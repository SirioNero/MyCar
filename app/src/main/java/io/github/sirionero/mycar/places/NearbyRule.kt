package io.github.sirionero.mycar.places

/** What the driver said of sending, with a search's words, the area the Home's map shows. */
enum class NearbyChoice {
    /** Not asked yet: the Home asks at the first search with an area to send. */
    UNASKED,

    /** The area the map shows goes with the words. */
    NEAR,

    /** Only the words go. */
    WORDS,
}

/**
 * What a press of Search does about the area the map shows ([PlaceZone]): asks the driver first,
 * sends it with the words, or sends the words alone.
 *
 * The area leaves the phone on one condition only: the driver said "Search nearby". Never asked, the
 * search waits for the answer and sends nothing; with no area to send (the map off, or showing more
 * than a region) there is nothing to ask about, whatever was said.
 */
internal object NearbyRule {

    enum class Step {
        /** Nothing is sent: the Home asks, and the search goes on from the answer. */
        ASK,

        /** The words and the area. */
        WITH_AREA,

        /** The words alone. */
        WORDS_ONLY,
    }

    /** At a press of Search. */
    fun atSearch(choice: NearbyChoice, hasArea: Boolean): Step = when {
        !hasArea -> Step.WORDS_ONLY
        choice == NearbyChoice.UNASKED -> Step.ASK
        choice == NearbyChoice.NEAR -> Step.WITH_AREA
        else -> Step.WORDS_ONLY
    }

    /** With the answer just given, for the search that was pressed. */
    fun afterAnswer(near: Boolean, hasArea: Boolean): Step =
        if (near && hasArea) Step.WITH_AREA else Step.WORDS_ONLY
}
