package io.github.sirionero.mycar.ui

import android.content.Context
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.height
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.car.CarSettings
import io.github.sirionero.mycar.car.DistanceUnit
import io.github.sirionero.mycar.car.UnitSystem
import io.github.sirionero.mycar.places.Place
import io.github.sirionero.mycar.places.PlaceSearch
import io.github.sirionero.mycar.places.PlaceZone
import io.github.sirionero.mycar.places.NearbyChoice
import io.github.sirionero.mycar.places.NearbyRule
import io.github.sirionero.mycar.places.PlaceNearby
import io.github.sirionero.mycar.places.PlaceService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The search at the top of the phone's Home: the bar, what was found under it, and the card of the
 * place picked, with "Take me here".
 *
 * One question goes to the search service at each press of Search, never while typing
 * ([PlaceSearch]). The bar says where the words go before the first press.
 */
@Stable
internal class HomeSearchState {
    /** The bar is a field to type in, with what was found under it. */
    var open: Boolean by mutableStateOf(false)
    var words: String by mutableStateOf("")

    /** A question is with the service. */
    var finding: Boolean by mutableStateOf(false)
        private set

    /** The answer to the last question; null before the first, and once the words change. */
    var answer: PlaceSearch.Answer? by mutableStateOf(null)
        private set

    /** The place looked at: its card shows, and the map's pin is on it. */
    var chosen: Place? by mutableStateOf(null)

    /**
     * The first search with a zone to send: the Home asks whether it may go with the words
     * ([PlaceNearby]). Nothing has been sent yet; the search goes on from the answer.
     */
    var askingNear: Boolean by mutableStateOf(false)
        private set

    private var asking: Job? = null
    private var askedAt = 0L

    fun typed(text: String) {
        words = text.take(PlaceSearch.MAX_WORDS)
        // What was found belongs to the words it was found with; the question comes back at the next press.
        if (!finding) answer = null
        askingNear = false
    }

    /**
     * The press of Search: one question, and none while one is still out. [zone] is the part of the
     * world the Home's map shows, none with the map off or showing half a continent.
     */
    fun search(scope: CoroutineScope, context: Context, zone: PlaceZone?) {
        if (finding || words.isBlank()) return
        when (NearbyRule.atSearch(PlaceNearby.choice(context).value, hasArea = zone != null)) {
            NearbyRule.Step.ASK -> {
                answer = null
                askingNear = true
            }
            NearbyRule.Step.WITH_AREA -> ask(scope, context, zone)
            NearbyRule.Step.WORDS_ONLY -> ask(scope, context, null)
        }
    }

    /** The driver's answer to the question: kept, and the search they pressed goes with it. */
    fun answerNear(scope: CoroutineScope, context: Context, near: Boolean, zone: PlaceZone?) {
        PlaceNearby.set(context, near)
        askingNear = false
        if (finding || words.isBlank()) return
        ask(scope, context, zone.takeIf { NearbyRule.afterAnswer(near, hasArea = zone != null) == NearbyRule.Step.WITH_AREA })
    }

    private fun ask(scope: CoroutineScope, context: Context, zone: PlaceZone?) {
        // The words as they stand at the press: what is typed while the question waits its turn
        // has had no press of its own, and doesn't go with this one.
        val pressed = words
        finding = true
        answer = null
        asking = scope.launch {
            try {
                // Presses in a row are still occasional searches: the public server asks for that.
                val wait = askedAt + BETWEEN_MS - SystemClock.elapsedRealtime()
                if (wait > 0) delay(wait)
                askedAt = SystemClock.elapsedRealtime()
                answer = PlaceSearch.search(context.applicationContext, pressed, zone)
            } finally {
                finding = false
            }
        }
    }

    /** Back to the bar as it was: nothing typed, nothing found, no place looked at. */
    fun close() {
        asking?.cancel()
        open = false
        words = ""
        answer = null
        chosen = null
        askingNear = false
    }

    private companion object {
        const val BETWEEN_MS = 1_500L
    }
}

