package io.github.sirionero.mycar.ui

import android.content.Intent
import android.net.Uri
import android.net.ConnectivityManager
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.sirionero.mycar.BuildConfig
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.SessionStatus
import io.github.sirionero.mycar.car.BluetoothAudioCheck
import io.github.sirionero.mycar.car.CarSettings
import io.github.sirionero.mycar.car.PlaceForCar
import io.github.sirionero.mycar.places.Place
import io.github.sirionero.mycar.places.WaitingPlace
import io.github.sirionero.mycar.places.RecentPlaces
import io.github.sirionero.mycar.places.PlaceZone
import io.github.sirionero.mycar.places.NearbyChoice
import io.github.sirionero.mycar.places.PlaceNearby
import io.github.sirionero.mycar.speech.SpeechModels
import io.github.sirionero.mycar.stats.WorkedPrompt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * The phone's Home: a map behind everything, a bar at the top to look a place up and pick it, and
 * at the bottom, where a thumb reaches, the console that says whether the car is connected
 * ([HomeConsole]). In between, over the map, only what matters now: what was found, the place
 * picked, or the cards of the moment (a map app to get, an update, a setup left half way).
 *
 * The place picked waits in the bar until a car connects, and its map app then opens on it
 * ([WaitingPlace], [PlaceForCar]). The map here is to see and pick a place, never to guide.
 *
 * With the map turned off in Settings, or on a phone that can't draw it, the Home is the same on
 * the theme's plain ground: the search needs no map.
 */
