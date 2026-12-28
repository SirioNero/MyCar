package io.github.sirionero.mycar.places

import java.util.Locale
import kotlin.math.roundToLong

/**
 * The part of the world a search may say it is about, for places near it to come first: the middle
 * of what the Home's map shows, to a tenth of a degree. That is a square some 11 km tall, and
 * narrower the further from the equator: a town or a stretch of country, never a street.
 *
 * It is the map's middle, not the phone's position: the two differ as soon as the map is moved,
 * and what is sent is rounded either way. Sent only if the driver said so, once, at their first
 * search ([PlaceNearby]).
 */
class PlaceZone private constructor(val lat: Double, val lng: Double) {

    /** As a search service is told: Photon's "lat", "lon" and how wide around them to prefer ("zoom"). */
    val parameters: List<Pair<String, String>>
        get() = listOf("lat" to tenth(lat), "lon" to tenth(lng), "zoom" to PHOTON_ZOOM.toString())

    /** [parameters] as they stand in an address. */
    val query: String get() = parameters.joinToString("&") { (name, value) -> "$name=$value" }

    /** Never where it is: a zone in a log would say roughly where its driver was looking. */
    override fun toString(): String = "a zone"

    companion object {
        /** A map zoomed further out than this shows a country or more: its middle is near nothing. */
        const val MIN_MAP_ZOOM = 7.0

        /**
         * How wide around the zone Photon prefers places. It is no part of where the zone is: the
         * same for every search. Its zoom 14 is some 4 km, about half the square the rounding makes.
         *
         * Tried from the middle of Milan (the CI shot home-map-near-zoom, December 2026). Of the
         * first eight places found for "farmacia", those within 8 km: one at zoom 11 (the others 20 to
         * 60 km away), three at 13, six at 14. For "supermercato": none at 11 (the others up to 170 km
         * away), four at 13 and at 14. The order is never by distance alone: Photon weighs how well
         * the name fits first, which is why the texts say near places "come higher", not "first".
         */
        private const val PHOTON_ZOOM = 14

        /**
         * The zone around [lat], [lng], the middle of a map at [mapZoom]. None off the Earth, or from
         * a map zoomed too far out to be about anywhere.
         */
        fun of(lat: Double, lng: Double, mapZoom: Double): PlaceZone? {
            if (lat.isNaN() || lng.isNaN() || mapZoom.isNaN()) return null
            if (lat < -90.0 || lat > 90.0 || lng < -180.0 || lng > 180.0) return null
            if (mapZoom < MIN_MAP_ZOOM) return null
            return PlaceZone(round(lat), round(lng))
        }

        private fun round(degrees: Double): Double = (degrees * 10).roundToLong() / 10.0

        /** One decimal, with a dot, and no "-0.0". */
        private fun tenth(degrees: Double): String = String.format(Locale.ROOT, "%.1f", if (degrees == 0.0) 0.0 else degrees)
    }
}
