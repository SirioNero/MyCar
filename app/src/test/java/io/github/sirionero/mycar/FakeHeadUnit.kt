package io.github.sirionero.mycar

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.KeyStore
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.SSLEngineResult
import javax.net.ssl.SSLEngineResult.HandshakeStatus
import javax.net.ssl.X509TrustManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

/**
 * A head unit for the tests, as the phone meets one: it speaks first, it is the TLS client and it
 * shows a certificate of its own, which is how myCar tells head units apart ([PhoneTls.headUnitKey]).
 * Give its [input] and [output] to the phone's side.
 */
internal class FakeHeadUnit(private val certificate: KeyStore = SelfSignedCert.generate("head unit", "tests").keyStore) {

    private val toPhone = Line()
    private val fromPhone = Line()

    /** What the phone reads, and where it writes. */
    val input: InputStream get() = toPhone.input
    val output: OutputStream get() = fromPhone.output

    private val parser = Frames.Parser()
    private var tls = TlsClient(certificate)

    fun send(bytes: ByteArray) = toPhone.output.write(bytes)

    /** The connection ends, as when the cable goes or the head unit resets. */
    fun hangUp() = toPhone.output.close()

    /** The next frame from the phone; fails when none comes in twenty seconds (a slow machine makes its key in a few). */
    fun frame(): Frames.Frame {
        while (true) {
            parser.next()?.let { return it }
            val piece = fromPhone.poll(20_000) ?: throw AssertionError("nothing from the phone in 20 s")
            parser.append(piece, piece.size)
        }
    }

    /** Whether the phone sends nothing for [ms]. */
    fun quiet(ms: Long): Boolean {
        if (parser.next() != null) return false
        val piece = fromPhone.poll(ms) ?: return true
        parser.append(piece, piece.size)
        return false
    }

    /** The next message from the phone, which must be in the clear and in one frame: its id and body. */
    fun plain(): Pair<Int, ByteArray> {
        val frame = frame()
        assertFalse("in the clear", frame.encrypted)
        assertEquals(Frames.TYPE_BULK, frame.frameType)
        return id(frame.payload) to frame.payload.copyOfRange(2, frame.payload.size)
    }

    /**
     * The next message from the phone, which must be encrypted: its id, its body and the frames it
     * came in. Each frame is decrypted on its own, as aasdk does: one that ends in the middle of a TLS
     * record fails here.
     */
    fun encrypted(): Triple<Int, ByteArray, Int> {
        val whole = ByteArrayOutputStream()
        var frames = 0
        while (true) {
            val frame = frame()
            assertTrue("encrypted", frame.encrypted)
            assertEquals(Frames.CHANNEL_CONTROL, frame.channel)
            whole.write(tls.decrypt(frame.payload))
            frames++
            if (frame.frameType == Frames.TYPE_BULK || frame.frameType == Frames.TYPE_LAST) break
        }
        val message = whole.toByteArray()
        return Triple(id(message), message.copyOfRange(2, message.size), frames)
    }

    /** VersionRequest, and the phone's VersionResponse. */
    fun version(major: Int, minor: Int) {
        send(message(1, byteArrayOf(0, major.toByte(), 0, minor.toByte())))
        val (id, body) = plain()
        assertEquals("VersionResponse", 2, id)
        assertEquals("status", 0, body[5].toInt())
    }

    /** A TLS handshake from the start, with a new session on this side. */
    fun secure() {
        tls = TlsClient(certificate)
        var out = tls.pump(null)
        while (true) {
            out.forEach { send(message(3, it)) }
            if (tls.done) break
            val (id, body) = plain()
            assertEquals("EncapsulatedSSL", 3, id)
            out = tls.pump(body)
        }
    }

    /** AuthComplete: 0 accepts the phone's certificate. */
    fun auth(status: Int = 0) = send(message(4, Protobuf.varintField(1, status.toLong())))

    /**
     * From the VersionRequest to the phone's ServiceDiscoveryRequest, as a head unit that accepts the
     * certificate: the request's field numbers and the frames it came in.
     */
    fun start(major: Int, minor: Int): Pair<List<Int>, Int> {
        version(major, minor)
        secure()
        auth()
        val (id, body, frames) = encrypted()
        assertEquals("ServiceDiscoveryRequest", 5, id)
        return Wire.fields(body).map { it.number } to frames
    }