@Composable
fun HomeScreen(
    onOpenSettings: () -> Unit,
    onOpenWhatsNew: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenUsageNotes: () -> Unit,
    onOpenCertificate: () -> Unit,
    onOpenSetup: () -> Unit,
    onDisconnect: () -> Unit,
) {
    val status by SessionStatus.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val workedCar by remember { WorkedPrompt.pending(context) }.collectAsStateWithLifecycle()
    val live = status.phase == SessionStatus.Phase.CONNECTING ||
        status.phase == SessionStatus.Phase.PROJECTING
    val celebrate by WorkedPrompt.celebrate.collectAsStateWithLifecycle()

    val mapWanted by remember { HomeMapSetting.wanted(context) }.collectAsStateWithLifecycle()
    val canDraw = remember { HomeMapSetting.canDraw(context) }
    // Left off for having taken myCar down twice as it started: the Home says so, and how to try again.
    val leftOff by remember { HomeMapGuard.leftOff(context) }.collectAsStateWithLifecycle()
    val mapOn = mapWanted && canDraw && !leftOff
    val map = remember { HomeMapState() }
    val search = remember { HomeSearchState() }
    val dark = phoneDark()
    val look = remember(dark, scheme.background) {
        HomeMapLook(dark, scheme.background.toArgb(), HERE_COLOR.toArgb(), PIN_COLOR.toArgb())
    }

    // The place that waits for the drive, and the map app it will open in.
    remember { WaitingPlace.load(context) }
    val waiting by WaitingPlace.place.collectAsStateWithLifecycle()
    val sent by PlaceForCar.sent.collectAsStateWithLifecycle()
    var mapApp by remember { mutableStateOf<String?>(null) }
    LifecycleResumeEffect(Unit) {
        // Read again each time the Home comes back: a map app may have been installed meanwhile.
        val reading = scope.launch { mapApp = PlaceForCar.mapApp(context.applicationContext)?.label }
        onPauseOrDispose { reading.cancel() }
    }
    // The pin is on the place looked at; with none, on the one that waits.
    LaunchedEffect(search.chosen, waiting) { map.pin = search.chosen ?: waiting }

    // Where the phone is: only if myCar already may know, and only while the Home is in view.
    var mayKnow by remember { mutableStateOf(HomePosition.allowed(context)) }
    val owner = LocalLifecycleOwner.current
    // What the "where am I" button couldn't do, said under the bar rather than nothing happening.
    var positionNote by remember { mutableStateOf(PositionNote.NONE) }
    LifecycleResumeEffect(Unit) {
        mayKnow = HomePosition.allowed(context)
        // Allowed in Android's settings meanwhile: the note about the permission goes.
        if (mayKnow && positionNote == PositionNote.DENIED) positionNote = PositionNote.NONE
        onPauseOrDispose { }
    }
    LaunchedEffect(mayKnow, owner) {
        if (!mayKnow) return@LaunchedEffect
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            HomePosition.last(context)?.let { map.here = HomeMapState.Here(it.latitude, it.longitude) }
            HomePosition.updates(context).collect { map.here = HomeMapState.Here(it.latitude, it.longitude) }
        }
    }
    var goHere by remember { mutableStateOf(false) }
    val askPosition = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        mayKnow = HomePosition.allowed(context)
        goHere = mayKnow
        // A no, or Android no longer asking: the way back is the app's own settings.
        positionNote = if (mayKnow) PositionNote.NONE else PositionNote.DENIED
    }
    // Asked for at the button: the map goes there as soon as the phone says where it is.
    LaunchedEffect(goHere, map.here) {
        val here = map.here
        if (!goHere) return@LaunchedEffect
        if (here != null) {
            goHere = false
            positionNote = PositionNote.NONE
            map.show(here.lat, here.lng, HomeMapState.HERE_ZOOM)
        } else {
            // Location turned off on the phone, or no fix indoors: said after a while, and the
            // map still goes there if the phone finds out.
            delay(POSITION_WAIT_MS)
            positionNote = PositionNote.UNKNOWN
        }
    }

    // What a search may say of where the map is: the middle of what it shows, rounded, and only
    // with the map on and close enough to be about somewhere. Whether it goes is the driver's choice.
    val nearby by remember { PlaceNearby.choice(context) }.collectAsStateWithLifecycle()
    fun zone(): PlaceZone? = if (mapOn) map.centre?.let { PlaceZone.of(it.lat, it.lng, it.zoom) } else null
    // Whether there is one, for the line under the bar to say so before the press; it changes only
    // when the answer does, not at every rest of the map.
    val hasZone by remember(mapOn) { derivedStateOf { zone() != null } }
    // The places sent on their way lately: the search offers them again.
    val recent by remember { RecentPlaces.load(context); RecentPlaces.places }.collectAsStateWithLifecycle()

    // Back closes what the search opened, a step at a time, before it leaves myCar.
    BackHandler(enabled = search.open || search.chosen != null) {
        if (search.chosen != null) search.chosen = null else search.close()
    }

    var barBottom by remember { mutableIntStateOf(0) }
    var cardBottom by remember { mutableIntStateOf(0) }
    var consoleHeight by remember { mutableIntStateOf(0) }
    var cardsBottom by remember { mutableIntStateOf(0) }
    // With the keyboard up for a search the console goes: the screen is for what is being looked up.
    // And while the Home asks whether the area the map shows may go with the words: on a small
    // phone the question and its two answers need the room (the second answer stood below the edge).
    val keyboard = WindowInsets.ime.getBottom(density)
    val typing = search.open && keyboard > 0
    val asking = search.open && search.askingNear
    val consoleGone = typing || asking
    val consoleNow = if (consoleGone) 0 else consoleHeight
    // With the console gone it is the Home that keeps clear of the bar at the bottom of the screen.
    val navigationBar = WindowInsets.navigationBars.getBottom(density)
    // While a place is looked up or shown the console is without its doors: the map has the room.
    val finding = search.open || search.chosen != null
    // The line that says whose map it is: nothing goes over it, and the camera aims above it.
    var creditHeight by remember { mutableIntStateOf(0) }
    val creditRoom = if (mapOn) with(density) { creditHeight.toDp() } + 6.dp else 0.dp
    // How far the keyboard stands above the console, or above the screen's bottom with the console gone.
    val under = with(density) { (maxOf(keyboard, if (consoleGone) navigationBar else 0) - consoleNow).coerceAtLeast(0).toDp() }
    val edge = with(density) { 8.dp.roundToPx() }
    val pinTall = with(density) { 50.dp.roundToPx() }
    LaunchedEffect(barBottom, cardBottom, cardsBottom, finding, consoleNow, keyboard, creditHeight, mapOn, search.chosen, asking) {
        // The pin stands above its place: room for it under the bar, under the card of the place
        // picked, or under the cards of the moment. Below, the whole console counts, the round
        // button's upper half too (a place in the middle of the screen would sit behind it), or
        // the keyboard when it stands taller.
        val top = when {
            search.chosen != null -> maxOf(barBottom, cardBottom)
            !finding -> maxOf(barBottom, cardsBottom)
            else -> barBottom
        }
        map.coveredTop = top + edge + pinTall
        // While the question is up the map stays aimed as with the console there: it comes back with the answer.
        map.coveredBottom = maxOf(if (asking) consoleHeight else consoleNow, keyboard) + (if (mapOn) creditHeight else 0) + edge
    }
    // "Take me here" takes the card away: the place comes to the middle of the map that is left.
    // Not as the Home opens: the map is already where it was left.
    var waitingShown by remember { mutableStateOf(waiting) }
    LaunchedEffect(waiting) {
        if (waiting == waitingShown) return@LaunchedEffect
        waitingShown = waiting
        val place = waiting ?: return@LaunchedEffect
        withFrameNanos { }
        withFrameNanos { }
        map.show(place.lat, place.lng)
    }
    // The place picked comes to the middle of what its card and the console leave of the map:
    // two frames on, when the card has its size.
    LaunchedEffect(search.chosen) {
        val place = search.chosen ?: return@LaunchedEffect
        withFrameNanos { }
        withFrameNanos { }
        map.show(place.lat, place.lng)
    }

    var credits by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(scheme.background)) {
        if (mapOn) {
            HomeMap(map, look, Modifier.fillMaxSize())
            // The status bar and the search bar stay readable over any map.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 110.dp)
                    .background(Brush.verticalGradient(listOf(scheme.background.copy(alpha = 0.82f), scheme.background.copy(alpha = 0f)))),
            )
        }
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            if (BuildConfig.DEBUG) DebugBuildBanner()
            HomeSearchBar(
                state = search,
                waiting = waiting,
                waitingFor = mapApp,
                onRemoveWaiting = { WaitingPlace.clear(context) },
                onSearch = { search.chosen = null; search.search(scope, context, zone()) },
                modifier = Modifier
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp)
                    .onGloballyPositioned { barBottom = it.boundsInRoot().bottom.roundToInt() },
                connected = status.phase == SessionStatus.Phase.PROJECTING,
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (mapOn) {
                    // Whose map it is, in the style's own words and always in sight; a tap says the
                    // rest. A thin line to look at, 48 dp to touch.
                    Box(
                        Modifier
                            .align(Alignment.BottomStart)
                            // Above the keyboard too, when it stands taller than the console.
                            .padding(start = 10.dp, end = 72.dp, bottom = under)
                            .heightIn(min = 48.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClickLabel = stringResource(R.string.home_map_credits_title),
                            ) { credits = true },
                        contentAlignment = Alignment.BottomStart,
                    ) {
                        Text(
                            map.credit,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.1.sp),
                            color = scheme.onBackground.copy(alpha = 0.85f),
                            maxLines = 2,
                            modifier = Modifier
                                .padding(bottom = 2.dp)
                                .onSizeChanged { creditHeight = it.height }
                                .clip(RoundedCornerShape(8.dp))
                                // Nearly solid: with a thin veil the map's street names ran through the words.
                                .background((if (dark) Color(0xFF15171C) else Color.White).copy(alpha = 0.9f))
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }
                } else if (status.phase == SessionStatus.Phase.IDLE && !search.open && search.chosen == null) {
                    // With no map there is room to say how a car connects: the cable isn't named anywhere else here.
                    Text(
                        status.detail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(start = 32.dp, end = 32.dp, bottom = 20.dp),
                    )
                }
                val chosen = search.chosen
                when {
                    chosen != null -> HomePlaceCard(
                        place = chosen,
                        here = map.here,
                        mapApp = mapApp,
                        goesNow = status.phase == SessionStatus.Phase.PROJECTING,
                        onGo = {
                            WaitingPlace.keep(context, chosen)
                            RecentPlaces.add(context, chosen)
                            search.close()
                        },
                        onClose = { search.chosen = null },
                        modifier = Modifier
                            .padding(start = 16.dp, end = 16.dp, top = 8.dp)
                            .onGloballyPositioned { cardBottom = it.boundsInRoot().bottom.roundToInt() },
                    )
                    search.open -> {
                        // The keyboard covers the console and then some: what was found ends above it.
                        HomeSearchPanel(
                            state = search,
                            here = map.here,
                            recent = recent,
                            near = nearby == NearbyChoice.NEAR && hasZone,
                            onChoose = { search.chosen = it },
                            onSearch = { search.search(scope, context, zone()) },
                            onNear = { search.answerNear(scope, context, it, zone()) },
                            onClearRecent = { RecentPlaces.clear(context) },
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = under + creditRoom + 8.dp),
                        )
                    }
                    else -> BoxWithConstraints(Modifier.fillMaxSize()) {
                        // What matters now, over the map: never over all of it on a tall phone; on
                        // a small one as much as a card with its buttons needs, short of the line
                        // that says whose map it is.
                        val most = maxOf(maxHeight * 0.62f, minOf(maxHeight - creditRoom - 4.dp, 264.dp))
                        val scroll = rememberScrollState()
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(max = most)
                                .onGloballyPositioned { cardsBottom = it.boundsInRoot().bottom.roundToInt() }
                                .verticalScroll(scroll)
                                .padding(horizontal = 16.dp),
                        ) {
                            HomeNotes(map, mapOn, sent, positionNote, leftOff = leftOff && mapWanted && canDraw)
                            if (HomePreview.cards) HomeCards(live, workedCar, onOpenHelp, onOpenCertificate, onOpenSetup, onOpenUsageNotes)
                        }
                        // More below: the cards fade at the edge, rather than end in a clean cut.
                        if (scroll.canScrollForward) {
                            Box(
                                Modifier
                                    .padding(top = (most - 24.dp).coerceAtLeast(0.dp))
                                    .fillMaxWidth()
                                    .height(24.dp)
                                    .background(Brush.verticalGradient(listOf(scheme.background.copy(alpha = 0f), scheme.background.copy(alpha = 0.85f)))),
                            )
                        }
                    }
                }
            }
            // Gone while the keyboard is up: its round button stood out over the keys, saying nothing there.
            // And while the question about searching nearby is up.
            if (!consoleGone) HomeConsole(
                status = status,
                onOpenWhatsNew = onOpenWhatsNew,
                onOpenHelp = onOpenHelp,
                onOpenSettings = onOpenSettings,
                onDisconnect = onDisconnect,
                modifier = Modifier.onGloballyPositioned { consoleHeight = it.size.height },
                doors = !finding,
            ) {
                if (mapOn) {
                    val whereAmI = stringResource(R.string.home_map_where_am_i)
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(end = 16.dp)
                            .size(48.dp)
                            .shadow(8.dp, CircleShape)
                            .clip(CircleShape)
                            .background(homeRaised())
                            .border(1.dp, homeHairline(), CircleShape)
                            .clickable(role = Role.Button) {
                                val here = map.here
                                when {
                                    !mayKnow -> askPosition.launch(HomePosition.permissions)
                                    here != null -> map.show(here.lat, here.lng, HomeMapState.HERE_ZOOM)
                                    else -> goHere = true
                                }
                            }
                            .semantics { contentDescription = whereAmI },
                        contentAlignment = Alignment.Center,
                    ) { LocateIcon(scheme.primary) }
                }
            }
        }
        // Sharing just went on from the "it worked" ask: a little thanks.
        if (celebrate) ConfettiFall(onDone = WorkedPrompt::celebrated)
        // The usage notes ask comes first; the donation ask waits until that's answered.
        if (workedCar == null) DonateDialog(live)
    }
    if (credits) {
        AlertDialog(
            onDismissRequest = { credits = false },
            title = { Text(stringResource(R.string.home_map_credits_title)) },
            text = { Text(stringResource(R.string.home_map_credits_text)) },
            confirmButton = { TextButton(onClick = { credits = false }) { Text(stringResource(R.string.common_ok)) } },
        )
    }
}

