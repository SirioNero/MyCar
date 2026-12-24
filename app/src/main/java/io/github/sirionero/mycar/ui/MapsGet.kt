package io.github.sirionero.mycar.ui

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.car.MapsAsk
import io.github.sirionero.mycar.setup.FirstSetup
import io.github.sirionero.mycar.setup.MapApps
import io.github.sirionero.mycar.setup.MapInstall
import io.github.sirionero.mycar.setup.SetupSteps
import io.github.sirionero.mycar.setup.SetupSteps.Id
import io.github.sirionero.mycar.setup.SetupSteps.Status

/*
 * «Maps» on the phone: a map app for the car, for a phone that has none. myCar has no map of its
 * own - the car shows another app's - so the setup list's step and Home's card offer to get Vela
 * Maps with one tap (setup/MapInstall). Both share one block: the tap, the download as it goes,
 * Android's installer, what went wrong.
 */

/** The map apps for the car as the phone has them now, read again when the screen comes back. */
internal class MapsOnPhone(
    /** The map apps myCar can start, by the names the phone gives them. */
    val names: List<String>,
    /** Vela Maps is here but can't see where the phone is until it's opened and asks. */
    val velaNeedsOpening: Boolean,
    /** ...and it came from myCar's own install, so Home says so once (MapInstall.hintDue). */
    val openHint: Boolean,
)

@Composable
internal fun rememberMapsOnPhone(): MapsOnPhone {
    val context = LocalContext.current
    fun read(): MapsOnPhone {
        val needsOpening = MapApps.velaNeedsOpening(context)
        return MapsOnPhone(MapApps.usable(context).map { MapApps.label(context, it) }, needsOpening, needsOpening && MapInstall.hintDue(context))
    }
    var now by remember { mutableStateOf(read()) }
    // Back from Android's installer, or from Vela itself: what's on the phone may have changed.
    LifecycleResumeEffect(Unit) {
        MapInstall.settle(context)
        now = read()
        onPauseOrDispose {}
    }
    return now
}

/** The step's words in the setup list, for how the map stands. */
@Composable
internal fun mapsStepBody(status: Status, maps: MapsOnPhone): String = when (status) {
    Status.DONE -> stringResource(R.string.maps_body_done, maps.names.joinToString(stringResource(R.string.common_list_separator)))
    Status.SKIPPED -> stringResource(R.string.maps_body_skipped)
    else -> stringResource(R.string.maps_body)
}

/** What the setup list's «Maps» card holds under its words. */
@Composable
internal fun ColumnScope.SetupMapsStep(status: Status, maps: MapsOnPhone, onNotNow: () -> Unit) {
    if (status == Status.DONE) {
        if (maps.velaNeedsOpening) OpenVelaOnce()
    } else {
        MapsGetBlock(onNotNow = onNotNow.takeIf { status == Status.TODO })
    }
}

/**
 * Getting Vela Maps, as it goes: the tap; the download, which can be stopped; Android's installer,
 * again if it was closed; what went wrong, with another try and the way by hand.
 */
