package io.github.sirionero.mycar.door

/**
 * What the door knows of a service's search: where its page for some words is, whether the door
 * reads results from it (a line for it in assets/door/read.js) or can only say where that page is,
 * and which hosts a result's address and its cover may be on. Data, one line per service.
 */
class DoorPage(
    /** The service's id in myCar ([io.github.sirionero.mycar.webmusic.WebMusic]), or "cinema:" and a Cinema site's host. */
    val id: String,
    /** Its results for some words, songs or videos where it has a page of only those: `{q}` is where the words go. */
    val page: String,
    /** The hosts a result may open on. */
    val opens: List<String>,
    /** Whether the door reads results from [page]; false: it only says where the page is. */
    val reads: Boolean = false,
    /** The hosts its covers come from: these and what is under them, nothing else is fetched. */
    val art: List<String> = emptyList(),
    /** The cookie that is there while somebody is signed in, and the address it belongs to; null: the door can't tell. */
    val account: Pair<String, String>? = null,
) {
    val video: Boolean get() = id.startsWith(DoorPact.CINEMA)

    /** [page] for [words]. */
    fun pageFor(words: String): String = page.replace("{q}", DoorCatalog.encode(words))

    /** Whether [address] is one a result of this service may open: https, on one of [opens]. */
    fun mayOpen(address: String): Boolean = DoorCatalog.host(address)?.let { it in opens } == true

    /** Whether [address] is one a cover of this service may come from: https, on or under one of [art]. */
    fun mayShow(address: String): Boolean =
        DoorCatalog.host(address)?.let { host -> art.any { host == it || host.endsWith(".$it") } } == true
}

object DoorCatalog {
    private val AMAZON = listOf("com", "de", "co.uk", "it", "fr", "es", "ca", "com.br", "com.mx", "co.jp", "in", "com.au")

    val PAGES = listOf(
        DoorPage(
            "spotify", "https://open.spotify.com/search/{q}/tracks", listOf("open.spotify.com"),
            reads = true, art = listOf("scdn.co", "spotifycdn.com"), account = "sp_dc" to "https://open.spotify.com",
        ),
        DoorPage(
            "youtube-music", "https://music.youtube.com/search?q={q}", listOf("music.youtube.com"),
            reads = true, art = listOf("googleusercontent.com", "ytimg.com", "ggpht.com"), account = "SAPISID" to "https://music.youtube.com",
        ),
        DoorPage(
            "apple-music", "https://music.apple.com/search?term={q}", listOf("music.apple.com"),
            account = "media-user-token" to "https://music.apple.com",
        ),
        DoorPage(
            "amazon-music", "https://music.amazon.com/search/{q}", AMAZON.map { "music.amazon.$it" },
            reads = true, art = listOf("media-amazon.com", "ssl-images-amazon.com"),
        ),
        DoorPage(
            "deezer", "https://www.deezer.com/search/{q}/track", listOf("www.deezer.com"),
            account = "arl" to "https://www.deezer.com",
        ),
        DoorPage("tidal", "https://listen.tidal.com/search?q={q}", listOf("listen.tidal.com", "tidal.com")),
        DoorPage(
            "soundcloud", "https://soundcloud.com/search/sounds?q={q}", listOf("soundcloud.com"),
            reads = true, art = listOf("sndcdn.com"), account = "oauth_token" to "https://soundcloud.com",
        ),
        DoorPage("qobuz", "https://play.qobuz.com/search?q={q}", listOf("play.qobuz.com", "open.qobuz.com")),
        // Cinema's sites, by host.
        DoorPage(
            "cinema:youtube.com", "https://www.youtube.com/results?search_query={q}", listOf("www.youtube.com", "youtube.com"),
            reads = true, art = listOf("ytimg.com"),
        ),
        DoorPage("cinema:raiplay.it", "https://www.raiplay.it/ricerca.html?q={q}", listOf("www.raiplay.it", "raiplay.it")),
        DoorPage("cinema:twitch.tv", "https://www.twitch.tv/search?term={q}", listOf("www.twitch.tv", "twitch.tv")),
        DoorPage("cinema:dailymotion.com", "https://www.dailymotion.com/search/{q}/videos", listOf("www.dailymotion.com", "dailymotion.com")),
        DoorPage("cinema:vimeo.com", "https://vimeo.com/search?q={q}", listOf("vimeo.com")),
        DoorPage("cinema:ted.com", "https://www.ted.com/search?q={q}", listOf("www.ted.com", "ted.com")),
        DoorPage("cinema:arte.tv", "https://www.arte.tv/search/?q={q}", listOf("www.arte.tv", "arte.tv")),
        DoorPage("cinema:plus.nasa.gov", "https://plus.nasa.gov/?s={q}", listOf("plus.nasa.gov")),
        DoorPage("cinema:archive.org", "https://archive.org/search?query={q}", listOf("archive.org")),
    )

    fun byId(id: String?): DoorPage? = PAGES.firstOrNull { it.id == id }

    /** The id of the Cinema site at [host] (without "www."). */
    fun cinema(host: String): String = DoorPact.CINEMA + host

    /** [words] as they go in an address: everything but letters, digits and -._~ as %XX of its UTF-8. */
    fun encode(words: String): String = buildString {
        for (b in words.toByteArray(Charsets.UTF_8)) {
            val c = b.toInt() and 0xFF
            if (c < 0x80 && (c.toChar().isLetterOrDigit() || c.toChar() in "-._~")) append(c.toChar())
            else append('%').append("0123456789ABCDEF"[c shr 4]).append("0123456789ABCDEF"[c and 15])
        }
    }

    /** The host of an https address with nothing odd in it (no user, no port); null for any other. */
    fun host(address: String): String? {
        if (!address.startsWith("https://")) return null
        val host = address.substring(8).substringBefore('/').substringBefore('?').substringBefore('#').lowercase()
        return host.takeIf { it.isNotEmpty() && it.all { c -> c.isLetterOrDigit() || c == '.' || c == '-' } && '.' in it }
    }
}
