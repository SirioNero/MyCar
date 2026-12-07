package io.github.sirionero.mycar.car

import android.content.Context
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.background
import androidx.compose.ui.draw.shadow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.sirionero.mycar.AppSettings
import io.github.sirionero.mycar.MyCarLog
import io.github.sirionero.mycar.car.BubblePlaces.Bubble
import io.github.sirionero.mycar.car.design.MyCarMotion
import io.github.sirionero.mycar.car.design.MyCarSize
import io.github.sirionero.mycar.car.design.MyCarSpace
import kotlin.math.roundToInt

/**
 * Where the driver left each bubble, on its key (one of the car's own settings, [CarProfileRules.PER_CAR]).
 * Compose state, not a flow: a bubble let go is drawn at its new place in the frame its drag ends, with
 * nothing in between that would spring it back for a frame.
 */
internal object BubbleSetting {
    const val KEY = "car_dock_bubbles"
    private var app: Context? = null
    var spots by mutableStateOf<Map<String, BubblePlaces.Spot>>(emptyMap())
        private set

    fun init(context: Context) {
        val app = context.applicationContext.also { this.app = it }
        spots = BubblePlaces.parse(AppSettings.getString(app, KEY, ""))
    }

    fun move(id: String, spot: BubblePlaces.Spot) {
        spots = spots + (id to spot)
        app?.let { AppSettings.putString(it, KEY, BubblePlaces.saved(spots)) }
    }

    /** Every bubble back where it starts, as the dock had them down the left. */
    fun reset() {
        spots = emptyMap()
        app?.let { AppSettings.putString(it, KEY, "") }
    }
}

/** The room every screen, Home's map too, leaves the bubbles along the edges (see [BubblePlaces.room]), in dp. */
internal object BubbleRoom {
    var room by mutableStateOf(BubblePlaces.Room())
}

/**
 * The dock as bubbles (DockPlace.BUBBLES): the clock, the next turn, the map, the song, the apps, the Jolly
 * key, the microphone and the app grid, each a bubble over the screen, the map's included, which the
 * driver puts where they want: held, a bubble lifts; dragged, it follows the finger and stays where it's
 * let go (beside the others, if let go over one), for the next drives too. Held and let go without moving,
 * it does what holding it does in the dock (an app's menu, the full player, the Jolly key's choice); a tap
 * is a tap. Never moved, they start as the dock had them, down the left; every screen, Home's map too,
 * keeps clear of the bubbles along an edge ([BubbleRoom]), and the ones out in the screen float over it.
 */
@Composable
internal fun DockBubbles(navigator: CarNavigator) {
    val dock = rememberDockState(navigator)
    val spots = BubbleSetting.spots
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val areaW = maxWidth.value
        val areaH = maxHeight.value
        val middle = dock.slots.take(MAX_MIDDLE)
        val songShown = dock.mediaShown && middle.any { it.key == "media" }
        SideEffect { navigator.dockShowsSong = songShown }
        val square = MyCarSize.TouchTarget.value
        val wide = (MyCarSize.DockWidth - MyCarSpace.S).value
        val top = listOf(Bubble(CLOCK, wide, square)) + middle.map { Bubble(it.key, it.extent.value, square) }
        val foot = listOfNotNull(Bubble(GRID, square, square), Bubble(MIC, square, square), if (dock.jollyOn) Bubble(JOLLY, square, square) else null)
        val boxes = remember(top, foot, spots, areaW, areaH) { BubblePlaces.arrange(top, foot, spots, areaW, areaH) }
        SideEffect { BubbleRoom.room = BubblePlaces.room(boxes.values, areaW, areaH) }
        val placed: (String) -> BubblePlaces.Box? = { boxes[it] }
        val others: (String) -> List<BubblePlaces.Box> = { id -> boxes.filterKeys { it != id }.values.toList() }

        placed(CLOCK)?.let { box ->
            key(CLOCK) { DockBubble(CLOCK, box, areaW, areaH, others, pill = true) { DockClock(navigator) } }
        }
        middle.forEach { slot ->
            placed(slot.key)?.let { box -> key(slot.key) { DockBubble(slot.key, box, areaW, areaH, others, pill = slot.wide) { slot.content() } } }
        }
        if (dock.jollyOn) {
            placed(JOLLY)?.let { box ->
                key(JOLLY) { DockBubble(JOLLY, box, areaW, areaH, others) { DockJolly(navigator, dock.entries, dock.running, dock.frame) } }
            }
        }
        placed(MIC)?.let { box -> key(MIC) { DockBubble(MIC, box, areaW, areaH, others) { DockAssistant() } } }
        placed(GRID)?.let { box -> key(GRID) { DockBubble(GRID, box, areaW, areaH, others) { DockGridButton(navigator) } } }
    }
}

