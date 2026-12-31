package io.github.sirionero.mycar.adb

import android.net.ssl.SSLSockets
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import javax.net.ssl.SSLSocket

/**
 * Android's Wireless debugging from myCar itself, on the phone's own 127.0.0.1 only: the pairing (TLS 1.3,
 * then adb's exchange with the code and the key TLS exports) and the commands (adb's protocol, TLS with
 * the paired key). Blocking: on a thread of its own.
 */
internal object WirelessDebug {

    /** 127.0.0.1 itself: Android's InetAddress.getLoopbackAddress() is ::1. */
    private val LOOPBACK: InetAddress = Inet4Address.getByAddress(byteArrayOf(127, 0, 0, 1))

    private const val CONNECT_MS = 5_000
    private const val READ_MS = 20_000

    /** Pairs [key] with the pairing service at [port], with the six digits of [code]; adbd's GUID back. */
    fun pair(port: Int, code: String, key: AdbKey): String {
        Socket().use { plain ->
            plain.connect(InetSocketAddress(LOOPBACK, port), CONNECT_MS)
            plain.soTimeout = READ_MS
            plain.tcpNoDelay = true
            val tls = tlsOver(plain, port, key)
            // adb's pairing: SPAKE2's password is the code, then 64 bytes of this TLS session ("adb-label\0").
            val exported = SSLSockets.exportKeyingMaterial(tls, PairingExchange.EXPORT_LABEL, null, PairingExchange.EXPORT_LENGTH)
                ?: throw PairingExchange.Refused(PairingExchange.Reason.NOT_ADB, "no keying material from the TLS session")
            val peer = PairingExchange.asClient(tls.inputStream, tls.outputStream, PairingExchange.password(code, exported), key.publicKeyText)
            if (peer.type != PairingExchange.PEER_DEVICE_GUID) throw PairingExchange.Refused(PairingExchange.Reason.NOT_ADB, "a PeerInfo of type ${peer.type}")
            return peer.text
        }
    }

    /** Runs [commands], one after the other, through adbd's shell at [port], with the paired [key]. */
    fun run(port: Int, key: AdbKey, commands: List<String>): List<AdbProtocol.Result> {
        Socket().use { plain ->
            plain.connect(InetSocketAddress(LOOPBACK, port), CONNECT_MS)
            plain.soTimeout = READ_MS
            plain.tcpNoDelay = true
            val (input, output, _) = AdbProtocol.connect(plain.getInputStream(), plain.getOutputStream()) {
                val tls = tlsOver(plain, port, key)
                tls.inputStream to tls.outputStream
            }
            return commands.mapIndexed { i, command -> AdbProtocol.shell(input, output, command, localId = i + 1) }
        }
    }

    private fun tlsOver(plain: Socket, port: Int, key: AdbKey): SSLSocket {
        val tls = key.sslContext().socketFactory.createSocket(plain, "127.0.0.1", port, true) as SSLSocket
        tls.useClientMode = true
        tls.enabledProtocols = arrayOf("TLSv1.3")
        tls.soTimeout = READ_MS
        tls.startHandshake()
        return tls
    }
}
