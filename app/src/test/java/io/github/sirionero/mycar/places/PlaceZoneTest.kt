package io.github.sirionero.mycar.places

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PlaceZoneTest {

    @Test
    fun `the middle of the map goes out to a tenth of a degree`() {
        // Piazza del Duomo, Milan: what goes out is a point some kilometres away.
        val zone = PlaceZone.of(45.4641, 9.1919, mapZoom = 14.5)!!
        assertEquals(45.5, zone.lat, 0.0)
        assertEquals(9.2, zone.lng, 0.0)
        assertEquals("lat=45.5&lon=9.2&zoom=14", zone.query)
    }

    @Test
    fun `two spots in the same town give the same zone`() {
        val a = PlaceZone.of(45.4641, 9.1919, mapZoom = 15.0)!!
        val b = PlaceZone.of(45.4780, 9.2250, mapZoom = 12.0)!!
        assertEquals(a.query, b.query)
    }

    @Test
    fun `south and west of zero keep their sign, and zero has none`() {
        assertEquals("lat=-33.9&lon=18.4&zoom=14", PlaceZone.of(-33.9249, 18.4241, mapZoom = 10.0)!!.query)
        assertEquals("lat=40.4&lon=-3.7&zoom=14", PlaceZone.of(40.4168, -3.7038, mapZoom = 10.0)!!.query)
        assertEquals("lat=0.0&lon=0.0&zoom=14", PlaceZone.of(-0.04, -0.04, mapZoom = 10.0)!!.query)
    }

    @Test
    fun `the number is written with a dot whatever the phone's language`() {
        val before = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.ITALY)
            assertEquals("lat=45.5&lon=9.2&zoom=14", PlaceZone.of(45.4641, 9.1919, mapZoom = 14.5)!!.query)
        } finally {
            java.util.Locale.setDefault(before)
        }
    }

    @Test
    fun `a map that shows a country or the world gives no zone`() {
        assertNull(PlaceZone.of(25.0, 10.0, mapZoom = 0.6))
        assertNull(PlaceZone.of(45.4641, 9.1919, mapZoom = 6.9))
        assertNotNull(PlaceZone.of(45.4641, 9.1919, mapZoom = PlaceZone.MIN_MAP_ZOOM))
    }

    @Test
    fun `nowhere on Earth gives no zone`() {
        assertNull(PlaceZone.of(91.0, 0.0, mapZoom = 12.0))
        assertNull(PlaceZone.of(0.0, 181.0, mapZoom = 12.0))
        assertNull(PlaceZone.of(Double.NaN, 9.0, mapZoom = 12.0))
    }

    @Test
    fun `a zone never says where it is when it is written out`() {
        assertEquals("a zone", PlaceZone.of(45.4641, 9.1919, mapZoom = 14.5).toString())
    }
}
