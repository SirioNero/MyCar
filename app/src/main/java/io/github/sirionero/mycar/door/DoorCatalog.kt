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
    /**
     * The service's search page without any words, where the page takes the words by itself: its own router is told the
     * address, as when somebody types there, and no request with the words in its address leaves. Null: [page] is loaded.
     */
    val home: String? = null,
    /** In a cover's address, what says "tiny" and what says "small" in its place, where the page shows tiny ones. */
    val bigger: Pair<String, String>? = null,
    /** The only parts of a result's query that say which result it is; empty: all of it. */
    val keeps: List<String> = emptyList(),
    /**
     * What a result's path begins with where it only says which language the page was in ("/intl-it" before
     * "/track/..."): left out, so that a song has one address whatever language myCar is in.
     */
    val language: Regex? = null,
) {
    val video: Boolean get() = id.startsWith(DoorPact.CINEMA)

    /** [page] for [words]. */
    fun pageFor(words: String): String = page.replace("{q}", DoorCatalog.encode(words))

    /** [address] of this service as its page's router takes it: without the site. */
    fun route(address: String): String = "/" + address.substringAfter("://").substringAfter('/', "")

    /** A result's address with only what says which result it is: not the page's language ([language]), and of its query only [keeps]. */
    fun result(written: String): String {
        val path = written.indexOf('/', HTTPS.length)
        val address = language?.takeIf { written.startsWith(HTTPS) && path > 0 }?.matchAt(written, path)?.let { written.removeRange(it.range) } ?: written
        if (keeps.isEmpty() || '?' !in address) return address
        val kept = address.substringAfter('?').substringBefore('#').split('&').filter { it.substringBefore('=') in keeps }
        return address.substringBefore('?') + if (kept.isEmpty()) "" else "?" + kept.joinToString("&")
    }

    /**
     * Whether [host] is the service's own: one of [opens], or under the site they are on ("api.example.com" for
     * "open.example.com"). The words somebody looks for go to the service, and to nobody its page would tell them to.
     */
    fun own(host: String): Boolean = opens.any { mine ->
        val site = if (mine.count { it == '.' } >= 2) mine.substringAfter('.') else mine
        host == mine || host == site || host.endsWith(".$site")
    }

    /**
     * Whether a request of this service's page gets nothing. The words are for the service: one for [address] that has
     * any of [words] in it and isn't to the service ([own]) is stopped - that is the page telling somebody else what
     * was looked for; and so is every one that sends something (a [method] that isn't GET) to a host that is neither
     * the service's nor one of its covers', whether words show in its address or not: what it carries can't be seen.
     * The page itself ([mainFrame]) loading from another host is only stopped with the words in its address; that it
     * doesn't go there at all is the business of who lets it navigate.
     */
    fun stops(address: String, mainFrame: Boolean, method: String, words: Set<String>): Boolean {
        // Nothing of these leaves the phone.
        if (LOCAL.any { address.startsWith(it, ignoreCase = true) }) return false
        if (DoorCatalog.host(address)?.let(::own) == true) return false
        if (words.any { DoorCatalog.says(address, it) }) return true
        return !mainFrame && !method.equals("GET", ignoreCase = true) && !mayShow(address)
    }

    /**
     * What goes with the nothing that a stopped request gets ([stops]), so that the page's script may take it for an
     * answer. An answer a script may not read makes the web engine write on the page's console that the request "has
     * been blocked by CORS policy", with the request's address in it: the words, when they are why it was stopped.
     * And what a page's console says while the page is going (a car's screen came in the middle of a search) the
     * engine copies into the phone's log. So the nothing is said to whoever [asked]: the origin the request names,
     * else where it was sent from, else the service's own page.
     */
    fun nothingFor(asked: Map<String, String>): Map<String, String> {
        fun said(name: String) = asked.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
        val origin = listOfNotNull(said("Origin"), said("Referer"), page).firstNotNullOfOrNull { DoorCatalog.host(it) }
            ?: return mapOf("Cache-Control" to "no-store")
        return mapOf("Access-Control-Allow-Origin" to "$HTTPS$origin", "Access-Control-Allow-Credentials" to "true", "Cache-Control" to "no-store")
    }

    /** A cover's [address], small where the page had it tiny ([bigger]). */
    fun cover(address: String): String = bigger?.let { address.replace(it.first, it.second) } ?: address

    /** Whether [address] is one a result of this service may open: https, on one of [opens]. */
    fun mayOpen(address: String): Boolean = DoorCatalog.host(address)?.let { it in opens } == true

    /** Whether [address] is one a cover of this service may come from: https, on or under one of [art]. */
    fun mayShow(address: String): Boolean =
        DoorCatalog.host(address)?.let { host -> art.any { host == it || host.endsWith(".$it") } } == true
}

private val LOCAL = listOf("data:", "blob:", "about:")
private const val HTTPS = "https://"

object DoorCatalog {
    private val AMAZON = listOf("com", "de", "co.uk", "it", "fr", "es", "ca", "com.br", "com.mx", "co.jp", "in", "com.au")

    val PAGES = listOf(
        DoorPage(
            "spotify", "https://open.spotify.com/search/{q}/tracks", listOf("open.spotify.com"),
            reads = true, art = listOf("scdn.co", "spotifycdn.com"), account = "sp_dc" to "https://open.spotify.com",
            home = "https://open.spotify.com/search", bigger = "/image/ab67616d00004851" to "/image/ab67616d00001e02",
            // In any language but English its page writes "/intl-it/track/...", "/intl-de/track/...".
            language = Regex("/intl-[a-z]{2,3}(?:-[A-Za-z0-9]{2,8})*(?=/)"),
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
            account = "at-main" to "https://music.amazon.com",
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
            reads = true, art = listOf("ytimg.com"), keeps = listOf("v"), account = "SAPISID" to "https://www.youtube.com",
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

    /**
     * Whether [address] has [words] in it, however it wrote them: capitals, %20 or + for the space, and an address
     * inside an address inside an address (%2520, %252520), as the pages' counters of visits pass them on.
     */
    fun says(address: String, words: String): Boolean {
        val wanted = words.trim()
        if (wanted.isEmpty()) return false
        val plain = flat(address)
        return flat(wanted) in plain || flat(encode(wanted)) in plain
    }

    private fun flat(text: String): String {
        var out = text.lowercase()
        repeat(4) { out = out.replace("%25", "%") }
        return out.replace("%20", " ").replace("%2b", " ").replace('+', ' ')
    }

    /** The host of an https address with nothing odd in it (no user, no port); null for any other. */
    fun host(address: String): String? {
        if (!address.startsWith("https://")) return null
        val host = address.substring(8).substringBefore('/').substringBefore('?').substringBefore('#').lowercase()
        return host.takeIf { it.isNotEmpty() && it.all { c -> c.isLetterOrDigit() || c == '.' || c == '-' } && '.' in it }
    }
}
