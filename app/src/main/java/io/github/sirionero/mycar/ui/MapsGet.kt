package io.github.sirionero.mycar.ui

import android.content.Context
import android.os.SystemClock
import android.text.format.Formatter
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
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
import kotlinx.coroutines.delay

/*
 * «Maps» on the phone: a map app for the car, for a phone that has none. myCar has no map of its
 * own - the car shows another app's - so the setup list's step and Home's card offer to get Vela
 * Maps with one tap (setup/MapInstall). Both share one block: the tap, the download as it goes,
 * Android's installer, what went wrong.
 *
 * The words are kept short (the aesthetics and UX review of the first version: a wall of text on
 * a phone 320 dp wide): two sentences say why and what; the facts, and what Android will ask,
 * are small lines under them, each only when it applies.
 */

/** The map apps for the car as the phone has them now, read again when the screen comes back. */
internal class MapsOnPhone(
    /** The map apps myCar can start, by the names the phone gives them. */
    val names: List<String>,
    /** Vela Maps is here but can't see where the phone is until it's opened and asks. */
    val velaNeedsOpening: Boolean,
    /** ...and it came from myCar's own install, so Home says so once (MapInstall.hintDue). */
    val openHint: Boolean,
    /** Google Maps or Waze is on the phone (MapApps.hasGoogleOnes): a line says why they don't count. */
    val googleOnes: Boolean,
    /** Android already lets myCar hand it apps to install (MapApps.mayInstall): no detour through Settings. */
    val mayInstall: Boolean,
)

@Composable
internal fun rememberMapsOnPhone(): MapsOnPhone {
    val context = LocalContext.current
    fun read(): MapsOnPhone {
        val needsOpening = MapApps.velaNeedsOpening(context)
        return MapsOnPhone(
            names = MapApps.usable(context).map { MapApps.label(context, it) },
            velaNeedsOpening = needsOpening,
            openHint = needsOpening && MapInstall.hintDue(context),
            googleOnes = MapApps.hasGoogleOnes(context),
            mayInstall = MapApps.mayInstall(context),
        )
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

/** The offer stands (or a try went wrong and stands again): nothing is under way, no file waits for Android. */
private val MapInstall.State.offering get() = this == MapInstall.State.Idle || this is MapInstall.State.Failed

/**
 * The step's words in the setup list, for how the map stands. None while the download is under way
 * or the file waits for Android's installer: the card then says only what is happening.
 */
@Composable
internal fun mapsStepBody(status: Status, maps: MapsOnPhone, install: MapInstall.State): String? = when {
    status == Status.DONE -> stringResource(R.string.maps_body_done, maps.names.joinToString(stringResource(R.string.common_list_separator)))
    !install.offering -> null
    status == Status.SKIPPED -> stringResource(R.string.maps_body_skipped, stringResource(R.string.maps_get))
    else -> stringResource(R.string.maps_body)
}

/**
 * What the setup list's «Maps» card holds under its words. [openInBar]: the list's big button is
 * the one that opens Vela Maps for its first time, so the card keeps to its tick.
 */
@Composable
internal fun ColumnScope.SetupMapsStep(status: Status, maps: MapsOnPhone, openInBar: Boolean, onNotNow: () -> Unit) {
    if (status == Status.DONE) {
        if (maps.velaNeedsOpening && !openInBar) OpenVelaOnce()
    } else {
        // Passed over already: the words above are the short ones, and there's nothing more to pass over.
        val toDo = status == Status.TODO
        MapsGetBlock(
            maps,
            onNotNow = onNotNow.takeIf { toDo },
            facts = if (toDo) stringResource(R.string.maps_facts, MapInstall.ABOUT_MB) else null,
            stacked = true,
        )
    }
}

/** A line of the second rank: what the download is, what Android asks next. */
@Composable
private fun Small(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = LocalContentColor.current.copy(alpha = 0.75f))
}

/** A size as the phone writes it, in one piece: "25 MB" used to break after its number at the end of a line. */
private fun size(context: Context, bytes: Long) = Formatter.formatShortFileSize(context, bytes).replace(' ', '\u00A0')

/** The screen stays on while this is composed: a download behind a dark screen is one Android puts to sleep. */
@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        val before = view.keepScreenOn
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = before }
    }
}

