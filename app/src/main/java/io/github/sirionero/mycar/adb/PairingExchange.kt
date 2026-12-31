package io.github.sirionero.mycar.adb

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * What adb's pairing says once its TLS is up (adb/pairing_connection/pairing_connection.cpp), with
 * nothing of Android: each side sends its SPAKE2 message and reads the other's, then sends its PeerInfo
 * sealed with the key and reads the other's. The SPAKE2 password is the six digits of the code, then 64
 * bytes the TLS session exports with the label "adb-label\0" ([EXPORT_LABEL]): a man in the middle
 * would have two TLS sessions, and two passwords.
 *
 * Packets: version (1), type (0 SPAKE2's message, 1 PeerInfo), the length of what follows (4 bytes, big
 * endian), what follows. PeerInfo: a type (0 an adb public key, 1 a device's GUID) and 8191 bytes, the
 * text and zeros after it.
 */
internal object PairingExchange {

    /** The label for SSLSockets.exportKeyingMaterial, its NUL included, as adb's sizeof() counts it. */
    const val EXPORT_LABEL = "adb-label\u0000"
    const val EXPORT_LENGTH = 64

    const val CLIENT_NAME = "adb pair client\u0000"
    const val SERVER_NAME = "adb pair server\u0000"

    private const val VERSION = 1
    private const val TYPE_SPAKE2 = 0
    private const val TYPE_PEER_INFO = 1
    const val PEER_INFO_SIZE = 8192
    private const val MAX_PAYLOAD = PEER_INFO_SIZE * 2

    const val PEER_RSA_PUBLIC_KEY = 0
    const val PEER_DEVICE_GUID = 1

    /** What went wrong, in the words the screens say it with. */
    class Refused(val reason: Reason, message: String) : IOException(message)

    enum class Reason {
        /** The other side's PeerInfo didn't open with our key: the code typed isn't the one on the phone's screen. */
        WRONG_CODE,

        /** Not adb's pairing on the other end, or it closed. */
        NOT_ADB,
    }

    /** The other side's PeerInfo: its type and its text. */
    class Peer(val type: Int, val text: String)

    fun password(code: String, exported: ByteArray): ByteArray = code.toByteArray(Charsets.US_ASCII) + exported

    /** As the side that pairs: our SPAKE2 message out, theirs in, our PeerInfo (our adb public key) out, theirs in. */
    fun asClient(input: InputStream, output: OutputStream, password: ByteArray, publicKey: String,
                 spake: Spake2 = Spake2(true, CLIENT_NAME.ascii(), SERVER_NAME.ascii(), password)): Peer =
        exchange(input, output, spake, PEER_RSA_PUBLIC_KEY, publicKey)

    /** As adbd: for the tests. */
    fun asServer(input: InputStream, output: OutputStream, password: ByteArray, guid: String,
                 spake: Spake2 = Spake2(false, SERVER_NAME.ascii(), CLIENT_NAME.ascii(), password)): Peer =
        exchange(input, output, spake, PEER_DEVICE_GUID, guid)

    private fun exchange(input: InputStream, output: OutputStream, spake: Spake2, ourType: Int, ourText: String): Peer {
        val inData = DataInputStream(input)
        val outData = DataOutputStream(output)
        write(outData, TYPE_SPAKE2, spake.message)
        val theirMessage = read(inData, TYPE_SPAKE2)
        val key = spake.key(theirMessage) ?: throw Refused(Reason.NOT_ADB, "the other side's SPAKE2 message isn't a point")
        val cipher = PairingCipher(key)
        write(outData, TYPE_PEER_INFO, cipher.encrypt(peerInfo(ourType, ourText)))
        val sealed = read(inData, TYPE_PEER_INFO)
        val theirs = cipher.decrypt(sealed) ?: throw Refused(Reason.WRONG_CODE, "the other side's PeerInfo didn't open")
        if (theirs.size != PEER_INFO_SIZE) throw Refused(Reason.NOT_ADB, "a PeerInfo of ${theirs.size} bytes")
        var end = 1
        while (end < theirs.size && theirs[end] != 0.toByte()) end++
        return Peer(theirs[0].toInt() and 0xff, String(theirs, 1, end - 1, Charsets.UTF_8))
    }

    fun peerInfo(type: Int, text: String): ByteArray {
        val bytes = text.toByteArray(Charsets.UTF_8)
        require(bytes.size < PEER_INFO_SIZE - 1)
        return ByteArray(PEER_INFO_SIZE).also {
            it[0] = type.toByte()
            System.arraycopy(bytes, 0, it, 1, bytes.size)
        }
    }

    private fun write(out: DataOutputStream, type: Int, payload: ByteArray) {
        out.writeByte(VERSION)
        out.writeByte(type)
        out.writeInt(payload.size)
        out.write(payload)
        out.flush()
    }

    private fun read(input: DataInputStream, type: Int): ByteArray {
        val version: Int
        val theirType: Int
        val length: Int
        try {
            version = input.readUnsignedByte()
            theirType = input.readUnsignedByte()
            length = input.readInt()
        } catch (e: IOException) {
            throw Refused(Reason.NOT_ADB, "the other side closed (${e.javaClass.simpleName})")
        }
        if (version != VERSION || theirType != type || length <= 0 || length > MAX_PAYLOAD) {
            throw Refused(Reason.NOT_ADB, "a packet of version $version, type $theirType, $length bytes")
        }
        return ByteArray(length).also {
            try {
                input.readFully(it)
            } catch (e: IOException) {
                throw Refused(Reason.NOT_ADB, "the other side closed (${e.javaClass.simpleName})")
            }
        }
    }

    private fun String.ascii(): ByteArray = toByteArray(Charsets.US_ASCII)
}
