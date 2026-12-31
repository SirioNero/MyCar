package io.github.sirionero.mycar.adb

import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * adb's pairing cipher (adb/pairing_auth/aes_128_gcm.cpp): AES-128-GCM with a key from HKDF-SHA256 over
 * SPAKE2's 64 bytes (no salt, the info "adb pairing_auth aes-128-gcm key"), a 16-byte tag, no additional
 * data, and a nonce of 12 bytes that starts with a counter of the messages sent (or received) so far, 8
 * bytes little-endian, then zeros. One counter each way, both from 0.
 */
internal class PairingCipher(keyMaterial: ByteArray) {

    private val key = SecretKeySpec(hkdfSha256(keyMaterial, ByteArray(0), INFO.toByteArray(Charsets.US_ASCII), 16), "AES")
    private var sent = 0L
    private var received = 0L

    fun encrypt(plain: ByteArray): ByteArray = cipher(Cipher.ENCRYPT_MODE, sent++).doFinal(plain)

    /** The plain bytes, or null when they don't open: a wrong code, on one side or the other. */
    fun decrypt(sealed: ByteArray): ByteArray? = runCatching { cipher(Cipher.DECRYPT_MODE, received++).doFinal(sealed) }.getOrNull()

    private fun cipher(mode: Int, counter: Long): Cipher {
        val nonce = ByteArray(12)
        var n = counter
        for (i in 0 until 8) { nonce[i] = (n and 0xff).toByte(); n = n ushr 8 }
        return Cipher.getInstance("AES/GCM/NoPadding").apply { init(mode, key, GCMParameterSpec(128, nonce)) }
    }

    companion object {
        const val INFO = "adb pairing_auth aes-128-gcm key"

        /** RFC 5869, with an empty salt read as a hash's length of zeros. */
        fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(if (salt.isEmpty()) ByteArray(32) else salt, "HmacSHA256"))
            val prk = mac.doFinal(ikm)
            mac.init(SecretKeySpec(prk, "HmacSHA256"))
            val out = ByteArray(length)
            var t = ByteArray(0)
            var filled = 0
            var i = 1
            while (filled < length) {
                mac.update(t)
                mac.update(info)
                mac.update(i.toByte())
                t = mac.doFinal()
                val n = minOf(t.size, length - filled)
                System.arraycopy(t, 0, out, filled, n)
                filled += n
                i++
            }
            return out
        }
    }
}
