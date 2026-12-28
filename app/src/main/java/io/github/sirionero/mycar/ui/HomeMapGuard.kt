package io.github.sirionero.mycar.ui

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import io.github.sirionero.mycar.MyCarLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Whether the Home's map is left off for having taken myCar down as it started: the rule is
 * [HomeMapFalls], this is where it is written down and read from Android.
 *
 * [starting] before the map is made, [drew] once the map itself is on the screen, [putAway] when it
 * is taken down with myCar still standing. What the run before left is looked at once a run, the
 * first time anything here is asked.
 */
internal object HomeMapGuard {

    private const val FILE = "mycar_home_map_guard"
    private const val STARTING = "starting"
    private const val STARTED_AT = "started_at"
    private const val FALLS = "falls"

    private val log = MyCarLog.tagged("home map")

    @Volatile private var flow: MutableStateFlow<Boolean>? = null

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private fun flow(context: Context): MutableStateFlow<Boolean> =
        flow ?: synchronized(this) { flow ?: MutableStateFlow(look(context)).also { flow = it } }

    /** Once a run: what the run before left behind. */
    private fun look(context: Context): Boolean {
        val prefs = prefs(context)
        val before = prefs.getInt(FALLS, 0)
        val standing = prefs.getBoolean(STARTING, false)
        val falls = HomeMapFalls.after(
            before,
            standing,
            crashed = standing && HomeMapFalls.fell(ended(context, since = prefs.getLong(STARTED_AT, 0L))),
        )
        if (standing) prefs.edit().putBoolean(STARTING, false).putInt(FALLS, falls).apply()
        if (falls > before) log.w("myCar fell while the map was starting ($falls in a row)")
        if (HomeMapFalls.leftOff(falls)) log.w("the map is left off until it is asked for again")
        return HomeMapFalls.leftOff(falls)
    }

    /**
     * How the run that wrote a start down at [since] ended. Its end is the first one Android has of
     * myCar's own process from then on: not simply the newest, which can be a later run's (woken for
     * a broadcast, with no Home in it), nor an older one's, which is all there is when the system
     * itself went down and recorded nothing. With no way to ask, the map is given the benefit.
     */
    private fun ended(context: Context, since: Long): HomeMapFalls.End = runCatching {
        val manager = context.getSystemService(ActivityManager::class.java)
        val end = manager.getHistoricalProcessExitReasons(null, 0, 0)
            .filter { it.processName == context.packageName && it.timestamp >= since }
            .minByOrNull { it.timestamp }
        when (end?.reason) {
            null -> HomeMapFalls.End.UNTOLD
            ApplicationExitInfo.REASON_CRASH_NATIVE,
            ApplicationExitInfo.REASON_CRASH,
            ApplicationExitInfo.REASON_SIGNALED,
            ApplicationExitInfo.REASON_ANR,
            ApplicationExitInfo.REASON_INITIALIZATION_FAILURE,
            -> HomeMapFalls.End.CRASH
            else -> HomeMapFalls.End.OTHER
        }
    }.getOrDefault(HomeMapFalls.End.OTHER)

    /** Whether the map is left off for now. */
    fun leftOff(context: Context): StateFlow<Boolean> = flow(context)

    /** Before the map is made. Written at once: an instant later may be too late. */
    fun starting(context: Context) {
        // What the run before left is read first, or this would be taken for it.
        flow(context)
        prefs(context).edit().putBoolean(STARTING, true).putLong(STARTED_AT, System.currentTimeMillis()).commit()
    }

    /** The map itself drew, streets and names: it stands, and what fell before is forgotten. */
    fun drew(context: Context) {
        val prefs = prefs(context)
        if (prefs.getBoolean(STARTING, false) || prefs.getInt(FALLS, 0) != 0) {
            prefs.edit().putBoolean(STARTING, false).putInt(FALLS, 0).apply()
        }
    }

    /** The map was taken down, or couldn't be made, with myCar still standing. */
    fun putAway(context: Context) {
        val prefs = prefs(context)
        if (prefs.getBoolean(STARTING, false)) prefs.edit().putBoolean(STARTING, false).apply()
    }

    /** Asked for again, from the Home's note or the switch in Settings. */
    fun tryAgain(context: Context) {
        prefs(context).edit().putBoolean(STARTING, false).putInt(FALLS, 0).commit()
        if (flow(context).value) log.i("the map is tried again")
        flow(context).value = false
    }

    /** Debug builds, for a shot: as if myCar had fallen [falls] times in a row with the map starting. */
    fun pretend(context: Context, falls: Int) {
        prefs(context).edit().putBoolean(STARTING, false).putInt(FALLS, falls).commit()
        flow(context).value = HomeMapFalls.leftOff(falls)
    }
}
