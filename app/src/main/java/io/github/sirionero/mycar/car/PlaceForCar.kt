package io.github.sirionero.mycar.car

import android.content.ComponentName
import android.content.Context
import androidx.car.app.CarToast
import io.github.sirionero.mycar.MyCarLog
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.Words
import io.github.sirionero.mycar.host.CarAppCatalog
import io.github.sirionero.mycar.host.CarAppConnection
import io.github.sirionero.mycar.host.KnownApps
import io.github.sirionero.mycar.host.TemplateApp
import io.github.sirionero.mycar.places.Place
import io.github.sirionero.mycar.places.PlaceLink
import io.github.sirionero.mycar.places.WaitingPlace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

/**
 * The place chosen on the phone's Home ([WaitingPlace]), on its way to the car's map app.
 *
 * It goes when the car can take it: as the drive's map app starts ([forDriveStart], from
 * CarServices.autostart), or, with that app already running on a car's screen, at once ([watch]).
 * Until then it waits on the phone, where the Home shows it and its X takes it away.
 *
 * The map app gets the place's coordinates and name ([PlaceLink]) with ACTION_NAVIGATE, as a "navigate
 * to" does, and shows its own route to it: the driver starts it there. myCar is no navigator, and
 * taps nothing for the driver here.
 *
 * In the log: that a place went, and to which app. Never which place.
 */
internal object PlaceForCar {

    private val log = MyCarLog.tagged("places")

    /** A place a map app took: [app] is the app's name, [at] the phone's uptime then. */
    class Sent(val place: Place, val app: String, val at: Long)

    private val sentFlow = MutableStateFlow<Sent?>(null)

    /** The last place a map app took, for the phone's Home to say so. In memory alone. */
    val sent: StateFlow<Sent?> = sentFlow.asStateFlow()

    /** The Home has said it. */
    fun sentSeen(sent: Sent) {
        sentFlow.compareAndSet(sent, null)
    }

    /**
     * The map app a place goes to with no car connected yet: the one a drive opens by itself (the one
     * used last, else the first that can start), as CarServices.autostart picks it. None when the
     * phone has no map app myCar can start.
     */
    suspend fun mapApp(context: Context): TemplateApp? = withContext(Dispatchers.IO) {
        val maps = CarAppCatalog.installed(context)
            .filter { it.isNavigation }
            .filterNot { KnownApps.wontStart(context, it.component.packageName) }
        val last = CarSettings.lastNav.value?.let(ComponentName::unflattenFromString)
        maps.firstOrNull { it.component == last } ?: maps.firstOrNull()
    }

    /**
     * As a drive's map app [app] is about to start: the link of the place that waited, which then
     * waits no longer. Null with none waiting.
     */
    fun forDriveStart(context: Context, app: TemplateApp): String? {
        val place = WaitingPlace.take(context) ?: return null
        val link = PlaceLink.of(place) ?: return null
        went(place, app.label, "as the drive's map starts")
        return link
    }

    /**
     * On a car's screen, for as long as it's up: a place chosen on the phone while the map app is
     * already there goes to it at once, and the screen turns to the map.
     */
    suspend fun watch(context: Context, navigator: CarNavigator) = coroutineScope {
        // One kept by an earlier run of myCar, with the Home never opened in this one.
        WaitingPlace.load(context)
        val nav = CarServices.nav
        launch {
            nav.status.collect { status ->
                when (status.phase) {
                    CarAppConnection.Phase.RUNNING -> unconfirmed = null
                    CarAppConnection.Phase.BINDING, CarAppConnection.Phase.HANDSHAKE -> Unit
                    // The map app never got to run (it turned myCar down, it fell, the drive ended):
                    // the place it was handed waits again, rather than be lost without a word.
                    else -> unconfirmed?.let { place ->
                        unconfirmed = null
                        sentFlow.value = null
                        if (WaitingPlace.place.value == null) {
                            WaitingPlace.keep(context, place)
                            log.i("the map app never started: the place waits again")
                        }
                    }
                }
            }
        }
        combine(WaitingPlace.place, nav.status) { place, status -> place.takeIf { status.phase in LIVE } }
            .collect { waiting ->
                if (waiting == null) return@collect
                // Whoever takes it sends it: two car screens up at once (the phone's preview) send it once.
                val place = WaitingPlace.take(context) ?: return@collect
                val link = PlaceLink.of(place) ?: return@collect
                nav.navigateTo(link)
                navigator.home()
                went(place, nav.status.value.app ?: "", "with the map already on the car's screen")
            }
    }

    /** A place handed to a map app that isn't running yet; see [watch]. */
    @Volatile private var unconfirmed: Place? = null

    private fun went(place: Place, app: String, how: String) {
        log.i("the place chosen on the phone goes to ${app.ifEmpty { "the map app" }}, $how")
        unconfirmed = place.takeIf { CarServices.nav.status.value.phase != CarAppConnection.Phase.RUNNING }
        sentFlow.value = Sent(place, app, android.os.SystemClock.elapsedRealtime())
        CarToasts.show(this, Words.get(R.string.car_place_from_phone, place.name, app), CarToast.LENGTH_LONG)
    }

    private val LIVE = setOf(
        CarAppConnection.Phase.BINDING,
        CarAppConnection.Phase.HANDSHAKE,
        CarAppConnection.Phase.RUNNING,
    )
}
