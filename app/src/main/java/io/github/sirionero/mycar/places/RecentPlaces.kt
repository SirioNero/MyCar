package io.github.sirionero.mycar.places

import android.content.Context
import io.github.sirionero.mycar.MyCarLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The last places sent on their way from the phone's Home ([RecentRule]: five, the newest first),
 * for the search to offer them again without asking anyone.
 *
 * Kept on this phone alone: in a file of its own that Android's backup and its copy from phone to
 * phone leave behind (res/xml/data_extraction_rules.xml; myCar is out of the cloud backup
 * altogether), and never in the log, which says how many are kept and not which. "Clear" on the
 * Home empties it.
 */
object RecentPlaces {

    /** The file's name is also in res/xml/data_extraction_rules.xml: change both. */
    private const val PREFS = "mycar_recent_places"
    private const val COUNT = "count"

    private val log = MyCarLog.tagged("places")
    private val flow = MutableStateFlow<List<Place>>(emptyList())

    @Volatile private var read = false

    /** The recent places, the newest first. [load] first. */
    val places: StateFlow<List<Place>> = flow.asStateFlow()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Reads the places kept by an earlier run of myCar, once. */
    fun load(context: Context) {
        if (read) return
        synchronized(this) {
            if (read) return
            val prefs = prefs(context)
            flow.value = (0 until prefs.getInt(COUNT, 0).coerceIn(0, RecentRule.MOST)).mapNotNull { index ->
                val name = prefs.getString("name.$index", null) ?: return@mapNotNull null
                if (!prefs.contains("lat.$index") || !prefs.contains("lng.$index")) return@mapNotNull null
                Place(
                    name,
                    prefs.getString("detail.$index", "") ?: "",
                    Double.fromBits(prefs.getLong("lat.$index", 0L)),
                    Double.fromBits(prefs.getLong("lng.$index", 0L)),
                ).takeIf { it.onEarth }
            }
            read = true
        }
    }

    /** [place] was sent on its way: it is the newest of the recent ones. */
    fun add(context: Context, place: Place) {
        load(context)
        val recent = RecentRule.after(flow.value, place)
        write(context, recent)
        flow.value = recent
        log.i("${recent.size} recent places kept on the phone")
    }

    /** The driver cleared them. */
    fun clear(context: Context) {
        load(context)
        if (flow.value.isEmpty()) return
        prefs(context).edit().clear().apply()
        flow.value = emptyList()
        log.i("the recent places were cleared")
    }

    private fun write(context: Context, recent: List<Place>) {
        val edit = prefs(context).edit().clear().putInt(COUNT, recent.size)
        recent.forEachIndexed { index, place ->
            edit.putString("name.$index", place.name)
                .putString("detail.$index", place.detail)
                .putLong("lat.$index", place.lat.toRawBits())
                .putLong("lng.$index", place.lng.toRawBits())
        }
        edit.apply()
    }
}
