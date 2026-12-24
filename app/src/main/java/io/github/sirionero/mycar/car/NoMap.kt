package io.github.sirionero.mycar.car

import android.app.ActivityOptions
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.view.Display
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.sirionero.mycar.MyCarActivity
import io.github.sirionero.mycar.MyCarLog
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.car.design.MyCarSpace
import io.github.sirionero.mycar.car.theme.GsButton
import io.github.sirionero.mycar.car.theme.GsTone
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Home's map page with no map to start. myCar has no map of its own: the car's map is another
 * app's, and this phone has none myCar can start. It says so, and where one comes from: myCar on
 * the phone gets Vela Maps with a tap (setup/MapInstall). For as long as it shows it watches the
 * phone for a map app arriving, and starts it: nobody has to connect the car again.
 *
 * [someToChoose]: apps for navigation are on the phone, only none myCar starts by itself (known not
 * to work with it, or they turned it down): the grid is still worth a look.
 */
@Composable
internal fun NoMapYet(frame: CarEnvironment.Frame, someToChoose: Boolean) {
    val context = LocalContext.current
    val navigator = LocalCarNavigator.current
    MapAppWatch(frame)
    Column(
        verticalArrangement = Arrangement.spacedBy(MyCarSpace.M),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painterResource(R.drawable.sym_map),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(56.dp),
        )
        Text(
            stringResource(R.string.car_map_none_installed),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.car_map_none_installed_detail),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 560.dp),
        )
        GsButton(onClick = { MapsAsk.showOnPhone(context) }, tone = GsTone.Tonal) {
            Text(stringResource(R.string.car_map_show_on_phone))
        }
        if (someToChoose) GsButton(onClick = navigator::apps, tone = GsTone.Tonal) { Text(stringResource(R.string.car_map_car_apps)) }
    }
}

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
 * phone, on Home, with its «Maps» card. Seen at once on a phone that's unlocked, after the unlock
 * on one that isn't.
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
