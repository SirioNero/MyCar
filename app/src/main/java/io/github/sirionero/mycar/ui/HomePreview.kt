package io.github.sirionero.mycar.ui

import android.app.Activity
import io.github.sirionero.mycar.BuildConfig
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.SessionStatus
import io.github.sirionero.mycar.places.Place
import io.github.sirionero.mycar.places.WaitingPlace

/**
 * The debug build's CI shots set the phone's Home up from the intent that opens it
 * (.github/car-preview-home.sh), as `--es screen` picks the screen. Nothing of this in a release
 * build: [BuildConfig.DEBUG] is false there, and the code goes with it.
 *
 *  --es phoneTheme dark|light|black|monokai|phone   the phone's theme
 *  --ez homeMap false                               the Home with its map turned off
 *  --es waitingPlace "45.4641,9.1919,Duomo di Milano"   a place that waits for the drive ("none": none)
 *  --es homeState connecting|connected|failed       the console as if a car were at that point
 *  --ez homeCards false                             without the cards of the moment (a setup left half way...)
 *  --ei homeMapFalls 2                              as if myCar had fallen that many times with the map starting
 */
internal object HomePreview {

    /** Whether the Home shows its cards of the moment: always, but in a shot that asks for none. */
    var cards = true
        private set

    fun apply(activity: Activity?) {
        if (!BuildConfig.DEBUG) return
        val intent = activity?.intent ?: return
        intent.getStringExtra("phoneTheme")?.let { key ->
            PhoneTheme.entries.firstOrNull { it.key == key }?.let { PhoneThemes.set(activity, it) }
        }
        if (intent.hasExtra("homeMap")) HomeMapSetting.set(activity, intent.getBooleanExtra("homeMap", true))
        if (intent.hasExtra("homeMapFalls")) HomeMapGuard.pretend(activity, intent.getIntExtra("homeMapFalls", 0))
        intent.getStringExtra("waitingPlace")?.let { text ->
            val parts = text.split(",", limit = 3)
            val lat = parts.getOrNull(0)?.toDoubleOrNull()
            val lng = parts.getOrNull(1)?.toDoubleOrNull()
            if (lat != null && lng != null) {
                WaitingPlace.keep(activity, Place(parts.getOrNull(2)?.trim().orEmpty(), "", lat, lng))
            } else {
                WaitingPlace.clear(activity)
            }
        }
        cards = intent.getBooleanExtra("homeCards", true)
        when (intent.getStringExtra("homeState")) {
            "connecting" -> SessionStatus.connecting(R.string.connection_stage_talking)
            "connected" -> SessionStatus.projecting()
            // A wireless start that didn't make it, with words as long as they come.
            "failed" -> SessionStatus.failed(R.string.wireless_link_wifi_off, R.string.wireless_link_wifi_off_detail)
        }
    }
}
