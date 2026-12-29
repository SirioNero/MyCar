package io.github.sirionero.mycar.door

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DoorCatalogTest {

    @Test
    fun `words go in an address whole`() {
        assertEquals("bohemian%20rhapsody", DoorCatalog.encode("bohemian rhapsody"))
        assertEquals("caf%C3%A9%20%26%20t%C3%A9", DoorCatalog.encode("café & té"))
        assertEquals("a%2Fb%3Fc%23d%25", DoorCatalog.encode("a/b?c#d%"))
        assertEquals("%E6%AD%8C", DoorCatalog.encode("歌"))
        assertEquals(
            "https://open.spotify.com/search/bohemian%20rhapsody/tracks",
            DoorCatalog.byId("spotify")!!.pageFor("bohemian rhapsody"),
        )
        // Words can't leave the place they are put in.
        assertEquals("https://music.youtube.com/search?q=x%26list%3Dy", DoorCatalog.byId("youtube-music")!!.pageFor("x&list=y"))
    }

    @Test
    fun `a page's own address is one it may open`() {
        for (page in DoorCatalog.PAGES) {
            assertTrue(page.id, page.page.contains("{q}"))
            assertTrue(page.id, page.mayOpen(page.pageFor("a b")))
        }
    }

    @Test
    fun `a result opens only on its service, over https`() {
        val spotify = DoorCatalog.byId("spotify")!!
        assertTrue(spotify.mayOpen("https://open.spotify.com/track/2JiDi0qAXsPwhPqA2qaKGt"))
        assertFalse(spotify.mayOpen("http://open.spotify.com/track/2JiDi0qAXsPwhPqA2qaKGt"))
        assertFalse(spotify.mayOpen("https://open.spotify.com.example.org/track/1"))
        assertFalse(spotify.mayOpen("https://open.spotify.com@example.org/track/1"))
        assertFalse(spotify.mayOpen("https://example.org/open.spotify.com"))
        assertFalse(spotify.mayOpen("spotify:track:1"))
        assertFalse(spotify.mayOpen("intent://open.spotify.com/#Intent;end"))
        assertFalse(spotify.mayOpen("javascript:alert(1)"))
        assertFalse(spotify.mayOpen("https://accounts.spotify.com/login"))
    }

    @Test
    fun `a cover comes only from where the service keeps its covers`() {
        val spotify = DoorCatalog.byId("spotify")!!
        assertTrue(spotify.mayShow("https://i.scdn.co/image/ab67616d00004851fdab4a163ab9f6db72c952ee"))
        assertFalse(spotify.mayShow("http://i.scdn.co/image/ab"))
        assertFalse(spotify.mayShow("https://evilscdn.co/image/ab"))
        assertFalse(spotify.mayShow("https://192.168.1.10/cover.jpg"))
        assertFalse(spotify.mayShow("https://i.scdn.co:8443/image/ab"))
        assertFalse(spotify.mayShow("content://media/external/images/1"))
        // A service the door only knows the page of shows no covers.
        assertFalse(DoorCatalog.byId("tidal")!!.mayShow("https://resources.tidal.com/images/a.jpg"))
    }

    @Test
    fun `hosts`() {
        assertEquals("open.spotify.com", DoorCatalog.host("https://Open.Spotify.com/track/1?x=1#y"))
        assertNull(DoorCatalog.host("https://"))
        assertNull(DoorCatalog.host("https://localhost/x"))
        assertNull(DoorCatalog.host("ftp://open.spotify.com/"))
    }

    @Test
    fun `ids are one each, and Cinema's are by host`() {
        assertEquals(DoorCatalog.PAGES.size, DoorCatalog.PAGES.map { it.id }.toSet().size)
        assertEquals("cinema:youtube.com", DoorCatalog.cinema("youtube.com"))
        assertTrue(DoorCatalog.byId("cinema:youtube.com")!!.video)
        assertFalse(DoorCatalog.byId("spotify")!!.video)
        assertNull(DoorCatalog.byId("napster"))
        assertNull(DoorCatalog.byId(null))
    }

    /** The reader's table (assets/door/read.js) has a line for every service the door says it reads, and for no other. */
    @Test
    fun `the page's reader knows the services the door reads`() {
        val reader = listOf("src/main/assets/door/read.js", "app/src/main/assets/door/read.js").map(::File).first { it.isFile }.readText()
        val table = reader.substringAfter("var PAGES = {").substringBefore("\n};")
        val lines = Regex("^  \"([^\"]+)\": \\{", RegexOption.MULTILINE).findAll(table).map { it.groupValues[1] }.toSet()
        assertEquals(DoorCatalog.PAGES.filter { it.reads }.map { it.id }.toSet(), lines)
        for (page in DoorCatalog.PAGES.filter { it.reads }) assertTrue(page.id, page.art.isNotEmpty())
    }

    /**
     * Spotify's page writes a song's link as "/track/..." in English and "/intl-it/track/..." in Italian, and who sings
     * it likewise: a reader that wanted the link to begin with "/track/" read no row at all in any language but English.
     */
    @Test
    fun `the page's reader takes Spotify's links in any language`() {
        val reader = listOf("src/main/assets/door/read.js", "app/src/main/assets/door/read.js").map(::File).first { it.isFile }.readText()
        val spotify = reader.substringAfter("\"spotify\": {").substringBefore("}")
        assertTrue(spotify, "link: 'a[href*=\"/track/\"]'" in spotify)
        assertTrue(spotify, "by: 'a[href*=\"/artist/\"]'" in spotify)
        assertFalse(spotify, "href^=" in spotify)
    }

    @Test
    fun `the words are found in an address however it wrote them`() {
        assertTrue(DoorCatalog.says("https://open.spotify.com/search/bohemian%20rhapsody/tracks", "Bohemian Rhapsody"))
        assertTrue(DoorCatalog.says("https://www.youtube.com/results?search_query=bohemian+rhapsody", "bohemian rhapsody"))
        assertTrue(DoorCatalog.says("https://api.example.org/s?q=perch%C3%A9+no", "perché no"))
        assertFalse(DoorCatalog.says("https://i.scdn.co/image/ab67616d00004851aa", "bohemian rhapsody"))
        assertFalse(DoorCatalog.says("https://open.spotify.com/search", " "))
        // An address inside an address, as a counter of visits is told where somebody was.
        assertTrue(DoorCatalog.says("https://sb.example.com/b?c7=https%3A%2F%2Fopen.spotify.com%2Fsearch%2Fdancing%2520queen%2Ftracks", "dancing queen"))
        assertTrue(DoorCatalog.says("https://a.example.com/?next%3Dhttps%253A%252F%252Fx.example%252Fresults%253Fsearch_query%253Dbohemian%252Brhapsody", "bohemian rhapsody"))
        assertTrue(DoorCatalog.says("https://a.example.com/?u=perch%25C3%25A9%2520no", "perché no"))
        // An address that isn't written well is still looked at as it is.
        assertTrue(DoorCatalog.says("https://example.org/%zz/queen", "queen"))
    }

    @Test
    fun `spotify takes the words by its own router and gives a cover that is not tiny`() {
        val spotify = DoorCatalog.byId("spotify")!!
        assertEquals("https://open.spotify.com/search", spotify.home)
        assertEquals("/search/dancing%20queen/tracks", spotify.route(spotify.pageFor("dancing queen")))
        assertEquals("/search", spotify.route(spotify.home!!))
        assertEquals("https://i.scdn.co/image/ab67616d00001e02abc", spotify.cover("https://i.scdn.co/image/ab67616d00004851abc"))
        assertEquals("https://i.scdn.co/image/other", spotify.cover("https://i.scdn.co/image/other"))
        // A wordless page is on the service's own site, and is not the page of some words.
        for (page in DoorCatalog.PAGES) page.home?.let {
            assertTrue(page.id, DoorCatalog.host(it) in page.opens)
            assertFalse(page.id, "{q}" in it)
            assertEquals(page.id, DoorCatalog.host(it), DoorCatalog.host(page.pageFor("x")))
        }
    }

    @Test
    fun `a video's address keeps only what says which video`() {
        val youtube = DoorCatalog.byId("cinema:youtube.com")!!
        assertEquals("https://www.youtube.com/watch?v=abc", youtube.result("https://www.youtube.com/watch?v=abc&list=RDabc&start_radio=1&pp=xyz"))
        assertEquals("https://www.youtube.com/watch?v=abc", youtube.result("https://www.youtube.com/watch?v=abc"))
        val spotify = DoorCatalog.byId("spotify")!!
        assertEquals("https://open.spotify.com/track/1?si=2", spotify.result("https://open.spotify.com/track/1?si=2"))
    }

    @Test
    fun `the service's own hosts, and nobody else's`() {
        val spotify = DoorCatalog.byId("spotify")!!
        assertTrue(spotify.own("open.spotify.com"))
        assertTrue(spotify.own("api-partner.spotify.com"))
        assertTrue(spotify.own("spotify.com"))
        assertFalse(spotify.own("www.google-analytics.com"))
        assertFalse(spotify.own("notspotify.com"))
        assertFalse(spotify.own("spotify.com.example.org"))
        val amazon = DoorCatalog.byId("amazon-music")!!
        assertTrue(amazon.own("music.amazon.co.uk"))
        assertTrue(amazon.own("api.amazon.co.uk"))
        assertFalse(amazon.own("example.co.uk"))
        val soundcloud = DoorCatalog.byId("soundcloud")!!
        assertTrue(soundcloud.own("api-v2.soundcloud.com"))
        assertFalse(soundcloud.own("cloud.com"))
    }

    @Test
    fun `the page doesn't pass the words on, nor send anything to somebody else`() {
        val spotify = DoorCatalog.byId("spotify")!!
        val words = setOf("dancing queen", "bohemian rhapsody")
        // To the service itself, whatever it is.
        assertFalse(spotify.stops("https://api-partner.spotify.com/pathfinder/v2/query", false, "POST", words))
        assertFalse(spotify.stops("https://open.spotify.com/search/bohemian%20rhapsody/tracks", true, "GET", words))
        // Somebody else's files and pictures are read as always.
        assertFalse(spotify.stops("https://www.googletagmanager.com/gtm.js?id=1", false, "GET", words))
        assertFalse(spotify.stops("https://i.scdn.co/image/ab67616d00001e02", false, "GET", words))
        // A counter told the page's address: the words now, and the ones of the search before.
        assertTrue(spotify.stops("https://sb.scorecardresearch.com/p?c7=https%253A%252F%252Fopen.spotify.com%252Fsearch%252Fbohemian%252520rhapsody", false, "GET", words))
        assertTrue(spotify.stops("https://www.google-analytics.com/g/collect?dl=search%2Fdancing+queen", false, "GET", words))
        // What is sent to somebody else can't be read: none of it goes, words in the address or not.
        assertTrue(spotify.stops("https://www.google-analytics.com/g/collect?v=2", false, "POST", words))
        assertTrue(spotify.stops("https://o22381.ingest.sentry.io/api/1/envelope/", false, "post", words))
        assertTrue(spotify.stops("http://open.spotify.com/x", false, "POST", words))
        assertTrue(spotify.stops("https://open.spotify.com.example.org/x", false, "PUT", words))
        // The page on another host: with the words, nothing; without, it is whoever lets it navigate that says no.
        assertTrue(spotify.stops("https://example.org/?q=bohemian+rhapsody", true, "GET", words))
        assertFalse(spotify.stops("https://example.org/", true, "GET", words))
        // What never leaves the phone.
        assertFalse(spotify.stops("blob:https://open.spotify.com/1-2-3", false, "GET", words))
        assertFalse(spotify.stops("data:text/plain,bohemian%20rhapsody", false, "GET", words))
        // Before any words, too.
        assertTrue(spotify.stops("https://www.google-analytics.com/g/collect?v=2", false, "POST", emptySet()))
        assertFalse(spotify.stops("https://www.google-analytics.com/g/collect?v=2", false, "GET", emptySet()))
    }
    /**
     * A stopped request gets nothing, in an answer the page's script may read: one it may not read is written on the
     * page's console by the web engine, address and all, and from there it can reach the phone's log.
     */
    @Test
    fun `the nothing a stopped request gets is an answer the page's script may take`() {
        val spotify = DoorCatalog.byId("spotify")!!
        val own = spotify.nothingFor(mapOf("Origin" to "https://open.spotify.com", "Referer" to "https://open.spotify.com/"))
        assertEquals("https://open.spotify.com", own["Access-Control-Allow-Origin"])
        assertEquals("true", own["Access-Control-Allow-Credentials"])
        // Asked from somebody else's frame inside the page: that frame's own origin, however the name is written.
        assertEquals("https://www.google.com", spotify.nothingFor(mapOf("origin" to "https://www.google.com", "Referer" to "https://open.spotify.com/"))["Access-Control-Allow-Origin"])
        // No origin said, or none that is one: where the request was sent from, else the service's own page.
        assertEquals("https://accounts.spotify.com", spotify.nothingFor(mapOf("Referer" to "https://accounts.spotify.com/a/b?c=d"))["Access-Control-Allow-Origin"])
        assertEquals("https://open.spotify.com", spotify.nothingFor(mapOf("Origin" to "null"))["Access-Control-Allow-Origin"])
        assertEquals("https://open.spotify.com", spotify.nothingFor(emptyMap())["Access-Control-Allow-Origin"])
        for (page in DoorCatalog.PAGES) assertTrue(page.id, page.nothingFor(emptyMap()).getValue("Access-Control-Allow-Origin").startsWith("https://"))
    }
}
