package io.github.sirionero.mycar.door

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

/**
 * The covers of the answers given to myGlass, which has no network of its own for them: each under
 * a key made here, fetched from the service's own covers the first time myGlass opens it, made
 * small, and kept in memory only - never in a file: a cover says what was looked for. The last
 * searches' covers stay; older keys open nothing.
 */
internal object DoorArt {
    private class Cover(val address: String, var jpeg: ByteArray? = null, var failed: Boolean = false)

    private val http = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.SECONDS)
        .callTimeout(5, TimeUnit.SECONDS)
        .followRedirects(false)
        .build()
    private val random = SecureRandom()
    private val covers = LinkedHashMap<String, Cover>()

    /** A key for the cover at [address], which [DoorPage.mayShow] has passed. */
    fun keep(address: String): String = synchronized(covers) {
        covers.entries.firstOrNull { it.value.address == address }?.let { return it.key }
        val key = ByteArray(12).also(random::nextBytes).joinToString("") { "%02x".format(it) }
        covers[key] = Cover(address)
        while (covers.size > KEPT) covers.remove(covers.keys.first())
        key
    }

    /** The cover under [key] as a small JPEG, fetched now if it wasn't yet; null when there's none. Never on the main thread. */
    fun jpeg(key: String): ByteArray? {
        val cover = synchronized(covers) { covers[key] } ?: return null
        synchronized(cover) {
            cover.jpeg?.let { return it }
            if (cover.failed) return null
            val made = runCatching { small(fetch(cover.address)) }.getOrNull()
            if (made == null) cover.failed = true else cover.jpeg = made
            return made
        }
    }

    /** Everything goes: the door was turned off, or the phone is short of memory. */
    fun forget() = synchronized(covers) { covers.clear() }

    private fun fetch(address: String): ByteArray {
        http.newCall(Request.Builder().url(address).build()).execute().use { response ->
            if (!response.isSuccessful) error("no cover")
            val source = response.body?.source() ?: error("no cover")
            // No more than a cover weighs: a longer answer is left there.
            if (source.request(MAX_BYTES + 1)) error("too big")
            return source.readByteArray()
        }
    }

    private fun small(bytes: ByteArray): ByteArray? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= DoorPact.ART_PX) sample *= 2
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val longest = maxOf(decoded.width, decoded.height)
        val fitted = if (longest <= DoorPact.ART_PX) decoded else Bitmap.createScaledBitmap(
            decoded,
            (decoded.width * DoorPact.ART_PX / longest).coerceAtLeast(1),
            (decoded.height * DoorPact.ART_PX / longest).coerceAtLeast(1),
            true,
        )
        val out = ByteArrayOutputStream()
        fitted.compress(Bitmap.CompressFormat.JPEG, 82, out)
        if (fitted !== decoded) fitted.recycle()
        decoded.recycle()
        return out.toByteArray()
    }

    /** Three searches of ten. */
    private const val KEPT = 30
    private const val MAX_BYTES = 600_000L
}
