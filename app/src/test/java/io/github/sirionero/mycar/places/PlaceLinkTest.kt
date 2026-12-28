package io.github.sirionero.mycar.places

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URI
import java.util.Locale

class PlaceLinkTest {

    private fun place(name: String, lat: Double = 45.4641, lng: Double = 9.1919) = Place(name, "", lat, lng)

    /** How Vela Maps reads the link (its parseNavDest, December 2026): the part after "q=", decoded. */
    private fun asVelaReads(link: String): Triple<Double, Double, String>? {
        val decoded = URI(link).schemeSpecificPart
        val q = decoded.substringAfter("q=", "").takeIf { it.isNotBlank() } ?: decoded.substringBefore('?')
        val m = Regex("""(-?\d+\.?\d*)\s*,\s*(-?\d+\.?\d*)\s*(?:\((.*)\))?""").find(q) ?: return null
        return Triple(m.groupValues[1].toDouble(), m.groupValues[2].toDouble(), m.groupValues[3])
    }

    @Test
    fun `the coordinates come twice, the name once, in brackets`() {
        assertEquals(
            "geo:45.4641,9.1919?q=45.4641,9.1919(Duomo%20di%20Milano)",
            PlaceLink.of(place("Duomo di Milano")),
        )
    }

    @Test
    fun `the map app reads back the point and the name`() {
        for (name in listOf("Duomo di Milano", "Caffè Città (centro)", "A & B? #1", "Bar :)", "東京駅", "Ελληνικό")) {
            val read = asVelaReads(PlaceLink.of(place(name))!!)!!
            assertEquals(45.4641, read.first, 1e-9)
            assertEquals(9.1919, read.second, 1e-9)
            assertEquals(name, read.third)
        }
    }

    @Test
    fun `a dot in the numbers whatever the phone's language, and no exponent`() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.ITALY)
            assertEquals("geo:-33.86882,151.209296?q=-33.86882,151.209296(X)", PlaceLink.of(place("X", -33.86882, 151.2092955)))
            assertEquals("geo:0.00001,-0.5?q=0.00001,-0.5(X)", PlaceLink.of(place("X", 0.00001, -0.5)))
            assertEquals("geo:46.0,9.0?q=46.0,9.0(X)", PlaceLink.of(place("X", 46.0, 9.0)))
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    fun `a name on more lines or far too long is still one short label`() {
        assertEquals("geo:45.4641,9.1919?q=45.4641,9.1919(Via%20Roma%201)", PlaceLink.of(place("Via Roma\n\t 1")))
        val long = PlaceLink.label("x".repeat(300))
        assertEquals(80, long.length)
    }

    @Test
    fun `a place with no name is its point alone`() {
        assertEquals("geo:45.4641,9.1919?q=45.4641,9.1919", PlaceLink.of(place("  ")))
    }

    @Test
    fun `a point that isn't on the Earth gives no link`() {
        assertNull(PlaceLink.of(place("X", 91.0, 9.0)))
        assertNull(PlaceLink.of(place("X", 45.0, 181.0)))
        assertNull(PlaceLink.of(place("X", Double.NaN, 9.0)))
    }

    @Test
    fun `a link is told from words to look up`() {
        assertTrue(PlaceLink.isPlace(PlaceLink.of(place("Duomo di Milano"))!!))
        assertFalse(PlaceLink.isPlace("the station"))
        assertFalse(PlaceLink.isPlace("Geografia 12"))
    }

    @Test
    fun `nothing in the link but what a link may hold`() {
        val link = PlaceLink.of(place("Piazza \"Grande\" <1> {a}|b\\c^d`e"))!!
        assertTrue(link, Regex("""geo:[0-9.,\-]+\?q=[0-9.,\-]+\([A-Za-z0-9%._~\-]*\)""").matches(link))
        // java.net.URI is strict about what a link may hold: it takes this one.
        URI(link)
    }
}
