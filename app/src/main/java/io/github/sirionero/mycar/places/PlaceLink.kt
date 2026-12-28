package io.github.sirionero.mycar.places

import java.util.Locale

/**
 * The link a map app is sent to drive to a [Place]: `geo:LAT,LNG?q=LAT,LNG(Name)`, the one Android's
 * map apps pass each other, with androidx.car.app's ACTION_NAVIGATE. No Android here (PlaceLinkTest).
 *
 * The coordinates say where; the name is only what the app shows. They come twice because apps
 * differ in which they read: before the question mark is the plain form of the link, after it the
 * one that carries the name. Read in their sources (December 2026): Vela Maps and OsmAnd open their
 * route preview on it, and the driver taps their Go; Organic Maps and CoMaps show the point on their
 * map. None of them starts guiding by itself.
 *
 * Words to look up ("navigate to the station") are another link, `geo:0,0?q=words`, and the app
 * searches near itself: see [io.github.sirionero.mycar.host.CarAppConnection].
 */
object PlaceLink {

    private const val SCHEME = "geo:"

    /** A name longer than this is cut: it is a label on the app's screen, not the address. */
    private const val NAME_MAX = 80

    /** The link for [place], or null for a point that isn't on the Earth. */
    fun of(place: Place): String? {
        if (!place.onEarth) return null
        val at = "${number(place.lat)},${number(place.lng)}"
        val name = label(place.name)
        return if (name.isEmpty()) "$SCHEME$at?q=$at" else "$SCHEME$at?q=$at(${encode(name)})"
    }

    /** Whether a destination handed to the map app is one of these links, not words to look up. */
    fun isPlace(destination: String): Boolean = destination.startsWith(SCHEME)

    /** Six decimals (a tenth of a metre), a dot whatever the phone's language, never an exponent. */
    internal fun number(value: Double): String =
        String.format(Locale.ROOT, "%.6f", value).trimEnd('0').let { if (it.endsWith('.')) it + "0" else it }

    /** The name on one line, without the characters that would end the link's name early. */
    internal fun label(name: String): String =
        name.map { if (it.isISOControl()) ' ' else it }.joinToString("")
            .replace(Regex("\\s+"), " ").trim().take(NAME_MAX).trim()

    /** Percent-encoded as UTF-8, all but letters, digits and `-._~`: a space is `%20`, never a plus. */
    internal fun encode(text: String): String = buildString {
        for (byte in text.toByteArray(Charsets.UTF_8)) {
            val c = byte.toInt().toChar()
            if (byte >= 0 && (c.isAsciiLetterOrDigit() || c in "-._~")) append(c)
            else append('%').append(HEX[(byte.toInt() shr 4) and 0xF]).append(HEX[byte.toInt() and 0xF])
        }
    }

    private fun Char.isAsciiLetterOrDigit() = this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9'

    private const val HEX = "0123456789ABCDEF"
}
