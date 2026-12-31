package io.github.sirionero.mycar.adb

import io.github.sirionero.mycar.SelfSignedCert
import java.math.BigInteger
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Principal
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import java.security.spec.RSAKeyGenParameterSpec
import java.util.Base64
import javax.net.ssl.KeyManager
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.TrustManager
import javax.net.ssl.X509ExtendedKeyManager
import javax.net.ssl.X509ExtendedTrustManager

/**
 * The key Wireless debugging pairs with: an RSA-2048 key made for one run, never written anywhere, gone
 * with it. adbd knows it from then on by its public half in adb's own format ([publicKeyText]), and TLS
 * shows it in a self-signed certificate ([certificate]): at the connection adbd takes the key out of the
 * certificate and looks for it among the paired ones.
 */
internal class AdbKey private constructor(val keyPair: KeyPair, val certificate: X509Certificate, private val name: String) {

    /** The public key as adbkey.pub has it: base64 of android_pubkey_encode's struct, a space, a name. */
    val publicKeyText: String get() = encodePublicKey(keyPair.public as RSAPublicKey) + " " + name

    /**
     * TLS 1.3 with this key as our certificate. The other side's certificate is taken as it comes: the
     * pairing proves itself with the code (SPAKE2, bound to this TLS session's exported key), and the
     * connection goes only to the phone's own 127.0.0.1, its outcome read back from Android itself.
     */
    fun sslContext(): SSLContext = SSLContext.getInstance("TLSv1.3").apply {
        init(arrayOf<KeyManager>(OurKey(keyPair.private, certificate)), arrayOf<TrustManager>(AnyCertificate), SecureRandom())
    }

    companion object {
        fun generate(name: String = "myCar"): AdbKey {
            val pair = KeyPairGenerator.getInstance("RSA").apply {
                initialize(RSAKeyGenParameterSpec(2048, RSAKeyGenParameterSpec.F4), SecureRandom())
            }.generateKeyPair()
            return AdbKey(pair, SelfSignedCert.certificateFor(pair, "myCar"), name)
        }

        /**
         * android_pubkey_encode (libcrypto_utils): the modulus's length in 32-bit words (64), n0inv =
         * -1/n mod 2^32, the modulus little endian, rr = (2^2048)^2 mod n little endian, the exponent; all
         * the numbers 4 bytes little endian. 524 bytes, then base64.
         */
        fun encodePublicKey(key: RSAPublicKey): String {
            val n = key.modulus
            require(n.bitLength() == 2048) { "adb's keys are 2048 bits" }
            val r32 = BigInteger.ONE.shiftLeft(32)
            val n0inv = r32.subtract(n.mod(r32).modInverse(r32)).toLong().toInt()
            val rr = BigInteger.ONE.shiftLeft(2048).pow(2).mod(n)
            val out = ByteBuffer.allocate(4 + 4 + 256 + 256 + 4).order(ByteOrder.LITTLE_ENDIAN)
            out.putInt(64)
            out.putInt(n0inv)
            out.put(littleEndian(n, 256))
            out.put(littleEndian(rr, 256))
            out.putInt(key.publicExponent.toInt())
            return Base64.getEncoder().encodeToString(out.array())
        }

        private fun littleEndian(v: BigInteger, size: Int): ByteArray {
            val big = v.toByteArray()
            val out = ByteArray(size)
            for (i in 0 until minOf(size, big.size)) out[i] = big[big.size - 1 - i]
            return out
        }
    }

    /** Our one key, whatever TLS asks for. */
    private class OurKey(private val key: PrivateKey, private val certificate: X509Certificate) : X509ExtendedKeyManager() {
        override fun getClientAliases(keyType: String?, issuers: Array<out Principal>?) = arrayOf(ALIAS)
        override fun chooseClientAlias(keyType: Array<out String>?, issuers: Array<out Principal>?, socket: Socket?) = ALIAS
        override fun chooseEngineClientAlias(keyType: Array<out String>?, issuers: Array<out Principal>?, engine: SSLEngine?) = ALIAS
        override fun getServerAliases(keyType: String?, issuers: Array<out Principal>?) = arrayOf(ALIAS)
        override fun chooseServerAlias(keyType: String?, issuers: Array<out Principal>?, socket: Socket?) = ALIAS
        override fun chooseEngineServerAlias(keyType: String?, issuers: Array<out Principal>?, engine: SSLEngine?) = ALIAS
        override fun getCertificateChain(alias: String?) = arrayOf(certificate)
        override fun getPrivateKey(alias: String?) = key

        companion object { const val ALIAS = "adb" }
    }

    /** See [sslContext]. */
    private object AnyCertificate : X509ExtendedTrustManager() {
        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?, socket: Socket?) {}
        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?, socket: Socket?) {}
        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?, engine: SSLEngine?) {}
        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?, engine: SSLEngine?) {}
        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    }
}