/**
 * The cards of the moment, as they come: what stands in the way of a connection first, then what
 * the drive under way is missing, then the rest.
 */
@Composable
private fun HomeCards(
    live: Boolean,
    workedCar: String?,
    onOpenHelp: () -> Unit,
    onOpenCertificate: () -> Unit,
    onOpenSetup: () -> Unit,
    onOpenUsageNotes: () -> Unit,
) {
    if (!live) CertNoticeCard(onOpenHelp = onOpenHelp, onOpenSettings = onOpenCertificate)
    if (!live) SetupLeftCard(onOpenSetup)
    // Composed during a drive too: a car that came on this cable keeps it away until unplugged.
    // Above «Maps»: a phone that charges with no car answering is the moment someone needs help.
    ChargingNoCarCard()
    // With a car connected too: its map page is empty, and sends the driver here.
    MapsCard(live)
    if (live) BluetoothMissingCard()
    if (live) AudioDeniedCard()
    GameOnCarCard()
    PhoneAddressCard()
    VoiceDownloadCard()
    // The first drive that worked asks once to share it, right under the result.
    val car = workedCar
    if (car != null && !live) {
        Spacer(Modifier.height(16.dp))
        WorkedCard(car, onSeeWhatsSent = onOpenUsageNotes)
    }
    Spacer(Modifier.height(16.dp))
    UpdateCard()
}