/** The pill at the top of the Home: the question, the field to type in, or the place that waits. */
@Composable
internal fun HomeSearchBar(
    state: HomeSearchState,
    waiting: Place?,
    waitingFor: String?,
    onRemoveWaiting: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    connected: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val tall = !state.open && waiting != null
    val shape = RoundedCornerShape(32.dp)
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = if (tall) 64.dp else 54.dp)
            .shadow(10.dp, shape)
            .clip(shape)
            .background(homeRaised())
            .border(1.dp, homeHairline(), shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The bar is no Material surface: left alone, a name or an icon in it would be black, on a dark bar too.
        CompositionLocalProvider(LocalContentColor provides scheme.onSurface) {
        when {
            state.open -> SearchField(state, onSearch)
            waiting != null -> WaitingPlaceRow(waiting, waitingFor, connected, onRemoveWaiting, onChange = { state.open = true })
            else -> Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { state.open = true }
                    .padding(horizontal = 20.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Filled.Search, contentDescription = null, tint = scheme.onSurface.copy(alpha = 0.8f), modifier = Modifier.size(22.dp))
                Text(
                    stringResource(R.string.home_search_hint),
                    style = MaterialTheme.typography.bodyLarge,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        }
    }
}

@Composable
private fun RowScope.SearchField(state: HomeSearchState, onSearch: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    // Opened by a tap on the bar: the keyboard comes with it.
    LaunchedEffect(Unit) { focus.requestFocus() }
    val go = {
        if (state.words.isNotBlank()) {
            // The list has the room the keyboard took.
            keyboard?.hide()
            onSearch()
        }
    }
    IconButton(onClick = state::close, modifier = Modifier.padding(start = 4.dp)) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
    }
    BasicTextField(
        value = state.words,
        onValueChange = state::typed,
        modifier = Modifier.weight(1f).focusRequester(focus).padding(vertical = 15.dp),
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
        cursorBrush = SolidColor(scheme.primary),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { go() }),
        decorationBox = { field ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (state.words.isEmpty()) {
                    Text(
                        stringResource(R.string.home_search_hint),
                        style = MaterialTheme.typography.bodyLarge,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                field()
            }
        },
    )
    if (state.words.isNotEmpty()) {
        IconButton(onClick = { state.typed("") }) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.home_search_clear), tint = scheme.onSurfaceVariant)
        }
        // The press that asks: here as well as on the keyboard, where its key is easy to miss.
        // 40 dp to look at, 48 to touch.
        Box(
            Modifier.padding(end = 3.dp).size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = go),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(scheme.primary), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.home_search_go), tint = scheme.onPrimary, modifier = Modifier.size(22.dp))
            }
        }
    } else {
        Spacer(Modifier.width(16.dp))
    }
}

/**
 * The place that waits for the drive: its name, where it will open, and the X that takes it away.
 * A tap on the rest opens the search, for another place in its stead. With a car [connected] and
 * the place still here, no map app is up on the car's screen to take it: it waits for that.
 */
