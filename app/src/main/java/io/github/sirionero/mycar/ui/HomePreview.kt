package io.github.sirionero.mycar.ui

import android.app.Activity
import io.github.sirionero.mycar.BuildConfig
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.SessionStatus
import io.github.sirionero.mycar.car.CarSettings
import io.github.sirionero.mycar.car.Units
import io.github.sirionero.mycar.places.Place
import io.github.sirionero.mycar.places.PlaceNearby
import io.github.sirionero.mycar.places.RecentPlaces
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
 *  --es nearby ask|near|words                       the answer to "search near what the map shows?" ("ask": never asked)
 *  --es recentPlaces "45.4641,9.1919,Duomo|Milano;..."   the places sent on their way lately, the newest first,
 *                                                   each with the line under its name if any ("none": none)
 *  --es units auto|metric|imperial|uk               the units of the distances (the emulator is an American
 *                                                   phone: its Italian shots would say miles)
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
        when (intent.getStringExtra("nearby")) {
            "ask" -> PlaceNearby.forget(activity)
            "near" -> PlaceNearby.set(activity, true)
            "words" -> PlaceNearby.set(activity, false)
        }
        intent.getStringExtra("recentPlaces")?.let { text ->
            RecentPlaces.clear(activity)
            // The first written is the newest: added last.
            text.split(";").reversed().forEach { one ->
                val parts = one.split(",", limit = 3)
                val lat = parts.getOrNull(0)?.trim()?.toDoubleOrNull()
                val lng = parts.getOrNull(1)?.trim()?.toDoubleOrNull()
                // "Name|the line under it"
                val words = parts.getOrNull(2).orEmpty().split("|", limit = 2)
                val name = words[0].trim()
                val detail = words.getOrNull(1)?.trim().orEmpty()
                if (lat != null && lng != null && name.isNotEmpty()) RecentPlaces.add(activity, Place(name, detail, lat, lng))
            }
        }
        intent.getStringExtra("units")?.let { name ->
            Units.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }?.let { CarSettings.setUnits(it) }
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
