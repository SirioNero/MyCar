package io.github.sirionero.mycar.adb

import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.security.MessageDigest
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test

/** adb's pairing cipher and its exchange, both sides on the JVM (adbd's side only for the tests). */
class PairingExchangeTest {

    private fun hex(s: String) = ByteArray(s.length / 2) { s.substring(2 * it, 2 * it + 2).toInt(16).toByte() }
    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }

    @Test
    fun hkdfAsRfc5869HasIt() {
        // RFC 5869 test case 3: no salt, no info.
        val okm = PairingCipher.hkdfSha256(ByteArray(22) { 0x0b }, ByteArray(0), ByteArray(0), 42)
        assertEquals("8da4e775a563c18f715f802a063c5a31b8a11f5c5ee1879ec3454e5f3c738d2d9d201395faa4b61a96c8", hex(okm))
    }

    @Test
    fun theCipherAsPythonsCryptographyHasIt() {
        // From the key of Spake2Test: HKDF and AES-GCM by the Python cryptography package.
        val keyMaterial = hex("a95efb8359cd5833e33644e94f69635ed951cda04cfb04b74673229723705ec0" +
            "41d7713965b5d033cadc6836c0d47fe2a93696d4c76e003ee842109548e6b334")
        assertEquals("23e473d717210a5fcaa1a81a6964e96d",
            hex(PairingCipher.hkdfSha256(keyMaterial, ByteArray(0), PairingCipher.INFO.toByteArray(), 16)))
        val cipher = PairingCipher(keyMaterial)
        val first = cipher.encrypt(PairingExchange.peerInfo(0, "QAAAAtest myCar"))
        assertEquals(8208, first.size)
        assertEquals("decf67f920dc2a985b28abb7a8b3c42fb23e64ca3ea310aa1b0e2bc378b4e76f", hex(MessageDigest.getInstance("SHA-256").digest(first)))
        // The second message: the counter in the nonce is 1.
        assertEquals("39977630aea70bbd7686f79610aaf6084393dc3eb3ff", hex(cipher.encrypt("second".toByteArray())))
        val other = PairingCipher(keyMaterial)
        assertArrayEquals(PairingExchange.peerInfo(0, "QAAAAtest myCar"), other.decrypt(first))
        assertNull(other.decrypt(first))   // the same again: the counter has moved on
    }

    private fun pipes(): Pair<PipedInputStream, PipedOutputStream> {
        val input = PipedInputStream(64 * 1024)
        return input to PipedOutputStream(input)
    }

    private fun run(clientCode: String, serverCode: String): Pair<Result<PairingExchange.Peer>, Result<PairingExchange.Peer>> {
        val exported = ByteArray(64) { (it * 7).toByte() }
        val (toServerIn, toServerOut) = pipes()
        val (toClientIn, toClientOut) = pipes()
        val pool = Executors.newFixedThreadPool(2)
        try {
            val server = pool.submit(Callable {
                runCatching {
                    PairingExchange.asServer(toServerIn, toClientOut, PairingExchange.password(serverCode, exported), "adb-EMULATOR-abcdef")
                }.also { toClientOut.close() }
            })
            val client = pool.submit(Callable {
                runCatching {
                    PairingExchange.asClient(toClientIn, toServerOut, PairingExchange.password(clientCode, exported), "QAAAAkey myCar")
                }.also { toServerOut.close() }
            })
            return client.get(30, TimeUnit.SECONDS) to server.get(30, TimeUnit.SECONDS)
        } finally {
            pool.shutdownNow()
        }
    }

    @Test
    fun theSameCodePairs() {
        val (client, server) = run("123456", "123456")
        assertEquals(PairingExchange.PEER_DEVICE_GUID, client.getOrThrow().type)
        assertEquals("adb-EMULATOR-abcdef", client.getOrThrow().text)
        assertEquals(PairingExchange.PEER_RSA_PUBLIC_KEY, server.getOrThrow().type)
        assertEquals("QAAAAkey myCar", server.getOrThrow().text)
    }

    @Test
    fun aWrongCodeIsSaidAsOne() {
        val (client, server) = run("123456", "123457")
        val e = client.exceptionOrNull() as? PairingExchange.Refused ?: fail("the client paired with a wrong code").let { return }
        assertEquals(PairingExchange.Reason.WRONG_CODE, e.reason)
        assertEquals(PairingExchange.Reason.WRONG_CODE, (server.exceptionOrNull() as PairingExchange.Refused).reason)
    }
}