/**
 * Getting Vela Maps, as it goes: the tap; the download, which can be stopped; Android's installer,
 * again if it was closed; what went wrong, with another try and the way by hand.
 *
 * [onNotNow] passes the offer over (null where it already was: the second button only stops what
 * is under way). [facts]: with the tap, what the download is, in the words of where it's shown.
 * [stacked]: the buttons one under the other, as in the setup list's narrow column; side by side
 * on Home, like the cards next to it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.MapsGetBlock(maps: MapsOnPhone, onNotNow: (() -> Unit)?, facts: String?, stacked: Boolean) {
    val context = LocalContext.current
    val state by MapInstall.state.collectAsStateWithLifecycle()
    // Stops what is under way and, where there's an offer to pass over, passes it over: one tap for both.
    val away = {
        MapInstall.cancel(context)
        onNotNow?.invoke()
        Unit
    }
    val awayLabel = stringResource(if (onNotNow != null) R.string.common_not_now else R.string.common_cancel)

    @Composable
    fun Buttons(content: @Composable () -> Unit) {
        if (stacked) content() else FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) { content() }
    }

    when (val s = state) {
        MapInstall.State.Idle -> {
            if (facts != null) {
                Small(facts)
                if (maps.googleOnes) Small(stringResource(R.string.maps_other_apps))
            }
            Buttons {
                Button(onClick = { MapInstall.get(context) }) { Text(stringResource(R.string.maps_get)) }
                if (onNotNow != null) TextButton(onClick = onNotNow) { Text(stringResource(R.string.common_not_now)) }
            }
        }
        MapInstall.State.Looking, is MapInstall.State.Downloading, MapInstall.State.Checking -> {
            KeepScreenOn()
            val downloading = s as? MapInstall.State.Downloading
            Text(
                when {
                    downloading == null && s == MapInstall.State.Checking -> stringResource(R.string.maps_checking)
                    downloading == null -> stringResource(R.string.maps_looking)
                    downloading.total > 0 -> stringResource(
                        R.string.maps_downloading,
                        size(context, downloading.done),
                        size(context, downloading.total),
                    )
                    else -> stringResource(R.string.maps_downloading_unknown, size(context, downloading.done))
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            // The track named: left to itself it takes the colour of Home's card, and the bar grows into nothing.
            val bar = MaterialTheme.colorScheme.primary
            val track = LocalContentColor.current.copy(alpha = 0.16f)
            if (downloading != null && downloading.total > 0) {
                LinearProgressIndicator(
                    progress = { (downloading.done.toFloat() / downloading.total).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = bar,
                    trackColor = track,
                )
            } else {
                LinearProgressIndicator(Modifier.fillMaxWidth(), color = bar, trackColor = track)
            }
            Small(stringResource(R.string.maps_keep_open))
            // Read while waiting: Android's installer comes by itself, and the first time with a detour.
            if (!maps.mayInstall) Small(stringResource(R.string.maps_next_allow))
            TextButton(onClick = { MapInstall.cancel(context) }) { Text(stringResource(R.string.common_cancel)) }
        }
        is MapInstall.State.Ready -> {
            Text(stringResource(R.string.maps_ready), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Small(stringResource(R.string.maps_next_android))
            if (!maps.mayInstall) Small(stringResource(R.string.maps_next_allow))
            Buttons {
                Button(onClick = { MapInstall.install(context) }) { Text(stringResource(R.string.maps_install)) }
                TextButton(onClick = away) { Text(awayLabel) }
            }
        }
        is MapInstall.State.Failed -> {
            // A mark, not a red card: nothing of myCar's is broken.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                Text(s.message, style = MaterialTheme.typography.bodyMedium)
            }
            Buttons {
                Button(onClick = { MapInstall.get(context) }) { Text(stringResource(R.string.common_retry)) }
                if (s.page) TextButton(onClick = { MapInstall.openPage(context) }) { Text(stringResource(R.string.maps_page)) }
                // Where there's no offer to pass over, nothing is under way either: it only puts the message away.
                TextButton(onClick = away) {
                    Text(stringResource(if (onNotNow != null) R.string.common_not_now else R.string.common_close))
                }
            }
        }
    }
}

/** Vela Maps is on the phone but hasn't been told it may see where the phone is: it asks when opened. */
@Composable
private fun ColumnScope.OpenVelaOnce(second: (@Composable () -> Unit)? = null) {
    val context = LocalContext.current
    Text(stringResource(R.string.maps_open_once), style = MaterialTheme.typography.bodyMedium)
    val open: @Composable () -> Unit = {
        Button(onClick = { openVelaMaps(context) }) { Text(stringResource(R.string.maps_open)) }
    }
    if (second == null) open() else OpenAndSecond(open, second)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OpenAndSecond(first: @Composable () -> Unit, second: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
        first()
        second()
    }
}