/**
 * One bubble at [box] (dp, in the car's screen [areaW] by [areaH]): the dock's own button inside, on a
 * round of the screen's raised colour with a shadow, a pill for the clock and the next turn.
 */
@Composable
private fun DockBubble(
    id: String,
    box: BubblePlaces.Box,
    areaW: Float,
    areaH: Float,
    others: (String) -> List<BubblePlaces.Box>,
    pill: Boolean = false,
    content: @Composable () -> Unit,
) {
    val hold = remember { BubbleHold() }
    val density = LocalDensity.current
    val boxNow by rememberUpdatedState(box)
    val areaNow by rememberUpdatedState(areaW to areaH)
    val othersNow by rememberUpdatedState(others)
    var held by remember { mutableStateOf(false) }
    // How far the finger has taken it from where it rests, in pixels.
    var moved by remember { mutableStateOf(Offset.Zero) }
    val lift by animateFloatAsState(
        if (held) LIFTED else 1f,
        tween(MyCarMotion.PressMs, easing = MyCarMotion.Decelerate),
        label = "bubbleLift",
    )
    val shadow by animateDpAsState(if (held) 12.dp else 6.dp, tween(MyCarMotion.PressMs), label = "bubbleShadow")
    val shape = if (pill) RoundedCornerShape(percent = 50) else CircleShape
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .offset { IntOffset((box.x.dp.toPx() + moved.x).roundToInt(), (box.y.dp.toPx() + moved.y).roundToInt()) }
            .size(box.w.dp, box.h.dp)
            .pointerInput(id) {
                dragAfterHold(
                    onHold = { held = true },
                    onDrag = { by ->
                        // Inside the car's screen whichever way, from where it rests to either edge.
                        val b = boxNow
                        val (w, h) = areaNow
                        val px = density.density
                        val next = moved + by
                        moved = Offset(
                            next.x.coerceIn(-b.x * px, (w - b.right) * px),
                            next.y.coerceIn(-b.y * px, (h - b.bottom) * px),
                        )
                    },
                    onEnd = { dragged ->
                        if (dragged) {
                            val b = boxNow
                            val (w, h) = areaNow
                            val px = density.density
                            val dropped = BubblePlaces.inside(b.copy(x = b.x + moved.x / px, y = b.y + moved.y / px), w, h)
                            val at = BubblePlaces.clear(dropped, othersNow(id), w, h)
                            BubbleSetting.move(id, BubblePlaces.spotOf(at, w, h))
                            MyCarLog.i("dock bubble: $id let go at ${at.x.roundToInt()},${at.y.roundToInt()} dp")
                        } else {
                            // Held and let go: what holding it does in the dock, or else its tap.
                            (hold.longPress ?: hold.tap)?.invoke()
                        }
                        moved = Offset.Zero
                        held = false
                    },
                    tapAfterHold = false,
                )
            }
            // After the gesture in the chain: a lifted bubble doesn't scale the finger's moves.
            .graphicsLayer {
                scaleX = lift
                scaleY = lift
            }
            // Not clipped: the Jolly key's flourish goes past the bubble, as past its slot in the dock.
            .shadow(shadow, shape, clip = false)
            .background(scheme.surfaceContainerHigh, shape),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(
            LocalBubbleHold provides hold,
            LocalDockItemShape provides shape,
            LocalContentColor provides scheme.onSurface,
        ) { content() }
    }
}

private const val CLOCK = "clock"
private const val JOLLY = "jolly"
private const val MIC = "mic"
private const val GRID = "grid"

/** At most this many bubbles from the dock's middle (the next turn, the map, the song, the apps). */
private const val MAX_MIDDLE = 8

private const val LIFTED = 1.08f
