package io.github.sirionero.mycar.car

import android.content.ComponentName
import android.content.Context
import androidx.car.app.CarToast
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.MapTemplate
import androidx.car.app.navigation.model.MapWithContentTemplate
import androidx.car.app.navigation.model.RoutePreviewNavigationTemplate
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import io.github.sirionero.mycar.MyCarLog
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.SessionService
import io.github.sirionero.mycar.Words
import io.github.sirionero.mycar.host.CarAppCatalog
import io.github.sirionero.mycar.host.CarAppConnection
import io.github.sirionero.mycar.host.KnownApps
import io.github.sirionero.mycar.host.TemplateApp
import io.github.sirionero.mycar.host.isDrawable
import io.github.sirionero.mycar.places.Place
import io.github.sirionero.mycar.places.PlaceLink
import io.github.sirionero.mycar.places.WaitingPlace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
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
     * A place from the phone is with the map app, and the "Go" of the route to it waits for the
     * driver's own tap. A route asked for in the car starts by itself on the map app's start screen
     * after a few seconds (the host's AutoStartButton, as Android Auto's own does); a place picked
     * on the phone, perhaps hours before the drive, must not: the driver sees where it goes and
     * starts it. Read by that button; the rule is [GoWait].
     */
    var waitsForGo: Boolean by mutableStateOf(false)
        private set

    private val wait = GoWait()

    /** Since the place was handed over, the map app has been seen on its way up or running. */
    private var seenRunning = false

    /** The last screen of the map app looked at while a place waited: handed over again, it is no news. */
    private var lastScreen: Template? = null

    private fun hold() {
        seenRunning = false
        lastScreen = null
        wait.hold()
        waitsForGo = true
    }

    private fun letGo() {
        wait.release()
        waitsForGo = false
    }

    /**
     * The driver asked the map for somewhere else on the car's screen (the assistant, the Jolly key):
     * that route starts as the ones asked for in the car always do. From the app's next screen on,
     * the one that answers them: let go at once, the "Go" of the route to the phone's place, still
     * on the screen while the app looks the new place up, counted itself down and could start first.
     */
    fun askedInCar() {
        if (waitsForGo) wait.releaseAtNextScreen()
    }

    /**
     * The drive is over: nothing waits on a start screen any more, and a place its map app never
     * got to take waits on the phone again.
     */
    fun driveEnded(context: Context) {
        letGo()
        giveBack(context)
    }

    /** Each screen of the map app while a place waits for its Go. */
    private fun onScreen(template: Template?) {
        if (template == null || !wait.waiting) return
        // The screen already looked at, handed over again as a car's screen is made anew: not the app's answer.
        if (template === lastScreen) return
        lastScreen = template
        wait.screen(template.javaClass.name, startsByItself(template))
        if (!wait.waiting) waitsForGo = false
    }

    /** Each state of the map app while a place waits for its Go: gone after it had come, nothing is left to wait on. */
    private fun onState(status: CarAppConnection.Status) {
        if (!wait.waiting) return
        if (status.phase in LIVE) seenRunning = true else if (seenRunning) letGo()
    }

    /** Whether the host draws [template] with a start button that counts itself down (AutoStartButton's three places). */
    private fun startsByItself(template: Template): Boolean = when (template) {
        // The screen that proposes routes: its "navigate" is that button, missing only while routes load.
        is RoutePreviewNavigationTemplate -> true
        is MapTemplate -> template.pane.oneAction()
        is MapWithContentTemplate -> (template.contentTemplate as? PaneTemplate)?.pane.oneAction()
        else -> false
    }

    private fun Pane?.oneAction(): Boolean = this?.actions.orEmpty().count { it.isDrawable() } == 1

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
            // A map app that shows the place another way (the point on its map, no start screen)
            // holds nothing back for good: routes asked for later in the drive start as they always do.
            snapshotFlow { waitsForGo }.collectLatest { held ->
                if (held) {
                    delay(HOLD_MS)
                    if (!wait.offered) letGo()
                }
            }
        }
        launch { nav.template.collect { onScreen(it) } }
        launch {
            nav.status.collect { status ->
                onState(status)
                when (status.phase) {
                    CarAppConnection.Phase.RUNNING -> unconfirmed = null
                    CarAppConnection.Phase.BINDING, CarAppConnection.Phase.HANDSHAKE -> Unit
                    // The map app never got to run (it turned myCar down, it fell): the place it was
                    // handed waits again, rather than be lost without a word.
                    else -> giveBack(context)
                }
            }
        }
        combine(WaitingPlace.place, nav.status) { place, status -> place.takeIf { status.phase in LIVE } }
            .collect { waiting ->
                if (waiting == null) return@collect
                // The phone's own preview of the car's screen is no drive (as CarServices.autostart has
                // it): the place goes on waiting for one, rather than be spent on a look at the preview.
                if (CarServices.phonePreview && !SessionService.running) return@collect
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

    private fun giveBack(context: Context) {
        val place = unconfirmed ?: return
        unconfirmed = null
        sentFlow.value = null
        if (WaitingPlace.place.value == null) {
            WaitingPlace.keep(context, place)
            log.i("the map app never started: the place waits again")
        }
    }

    private fun went(place: Place, app: String, how: String) {
        log.i("the place chosen on the phone goes to ${app.ifEmpty { "the map app" }}, $how")
        unconfirmed = place.takeIf { CarServices.nav.status.value.phase != CarAppConnection.Phase.RUNNING }
        hold()
        sentFlow.value = Sent(place, app, android.os.SystemClock.elapsedRealtime())
        CarToasts.show(this, Words.get(R.string.car_place_from_phone, place.name, app), CarToast.LENGTH_LONG)
    }

    /**
     * How long a place waits for a start screen that may never come: long enough for a map app that
     * needs a while to find where the phone is before it can propose a route.
     */
    private const val HOLD_MS = 5 * 60_000L

    private val LIVE = setOf(
        CarAppConnection.Phase.BINDING,
        CarAppConnection.Phase.HANDSHAKE,
        CarAppConnection.Phase.RUNNING,
    )
}