/** Opens Vela Maps, which asks for the location itself; the reminder to do so has done its work. */
internal fun openVelaMaps(context: Context) {
    MapInstall.hintSeen(context)
    MapApps.open(context, MapApps.VELA)
}

/**
 * Home's «Maps» card asked into sight, once: on a small phone it sits under the fold, and only its
 * top edge shows above Home's foot. Asked for when the setup list is left with the map still to
 * get, and for the reminder to open Vela Maps - not at each opening of myCar, which would push the
 * car's state out of sight. An ask is good for a moment: it isn't kept for a Home opened later.
 * Main thread.
 */
internal object MapsCardSight {
    private const val GOOD_FOR_MS = 3_000L
    private var wantedAt = 0L
    private var reminded = false

    fun want() {
        wantedAt = SystemClock.uptimeMillis()
    }

    /** An ask of a moment ago, taken: it counts once. */
    fun take(): Boolean {
        val due = wantedAt != 0L && SystemClock.uptimeMillis() - wantedAt < GOOD_FOR_MS
        wantedAt = 0L
        return due
    }

    /** The reminder to open Vela Maps hasn't been brought into sight yet since myCar started. */
    fun takeReminder(): Boolean = !reminded.also { reminded = true }
}

/** Home has just come to the front when the car's screen asks: the card is laid out by then. */
private const val INTO_SIGHT_AFTER_MS = 400L

/** The last ask of the car's screen (MapsAsk.asked) the card was scrolled into sight for: once each. Main thread. */
private var broughtIntoSight = 0

/**
 * On Home, with no map app for the car on the phone: what that means and the tap that gets one.
 * Not while something needed to connect is still missing (the setup list holds the same step, and
 * its own card leads there). "Not now" puts it away for good - except with a car connected, whose
 * map page is empty, or when the car's screen sent the driver here ("Show on the phone"). After
 * the install, once, the reminder to open Vela Maps so that it can ask for the location.
 */
@OptIn(ExperimentalFoundationApi::class)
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
    // Sent here from the car's screen, or straight from the setup list, or with the reminder to
    // show: the card comes into sight by itself, under whatever Home shows first (MapsCardSight).
    val requester = remember { BringIntoViewRequester() }
    var intoSight by remember { mutableStateOf(false) }
    LaunchedEffect(asked, openHint) {
        if (MapsCardSight.take() || (openHint && MapsCardSight.takeReminder())) intoSight = true
        if (asked > broughtIntoSight || intoSight) {
            delay(INTO_SIGHT_AFTER_MS)
            requester.bringIntoView()
            broughtIntoSight = asked
            intoSight = false
        }
    }
    // What the tap led to is shown whole: on a small phone the words of an error, or of the file
    // being ready, pushed the buttons that answer them under the fold. Only when it turns so with
    // the card on screen: Home opened later doesn't jump to it.
    val toAnswer = state is MapInstall.State.Failed || state is MapInstall.State.Ready
    var answerSeen by remember { mutableStateOf(toAnswer) }
    LaunchedEffect(toAnswer) {
        if (toAnswer && !answerSeen) {
            delay(INTO_SIGHT_AFTER_MS)
            requester.bringIntoView()
        }
        answerSeen = toAnswer
    }
    Spacer(Modifier.height(16.dp))
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.bringIntoViewRequester(requester),
    ) {
        Column(
            // The card grows and shrinks with what it holds (the tap, the download, what went wrong) without a jump.
            // Less under it than round it: its last row is buttons, which bring their own air.
            Modifier.fillMaxWidth().animateContentSize(tween(220)).padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // The same sign as on the car's own page with no map: the thread between the two screens.
                Box(
                    Modifier.size(40.dp).background(LocalContentColor.current.copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.sym_map), contentDescription = null, modifier = Modifier.size(24.dp))
                }
                Text(stringResource(R.string.maps_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            }
            if (openHint) {
                OpenVelaOnce {
                    TextButton(onClick = {
                        MapInstall.hintSeen(context)
                        putAway = true
                    }) { Text(stringResource(R.string.common_not_now)) }
                }
            } else {
                // Shorter than the setup list's words: Home has the car's state above and the rest below.
                // Only with the offer: once it's under way the card says what is happening, nothing else.
                if (state.offering) Text(stringResource(R.string.maps_body_home), style = MaterialTheme.typography.bodyMedium)
                MapsGetBlock(
                    maps,
                    onNotNow = {
                        FirstSetup.skip(context, Id.MAPS)
                        putAway = true
                    },
                    facts = stringResource(R.string.maps_facts, MapInstall.ABOUT_MB),
                    stacked = false,
                )
            }
        }
    }
}
