package io.github.sirionero.mycar.car

import java.util.Locale
import kotlin.math.roundToInt

/** Distances and temperatures. [AUTO] goes by the phone's region. [UK]: miles and yards, with °C. */
enum class Units { AUTO, IMPERIAL, METRIC, UK }

/**
 * The units in use, [Units.AUTO] worked out: [miles] for distances in miles and speeds in mph,
 * [fahrenheit] for temperatures, [yards] where the short distances are read in yards, not feet.
 */
enum class ResolvedUnits(val miles: Boolean, val fahrenheit: Boolean, val yards: Boolean) {
    METRIC(miles = false, fahrenheit = false, yards = false),
    IMPERIAL(miles = true, fahrenheit = true, yards = false),

    /** The United Kingdom's: the road's distances in miles and yards, temperatures in °C. */
    UK(miles = true, fahrenheit = false, yards = true),
}

/** The unit a converted distance is shown in. */
enum class DistanceUnit { METERS, KILOMETERS, MILES, FEET, YARDS }

/**
 * Which units myCar shows, and distances converted to them. No Android: tried on the JVM
 * (UnitSystemTest). The United Kingdom's units come from a change by aliicex (pull request #54).
 */
object UnitSystem {

    /**
     * [units] as chosen in myCar; [Units.AUTO] by the phone's [country]: the few countries that use
     * miles, feet and °F, and the United Kingdom with its islands.
     */
    fun resolve(units: Units, country: String): ResolvedUnits = when (units) {
        Units.IMPERIAL -> ResolvedUnits.IMPERIAL
        Units.METRIC -> ResolvedUnits.METRIC
        Units.UK -> ResolvedUnits.UK
        Units.AUTO -> when (country.uppercase(Locale.ROOT)) {
            "US", "LR", "MM" -> ResolvedUnits.IMPERIAL
            "GB", "IM", "JE", "GG" -> ResolvedUnits.UK
            else -> ResolvedUnits.METRIC
        }
    }

    /**
     * [meters] in [units], rounded the way a nav app would: feet in steps of 50 under a tenth of a
     * mile (yards where they're read in yards: in steps of 10, of 50 from 100), metres in steps of 10
     * (50 past 300) under a kilometre, one decimal under 10 miles or km, whole numbers above. The
     * number as [locale] writes it: "1,5" in Italian.
     */
    fun distance(
        meters: Double,
        units: ResolvedUnits,
        locale: Locale = Locale.getDefault(Locale.Category.FORMAT),
    ): Pair<String, DistanceUnit> {
        if (units.miles) {
            val miles = meters / 1609.344
            if (miles < 0.1) {
                if (!units.yards) return "${(meters / 0.3048 / 50).roundToInt() * 50}" to DistanceUnit.FEET
                val yards = meters / 0.9144
                val step = if (yards < 100) 10 else 50
                return "${(yards / step).roundToInt() * step}" to DistanceUnit.YARDS
            }
            return (if (miles < 10) "%.1f".format(locale, miles) else "%.0f".format(locale, miles)) to DistanceUnit.MILES
        }
        if (meters < 1000) {
            val step = if (meters < 300) 10 else 50
            return "${(meters / step).roundToInt() * step}" to DistanceUnit.METERS
        }
        val km = meters / 1000
        return (if (km < 10) "%.1f".format(locale, km) else "%.0f".format(locale, km)) to DistanceUnit.KILOMETERS
    }
}
