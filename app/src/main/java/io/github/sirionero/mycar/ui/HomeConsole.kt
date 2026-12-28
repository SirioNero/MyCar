package io.github.sirionero.mycar.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.SessionStatus

/**
 * The bottom of the phone's Home, where a thumb reaches: the round status button with myCar's mark,
 * the state in words, connect or disconnect, and three doors (What's new, How to connect, Settings).
 * The map shows above it; [above] is what sits on the map along the console's top edge. Without its
 * [doors] it is lower: while a place is looked up or shown, the map has the room instead.
 *
 * The button says the state before the words do: a dotted ring with the mark asleep when no car is
 * connected (a tap connects wirelessly), an arc going round while it connects, a full ring with the
 * mark in its colours once myCar is on the car's screen, a red ring when a start didn't make it (a
 * tap tries again).
 */
@Composable
internal fun HomeConsole(
    status: SessionStatus.Snapshot,
    onOpenWhatsNew: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenSettings: () -> Unit,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier,
    doors: Boolean = true,
    above: @Composable BoxScope.() -> Unit = {},
) {
    val live = status.phase == SessionStatus.Phase.CONNECTING || status.phase == SessionStatus.Phase.PROJECTING
    val wireless = rememberWirelessStart()
    val scheme = MaterialTheme.colorScheme
    Box(modifier.fillMaxWidth()) {
        // Along the top edge, over the map, either side of the button's half that stands above the console.
        Box(Modifier.fillMaxWidth().height(CONSOLE_ABOVE), content = above)
        Surface(
            modifier = Modifier.fillMaxWidth().padding(top = CONSOLE_ABOVE),
            shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp),
            color = scheme.surfaceContainer,
            contentColor = scheme.onSurface,
            shadowElevation = 16.dp,
            // A light edge where the console meets the map: on a dark map its shadow says nothing.
            border = BorderStroke(1.dp, homeHairline()),
        ) {
            Column(
                Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = 16.dp, end = 16.dp, top = ORB / 2 + 4.dp, bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    status.headline,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                // With no car in sight the words under the state are the button's own: connect wirelessly.
                if (status.phase != SessionStatus.Phase.IDLE && status.detail.isNotBlank()) StateDetail(status)
                if (live) {
                    // A drive under way asks first: a button where a thumb reaches, on a screen kept
                    // on all drive, ended it at a stray touch. Still connecting (a wireless start
                    // that hangs), it stops at once.
                    var askDisconnect by remember { mutableStateOf(false) }
                    val connected = status.phase == SessionStatus.Phase.PROJECTING
                    OutlinedButton(
                        onClick = { if (connected) askDisconnect = true else onDisconnect() },
                        modifier = Modifier.padding(top = 6.dp).heightIn(min = 48.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = scheme.onSurface),
                        border = BorderStroke(1.5.dp, scheme.outline),
                    ) { Text(stringResource(if (connected) R.string.home_disconnect else R.string.common_cancel), fontWeight = FontWeight.SemiBold) }
                    if (askDisconnect) {
                        ConfirmDialog(
                            title = stringResource(R.string.home_disconnect_title),
                            text = stringResource(R.string.home_disconnect_text),
                            confirm = stringResource(R.string.home_disconnect),
                            onConfirm = onDisconnect,
                            onDismiss = { askDisconnect = false },
                        )
                    }
                } else {
                    Spacer(Modifier.height(2.dp))
                    WirelessStartNotes(wireless)
                    TextButton(onClick = wireless::connect, modifier = Modifier.heightIn(min = 48.dp)) {
                        Box(Modifier.size(20.dp)) { WifiIcon(scheme.primary) }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.wireless_button_connect),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                AnimatedVisibility(visible = doors) {
                    // One height for the three, the tallest's: a name on two lines doesn't leave its door
                    // alone taller. The same air above them under the outlined button as under the link.
                    Row(
                        Modifier.fillMaxWidth().padding(top = if (live) 14.dp else 6.dp).height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Door(Icons.Filled.Star, stringResource(R.string.home_door_whats_new), onOpenWhatsNew, Modifier.weight(1f).fillMaxHeight())
                        Door(Icons.Filled.Info, stringResource(R.string.home_door_help), onOpenHelp, Modifier.weight(1f).fillMaxHeight())
                        Door(Icons.Filled.Settings, stringResource(R.string.common_settings), onOpenSettings, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }
        StatusOrb(
            phase = status.phase,
            // Connected or connecting, the button only shows: Disconnect is the one below, which asks first.
            onClick = if (live) null else wireless::connect,
            label = stringResource(R.string.wireless_button_connect),
            state = status.headline,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = CONSOLE_ABOVE - ORB / 2),
        )
    }
    WirelessStartDialog(wireless)
}

/**
 * The words under the state: what stage a start is at, why one failed. Some are long (a VPN in the
 * way takes a paragraph): three lines here, and the whole of it behind a tap, so the console never
 * grows over the map.
 */
@Composable
private fun StateDetail(status: SessionStatus.Snapshot) {
    val scheme = MaterialTheme.colorScheme
    var cut by remember(status) { mutableStateOf(false) }
    var whole by remember(status) { mutableStateOf(false) }
    Text(
        status.detail,
        style = MaterialTheme.typography.bodyMedium,
        color = scheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { cut = it.hasVisualOverflow },
        modifier = Modifier
            .padding(top = 2.dp)
            .then(if (cut) Modifier.clickable(onClickLabel = stringResource(R.string.home_read_all)) { whole = true } else Modifier),
    )
    if (cut) {
        TextButton(onClick = { whole = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.home_read_all)) }
    }
    if (whole) {
        AlertDialog(
            onDismissRequest = { whole = false },
            title = { Text(status.headline) },
            text = { Text(status.detail, modifier = Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = { whole = false }) { Text(stringResource(R.string.common_ok)) } },
        )
    }
}

/**
 * What stands out from the Home's ground, over the map: the search bar, its panels, the "where am
 * I" button, the status button's disc. A tone up from the ground in the dark themes; in the light
 * ones the lightest there is, with their shadow doing the rest (a grey one sank into the console).
 */
@Composable
internal fun homeRaised(): Color =
    if (phoneDark()) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLowest

/**
 * The thin edge of whatever floats over the map. On a dark map a shadow says nothing, and the bar,
 * the cards and the console looked painted on it: a line of light lifts them. In the light themes
 * the shadow already does, and the edge is the theme's own faint outline.
 */
@Composable
internal fun homeHairline(): Color =
    if (phoneDark()) Color.White.copy(alpha = 0.10f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)

/** One of the three ways out of the Home: an icon over a word or two. */
@Composable
private fun Door(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(scheme.surfaceContainerHighest)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        // Quiet: the accent is for what connects, finds and takes one somewhere.
        Icon(icon, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Text(
            label,
            // Tight: a door is 80 dp wide on a small phone. Two words break between them; only a
            // single long word breaks with a hyphen ("Come col-legarsi" read worse than two lines).
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.5.sp,
                letterSpacing = 0.sp,
                hyphens = if (label.any { it.isWhitespace() }) Hyphens.None else Hyphens.Auto,
                lineBreak = LineBreak.Heading,
            ),
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The round button's whole size; half of it stands above the console, over the map. */
internal val ORB = 104.dp

/** The strip of map along the console's top edge that the console lays out: room for a 48 dp button with air under it. */
internal val CONSOLE_ABOVE = 62.dp

/** The round status button: a ring that tells the state, around a disc with myCar's mark. */
@Composable
private fun StatusOrb(phase: SessionStatus.Phase, onClick: (() -> Unit)?, label: String, state: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val on = phase == SessionStatus.Phase.PROJECTING
    val connecting = phase == SessionStatus.Phase.CONNECTING
    // Only while it connects does anything move: an arc going round, once every 1.4 s.
    val turn = if (connecting) {
        val spin = rememberInfiniteTransition(label = "connecting")
        spin.animateFloat(0f, 360f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart), label = "arc").value
    } else {
        0f
    }
    val disc = if (on) scheme.primaryContainer else homeRaised()
    Box(
        modifier
            .size(ORB)
            .clip(CircleShape)
            // The words under it already say the state: a screen reader hears the button once, as
            // what a tap does, and not at all when a tap does nothing.
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label; stateDescription = state }
                } else {
                    Modifier.clearAndSetSemantics { }
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(ORB)) {
            val middle = Offset(size.width / 2, size.height / 2)
            val radius = 47.dp.toPx()
            // A disc of the Home's ground under the ring: the map doesn't show through the button.
            drawCircle(scheme.background, size.minDimension / 2, middle)
            when {
                on -> {
                    drawGlow(middle, size.minDimension / 2, 0f to Color.Transparent, 0.72f to Color.Transparent, 0.9f to scheme.primary.copy(alpha = 0.5f), 1f to Color.Transparent)
                    drawCircle(scheme.primary, radius, middle, style = Stroke(4.dp.toPx()))
                }
                connecting -> {
                    drawCircle(scheme.outline.copy(alpha = 0.6f), radius, middle, style = Stroke(3.dp.toPx()))
                    rotate(turn - 60f, middle) {
                        drawArc(
                            scheme.primary, 0f, 90f, useCenter = false,
                            topLeft = Offset(middle.x - radius, middle.y - radius), size = Size(radius * 2, radius * 2),
                            style = Stroke(4.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }
                }
                phase == SessionStatus.Phase.FAILED -> drawCircle(scheme.error, radius, middle, style = Stroke(3.5.dp.toPx()))
                // Not connected: a ring of dots.
                else -> drawCircle(
                    scheme.outline, radius, middle,
                    style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.5.dp.toPx(), 9.05.dp.toPx()))),
                )
            }
        }
        Box(
            Modifier.size(78.dp).shadow(if (on) 0.dp else 3.dp, CircleShape).clip(CircleShape).background(disc)
                .border(1.dp, homeHairline(), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            MyCarMark(awake = on, asleep = scheme.onSurfaceVariant, ground = disc, modifier = Modifier.size(width = 46.dp, height = 40.dp))
        }
    }
}

/**
 * myCar's mark, the padlock on its two wheels, drawn from the logo's own shapes: in its colours when
 * [awake] (cyan body, orange wheels), in the one colour [asleep] otherwise. [ground] is what it
 * stands on: the keyhole and the gap between body and wheels are cut in it.
 */
@Composable
internal fun MyCarMark(awake: Boolean, asleep: Color, ground: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) { drawMark(awake, asleep, ground) }
}

