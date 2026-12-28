package io.github.sirionero.mycar.places

import android.content.Context
import io.github.sirionero.mycar.MyCarLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The place chosen on the phone's Home that waits for the next drive: when the car connects, its
 * map app opens on it ([io.github.sirionero.mycar.car.PlaceForCar]). One place at a time; choosing
 * another takes its place, the X on the Home takes it away.
 *
 * Kept on the phone alone, in a file of its own, until the drive takes it or the driver removes it.
 * Never in the log: the log says that a place waits, not which.
 */
object WaitingPlace {

    /** The file's name is also in res/xml/data_extraction_rules.xml (it stays out of a copy to another phone): change both. */
    private const val PREFS = "mycar_waiting_place"
    private const val NAME = "name"
    private const val DETAIL = "detail"
    private const val LAT = "lat"
    private const val LNG = "lng"

    private val log = MyCarLog.tagged("places")
    private val flow = MutableStateFlow<Place?>(null)

    @Volatile private var read = false

    /** The place that waits, or none. [load] first. */
    val place: StateFlow<Place?> = flow.asStateFlow()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Reads the place kept by an earlier run of myCar, once. */
    fun load(context: Context) {
        if (read) return
        synchronized(this) {
            if (read) return
            val prefs = prefs(context)
            val name = prefs.getString(NAME, null)
            if (name != null && prefs.contains(LAT) && prefs.contains(LNG)) {
                val place = Place(
                    name,
                    prefs.getString(DETAIL, "") ?: "",
                    Double.fromBits(prefs.getLong(LAT, 0L)),
                    Double.fromBits(prefs.getLong(LNG, 0L)),
                )
                if (place.onEarth) flow.value = place
            }
            read = true
        }
    }

    /** [place] waits for the next drive, in place of the one that did. */
    fun keep(context: Context, place: Place) {
        load(context)
        prefs(context).edit()
            .putString(NAME, place.name)
            .putString(DETAIL, place.detail)
            .putLong(LAT, place.lat.toRawBits())
            .putLong(LNG, place.lng.toRawBits())
            .apply()
        flow.value = place
        log.i("a place waits for the next drive")
    }

    /** The driver took the place away. */
    fun clear(context: Context) {
        if (forget(context) != null) log.i("the place that waited was taken away")
    }

    /** The drive's map app takes the place: it waits no longer. Null when none did. */
    fun take(context: Context): Place? = forget(context)

    private fun forget(context: Context): Place? {
        load(context)
        val place = flow.value ?: return null
        prefs(context).edit().clear().apply()
        flow.value = null
        return place
    }
}
