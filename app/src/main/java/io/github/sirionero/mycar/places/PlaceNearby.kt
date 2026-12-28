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
 * goes ([NearbyRule]).
 */
object PlaceNearby {

    private const val KEY = "place_search_nearby"
    private const val NEAR = "near"
    private const val WORDS = "words"

    @Volatile private var flow: MutableStateFlow<NearbyChoice>? = null

    private fun flow(context: Context): MutableStateFlow<NearbyChoice> =
        flow ?: synchronized(this) {
            flow ?: MutableStateFlow(
                when (AppSettings.getString(context, KEY, "")) {
                    NEAR -> NearbyChoice.NEAR
                    WORDS -> NearbyChoice.WORDS
                    else -> NearbyChoice.UNASKED
                },
            ).also { flow = it }
        }

    fun choice(context: Context): StateFlow<NearbyChoice> = flow(context)

    /** The driver's answer, from the Home's question or from Settings. */
    fun set(context: Context, near: Boolean) {
        AppSettings.putString(context, KEY, if (near) NEAR else WORDS)
        flow(context).value = if (near) NearbyChoice.NEAR else NearbyChoice.WORDS
    }

    /** Debug builds, for a shot: as if the driver had never been asked. */
    fun forget(context: Context) {
        AppSettings.putString(context, KEY, "")
        flow(context).value = NearbyChoice.UNASKED
    }
}
