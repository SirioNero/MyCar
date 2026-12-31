package io.github.sirionero.mycar.adb

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * The part of adb's own protocol (adb's protocol.txt, adb.cpp) that runs one command through adbd's
 * shell over Wireless debugging, with nothing of Android:
 *  - CNXN out ("host::features=shell_v2"), adbd answers STLS, STLS back, then TLS over the same socket
 *    ([upgrade]: our certificate is the key that was paired), then adbd's own CNXN, inside TLS;
 *  - OPEN "shell,v2,raw:<command>": the command as the shell user, without a terminal, with the shell's
 *    v2 framing: packets of an id (1 stdout, 2 stderr, 3 the exit code), a length (4 bytes little
 *    endian), what follows; each WRTE answered with OKAY; CLSE at the end, answered with CLSE.
 * Messages: command, arg0, arg1, the payload's length and byte sum, the command XOR 0xffffffff, all 4
 * bytes little endian, then the payload.
 */
internal object AdbProtocol {

    const val CNXN = 0x4e584e43
    const val STLS = 0x534c5453
    const val AUTH = 0x48545541
    const val OPEN = 0x4e45504f
    const val OKAY = 0x59414b4f
    const val WRTE = 0x45545257
    const val CLSE = 0x45534c43

    const val VERSION = 0x01000001
    const val STLS_VERSION = 0x01000000
    const val MAX_PAYLOAD = 1024 * 1024
    const val BANNER = "host::features=shell_v2"

    private const val SHELL_STDOUT = 1
    private const val SHELL_STDERR = 2
    private const val SHELL_EXIT = 3

    class Message(val command: Int, val arg0: Int, val arg1: Int, val payload: ByteArray = ByteArray(0)) {
        override fun toString(): String = "${name(command)}($arg0, $arg1, ${payload.size} bytes)"
    }

    /** Why it stopped, for the screens. */
    class Failed(val reason: Reason, message: String) : IOException(message)

    enum class Reason {
        /** adbd closed or wanted something else than TLS: Wireless debugging not on, or not adbd. */
        NOT_ADB,

        /** The TLS handshake failed: adbd doesn't know our key (the pairing didn't take, or it was forgotten). */
        NOT_PAIRED,

        /** adbd refused the shell. */
        NO_SHELL,
    }

    /** What a command said, and how it ended. */
    class Result(val exitCode: Int?, val stdout: String, val stderr: String)

    fun write(out: OutputStream, m: Message) {
        val header = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
        header.putInt(m.command).putInt(m.arg0).putInt(m.arg1).putInt(m.payload.size)
        header.putInt(m.payload.fold(0) { sum, b -> sum + (b.toInt() and 0xff) })
        header.putInt(m.command.inv())
        out.write(header.array())
        out.write(m.payload)
        out.flush()
    }

    fun read(input: InputStream): Message {
        val data = DataInputStream(input)
        val header = ByteArray(24)
        try {
            data.readFully(header)
        } catch (e: IOException) {
            throw Failed(Reason.NOT_ADB, "adbd closed (${e.javaClass.simpleName})")
        }
        val b = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        val command = b.int
        val arg0 = b.int
        val arg1 = b.int
        val length = b.int
        b.int // the byte sum: adbd from version 0x01000001 doesn't check it, and neither do we
        val magic = b.int
        if (magic != command.inv() || length < 0 || length > MAX_PAYLOAD) {
            throw Failed(Reason.NOT_ADB, "not an adb message (${Integer.toHexString(command)}, $length bytes)")
        }
        val payload = ByteArray(length)
        try {
            data.readFully(payload)
        } catch (e: IOException) {
            throw Failed(Reason.NOT_ADB, "adbd closed (${e.javaClass.simpleName})")
        }
        return Message(command, arg0, arg1, payload)
    }