@Composable
private fun RowScope.WaitingPlaceRow(place: Place, mapApp: String?, connected: Boolean, onRemove: () -> Unit, onChange: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .weight(1f)
            .clickable(onClickLabel = stringResource(R.string.home_search_another), onClick = onChange)
            .padding(start = 11.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        Box(Modifier.size(42.dp).clip(CircleShape).background(scheme.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Place, contentDescription = null, tint = scheme.onPrimaryContainer, modifier = Modifier.size(23.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(place.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                when {
                    connected && mapApp != null -> stringResource(R.string.home_place_map_opens_in, mapApp)
                    connected -> stringResource(R.string.home_place_map_opens)
                    mapApp != null -> stringResource(R.string.home_place_next_drive_in, mapApp)
                    else -> stringResource(R.string.home_place_next_drive)
                },
                style = MaterialTheme.typography.bodySmall.copy(letterSpacing = 0.1.sp),
                fontWeight = FontWeight.SemiBold,
                // Readable on the bar in every theme, where the accent itself is too faint at this size.
                color = if (phoneDark()) scheme.onPrimaryContainer else scheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    // 38 dp to look at, 48 to touch: it takes the place away at once.
    Box(
        Modifier.padding(end = 7.dp).size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onRemove),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(scheme.onSurface.copy(alpha = 0.09f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.home_place_remove), modifier = Modifier.size(18.dp))
        }
    }
}

/** A panel over the map, under the bar: the look of the bar, with less round corners. */
@Composable
private fun SearchSurface(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = homeRaised(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, homeHairline()),
        content = content,
    )
}

/**
 * Under the open bar: the places sent on their way lately while nothing is typed, then where the
 * words go, before the first press; at the first press with a zone to send, the question whether
 * it may go; then what was found, or why nothing was. [here] is where the phone is, for how far each place is; [near] whether
 * the zone the map shows goes with the words.
 */
@Composable
internal fun HomeSearchPanel(
    state: HomeSearchState,
    here: HomeMapState.Here?,
    recent: List<Place>,
    near: Boolean,
    onChoose: (Place) -> Unit,
    onSearch: () -> Unit,
    onNear: (Boolean) -> Unit,
    onClearRecent: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val host = remember(state.finding, state.askingNear) { PlaceService.host(PlaceSearch.service(context)) }
    SearchSurface(modifier) {
        Column {
            if (state.finding) LinearProgressIndicator(Modifier.fillMaxWidth())
            val answer = state.answer
            when {
                state.askingNear -> NearQuestion(host, onNear)
                // What was chosen lately, while nothing is typed: a tap and it is the place again,
                // nobody asked. They have the room to themselves: nothing can be sent with no words,
                // and the line that says where the words go comes with the first letter.
                answer == null && !state.finding && state.words.isBlank() && recent.isNotEmpty() ->
                    Recent(recent, here, onChoose, onClearRecent, Modifier.weight(1f, fill = false))
                answer == null -> Note(
                    when {
                        state.finding -> stringResource(R.string.home_search_finding)
                        near -> stringResource(R.string.home_search_goes_to_near, host)
                        else -> stringResource(R.string.home_search_goes_to, host)
                    },
                )
                answer is PlaceSearch.Answer.Found -> if (answer.places.isEmpty()) {
                    Note(stringResource(R.string.home_search_none))
                } else {
                    val scroll = rememberScrollState()
                    val ground = homeRaised()
                    Box(Modifier.weight(1f, fill = false)) {
                        Column(Modifier.verticalScroll(scroll)) {
                            answer.places.forEachIndexed { index, place ->
                                if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = scheme.outlineVariant.copy(alpha = 0.5f))
                                Found(place, here, onClick = { onChoose(place) })
                            }
                        }
                        // More below: the list fades into the panel, rather than end on half a row.
                        if (scroll.canScrollForward) {
                            Box(
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(22.dp)
                                    .background(Brush.verticalGradient(listOf(ground.copy(alpha = 0f), ground))),
                            )
                        }
                    }
                    // Who found them, and whose data it is: said wherever their results show. In a band
                    // of its own, centred and under a line: right under the last place it read as its address.
                    HorizontalDivider(color = homeHairline())
                    Box(Modifier.fillMaxWidth().heightIn(min = 34.dp).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
                        Text(
                            stringResource(R.string.home_search_credit),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = scheme.onSurfaceVariant.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                answer is PlaceSearch.Answer.Offline -> Note(stringResource(R.string.home_search_offline), onSearch)
                else -> Note(stringResource(R.string.home_search_failed), onSearch)
            }
        }
    }
}

/**
 * Asked once, at the first search, before anything is sent: may the zone the map shows go with the
 * words, for places near it to come higher? It says what goes and, on a line of its own, what never
 * does; either answer starts the search that was pressed, and Settings changes it afterwards. Its
 * title is the name the setting has there.
 */
@Composable
private fun NearQuestion(host: String, onNear: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val scroll = rememberScrollState()
    val ground = homeRaised()
    Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 12.dp)) {
        // Where the words are taller than their room (the keyboard back up, large letters) they
        // scroll. The two answers never do: the one to drop off would be the one that sends less.
        Box(Modifier.weight(1f, fill = false)) {
            Column(Modifier.verticalScroll(scroll).semantics { liveRegion = LiveRegionMode.Polite }) {
                Text(stringResource(R.string.home_search_near_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.home_search_near_text, host),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
                // What never goes, on a line of its own and in the colour of what matters.
                Text(
                    stringResource(R.string.home_search_near_never),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurface,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            if (scroll.canScrollForward) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(22.dp)
                        .background(Brush.verticalGradient(listOf(ground.copy(alpha = 0f), ground))),
                )
            }
        }
        Button(onClick = { onNear(true) }, modifier = Modifier.padding(top = 14.dp).fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.home_search_near_yes), fontWeight = FontWeight.SemiBold)
        }
        TextButton(onClick = { onNear(false) }, modifier = Modifier.padding(top = 2.dp).fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.home_search_near_no), fontWeight = FontWeight.SemiBold)
        }
    }
}

