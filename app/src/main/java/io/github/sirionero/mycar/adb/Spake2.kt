package io.github.sirionero.mycar.adb

import java.math.BigInteger
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * SPAKE2 exactly as BoringSSL does it (crypto/curve25519/spake25519.c), the way adb's pairing uses it
 * (adb/pairing_auth/pairing_auth.cpp): the side that pairs is Alice, Android's adbd is Bob. Byte for byte,
 * since the other side is BoringSSL itself:
 *  - the masks are the points M (Alice's) and N (Bob's), from SHA-256 of their seeds, as BoringSSL's
 *    comments give them; neither is in the prime-order subgroup;
 *  - the password scalar is SHA-512 of the password, reduced mod L, then with L, 2L and 4L added as its
 *    bottom three bits say, so that it's a multiple of 8 (BoringSSL's "password scalar hack", on by
 *    default): the masks come out in the prime-order subgroup;
 *  - the secret scalar is a multiple of 8;
 *  - the key is SHA-512 over Alice's name, Bob's name, Alice's message, Bob's message, the shared point
 *    and the password's SHA-512, each after its length as 8 bytes little-endian.
 */
internal class Spake2(
    private val alice: Boolean,
    private val myName: ByteArray,
    private val theirName: ByteArray,
    password: ByteArray,
    /** The secret scalar, a multiple of 8; random but for the tests. */
    private val secret: BigInteger = randomSecret(),
) {
    private val passwordHash: ByteArray = MessageDigest.getInstance("SHA-512").digest(password)
    private val passwordScalar: BigInteger = passwordScalar(passwordHash)

    /** The message for the other side: the secret's point, masked. */
    val message: ByteArray = run {
        require(secret.mod(EIGHT).signum() == 0)
        val mask = Edwards25519.multiply(passwordScalar, if (alice) M else N)
        Edwards25519.encode(Edwards25519.add(Edwards25519.multiply(secret, Edwards25519.BASE), mask))
    }

    /** The 64-byte key from the other side's message, or null if it isn't a point. */
    fun key(theirMessage: ByteArray): ByteArray? {
        if (theirMessage.size != 32) return null
        val theirs = Edwards25519.decode(theirMessage) ?: return null
        val theirMask = Edwards25519.multiply(passwordScalar, if (alice) N else M)
        val shared = Edwards25519.encode(Edwards25519.multiply(secret, Edwards25519.subtract(theirs, theirMask)))
        val sha = MessageDigest.getInstance("SHA-512")
        fun put(part: ByteArray) {
            var n = part.size.toLong()
            repeat(8) { sha.update((n and 0xff).toByte()); n = n ushr 8 }
            sha.update(part)
        }
        if (alice) {
            put(myName); put(theirName); put(message); put(theirMessage)
        } else {
            put(theirName); put(myName); put(theirMessage); put(message)
        }
        put(shared)
        put(passwordHash)
        return sha.digest()
    }

    companion object {
        private val EIGHT = BigInteger.valueOf(8)

        /** M: 5ada7e4b…d12e, from "edwards25519 point generation seed (M)". */
        val M: Edwards25519.Point = point("edwards25519 point generation seed (M)")

        /** N: 10e3df0a…c778, from "edwards25519 point generation seed (N)". */
        val N: Edwards25519.Point = point("edwards25519 point generation seed (N)")

        /** BoringSSL's genpoint: SHA-256 of the seed, then of the hash, until it decodes to a point. */
        private fun point(seed: String): Edwards25519.Point {
            val sha = MessageDigest.getInstance("SHA-256")
            var v = sha.digest(seed.toByteArray(Charsets.US_ASCII))
            while (true) {
                Edwards25519.decode(v)?.let { return it }
                v = sha.digest(v)
            }
        }

        /** The password's SHA-512 reduced mod L, made a multiple of 8 with L, 2L, 4L, as BoringSSL does. */
        fun passwordScalar(passwordHash: ByteArray): BigInteger {
            var w = Edwards25519.fromLittleEndian(passwordHash).mod(Edwards25519.L)
            var order = Edwards25519.L
            for (bit in intArrayOf(0, 1, 2)) {
                if (w.testBit(bit)) w = w.add(order)
                order = order.shiftLeft(1)
            }
            return w
        }

        /** 8 times a random scalar mod L, as SPAKE2_generate_msg makes its own. */
        fun randomSecret(random: SecureRandom = SecureRandom()): BigInteger {
            val bytes = ByteArray(64).also { random.nextBytes(it) }
            return Edwards25519.fromLittleEndian(bytes).mod(Edwards25519.L).shiftLeft(3)
        }
    }
}
