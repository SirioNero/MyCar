package io.github.sirionero.mycar.places

/**
 * Photon's answer, one result at a time, as a [Place]. No Android here (PhotonPlacesTest):
 * [PlaceSearch] asks the service and hands each result's fields over as they come.
 *
 * Photon answers in GeoJSON, each result a point with the fields of the GeocodeJson draft: `name`,
 * `street`, `housenumber`, `postcode`, `city`, `district`, `locality`, `county`, `state`, `country`,
 * `countrycode`. A shop has a name and its street; an address has no name, only street and number;
 * a town is a name with its region and country.
 */
object PhotonPlaces {

    /** One result: where it is ([lng] first in GeoJSON, read by [PlaceSearch]) and its fields. */
    data class Result(val lat: Double, val lng: Double, val fields: Map<String, String>)

    /** The countries that write the number before the street: "12 Rue de Rivoli", "10 Downing Street". */
    private val NUMBER_FIRST = setOf("US", "CA", "GB", "IE", "AU", "NZ", "FR", "LU", "IN", "ZA")

    /** [result] as a place, or null with no name to show for it or no point on the Earth. */
    fun place(result: Result): Place? {
        fun field(key: String) = result.fields[key]?.trim()?.takeIf { it.isNotEmpty() }

        val street = field("street")?.let { street ->
            val number = field("housenumber") ?: return@let street
            if (field("countrycode")?.uppercase() in NUMBER_FIRST) "$number $street" else "$street $number"
        }
        val city = field("city")
        val town = city ?: field("locality") ?: field("district") ?: field("county")
        val name = field("name") ?: street ?: town ?: field("state") ?: field("country") ?: return null
        // A town, or a place outside any, isn't told apart by a town's name: its region does that.
        val around = listOfNotNull(street, town, field("state").takeIf { city == null || city == name }, field("country"))
        val detail = around.filter { !it.equals(name, ignoreCase = true) }.distinctBy { it.lowercase() }.joinToString(", ")
        return Place(name, detail, result.lat, result.lng).takeIf { it.onEarth }
    }

    /** Every result that makes a place, in the service's order, the same place (name and line) once. */
    fun places(results: List<Result>): List<Place> =
        results.mapNotNull(::place).distinctBy { it.name.lowercase() to it.detail.lowercase() }
}
