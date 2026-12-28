package io.github.sirionero.mycar.car

/**
 * The wait for the driver's own "Go", for a place that came from the phone's Home.
 *
 * A route asked for on the car's screen starts by itself after a few seconds on the map app's start
 * screen (the host's AutoStartButton, as Android Auto's own does). A place picked on the phone,
 * perhaps hours before the drive, doesn't: the driver sees where it goes, and starts it.
 *
 * The wait begins as the place is handed to the map app ([hold]). It ends when the screen that
 * offered the start gives way to another kind of screen (the route started, or the driver went back
 * from it), and with [release]: the driver asked the map for something else in the car, the app is
 * gone, the drive is over.
 *
 * No Android in here: a screen comes as its template's name and whether it would start by itself.
 */
internal class GoWait {

    /** A place from the phone is with the map app, and nothing there starts by itself. */
    var waiting = false
        private set

    /** The kind of screen the start was offered on; null until one is. */
    private var offeredOn: String? = null

    /** Whether a screen with a start has shown since the place was handed over. */
    val offered: Boolean get() = offeredOn != null

    fun hold() {
        waiting = true
        offeredOn = null
    }

    fun release() {
        waiting = false
        offeredOn = null
    }

    /**
     * The map app shows a screen of [kind]; [starts] when it carries a button that would start by
     * itself. The same kind again is the same screen: routes still loading, a pane filled in later,
     * the app sending it anew.
     */
    fun screen(kind: String, starts: Boolean) {
        if (!waiting) return
        val on = offeredOn
        when {
            on == null -> if (starts) offeredOn = kind
            kind != on -> release()
        }
    }
}