private fun DrawScope.drawMark(awake: Boolean, asleep: Color, ground: Color) {
    // The logo's own box: 392 x 342, from (60, 84).
    val unit = minOf(size.width / 392f, size.height / 342f)
    withTransform({
        translate((size.width - 392f * unit) / 2, (size.height - 342f * unit) / 2)
        scale(unit, unit, Offset.Zero)
        translate(-60f, -84f)
    }) {
        val wheels = if (awake) Color(0xFFFF740B) else asleep.copy(alpha = asleep.alpha * 0.55f)
        val body = if (awake) {
            Brush.linearGradient(
                listOf(Color(0xFF07B2D6), Color(0xFF10EAFD), Color(0xFF029FC5)),
                start = Offset(117f, 119f), end = Offset(394f, 258f),
            )
        } else {
            SolidColor(asleep)
        }
        drawRoundRect(wheels, Offset(76f, 308f), Size(58f, 102f), CornerRadius(17f))
        drawRoundRect(wheels, Offset(378f, 308f), Size(58f, 102f), CornerRadius(17f))
        // The gap between the body and its wheels, in the ground's colour.
        drawRoundRect(ground, Offset(117f, 212f), Size(277f, 160f), CornerRadius(32f), style = Stroke(18f))
        // The shackle: half a circle over the body.
        drawArc(body, 180f, 180f, useCenter = false, topLeft = Offset(159f, 119f), size = Size(194f, 194f), style = Stroke(29f))
        drawRoundRect(body, Offset(117f, 212f), Size(277f, 160f), CornerRadius(32f), style = Fill)
        drawCircle(ground, 16f, Offset(256f, 272f))
        val keyhole = androidx.compose.ui.graphics.Path().apply {
            moveTo(247f, 281f)
            lineTo(241f, 333f)
            lineTo(271f, 333f)
            lineTo(265f, 281f)
            close()
        }
        drawPath(keyhole, ground)
    }
}
