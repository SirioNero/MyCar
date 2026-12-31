package io.github.sirionero.mycar.adb

import java.math.BigInteger

/**
 * The group of edwards25519 (RFC 8032), as BoringSSL's SPAKE2 uses it (crypto/curve25519): points
 * decoded, added, multiplied and encoded, with nothing but BigInteger. Not constant-time: it runs a
 * handful of times, on the phone, for one pairing with Android's own adbd, whose code lasts a minute.
 *
 * Points are in extended coordinates (X:Y:Z:T), x = X/Z, y = Y/Z, x·y = T/Z, curve a = -1.
 */
internal object Edwards25519 {

    val P: BigInteger = BigInteger.ONE.shiftLeft(255).subtract(BigInteger.valueOf(19))

    /** The order of the prime-order subgroup. */
    val L: BigInteger = BigInteger.ONE.shiftLeft(252).add(BigInteger("27742317777372353535851937790883648493"))

    private val TWO = BigInteger.valueOf(2)
    private val D: BigInteger = BigInteger.valueOf(-121665).multiply(BigInteger.valueOf(121666).modInverse(P)).mod(P)
    private val D2: BigInteger = D.multiply(TWO).mod(P)
    private val SQRT_M1: BigInteger = TWO.modPow(P.subtract(BigInteger.ONE).shiftRight(2), P)

    class Point internal constructor(val x: BigInteger, val y: BigInteger, val z: BigInteger, val t: BigInteger)

    val IDENTITY = Point(BigInteger.ZERO, BigInteger.ONE, BigInteger.ONE, BigInteger.ZERO)

    /** The base point: y = 4/5, x even. */
    val BASE: Point = run {
        val y = BigInteger.valueOf(4).multiply(BigInteger.valueOf(5).modInverse(P)).mod(P)
        val bytes = littleEndian(y)
        checkNotNull(decode(bytes))
    }

    fun add(p: Point, q: Point): Point {
        // add-2008-hwcd-3, for a = -1.
        val a = p.y.subtract(p.x).multiply(q.y.subtract(q.x)).mod(P)
        val b = p.y.add(p.x).multiply(q.y.add(q.x)).mod(P)
        val c = p.t.multiply(D2).multiply(q.t).mod(P)
        val d = p.z.multiply(TWO).multiply(q.z).mod(P)
        val e = b.subtract(a)
        val f = d.subtract(c)
        val g = d.add(c)
        val h = b.add(a)
        return Point(e.multiply(f).mod(P), g.multiply(h).mod(P), f.multiply(g).mod(P), e.multiply(h).mod(P))
    }

    fun negate(p: Point): Point = Point(P.subtract(p.x).mod(P), p.y, p.z, P.subtract(p.t).mod(P))

    fun subtract(p: Point, q: Point): Point = add(p, negate(q))

    /** [k]·[p], for any k ≥ 0 (BoringSSL's scalars go up to 8·L, past 2^255). */
    fun multiply(k: BigInteger, p: Point): Point {
        require(k.signum() >= 0)
        var r = IDENTITY
        for (i in k.bitLength() - 1 downTo 0) {
            r = add(r, r)
            if (k.testBit(i)) r = add(r, p)
        }
        return r
    }

    /** The 32-byte encoding: y little-endian, the top bit x's sign (its lowest bit). */
    fun encode(p: Point): ByteArray {
        val zInv = p.z.modInverse(P)
        val x = p.x.multiply(zInv).mod(P)
        val y = p.y.multiply(zInv).mod(P)
        val out = littleEndian(y)
        if (x.testBit(0)) out[31] = (out[31].toInt() or 0x80).toByte()
        return out
    }

    /** A point from its encoding, or null if it isn't one on the curve (as x25519_ge_frombytes_vartime). */
    fun decode(bytes: ByteArray): Point? {
        if (bytes.size != 32) return null
        val sign = (bytes[31].toInt() ushr 7) and 1
        val y = fromLittleEndian(bytes).clearBit(255).mod(P)
        val yy = y.multiply(y).mod(P)
        val u = yy.subtract(BigInteger.ONE).mod(P)
        val v = D.multiply(yy).add(BigInteger.ONE).mod(P)
        // x = u·v³·(u·v⁷)^((p-5)/8), then fixed up by sqrt(-1) if needed.
        val v3 = v.multiply(v).multiply(v).mod(P)
        val v7 = v3.multiply(v3).multiply(v).mod(P)
        var x = u.multiply(v3).multiply(u.multiply(v7).mod(P).modPow(P.subtract(BigInteger.valueOf(5)).shiftRight(3), P)).mod(P)
        val vxx = v.multiply(x).multiply(x).mod(P)
        if (vxx != u) {
            if (vxx != P.subtract(u).mod(P)) return null
            x = x.multiply(SQRT_M1).mod(P)
        }
        if ((if (x.testBit(0)) 1 else 0) != sign) x = P.subtract(x).mod(P)
        return Point(x, y, BigInteger.ONE, x.multiply(y).mod(P))
    }

    fun equal(p: Point, q: Point): Boolean = encode(p).contentEquals(encode(q))

    /** The 32 bytes of [v] (< 2^256), least significant first. */
    fun littleEndian(v: BigInteger): ByteArray {
        val big = v.toByteArray()
        val out = ByteArray(32)
        for (i in big.indices) {
            val at = big.size - 1 - i
            if (i < 32) out[i] = big[at]
        }
        return out
    }

    fun fromLittleEndian(bytes: ByteArray): BigInteger = BigInteger(1, bytes.reversedArray())
}
