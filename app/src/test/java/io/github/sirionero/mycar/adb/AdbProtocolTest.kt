package io.github.sirionero.mycar.adb

import io.github.sirionero.mycar.SelfSignedCert
import java.math.BigInteger
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import java.util.Base64
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * adb's protocol against a stand-in for adbd on the JVM: CNXN, STLS, TLS 1.3 with our key's certificate
 * (adbd's check: the certificate's key among the paired ones), CNXN, then one command through the shell's
 * v2 framing. The real adbd is the CI's "wireless-debug".
 */
class AdbProtocolTest {

    @Test
    fun thePublicKeyInAdbsFormat() {
        val key = AdbKey.generate("myCar")
        val text = key.publicKeyText
        assertTrue(text.endsWith(" myCar"))
        val raw = Base64.getDecoder().decode(text.substringBefore(' '))
        assertEquals(524, raw.size)
        val b = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(64, b.int)
        val n0inv = b.int.toLong() and 0xffffffffL
        val modulus = ByteArray(256).also { b.get(it) }
        val rr = ByteArray(256).also { b.get(it) }
        val exponent = b.int
        val n = (key.keyPair.public as RSAPublicKey).modulus
        assertEquals(n, BigInteger(1, modulus.reversedArray()))
        assertEquals(BigInteger.ONE.shiftLeft(4096).mod(n), BigInteger(1, rr.reversedArray()))
        // n0inv = -1/n mod 2^32: n·n0inv + 1 is a multiple of 2^32.
        assertEquals(BigInteger.ZERO, n.multiply(BigInteger.valueOf(n0inv)).add(BigInteger.ONE).mod(BigInteger.ONE.shiftLeft(32)))
        assertEquals(65537, exponent)
    }

    /** adbd's part: [paired] is the key it knows; it answers the one command with [stdout] and [exit]. */
    private fun adbd(server: ServerSocket, paired: AdbKey, stdout: String, exit: Int, commands: MutableList<String>): Callable<String> = Callable {
        server.accept().use { plain ->
            val cnxn = AdbProtocol.read(plain.getInputStream())
            check(cnxn.command == AdbProtocol.CNXN) { "not a CNXN first" }
            AdbProtocol.write(plain.getOutputStream(), AdbProtocol.Message(AdbProtocol.STLS, AdbProtocol.STLS_VERSION, 0))
            val stls = AdbProtocol.read(plain.getInputStream())
            check(stls.command == AdbProtocol.STLS) { "not a STLS back" }
            val ours = SelfSignedCert.generate("adbd")
            val context = SSLContext.getInstance("TLSv1.3").apply {
                val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply { init(ours.keyStore, SelfSignedCert.PASSWORD) }
                init(kmf.keyManagers, arrayOf<TrustManager>(object : X509TrustManager {
                    override fun checkClientTrusted(chain: Array<out X509Certificate>, authType: String) {
                        // adbd_tls_verify_cert: the certificate's key has to be a paired one.
                        if (!chain[0].publicKey.encoded.contentEquals(paired.keyPair.public.encoded)) {
                            throw java.security.cert.CertificateException("not a paired key")
                        }
                    }
                    override fun checkServerTrusted(chain: Array<out X509Certificate>, authType: String) {}
                    override fun getAcceptedIssuers() = emptyArray<X509Certificate>()
                }), null)
            }
            val tls = context.socketFactory.createSocket(plain, "127.0.0.1", plain.port, true) as SSLSocket
            tls.useClientMode = false
            tls.needClientAuth = true
            tls.startHandshake()
            val input = tls.inputStream
            val output = tls.outputStream
            AdbProtocol.write(output, AdbProtocol.Message(AdbProtocol.CNXN, AdbProtocol.VERSION, AdbProtocol.MAX_PAYLOAD,
                "device::ro.product.name=sdk;features=shell_v2,cmd".toByteArray()))
            val open = AdbProtocol.read(input)
            check(open.command == AdbProtocol.OPEN)
            commands += String(open.payload).trimEnd('\u0000')
            val local = open.arg0
            AdbProtocol.write(output, AdbProtocol.Message(AdbProtocol.OKAY, 7, local))
            // The output in two writes, one shell packet cut across them, as a stream may come.
            val packets = AdbProtocol.shellPacket(1, stdout.toByteArray()) + AdbProtocol.shellPacket(2, "warn".toByteArray()) +
                AdbProtocol.shellPacket(3, byteArrayOf(exit.toByte()))
            val cut = 3
            for (part in listOf(packets.copyOfRange(0, cut), packets.copyOfRange(cut, packets.size))) {
                AdbProtocol.write(output, AdbProtocol.Message(AdbProtocol.WRTE, 7, local, part))
                val ack = AdbProtocol.read(input)
                check(ack.command == AdbProtocol.OKAY && ack.arg0 == local && ack.arg1 == 7) { "no OKAY for a WRTE" }
            }
            AdbProtocol.write(output, AdbProtocol.Message(AdbProtocol.CLSE, 7, local))
            val close = AdbProtocol.read(input)
            check(close.command == AdbProtocol.CLSE)
            "done"
        }
    }

    private fun client(port: Int, key: AdbKey, command: String): AdbProtocol.Result {
        Socket(InetAddress.getLoopbackAddress(), port).use { socket ->
            socket.soTimeout = 15_000
            val (input, output, banner) = AdbProtocol.connect(socket.getInputStream(), socket.getOutputStream()) {
                val tls = key.sslContext().socketFactory.createSocket(socket, "127.0.0.1", port, true) as SSLSocket
                tls.useClientMode = true
                tls.enabledProtocols = arrayOf("TLSv1.3")
                tls.startHandshake()
                tls.inputStream to tls.outputStream
            }
            assertTrue(banner.startsWith("device::"))
            return AdbProtocol.shell(input, output, command)
        }
    }

    @Test
    fun aCommandRunsWithThePairedKey() {
        val key = AdbKey.generate()
        val commands = mutableListOf<String>()
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { server ->
            val pool = Executors.newSingleThreadExecutor()
            try {
                val done = pool.submit(adbd(server, key, "Success\n", 0, commands))
                val result = client(server.localPort, key, "pm grant io.github.sirionero.mycar android.permission.WRITE_SECURE_SETTINGS")
                assertEquals("done", done.get(30, TimeUnit.SECONDS))
                assertEquals(0, result.exitCode)
                assertEquals("Success\n", result.stdout)
                assertEquals("warn", result.stderr)
                assertEquals(listOf("shell,v2,raw:pm grant io.github.sirionero.mycar android.permission.WRITE_SECURE_SETTINGS"), commands)
            } finally {
                pool.shutdownNow()
            }
        }
    }

    @Test
    fun anotherKeyIsSaidAsNotPaired() {
        val paired = AdbKey.generate()
        val other = AdbKey.generate()
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { server ->
            val pool = Executors.newSingleThreadExecutor()
            try {
                pool.submit(adbd(server, paired, "", 0, mutableListOf()))
                val e = runCatching { client(server.localPort, other, "id") }.exceptionOrNull()
                assertTrue("not refused: $e", e is AdbProtocol.Failed)
                assertEquals(AdbProtocol.Reason.NOT_PAIRED, (e as AdbProtocol.Failed).reason)
            } finally {
                pool.shutdownNow()
            }
        }
    }
}
