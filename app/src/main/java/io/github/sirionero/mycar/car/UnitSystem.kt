package io.github.sirionero.mycar.car

import kotlin.math.roundToInt

/** Resolved measurement system (never [Units.AUTO]). */
enum class ResolvedUnits(val imperialDistances: Boolean, val fahrenheit: Boolean, val shortYards: Boolean) {
    METRIC(imperialDistances = false, fahrenheit = false, shortYards = false),
    IMPERIAL(imperialDistances = true, fahrenheit = true, shortYards = false),
    UK(imperialDistances = true, fahrenheit = false, shortYards = true),
}

object UnitSystem {

    fun resolve(units: Units, country: String): ResolvedUnits = when (units) {
        Units.IMPERIAL -> ResolvedUnits.IMPERIAL
        Units.METRIC -> ResolvedUnits.METRIC
        Units.UK -> ResolvedUnits.UK
        Units.AUTO -> when (country.uppercase()) {
            "US", "LR", "MM" -> ResolvedUnits.IMPERIAL
            "GB", "IM", "JE", "GG" -> ResolvedUnits.UK
            else -> ResolvedUnits.METRIC
        }
    }

    /** Formats [meters] into (value, unitKind) where unitKind is "mi", "ft", "yd", "km", or "m". */
    fun formatDistance(meters: Double, resolved: ResolvedUnits): Pair<String, String> {
        if (resolved.imperialDistances) {
            val miles = meters / 1609.344
            if (miles < 0.1) {
                return if (resolved.shortYards) {
                    val yards = meters / 0.9144
                    val step = if (yards < 100) 10 else 50
                    "${(yards / step).roundToInt() * step}" to "yd"
                } else {
                    "${(meters / 0.3048 / 50).roundToInt() * 50}" to "ft"
                }
            }
            val formatted =
                if (miles < 10) "%.1f".format(java.util.Locale.US, miles) else "%.0f".format(java.util.Locale.US, miles)
            return formatted to "mi"
        }
        if (meters < 1000) {
            val step = if (meters < 300) 10 else 50
            return "${(meters / step).roundToInt() * step}" to "m"
        }
        val km = meters / 1000.0
        val formatted = if (km < 10) "%.1f".format(java.util.Locale.US, km) else "%.0f".format(java.util.Locale.US, km)
        return formatted to "km"
    }
}
