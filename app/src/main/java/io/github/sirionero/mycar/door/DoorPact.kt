package io.github.sirionero.mycar.door

/**
 * The pact between myCar and the search of myGlass, the Home screen made by the same hands: what
 * myGlass may ask through [GlassDoor], and the words both sides use. The services' sign-ins stay in
 * myCar: there is no field here for a cookie, a token, a password or an address of the house.
 * Only answers cross - a title, who it's by, a cover, where it opens.
 *
 * The other side of it is written in myGlass (docs/SOURCES.md there, "myCar").
 */
object DoorPact {
    const val VERSION = 1

    /** How myGlass finds the door: the action of its provider's intent filter. */
    const val ACTION = "io.github.sirionero.myglass.MEDIA"

    /** The only app the door answers. Not its ".dev" build, whose key anybody has. */
    const val MYGLASS = "io.github.sirionero.myglass"

    /** SHA-256 of the certificate myGlass is signed with - myCar's own. */
    const val MYGLASS_CERT = "e477a4794b984927360e9ae4a31e87cb08a26c54e0e27e4334116d1c7cdccc31"

    // What myGlass calls.
    const val HELLO = "hello"
    const val ALLOW = "allow"
    const val SEARCH = "search"
    const val STOP = "stop"

    // The door's states.
    /** Nobody has said yes yet. */
    const val ASK = "ask"
    const val READY = "ready"
    /** Turned off in myCar. */
    const val OFF = "off"

    // What a search can end with, in place of results.
    const val SIGN_IN = "sign_in"
    const val OFFLINE = "offline"
    const val NO_ANSWER = "no_answer"
    const val DRIVING = "driving"
    const val UNKNOWN = "unknown"
    const val STOPPED = "stopped"

    const val MUSIC = "music"
    const val VIDEO = "video"
    const val SONG = "song"

    /** A Cinema site's id: "cinema:" and its host. */
    const val CINEMA = "cinema:"

    const val MAX_RESULTS = 10
    const val MAX_WORDS = 100
    const val MAX_TEXT = 200

    /** How long a search may take before the door gives up on the service. */
    const val SEARCH_MS = 12_000L

    /** The side of a cover, at most, in pixels. */
    const val ART_PX = 192

    /** Whether [caller], signed or not with myGlass's certificate, may come in: in every call, before anything else. */
    fun mayCall(caller: String?, signedAsMyGlass: (String) -> Boolean): Boolean =
        caller == MYGLASS && signedAsMyGlass(caller)

    /** [MYGLASS_CERT] as the bytes Android compares. */
    fun certificate(): ByteArray = MYGLASS_CERT.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    /** What was typed, as the door takes it: one line, no longer than [MAX_WORDS]; null for nothing to look for. */
    fun words(typed: String?): String? =
        typed.orEmpty().replace(Regex("\\s+"), " ").trim().take(MAX_WORDS).trim().ifEmpty { null }

    /** How many results to give for [asked]. */
    fun limit(asked: Int): Int = if (asked <= 0) MAX_RESULTS else asked.coerceAtMost(MAX_RESULTS)

    /** The state after myGlass's [yes] or its taking back: a door turned off in myCar opens again on a yes. */
    fun allowed(yes: Boolean): String = if (yes) READY else ASK

    /** What is kept for [state], and read back: anything else is [ASK]. */
    fun state(kept: String?): String = if (kept == READY || kept == OFF) kept else ASK
}
