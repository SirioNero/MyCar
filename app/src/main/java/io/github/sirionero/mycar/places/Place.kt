package io.github.sirionero.mycar.places

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A place picked on the phone's map, to drive to: where it is, the [name] the map app will show for
 * it, and a line that tells it from its namesakes ("Piazza del Duomo, Milano, Italia"). No Android.
 *
 * What someone looks up and where they go is theirs: [toString] says nothing of it, so a place
 * never gets into a log by being written into one.
 */
data class Place(val name: String, val detail: String, val lat: Double, val lng: Double) {

    /** Whether [lat] and [lng] are a point on the Earth at all. */
    val onEarth: Boolean
        get() = lat in -90.0..90.0 && lng in -180.0..180.0

    /** Metres from a point to here, as the crow flies: worked out on the phone, nothing is asked. */
    fun metersFrom(fromLat: Double, fromLng: Double): Double {
        val a = sin(Math.toRadians(lat - fromLat) / 2).pow(2) +
            cos(Math.toRadians(fromLat)) * cos(Math.toRadians(lat)) * sin(Math.toRadians(lng - fromLng) / 2).pow(2)
        return 2 * EARTH_METERS * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }

    override fun toString(): String = "a place"

    private companion object {
        const val EARTH_METERS = 6_371_000.0
    }
}
