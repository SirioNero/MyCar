package io.github.sirionero.mycar.places

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PlaceTest {

    @Test
    fun `metres as the crow flies`() {
        // Milan's cathedral to its central station: about 2.4 km.
        val station = Place("Centrale", "", 45.4861, 9.2044)
        assertEquals(2_630.0, station.metersFrom(45.4641, 9.1919), 60.0)
        assertEquals(0.0, station.metersFrom(45.4861, 9.2044), 0.001)
        // A quarter of the way round the Earth.
        assertEquals(10_007_543.0, Place("x", "", 0.0, 90.0).metersFrom(0.0, 0.0), 1_000.0)
    }

    @Test
    fun `a place says nothing of itself when written out`() {
        val text = Place("Duomo di Milano", "Piazza del Duomo", 45.4641, 9.1919).toString()
        assertFalse(text.contains("Duomo"))
        assertFalse(text.contains("45"))
    }
}
