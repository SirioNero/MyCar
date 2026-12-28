package io.github.sirionero.mycar.places

import io.github.sirionero.mycar.places.PhotonPlaces.Result
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhotonPlacesTest {

    private fun result(vararg fields: Pair<String, String>, lat: Double = 45.4641, lng: Double = 9.1919) =
        Result(lat, lng, fields.toMap())

    @Test
    fun `a named place has its street and town on the line under it`() {
        val place = PhotonPlaces.place(
            result(
                "name" to "Duomo di Milano", "street" to "Piazza del Duomo", "city" to "Milano",
                "state" to "Lombardia", "country" to "Italia", "countrycode" to "IT",
            ),
        )!!
        assertEquals("Duomo di Milano", place.name)
        assertEquals("Piazza del Duomo, Milano, Italia", place.detail)
        assertEquals(45.4641, place.lat, 0.0)
        assertEquals(9.1919, place.lng, 0.0)
    }

    @Test
    fun `an address is called by its street and number, the number where its country writes it`() {
        val italy = PhotonPlaces.place(result("street" to "Via Torino", "housenumber" to "12", "city" to "Milano", "country" to "Italia", "countrycode" to "IT"))!!
        assertEquals("Via Torino 12", italy.name)
        assertEquals("Milano, Italia", italy.detail)
        val france = PhotonPlaces.place(result("street" to "Rue de Rivoli", "housenumber" to "12", "city" to "Paris", "country" to "France", "countrycode" to "FR"))!!
        assertEquals("12 Rue de Rivoli", france.name)
        val britain = PhotonPlaces.place(result("street" to "Downing Street", "housenumber" to "10", "city" to "London", "country" to "United Kingdom", "countrycode" to "gb"))!!
        assertEquals("10 Downing Street", britain.name)
    }

    @Test
    fun `a town is told from its namesakes by its region and country`() {
        val france = PhotonPlaces.place(result("name" to "Paris", "state" to "Île-de-France", "country" to "France"))!!
        assertEquals("Île-de-France, France", france.detail)
        val texas = PhotonPlaces.place(result("name" to "Paris", "county" to "Lamar County", "state" to "Texas", "country" to "United States"))!!
        assertEquals("Lamar County, Texas, United States", texas.detail)
        // The town's own name isn't said twice.
        val milan = PhotonPlaces.place(result("name" to "Milano", "city" to "Milano", "state" to "Lombardia", "country" to "Italia"))!!
        assertEquals("Lombardia, Italia", milan.detail)
    }

    @Test
    fun `a place in a village with no town uses what it has`() {
        val place = PhotonPlaces.place(result("name" to "Rifugio", "locality" to "Alpe", "state" to "Piemonte", "country" to "Italia"))!!
        assertEquals("Alpe, Piemonte, Italia", place.detail)
        val bare = PhotonPlaces.place(result("name" to "Somewhere"))!!
        assertEquals("", bare.detail)
    }

    @Test
    fun `nothing to call it by, or a point off the Earth, is no place`() {
        assertNull(PhotonPlaces.place(result("postcode" to "20100")))
        assertNull(PhotonPlaces.place(result("name" to "   ")))
        assertNull(PhotonPlaces.place(result("name" to "X", lat = 95.0)))
    }

    @Test
    fun `the same place twice in the answer shows once, in the service's order`() {
        val one = result("name" to "Duomo", "city" to "Milano")
        val other = result("name" to "Duomo", "city" to "Firenze")
        val places = PhotonPlaces.places(listOf(one, other, one.copy(lat = 45.4642), result("postcode" to "1")))
        assertEquals(listOf("Milano", "Firenze"), places.map { it.detail })
    }
}