/** The pin's red, the same on every map and theme: it has to stand out from all of them. */
private val PIN_COLOR = Color(0xFFFF5A4E)

/** The blue of where the phone is: fixed too, or a theme's own accent could make it a second pin. */
private val HERE_COLOR = Color(0xFF3D8BFF)

/** What the "where am I" button has to say when it can't show it. */
private enum class PositionNote { NONE, DENIED, UNKNOWN }

/** How long the button waits for the phone to say where it is before saying it doesn't know. */
private const val POSITION_WAIT_MS = 10_000L

/** A word under the bar: the place just went to the car's map app, or the map has nothing to show. */
@Composable
private fun HomeNotes(map: HomeMapState, mapOn: Boolean, sent: PlaceForCar.Sent?, position: PositionNote, leftOff: Boolean) {
    val context = LocalContext.current
    if (leftOff) {
        Spacer(Modifier.height(10.dp))
        HomeMapNote(stringResource(R.string.home_map_left_off), action = stringResource(R.string.common_retry)) {
            HomeMapGuard.tryAgain(context)
        }
    }
    when (position) {
        PositionNote.NONE -> Unit
        PositionNote.DENIED -> {
            Spacer(Modifier.height(10.dp))
            HomeMapNote(stringResource(R.string.home_position_denied), action = stringResource(R.string.common_open_settings)) {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
                }
            }
        }
        PositionNote.UNKNOWN -> {
            Spacer(Modifier.height(10.dp))
            HomeMapNote(stringResource(R.string.home_position_unknown))
        }
    }
    if (sent != null) {
        // Said for a few seconds, and only when it has just happened: not hours later, at the next look.
        val fresh = remember(sent) { SystemClock.elapsedRealtime() - sent.at < SENT_FRESH_MS }
        LaunchedEffect(sent) {
            if (fresh) delay(SENT_SHOWN_MS)
            PlaceForCar.sentSeen(sent)
        }
        if (fresh) {
            Spacer(Modifier.height(10.dp))
            HomeMapNote(
                if (sent.app.isEmpty()) stringResource(R.string.home_place_sent, sent.place.name)
                else stringResource(R.string.home_place_sent_in, sent.place.name, sent.app),
                strong = true,
            )
        }
    }
    if (mapOn && map.failed) {
        val online = remember(map.failed) { context.getSystemService(ConnectivityManager::class.java)?.activeNetwork != null }
        Spacer(Modifier.height(10.dp))
        HomeMapNote(stringResource(if (online) R.string.home_map_not_loading else R.string.home_map_offline))
    }
}

