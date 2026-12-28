package io.github.sirionero.mycar.places

import android.content.Context
import io.github.sirionero.mycar.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Whether a search says, with its words, which part of the world the Home's map shows ([PlaceZone]),
 * for places near it to come first. Without it a search service knows nothing of where the driver
 * is, and "pharmacy" finds pharmacies anywhere.
 *
 * It is the driver's to say, once: the Home asks at their first search, before anything is sent,
 * and Settings > General > Home changes it afterwards. Until they have said, nothing but the words
 * goes.
 */
object PlaceNearby {

    enum class Choice {
        /** Not asked yet: the Home asks at the first search with a zone to send. */
        UNASKED,

        /** The zone the map shows goes with the words. */
        NEAR,

        /** Only the words go. */
        WORDS,
    }

    private const val KEY = "place_search_nearby"
    private const val NEAR = "near"
    private const val WORDS = "words"

    @Volatile private var flow: MutableStateFlow<Choice>? = null

    private fun flow(context: Context): MutableStateFlow<Choice> =
        flow ?: synchronized(this) {
            flow ?: MutableStateFlow(
                when (AppSettings.getString(context, KEY, "")) {
                    NEAR -> Choice.NEAR
                    WORDS -> Choice.WORDS
                    else -> Choice.UNASKED
                },
            ).also { flow = it }
        }

    fun choice(context: Context): StateFlow<Choice> = flow(context)

    /** The driver's answer, from the Home's question or from Settings. */
    fun set(context: Context, near: Boolean) {
        AppSettings.putString(context, KEY, if (near) NEAR else WORDS)
        flow(context).value = if (near) Choice.NEAR else Choice.WORDS
    }

    /** Debug builds, for a shot: as if the driver had never been asked. */
    fun forget(context: Context) {
        AppSettings.putString(context, KEY, "")
        flow(context).value = Choice.UNASKED
    }
}
