package io.github.sirionero.mycar.places

import kotlin.math.abs

/**
 * Which places the Home keeps as recent, without Android in it: the last [MOST] that were sent on
 * their way with "Take me here", the newest first, each once.
 */
internal object RecentRule {

    /** How many are kept. */
    const val MOST = 5

    /** [recent] after [place] was chosen: it comes first, its earlier self goes, and the oldest past [MOST] too. */
    fun after(recent: List<Place>, place: Place): List<Place> {
        if (!place.onEarth || place.name.isBlank()) return recent.take(MOST)
        return (listOf(place) + recent.filterNot { same(it, place) }).take(MOST)
    }

    /** The same place chosen again: the same name on the same spot, to a few metres. */
    private fun same(a: Place, b: Place): Boolean =
        a.name == b.name && abs(a.lat - b.lat) < NEAR && abs(a.lng - b.lng) < NEAR

    private const val NEAR = 0.0001
}
