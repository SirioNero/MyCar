package io.github.sirionero.mycar.car

import android.app.ActivityOptions
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.view.Display
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.sirionero.mycar.MyCarActivity
import io.github.sirionero.mycar.MyCarLog
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.car.design.MyCarSize
import io.github.sirionero.mycar.car.design.MyCarSpace
import io.github.sirionero.mycar.car.design.raisedPanel
import io.github.sirionero.mycar.car.theme.GsButton
import io.github.sirionero.mycar.car.theme.GsTone
import io.github.sirionero.mycar.host.CarAppConnection
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Home's map page with no map to start. myCar has no map of its own: the car's map is another
 * app's, and this phone has none myCar can start. It says what to do, in words read at a glance:
 * myCar on the phone gets Vela Maps with a tap (setup/MapInstall), once parked. For as long as it
 * shows it watches the phone for a map app arriving, and starts it: nobody has to connect the car
 * again.
 *
 * "Show on the phone" is there only while the car stands still, like everything that sends the
 * driver to the phone; in motion the words stay. The page fits what room it has: beside the music
 * on a small screen at Extra large there is none for the sign, nor for the way to the app grid,
 * which the dock has anyway.
 *
 * [someToChoose]: apps for navigation are on the phone, only none myCar starts by itself (known not
 * to work with it, or they turned it down): the grid is still worth a look.
 *
 * [raised]: the page is the map's alone, with the wallpaper behind it ([noMapToStart] tells
 * HomePager): the words sit in a panel of their own, raised off it like the panels of a split
 * screen. This is the first thing of myCar a newcomer with no map sees in the car, and a black
 * page cut off against the dock's glass looked switched off. Beside the music the map's panel is
 * there already, and the words go straight into it.
 */
@Composable
internal fun NoMapYet(frame: CarEnvironment.Frame, someToChoose: Boolean, raised: Boolean) {
    val context = LocalContext.current
    val navigator = LocalCarNavigator.current
    val scheme = MaterialTheme.colorScheme
    MapAppWatch(frame)
    val parked = rememberVideoAllowed()
    // After the tap nothing changes on this screen, and the phone may be locked in a pocket: for a
    // moment the button's place says what to do there (MapsAsk: myCar can't always come up by itself).
    var asked by remember { mutableStateOf(false) }
    LaunchedEffect(asked) {
        if (asked) {
            delay(LOOK_AT_PHONE_MS)
            asked = false
        }
    }
    // The button's name as the phone writes it, in the same language, and told apart from the words round it.
    // Kept on one line: a name cut in two at the end of a line is no longer read as a name.
    val button = stringResource(R.string.maps_get).replace(' ', '\u00A0')
    val words = stringResource(R.string.car_map_none_installed_detail, button)
    val strong = scheme.onSurface
    val detail = remember(words, button, strong) {
        buildAnnotatedString {
            append(words)
            val at = words.indexOf(button)
            if (at >= 0) addStyle(SpanStyle(color = strong, fontWeight = FontWeight.SemiBold), at, at + button.length)
        }
    }
    BoxWithConstraints(contentAlignment = Alignment.Center) {
        // The panel's own air comes off the room the words have: less of it on a small screen.
        val airY = when {
            !raised -> 0.dp
            maxHeight >= 400.dp -> MyCarSpace.XXL
            maxHeight >= 300.dp -> MyCarSpace.XL
            else -> MyCarSpace.L
        }
        val airX = if (raised) airY + MyCarSpace.S else 0.dp
        val room = maxHeight - airY * 2
        val sign = room >= ROOM_FOR_SIGN
        val grid = someToChoose && room >= ROOM_FOR_GRID
        val narrow = maxWidth - airX * 2 < ROOM_FOR_HEADLINE
        // Short of height (a small screen at Extra large, beside the music or alone): smaller words
        // and less air between them, so the longest language still shows its button whole.
        val compact = room < ROOM_FOR_LARGE_WORDS
        val type = MaterialTheme.typography
        val panel = if (raised) Modifier.raisedPanel().background(scheme.surface).padding(horizontal = airX, vertical = airY) else Modifier
        Column(
            // Should a long language on a small screen still not fit, it scrolls: nothing is cut off.
            panel.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(if (compact) MyCarSpace.S else MyCarSpace.M),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Round and in the accent colour: meant, not switched off - and not a squircle, which would look like an app to tap.
            if (sign) {
                Box(Modifier.size(88.dp).background(scheme.surfaceContainerHigh, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.sym_map), contentDescription = null, tint = scheme.primary, modifier = Modifier.size(44.dp))
                }
            }
            Text(
                stringResource(R.string.car_map_none_installed),
                style = if (narrow || compact) type.titleLarge else type.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Text(
                detail,
                style = if (compact) type.bodyMedium else type.bodyLarge,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 560.dp),
            )
            // The button's place is kept while the car moves: the words above would jump at every traffic light.
            Box(Modifier.heightIn(min = MyCarSize.TouchTarget), contentAlignment = Alignment.Center) {
                if (asked) {
                    // A phone before the words: told apart at a glance from the two lines above.
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MyCarSpace.S)) {
                        Icon(painterResource(R.drawable.sym_smartphone), contentDescription = null, tint = scheme.primary, modifier = Modifier.size(28.dp))
                        Text(
                            stringResource(R.string.car_map_look_at_phone),
                            style = if (compact) type.titleSmall else type.titleMedium,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                } else if (parked) {
                    GsButton(
                        onClick = {
                            MapsAsk.showOnPhone(context)
                            asked = true
                        },
                        modifier = Modifier.heightIn(min = MyCarSize.TouchTarget),
                    ) {
                        Text(stringResource(R.string.car_map_show_on_phone), style = if (compact) type.titleSmall else type.titleMedium)
                    }
                }
            }
            if (grid) {
                GsButton(onClick = navigator::apps, modifier = Modifier.heightIn(min = MyCarSize.TouchTarget), tone = GsTone.Tonal) {
                    Text(stringResource(R.string.car_map_car_apps))
                }
            }
        }
    }
}

