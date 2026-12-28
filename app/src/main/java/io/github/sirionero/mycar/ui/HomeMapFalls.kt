package io.github.sirionero.mycar.ui

/**
 * The rule that keeps the Home's map from taking myCar down with it, without Android in it.
 *
 * The map is drawn by native code on the phone's graphics driver. If that falls as the map starts,
 * myCar goes with it, and the Home is the first thing myCar opens, also when a car connects: nobody
 * would reach the switch that turns the map off. So each start is written down before the map is
 * made, and crossed out once the map itself has drawn or when the map is put away. A start left
 * standing by a run that Android says ended in a crash is a fall, and so is one left by a run whose
 * end Android has no record of (the whole system went down with it, or the phone did): [MOST] falls
 * in a row and the map is left off until it is asked for again. A run stopped on request, updated
 * or closed for memory counts for nothing, whatever it left standing.
 */
internal object HomeMapFalls {

    /** Falls in a row before the map is left off. */
    const val MOST = 2

    /** How the run that left a start standing ended, as far as Android can say. */
    enum class End {
        /** A crash of myCar's own: in its code, in native code, a signal, a screen that stopped answering. */
        CRASH,

        /** Android has no record of that run ending: it went down with the system, or with the phone. */
        UNTOLD,

        /** Stopped on request, updated, closed for memory: an end the map had no part in. */
        OTHER,
    }

    /** Whether a run that ended so, with a start left standing, is the map's fall. */
    fun fell(end: End): Boolean = end != End.OTHER

    /** The falls in a row after a run that left a start [standing] and ended as [crashed] says. */
    fun after(falls: Int, standing: Boolean, crashed: Boolean): Int = if (standing && crashed) falls + 1 else falls

    fun leftOff(falls: Int): Boolean = falls >= MOST
}