@Composable
internal fun ColumnScope.MapsGetBlock(onNotNow: (() -> Unit)?) {
    val context = LocalContext.current
    val state by MapInstall.state.collectAsStateWithLifecycle()
    when (val s = state) {
        MapInstall.State.Idle -> {
            Button(onClick = { MapInstall.get(context) }) { Text(stringResource(R.string.maps_get)) }
            if (onNotNow != null) TextButton(onClick = onNotNow) { Text(stringResource(R.string.common_not_now)) }
        }
        MapInstall.State.Looking, is MapInstall.State.Downloading, MapInstall.State.Checking -> {
            val downloading = s as? MapInstall.State.Downloading
            Text(
                when {
                    downloading == null && s == MapInstall.State.Checking -> stringResource(R.string.maps_checking)
                    downloading == null -> stringResource(R.string.maps_looking)
                    downloading.total > 0 -> stringResource(
                        R.string.maps_downloading,
                        Formatter.formatShortFileSize(context, downloading.done),
                        Formatter.formatShortFileSize(context, downloading.total),
                    )
                    else -> stringResource(R.string.maps_downloading_unknown, Formatter.formatShortFileSize(context, downloading.done))
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            if (downloading != null && downloading.total > 0) {
                LinearProgressIndicator(
                    progress = { (downloading.done.toFloat() / downloading.total).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            // Read while waiting: what Android asks once the download is here.
            Text(stringResource(R.string.maps_next_android), style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = { MapInstall.cancel(context) }) { Text(stringResource(R.string.common_cancel)) }
        }
        is MapInstall.State.Ready -> {
            Text(stringResource(R.string.maps_ready), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.maps_next_android), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = { MapInstall.install(context) }) { Text(stringResource(R.string.maps_install)) }
            TextButton(onClick = { MapInstall.cancel(context) }) { Text(stringResource(R.string.common_not_now)) }
        }
        is MapInstall.State.Failed -> {
            Text(s.message, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Button(onClick = { MapInstall.get(context) }) { Text(stringResource(R.string.common_retry)) }
            TextButton(onClick = { MapInstall.openPage(context) }) { Text(stringResource(R.string.maps_page)) }
        }
    }
}

/** Vela Maps is on the phone but hasn't been told it may see where the phone is: it asks when opened. */
@Composable
private fun ColumnScope.OpenVelaOnce() {
    val context = LocalContext.current
    Text(stringResource(R.string.maps_open_once), style = MaterialTheme.typography.bodyMedium)
    Button(onClick = {
        MapInstall.hintSeen(context)
        MapApps.open(context, MapApps.VELA)
    }) { Text(stringResource(R.string.maps_open)) }
}

/**
 * On Home, with no map app for the car on the phone: what that means and the tap that gets one.
 * Not while something needed to connect is still missing (the setup list holds the same step, and
 * its own card leads there). "Not now" puts it away for good - except with a car connected, whose
 * map page is empty, or when the car's screen sent the driver here ("Show on the phone"). After
 * the install, once, the reminder to open Vela Maps so that it can ask for the location.
 */
@Composable
internal fun MapsCard(live: Boolean) {
    val context = LocalContext.current
    val steps = rememberSetupSteps()
    val maps = rememberMapsOnPhone()
    val state by MapInstall.state.collectAsStateWithLifecycle()
    // Put away with "Not now" until Home is opened again, or the car's screen asks for it (car/NoMap.kt).
    val asked by MapsAsk.asked.collectAsStateWithLifecycle()
    var putAway by remember(asked) { mutableStateOf(false) }
    // A car is connected with no map to show, or its screen sent the driver here: the card whatever else is left.
    val wanted = live || asked > 0
    if (!wanted && SetupSteps.leftToConnect(steps).isNotEmpty()) return
    val hasMap = maps.names.isNotEmpty()
    val status = steps.first { it.id == Id.MAPS }.status
    val openHint = hasMap && maps.openHint
    val offered = !hasMap && (status != Status.SKIPPED || wanted || state != MapInstall.State.Idle)
    if (putAway || (!offered && !openHint)) return
    Spacer(Modifier.height(16.dp))
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(painterResource(R.drawable.sym_map), contentDescription = null, modifier = Modifier.size(28.dp))
                Text(stringResource(R.string.maps_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            }
            if (openHint) {
                OpenVelaOnce()
                TextButton(onClick = {
                    MapInstall.hintSeen(context)
                    putAway = true
                }) { Text(stringResource(R.string.common_not_now)) }
            } else {
                Text(stringResource(R.string.maps_body), style = MaterialTheme.typography.bodyMedium)
                MapsGetBlock(
                    onNotNow = {
                        FirstSetup.skip(context, Id.MAPS)
                        putAway = true
                    },
                )
            }
        }
    }
}