    /**
     * The start, on a plain socket's streams: CNXN, then the STLS that Wireless debugging's adbd always
     * answers, then [upgrade] (the TLS handshake on the same socket, giving its streams), then adbd's CNXN.
     * Returns the streams inside TLS and adbd's banner.
     */
    fun connect(
        input: InputStream,
        output: OutputStream,
        upgrade: () -> Pair<InputStream, OutputStream>,
    ): Triple<InputStream, OutputStream, String> {
        write(output, Message(CNXN, VERSION, MAX_PAYLOAD, BANNER.toByteArray(Charsets.US_ASCII)))
        val first = read(input)
        if (first.command != STLS) {
            throw Failed(Reason.NOT_ADB, "adbd answered ${first} instead of STLS")
        }
        write(output, Message(STLS, STLS_VERSION, 0))
        val (tlsIn, tlsOut) = try {
            upgrade()
        } catch (e: IOException) {
            throw Failed(Reason.NOT_PAIRED, "the TLS handshake failed (${e.javaClass.simpleName})")
        }
        while (true) {
            val m = try {
                read(tlsIn)
            } catch (e: Failed) {
                // adbd checks our certificate's key against the paired ones, and closes if it isn't one.
                throw Failed(Reason.NOT_PAIRED, "adbd closed after TLS (${e.message})")
            }
            when (m.command) {
                CNXN -> return Triple(tlsIn, tlsOut, String(m.payload, Charsets.UTF_8).trimEnd('\u0000'))
                AUTH -> throw Failed(Reason.NOT_PAIRED, "adbd asked for adb's older key check")
                else -> continue
            }
        }
    }

    /** One command through "shell,v2,raw:", on the streams [connect] gave; [localId] is ours for the stream. */
    fun shell(input: InputStream, output: OutputStream, command: String, localId: Int = 1): Result {
        write(output, Message(OPEN, localId, 0, ("shell,v2,raw:$command\u0000").toByteArray(Charsets.UTF_8)))
        var remoteId = 0
        val stdout = ByteArrayOutputStream()
        val stderr = ByteArrayOutputStream()
        var exitCode: Int? = null
        val pending = ByteArrayOutputStream()
        while (true) {
            val m = read(input)
            when (m.command) {
                OKAY -> if (m.arg1 == localId) remoteId = m.arg0
                WRTE -> {
                    if (m.arg1 != localId) continue
                    remoteId = m.arg0
                    write(output, Message(OKAY, localId, remoteId))
                    pending.write(m.payload)
                    exitCode = drain(pending, stdout, stderr) ?: exitCode
                }
                CLSE -> {
                    if (m.arg1 != localId && m.arg1 != 0) continue
                    if (remoteId == 0) throw Failed(Reason.NO_SHELL, "adbd refused the shell")
                    write(output, Message(CLSE, localId, remoteId))
                    return Result(exitCode, stdout.toString("UTF-8"), stderr.toString("UTF-8"))
                }
                else -> continue
            }
        }
    }

    /** The whole shell packets in [pending] moved to stdout and stderr; the exit code if one came. */
    private fun drain(pending: ByteArrayOutputStream, stdout: ByteArrayOutputStream, stderr: ByteArrayOutputStream): Int? {
        val bytes = pending.toByteArray()
        var at = 0
        var exit: Int? = null
        while (bytes.size - at >= 5) {
            val id = bytes[at].toInt() and 0xff
            val length = ByteBuffer.wrap(bytes, at + 1, 4).order(ByteOrder.LITTLE_ENDIAN).int
            if (length < 0 || bytes.size - at - 5 < length) break
            val start = at + 5
            when (id) {
                SHELL_STDOUT -> stdout.write(bytes, start, length)
                SHELL_STDERR -> stderr.write(bytes, start, length)
                SHELL_EXIT -> if (length >= 1) exit = bytes[start].toInt() and 0xff
            }
            at = start + length
        }
        pending.reset()
        pending.write(bytes, at, bytes.size - at)
        return exit
    }

    /** A shell packet, for the tests' adbd. */
    fun shellPacket(id: Int, data: ByteArray): ByteArray =
        ByteBuffer.allocate(5 + data.size).order(ByteOrder.LITTLE_ENDIAN).put(id.toByte()).putInt(data.size).put(data).array()

    fun name(command: Int): String = when (command) {
        CNXN -> "CNXN"; STLS -> "STLS"; AUTH -> "AUTH"; OPEN -> "OPEN"
        OKAY -> "OKAY"; WRTE -> "WRTE"; CLSE -> "CLSE"
        else -> "0x" + Integer.toHexString(command)
    }
}
