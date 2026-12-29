package io.github.sirionero.mycar.door

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DoorRowsTest {
    private val spotify = DoorCatalog.byId("spotify")!!

    private fun row(title: String, by: String, time: String, art: String, open: String) =
        listOf(title, by, time, art, open).joinToString("\u001f")

    private fun answer(state: String, vararg rows: String) = (listOf(state) + rows).joinToString("\u001e")

    private val queen = row(
        "Bohemian Rhapsody", "Queen", "5:54",
        "https://i.scdn.co/image/ab67616d00004851fdab4a163ab9f6db72c952ee", "https://open.spotify.com/track/2JiDi0qAXsPwhPqA2qaKGt",
    )

    @Test
    fun `a row as the page shows it`() {
        val read = DoorRows.read(answer("rows", queen), spotify, 10)
        assertEquals("rows", read.state)
        assertEquals(
            listOf(DoorRow("Bohemian Rhapsody", "Queen", 354_000, "https://i.scdn.co/image/ab67616d00001e02fdab4a163ab9f6db72c952ee", "https://open.spotify.com/track/2JiDi0qAXsPwhPqA2qaKGt")),
            read.rows,
        )
    }

    @Test
    fun `no more than asked, and each address once`() {
        val rows = (1..15).map { row("Song $it", "Somebody", "3:0$it".take(4), "", "https://open.spotify.com/track/$it") }
        assertEquals(10, DoorRows.read(answer("rows", *rows.toTypedArray()), spotify, 10).rows.size)
        assertEquals(3, DoorRows.read(answer("rows", *rows.toTypedArray()), spotify, 3).rows.size)
        assertEquals(1, DoorRows.read(answer("rows", queen, queen), spotify, 10).rows.size)
    }

    @Test
    fun `a song has one address, whatever language its page was in`() {
        // As Spotify's page writes it with myCar in Italian, and the same song as the English page does: one row.
        val italian = row("Bohemian Rhapsody", "Queen", "5:54", "", "https://open.spotify.com/intl-it/track/2JiDi0qAXsPwhPqA2qaKGt")
        val read = DoorRows.read(answer("rows", italian, queen), spotify, 10)
        assertEquals(listOf("https://open.spotify.com/track/2JiDi0qAXsPwhPqA2qaKGt"), read.rows.map { it.open })
        assertEquals("Queen", read.rows.single().by)
        for ((written, plain) in listOf(
            "https://open.spotify.com/intl-de/track/1" to "https://open.spotify.com/track/1",
            "https://open.spotify.com/intl-pt-BR/track/1?si=abc" to "https://open.spotify.com/track/1?si=abc",
            "https://open.spotify.com/track/1" to "https://open.spotify.com/track/1",
            // Only what the path begins with, and only a language whole.
            "https://open.spotify.com/track/intl-it/1" to "https://open.spotify.com/track/intl-it/1",
            "https://open.spotify.com/intl-it" to "https://open.spotify.com/intl-it",
            "https://open.spotify.com/intl-italiano/track/1" to "https://open.spotify.com/intl-italiano/track/1",
            "https://open.spotify.com/international/track/1" to "https://open.spotify.com/international/track/1",
        )) assertEquals(written, plain, spotify.result(written))
        // The same path on somebody else's host is still nobody's.
        assertTrue(DoorRows.read(answer("rows", row("Song", "x", "", "", "https://example.org/intl-it/track/1")), spotify, 10).rows.isEmpty())
        // A service whose pages write no language keeps its addresses as they are.
        assertEquals("https://www.youtube.com/intl-it/watch?v=1", DoorCatalog.byId("cinema:youtube.com")!!.result("https://www.youtube.com/intl-it/watch?v=1&t=3"))
    }

    @Test
    fun `a row that opens elsewhere is left out`() {
        val bad = listOf(
            row("Free music", "x", "", "", "https://example.org/track/1"),
            row("App", "x", "", "", "spotify:track:1"),
            row("Script", "x", "", "", "javascript:alert(1)"),
            row("Intent", "x", "", "", "intent://x#Intent;component=a/b;end"),
            row("", "x", "", "", "https://open.spotify.com/track/1"),
            row("Long", "x", "", "", "https://open.spotify.com/track/" + "a".repeat(700)),
            "only\u001fthree\u001ffields",
        )
        val read = DoorRows.read(answer("rows", *bad.toTypedArray()), spotify, 10)
        assertTrue(read.rows.isEmpty())
        // Rows the page had, none of which holds: nothing found.
        assertEquals("none", read.state)
    }

    @Test
    fun `a cover from elsewhere is left out, the row stays`() {
        val read = DoorRows.read(answer("rows", row("Song", "Somebody", "", "https://example.org/a.jpg", "https://open.spotify.com/track/1")), spotify, 10)
        assertNull(read.rows.single().art)
        assertEquals(0L, read.rows.single().durationMs)
    }

    @Test
    fun `text is one line and not endless`() {
        val read = DoorRows.read(answer("rows", row("A\u0007B\nC" + "x".repeat(500), "  Queen  ", "", "", "https://open.spotify.com/track/1")), spotify, 10)
        assertEquals(DoorPact.MAX_TEXT, read.rows.single().title.length)
        assertTrue(read.rows.single().title.startsWith("ABCx"))
        assertEquals("Queen", read.rows.single().by)
    }

    @Test
    fun `how the page is, when it has no rows`() {
        assertEquals("wall", DoorRows.read("wall", spotify, 10).state)
        assertEquals("human", DoorRows.read("human", spotify, 10).state)
        assertEquals("none", DoorRows.read("none", spotify, 10).state)
        assertEquals("none", DoorRows.read(null, spotify, 10).state)
        assertEquals("none", DoorRows.read("", spotify, 10).state)
        assertEquals("none", DoorRows.read("anything the page says", spotify, 10).state)
    }

    @Test
    fun `how long`() {
        assertEquals(354_000, DoorRows.duration("5:54"))
        assertEquals(3_723_000, DoorRows.duration("1:02:03"))
        assertEquals(0, DoorRows.duration(""))
        assertEquals(0, DoorRows.duration("LIVE"))
        assertEquals(0, DoorRows.duration("5:5:5:5"))
        assertEquals(0, DoorRows.duration("555:54"))
        assertEquals(0, DoorRows.duration("5:"))
    }
}