private const val SENT_FRESH_MS = 60_000L
private const val SENT_SHOWN_MS = 8_000L

/** "Where am I": a ring round a dot, with four marks. */
@Composable
private fun LocateIcon(color: Color) {
    Canvas(Modifier.size(24.dp)) {
        val u = size.minDimension / 24f
        val middle = Offset(size.width / 2, size.height / 2)
        drawCircle(color, 6.2f * u, middle, style = Stroke(2f * u))
        drawCircle(color, 2.5f * u, middle)
        for ((dx, dy) in listOf(0f to -1f, 0f to 1f, -1f to 0f, 1f to 0f)) {
            drawLine(
                color,
                Offset(middle.x + dx * 6.2f * u, middle.y + dy * 6.2f * u),
                Offset(middle.x + dx * 9.6f * u, middle.y + dy * 9.6f * u),
                strokeWidth = 2f * u, cap = StrokeCap.Round,
            )
        }
    }
}

/** The phone isn't connected to the car for calls, or for music with Bluetooth audio. See [BluetoothAudioCheck]. */
@Composable
private fun BluetoothMissingCard() {
    val missing by BluetoothAudioCheck.missing.collectAsStateWithLifecycle()
    val usb by CarSettings.pipeAudio.collectAsStateWithLifecycle()
    val warn by CarSettings.bluetoothWarning.collectAsStateWithLifecycle()
    if (!missing || !warn) return
    val context = LocalContext.current
    // Yellow, not the theme's error red: music is missing, but nothing is broken. Material has no
    // warning colour, so these are fixed amber tones for light and dark.
    val dark = phoneDark()
    val container = if (dark) Color(0xFF4A3B00) else Color(0xFFFFE08A)
    val content = if (dark) Color(0xFFFFE08A) else Color(0xFF3A2E00)
    Spacer(Modifier.height(16.dp))
    Surface(color = container, contentColor = content, shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.home_bluetooth_missing_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(
                stringResource(if (usb) R.string.home_bluetooth_missing_calls else R.string.home_bluetooth_missing_calls_music),
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = content, contentColor = container),
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                },
                modifier = Modifier.padding(top = 4.dp),
            ) { Text(stringResource(R.string.home_bluetooth_settings)) }
        }
    }
}

/** While the voice models download, how far along they are; nothing otherwise. */
@Composable
private fun VoiceDownloadCard() {
    val progress by SpeechModels.progress.collectAsStateWithLifecycle()
    val percent = progress ?: return
    Spacer(Modifier.height(16.dp))
    SettingsCard {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.home_voice_downloading, percent), style = MaterialTheme.typography.bodyLarge)
            LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth())
        }
    }
}
