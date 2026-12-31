package io.github.sirionero.mycar.adb

import java.math.BigInteger
import java.security.MessageDigest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SPAKE2 as BoringSSL does it. The vectors come from an independent reference written in Python from
 * RFC 8032's formulas (affine coordinates, its own decoding), with fixed secrets: if the two agree, the
 * group's arithmetic and BoringSSL's steps are the same in both. The real check is Android's own adbd,
 * which is BoringSSL: the CI's "wireless-debug" pairs with it.
 */
class Spake2Test {

    private fun hex(s: String) = ByteArray(s.length / 2) { s.substring(2 * it, 2 * it + 2).toInt(16).toByte() }
    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }

    private val client = PairingExchange.CLIENT_NAME.toByteArray(Charsets.US_ASCII)
    private val server = PairingExchange.SERVER_NAME.toByteArray(Charsets.US_ASCII)
    private val password = "123456".toByteArray() + ByteArray(64) { it.toByte() }

    private fun secret(seed: String): BigInteger =
        Edwards25519.fromLittleEndian(MessageDigest.getInstance("SHA-512").digest(seed.toByteArray())).mod(Edwards25519.L).shiftLeft(3)

    @Test
    fun theMasksAreBoringSslPoints() {
        assertEquals("5ada7e4bf6ddd9adb6626d32131c6b5c51a1e347a3478f53cfcf441b88eed12e", hex(Edwards25519.encode(Spake2.M)))
        assertEquals("10e3df0ae37d8e7a99b5fe74b44672103dbddcbd06af680d71329a11693bc778", hex(Edwards25519.encode(Spake2.N)))
        // BoringSSL's comments give their coordinates too.
        val zInv = Spake2.M.z.modInverse(Edwards25519.P)
        assertEquals(BigInteger("31406539342727633121250288103050113562375374900226415211311216773867585644232"), Spake2.M.x.multiply(zInv).mod(Edwards25519.P))
        assertEquals(BigInteger("21177308356423958466833845032658859666296341766942662650232962324899758529114"), Spake2.M.y.multiply(zInv).mod(Edwards25519.P))
        // Neither is in the prime-order subgroup: why the password scalar has to be a multiple of 8.
        assertFalse(Edwards25519.equal(Edwards25519.multiply(Edwards25519.L, Spake2.M), Edwards25519.IDENTITY))
        assertFalse(Edwards25519.equal(Edwards25519.multiply(Edwards25519.L, Spake2.N), Edwards25519.IDENTITY))
    }

    @Test
    fun theBasePointIsEd25519s() {
        assertEquals("5866666666666666666666666666666666666666666666666666666666666666", hex(Edwards25519.encode(Edwards25519.BASE)))
        assertTrue(Edwards25519.equal(Edwards25519.multiply(Edwards25519.L, Edwards25519.BASE), Edwards25519.IDENTITY))
    }

    @Test
    fun thePasswordScalarIsBoringSslsHack() {
        val scalar = Spake2.passwordScalar(MessageDigest.getInstance("SHA-512").digest(password))
        assertEquals(BigInteger("39837409025852073884755531889382442941408848465909466083593610855980979708736"), scalar)
        assertEquals(0, scalar.mod(BigInteger.valueOf(8)).toInt())
    }

    @Test
    fun aliceAndBobAsThePythonReferenceHasThem() {
        val alice = Spake2(true, client, server, password, secret("alice secret"))
        val bob = Spake2(false, server, client, password, secret("bob secret"))
        assertEquals("b39c717e5c3a312cc51b89e0ec09f1024421c397e81b3a69125d91ffe015e443", hex(alice.message))
        assertEquals("6dea365a82a8ed4cae9d9ae73d62e7e13425eb3a02539c02192f3a2d75927fa6", hex(bob.message))
        val key = "a95efb8359cd5833e33644e94f69635ed951cda04cfb04b74673229723705ec0" +
            "41d7713965b5d033cadc6836c0d47fe2a93696d4c76e003ee842109548e6b334"
        assertEquals(key, hex(alice.key(bob.message)!!))
        assertEquals(key, hex(bob.key(alice.message)!!))
    }

    @Test
    fun randomSecretsAgreeAndAWrongCodeDoesNot() {
        repeat(3) {
            val alice = Spake2(true, client, server, password)
            val bob = Spake2(false, server, client, password)
            assertArrayEquals(alice.key(bob.message), bob.key(alice.message))
            val wrong = Spake2(false, server, client, "654321".toByteArray() + ByteArray(64) { i -> i.toByte() })
            assertFalse(alice.key(wrong.message)!!.contentEquals(wrong.key(alice.message)!!))
        }
    }

    @Test
    fun aMessageThatIsntAPointIsRefused() {
        val alice = Spake2(true, client, server, password)
        // y = 2: (y² - 1)/(d·y² + 1) has no square root.
        val notAPoint = ByteArray(32).also { it[0] = 2 }
        assertNull(Edwards25519.decode(notAPoint))
        assertNull(alice.key(notAPoint))
        assertNull(alice.key(ByteArray(31)))
        assertNotNull(alice.key(Edwards25519.encode(Edwards25519.BASE)))
    }

    @Test
    fun encodingAndDecodingGoBothWays() {
        var p = Edwards25519.BASE
        repeat(20) {
            val bytes = Edwards25519.encode(p)
            assertArrayEquals(bytes, Edwards25519.encode(Edwards25519.decode(bytes)!!))
            p = Edwards25519.add(p, Spake2.M)
        }
    }
}
