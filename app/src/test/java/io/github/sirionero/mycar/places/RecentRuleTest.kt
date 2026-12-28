package io.github.sirionero.mycar.places

import org.junit.Assert.assertEquals
import org.junit.Test

class RecentRuleTest {

    private fun place(name: String, lat: Double = 45.0, lng: Double = 9.0) = Place(name, "", lat, lng)

    @Test
    fun `the place just chosen comes first`() {
        val recent = RecentRule.after(listOf(place("Duomo")), place("Castello", 45.47, 9.18))
        assertEquals(listOf("Castello", "Duomo"), recent.map { it.name })
    }

    @Test
    fun `only the last five are kept`() {
        var recent = emptyList<Place>()
        for (n in 1..7) recent = RecentRule.after(recent, place("Place $n", 45.0 + n, 9.0))
        assertEquals(listOf("Place 7", "Place 6", "Place 5", "Place 4", "Place 3"), recent.map { it.name })
    }

    @Test
    fun `a place chosen again moves to the top and is there once`() {
        var recent = emptyList<Place>()
        recent = RecentRule.after(recent, place("Duomo", 45.4641, 9.1919))
        recent = RecentRule.after(recent, place("Castello", 45.4705, 9.1793))
        recent = RecentRule.after(recent, place("Duomo", 45.46411, 9.19191))
        assertEquals(listOf("Duomo", "Castello"), recent.map { it.name })
    }

    @Test
    fun `two places of the same name in different towns are two places`() {
        var recent = emptyList<Place>()
        recent = RecentRule.after(recent, place("Duomo", 45.4641, 9.1919))
        recent = RecentRule.after(recent, place("Duomo", 43.7731, 11.2560))
        assertEquals(2, recent.size)
    }

    @Test
    fun `a place with no name or off the Earth isn't kept`() {
        val kept = listOf(place("Duomo"))
        assertEquals(kept, RecentRule.after(kept, place("")))
        assertEquals(kept, RecentRule.after(kept, place("Nowhere", 95.0, 9.0)))
    }
}