/** The places sent on their way lately, the newest first, and the button that clears them. */
@Composable
private fun Recent(places: List<Place>, here: HomeMapState.Here?, onChoose: (Place) -> Unit, onClear: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.home_recent_title),
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            // In the quiet colour: the accent is for what searches, connects and goes, and this empties the list at once.
            TextButton(
                onClick = onClear,
                colors = ButtonDefaults.textButtonColors(contentColor = scheme.onSurfaceVariant),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.home_recent_clear)) }
        }
        val scroll = rememberScrollState()
        val ground = homeRaised()
        Box(Modifier.weight(1f, fill = false)) {
            Column(Modifier.verticalScroll(scroll).padding(bottom = 6.dp)) {
                places.forEach { place ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) { onChoose(place) }
                            .heightIn(min = 52.dp)
                            .padding(horizontal = 18.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Icon(painterResource(R.drawable.xonos_cat_recent), contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        Column(Modifier.weight(1f)) {
                            Text(place.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (place.detail.isNotEmpty()) {
                                Text(place.detail, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (here != null) {
                            Text(distanceText(place.metersFrom(here.lat, here.lng)), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, maxLines = 1)
                        }
                    }
                }
            }
            // More below (a small phone with its keyboard up): the list fades, rather than end on half a row.
            if (scroll.canScrollForward) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(22.dp)
                        .background(Brush.verticalGradient(listOf(ground.copy(alpha = 0f), ground))),
                )
            }
        }
    }
}

@Composable
private fun Note(text: String, onRetry: (() -> Unit)? = null) {
    // Large letters above the keyboard: the last sentence, the one on what isn't sent, must not be cut off.
    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = if (onRetry == null) 14.dp else 4.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            // "Looking it up", "No place found": said to whoever doesn't see them appear.
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (onRetry != null) {
            TextButton(onClick = onRetry, modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.common_retry)) }
        }
    }
}

@Composable
private fun Found(place: Place, here: HomeMapState.Here?, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 18.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(place.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (place.detail.isNotEmpty()) {
                Text(place.detail, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (here != null) {
            Text(distanceText(place.metersFrom(here.lat, here.lng)), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

/**
 * The place picked from what was found: its name, where it is, how far, and "Take me here", which
 * keeps it for the drive. [goesNow] with a car's screen up, [mapApp] the app that will open on it.
 */
@Composable
internal fun HomePlaceCard(
    place: Place,
    here: HomeMapState.Here?,
    mapApp: String?,
    goesNow: Boolean,
    onGo: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    SearchSurface(modifier) {
        Column(Modifier.padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f).padding(top = 10.dp)) {
                    Text(place.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val far = here?.let { distanceText(place.metersFrom(it.lat, it.lng)) }
                    // How far first: at the end of the line its dot was left hanging, or opened the next line.
                    val where = listOfNotNull(far, place.detail.takeIf { it.isNotEmpty() }).joinToString(" · ")
                    if (where.isNotEmpty()) {
                        Text(where, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                    }
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.common_close), tint = scheme.onSurfaceVariant)
                }
            }
            Button(onClick = onGo, modifier = Modifier.padding(top = 10.dp, end = 12.dp).fillMaxWidth().heightIn(min = 48.dp)) {
                Icon(carIcon(), contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.home_place_go), fontWeight = FontWeight.SemiBold)
            }
            Text(
                when {
                    mapApp == null -> stringResource(R.string.home_place_no_map)
                    goesNow -> stringResource(R.string.home_place_opens_now, mapApp)
                    else -> stringResource(R.string.home_place_opens_next, mapApp)
                },
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp, end = 12.dp),
            )
        }
    }
}

@Composable
private fun carIcon(): Painter = painterResource(R.drawable.sym_directions_car)

/** A word over the map, under the bar: the place just went to the car, or the map isn't loading. */
@Composable
internal fun HomeMapNote(text: String, modifier: Modifier = Modifier, strong: Boolean = false, action: String? = null, onAction: () -> Unit = {}) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = if (strong) scheme.primaryContainer else homeRaised(),
        contentColor = if (strong) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, homeHairline()),
    ) {
        Column {
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .padding(start = 16.dp, end = 16.dp, top = 9.dp, bottom = if (action == null) 9.dp else 0.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
            if (action != null) {
                TextButton(onClick = onAction, modifier = Modifier.padding(horizontal = 4.dp)) { Text(action) }
            }
        }
    }
}

/** [meters] as the crow flies, in the units chosen in myCar: "3,4 km", "0.8 mi". */
@Composable
internal fun distanceText(meters: Double): String {
    val (number, unit) = UnitSystem.distance(meters, CarSettings.resolvedUnits())
    return stringResource(
        when (unit) {
            DistanceUnit.FEET -> R.string.car_nav_feet
            DistanceUnit.YARDS -> R.string.car_nav_yards
            DistanceUnit.MILES -> R.string.car_nav_miles
            DistanceUnit.METERS -> R.string.car_nav_meters
            DistanceUnit.KILOMETERS -> R.string.car_nav_kilometers
        },
        number,
    )
}