/**
 * The map's page has no map to start and says so ([NoMapYet]): none on the phone, or only ones the
 * drive leaves be. Not while one is starting or has just failed: those have words of their own.
 */
internal fun noMapToStart(phase: CarAppConnection.Phase, hasNavApps: Boolean, hasMapToStart: Boolean): Boolean =
    phase == CarAppConnection.Phase.IDLE && (!hasNavApps || !hasMapToStart)

/** How long the page says "look at your phone" after the tap. */
private const val LOOK_AT_PHONE_MS = 8_000L

/** Under this much height the round sign goes: the words and the button come first. */
private val ROOM_FOR_SIGN = 340.dp

/** ...and under this much the way to the app grid too, which the dock has anyway. */
private val ROOM_FOR_GRID = 280.dp

/** Under this much width the title is a size smaller, so it stays on one line. */
private val ROOM_FOR_HEADLINE = 320.dp

/**
 * Under this much height the words are a size smaller and closer together. Measured with the app's
 * font in the nine languages, plain and pirate: beside the music at Extra large on an 800x480 screen
 * the words have 229 x 253 dp, and at the large size Greek, Russian and French needed up to 288
 * (the button came out cut); at this size the tallest needs 236. The page to itself there has 240.
 */
private val ROOM_FOR_LARGE_WORDS = 280.dp

/**
 * An app installed on the phone while the car has no map: the drive looks for its map again, as at
 * its start, and a map app that came (from myCar's own «Maps», or any other way) starts by itself.
 * Android tells of apps this one can see, and it sees the ones made for the car.
 */
@Composable
private fun MapAppWatch(frame: CarEnvironment.Frame) {
    val app = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(frame)
    DisposableEffect(app) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                MyCarLog.i("host: an app arrived on the phone with no map on the car's screen - looking for one again")
                scope.launch { CarServices.autostart(latest, withMedia = false) }
            }
        }
        val added = IntentFilter(Intent.ACTION_PACKAGE_ADDED).apply { addDataScheme("package") }
        val registered = runCatching { app.registerReceiver(receiver, added, Context.RECEIVER_NOT_EXPORTED) }.isSuccess
        onDispose { if (registered) runCatching { app.unregisterReceiver(receiver) } }
    }
}

/**
 * The car's screen asking the phone to show where a map comes from: myCar comes to the front on the
 * phone, on Home, with its «Maps» card scrolled into sight.
 *
 * Android lets an app in the background open a screen only with a reason, and the car's picture
 * isn't one (from Android 14 a window on a virtual display doesn't count as being in front:
 * WindowState.onSurfaceShownChanged). The reasons myCar can have: its accessibility service on, a
 * car allowed to connect by itself (a companion), or myCar being the last app in front - the usual
 * case, since the cable or "Connect" opened it. Otherwise nothing comes up, with no error to read:
 * so the car's words ask to unlock the phone and open myCar, which is right either way, and Home
 * shows the card as soon as it's opened.
 */
object MapsAsk {

    private val flow = MutableStateFlow(0)

    /** Counts the asks: the phone's screen goes to Home at each new one. */
    val asked: StateFlow<Int> = flow.asStateFlow()

    fun showOnPhone(context: Context) {
        flow.value++
        MyCarLog.i("host: the car's screen asked the phone to show how to get a map")
        val intent = Intent(context, MyCarActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        // On the phone's own screen, whichever screen the tap came from.
        val options = ActivityOptions.makeBasic().setLaunchDisplayId(Display.DEFAULT_DISPLAY)
        runCatching { context.applicationContext.startActivity(intent, options.toBundle()) }
            .onFailure { MyCarLog.w("host: could not open myCar on the phone: ${it.message}") }
    }
}