    companion object {
        /** A control message in the clear, as the head unit sends them before TLS is done. */
        fun message(id: Int, body: ByteArray = byteArrayOf()): ByteArray =
            Frames.build(Frames.CHANNEL_CONTROL, false, byteArrayOf((id shr 8).toByte(), id.toByte()) + body)

        private fun id(message: ByteArray) = ((message[0].toInt() and 0xFF) shl 8) or (message[1].toInt() and 0xFF)
    }

    /** Bytes one way, in the pieces they were written in. */
    private class Line {
        private val pieces = LinkedBlockingQueue<ByteArray>()

        val output: OutputStream = object : OutputStream() {
            override fun write(b: Int) = write(byteArrayOf(b.toByte()), 0, 1)
            override fun write(b: ByteArray, off: Int, len: Int) {
                if (len > 0) pieces.put(b.copyOfRange(off, off + len))
            }
            override fun close() = pieces.put(END)
        }

        /** Blocks like a socket, and gives -1 once the other side has closed. */
        val input: InputStream = object : InputStream() {
            private var piece = ByteArray(0)
            private var at = 0

            override fun read(): Int {
                val one = ByteArray(1)
                return if (read(one, 0, 1) < 0) -1 else one[0].toInt() and 0xFF
            }

            override fun read(b: ByteArray, off: Int, len: Int): Int {
                while (at == piece.size) {
                    if (piece === END) return -1
                    piece = pieces.take()
                    at = 0
                }
                val n = minOf(len, piece.size - at)
                System.arraycopy(piece, at, b, off, n)
                at += n
                return n
            }
        }

        fun poll(ms: Long): ByteArray? = pieces.poll(ms, TimeUnit.MILLISECONDS)?.takeUnless { it === END }

        private companion object {
            val END = ByteArray(0)
        }
    }

    /** The head unit's end of TLS: the client, with a certificate to show when the phone asks for one. */
    private class TlsClient(certificate: KeyStore) {
        private val engine: SSLEngine
        private var netIn = ByteArray(0)

        init {
            val keys = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
                .apply { init(certificate, SelfSignedCert.PASSWORD) }.keyManagers
            val context = SSLContext.getInstance("TLSv1.2").apply { init(keys, arrayOf(TrustAll), SecureRandom()) }
            engine = context.createSSLEngine().apply {
                useClientMode = true
                enabledProtocols = arrayOf("TLSv1.2")
                beginHandshake()
            }
        }

        val done: Boolean
            get() = engine.handshakeStatus == HandshakeStatus.NOT_HANDSHAKING &&
                engine.session.cipherSuite != "SSL_NULL_WITH_NULL_NULL"

        /** Takes in what the phone sent and gives what goes back, a TLS flight an element. */
        fun pump(incoming: ByteArray?): List<ByteArray> {
            if (incoming != null) netIn += incoming
            val out = ArrayList<ByteArray>()
            val source = ByteBuffer.wrap(netIn)
            val app = ByteBuffer.allocate(engine.session.applicationBufferSize)
            loop@ while (true) {
                when (engine.handshakeStatus) {
                    HandshakeStatus.NEED_TASK -> generateSequence { engine.delegatedTask }.forEach { it.run() }
                    HandshakeStatus.NEED_WRAP -> {
                        val net = ByteBuffer.allocate(engine.session.packetBufferSize)
                        val result = engine.wrap(ByteBuffer.allocate(0), net)
                        net.flip()
                        if (net.hasRemaining()) out += ByteArray(net.remaining()).also { net.get(it) }
                        if (result.status != SSLEngineResult.Status.OK) break@loop
                    }
                    HandshakeStatus.NEED_UNWRAP -> {
                        app.clear()
                        if (engine.unwrap(source, app).status != SSLEngineResult.Status.OK) break@loop
                    }
                    else -> break@loop
                }
            }
            netIn = ByteArray(source.remaining()).also { source.get(it) }
            return out
        }

        fun decrypt(cipher: ByteArray): ByteArray {
            val source = ByteBuffer.wrap(cipher)
            val out = ByteArrayOutputStream()
            val app = ByteBuffer.allocate(engine.session.applicationBufferSize)
            while (source.hasRemaining()) {
                app.clear()
                val result = engine.unwrap(source, app)
                assertEquals("a frame holds whole TLS records", SSLEngineResult.Status.OK, result.status)
                out.write(app.array(), 0, app.position())
            }
            return out.toByteArray()
        }
    }

    private object TrustAll : X509TrustManager {
        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    }
}
