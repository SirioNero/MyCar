package io.github.sirionero.mycar.ui

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import io.github.sirionero.mycar.LocalNetwork
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.adb.SelfGrant
import io.github.sirionero.mycar.adb.SelfGrantNotice
import io.github.sirionero.mycar.audio.LockedAudioAsk

/**
 * "Permissions without a computer" (Settings > Connection, and How to connect): where it stands first, then
 * everything about the two permissions and Android's Wireless debugging, the exact commands, what's needed,
 * the steps and Start. myCar presses nothing in Android's settings: the driver turns Wireless debugging on,
 * opens its pairing window and types the code in myCar's notification (adb/SelfGrant.kt).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NoComputerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val state by SelfGrant.state.collectAsState()
    // Read again each time the screen comes back: the driver changes these in Android's settings.
    var looked by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { looked++ }
    val held = remember(looked, state) { SelfGrant.held(context) }
    val developer = remember(looked) { developerOptionsOn(context) }
    val wifi = remember(looked) { onWifi(context) }
    val nearby = remember(looked) { LocalNetwork.allowed(context) }
    val notifications = remember(looked) { NotificationManagerCompat.from(context).areNotificationsEnabled() }
    val overLock = remember(looked) { LockedAudioAsk.mayOpenOverLock(context) }
    // After a no Android doesn't ask again: the button then opens myCar's settings instead.
    var nearbyRefused by rememberSaveable { mutableStateOf(false) }
    var notificationsRefused by rememberSaveable { mutableStateOf(false) }
    val askNearby = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        nearbyRefused = !granted
        looked++
    }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationsRefused = !granted
        looked++
    }
    // The result seen on the screen takes the notification away: only with the screen in front. Behind Android's
    // settings this screen is still composed, and the Done notification went the moment it came (CI).
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    LaunchedEffect(state, lifecycleState) {
        if (state is SelfGrant.State.Done && lifecycleState.isAtLeast(Lifecycle.State.RESUMED)) SelfGrant.seen(context)
    }
    // A wait whose notification has had its time is over.
    val shown = remember(state, looked) {
        val s = state
        if (s is SelfGrant.State.Waiting && SystemClock.elapsedRealtime() - s.since >= SelfGrant.WAIT_MS) SelfGrant.State.Gone(s.job) else s
    }
    val ready = developer && wifi && nearby && notifications
    val missing = SelfGrant.missing(held)
    val anyHeld = held.projectMedia || held.secureSettings
    val oldAndroid = !SelfGrant.secureSettingsNeeded

    fun begin(job: SelfGrant.Job) {
        SelfGrant.start(context, job)
        open(context, SelfGrantNotice.wirelessDebuggingIntent())
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.no_computer_row)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Spacer(Modifier.height(0.dp))
            if (!SelfGrant.available) {
                // Android 12 and 13: no Start, no steps for Wireless debugging; the commands for a computer.
                FromAndroid14Card()
            } else {
                // Where it stands comes first: back from the notification, the result is what's looked for.
                StateCard(
                    shown,
                    onOpen = { open(context, SelfGrantNotice.wirelessDebuggingIntent()) },
                    onCancel = { SelfGrant.cancel(context) },
                )
                Text(stringResource(R.string.no_computer_intro), style = MaterialTheme.typography.bodyLarge)
            }

            SettingsSection(stringResource(R.string.no_computer_held_title)) {
                HeldRow(held.projectMedia, stringResource(R.string.no_computer_held_media_yes), stringResource(R.string.no_computer_held_media_no))
                SettingsDivider()
                if (oldAndroid) {
                    HeldRow(true, stringResource(R.string.no_computer_held_settings_old), "")
                } else {
                    HeldRow(held.secureSettings, stringResource(R.string.no_computer_held_settings_yes), stringResource(R.string.no_computer_held_settings_no))
                }
            }

            SettingsSection(stringResource(R.string.no_computer_commands_title)) {
                Padded {
                    val commands = SelfGrant.commands(context, SelfGrant.Job.GIVE)
                    Heading(stringResource(R.string.no_computer_cmd_media_title))
                    Command(commands[0])
                    Body(stringResource(R.string.no_computer_cmd_media))
                    if (!overLock) {
                        Body(
                            stringResource(
                                R.string.no_computer_lock_note,
                                stringResource(R.string.accessibility_touch_label),
                                stringResource(R.string.settings_wireless_auto),
                                stringResource(R.string.keep_yes_title),
                            ),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Heading(stringResource(R.string.no_computer_cmd_settings_title))
                    Command(commands[1])
                    Body(stringResource(R.string.no_computer_cmd_settings))
                    if (oldAndroid) Body(stringResource(R.string.no_computer_cmd_settings_old))
                }
            }
            if (SelfGrant.available) {
                TextSection(R.string.no_computer_what_title, stringResource(R.string.no_computer_what))
                TextSection(R.string.no_computer_risks_title, stringResource(R.string.no_computer_risks))
            }
            SettingsSection(stringResource(R.string.no_computer_once_title)) {
                Padded {
                    Body(
                        if (SelfGrant.available) stringResource(R.string.no_computer_once, stringResource(R.string.no_computer_take_back))
                        else stringResource(R.string.no_computer_once_computer),
                    )
                    SelfGrant.commands(context, SelfGrant.Job.TAKE_BACK).forEach { Command(it) }
                }
            }
            if (!SelfGrant.available) {
                Spacer(Modifier.height(16.dp))
                return@Column
            }

            SettingsSection(stringResource(R.string.no_computer_steps_title)) {
                NeedRow(stringResource(R.string.no_computer_step_dev), developer, stringResource(R.string.no_computer_step_dev_on), stringResource(R.string.no_computer_step_dev_off)) {
                    FilledTonalButton(onClick = { open(context, Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)) }) {
                        Text(stringResource(R.string.common_open))
                    }
                }
                SettingsDivider()
                NeedRow(stringResource(R.string.no_computer_step_wifi), wifi, stringResource(R.string.no_computer_step_wifi_on), stringResource(R.string.no_computer_step_wifi_off)) {
                    FilledTonalButton(onClick = { open(context, Intent(Settings.ACTION_WIFI_SETTINGS)) }) {
                        Text(stringResource(R.string.common_open))
                    }
                }
                if (LocalNetwork.asked) {
                    SettingsDivider()
                    NeedRow(
                        stringResource(R.string.setup_group_nearby_devices),
                        nearby,
                        stringResource(R.string.no_computer_step_nearby_on),
                        stringResource(if (nearbyRefused) R.string.network_home_said_no else R.string.no_computer_step_nearby_off),
                    ) {
                        if (nearbyRefused) {
                            FilledTonalButton(onClick = { open(context, appDetails(context)) }) { Text(stringResource(R.string.common_open_settings)) }
                        } else {
                            FilledTonalButton(onClick = { askNearby.launch(LocalNetwork.PERMISSION) }) { Text(stringResource(R.string.common_allow)) }
                        }
                    }
                }
                if (!notifications) {
                    // Android 12 has no question for notifications, and after a no Android asks no more.
                    val settingsOnly = notificationsRefused || Build.VERSION.SDK_INT < 33
                    SettingsDivider()
                    NeedRow(
                        stringResource(R.string.no_computer_step_notifications),
                        false,
                        "",
                        stringResource(if (settingsOnly) R.string.no_computer_step_notifications_refused else R.string.no_computer_step_notifications_off),
                    ) {
                        if (settingsOnly) {
                            FilledTonalButton(onClick = { open(context, notificationSettings(context)) }) { Text(stringResource(R.string.common_open_settings)) }
                        } else {
                            FilledTonalButton(onClick = { askNotifications.launch(android.Manifest.permission.POST_NOTIFICATIONS) }) {
                                Text(stringResource(R.string.common_allow))
                            }
                        }
                    }
                }
            }

            HowItGoes()

            Buttons(
                shown = shown,
                ready = ready,
                missing = missing,
                anyHeld = anyHeld,
                onStart = ::begin,
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** Android 12 and 13: what this page can't do here, and what to do instead; drawn as the state card is. */
@Composable
private fun FromAndroid14Card() {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(24.dp))
                Text(stringResource(R.string.no_computer_from_14_title), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            }
            Text(stringResource(R.string.no_computer_from_14, stringResource(R.string.home_door_help)), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** The buttons at the bottom: what can be started from where it stands. */
@Composable
private fun Buttons(shown: SelfGrant.State, ready: Boolean, missing: Boolean, anyHeld: Boolean, onStart: (SelfGrant.Job) -> Unit) {
    val wide = Modifier.fillMaxWidth().heightIn(min = 56.dp)
    when (shown) {
        is SelfGrant.State.Working -> Unit
        is SelfGrant.State.Waiting -> OutlinedButton(onClick = { onStart(shown.job) }, enabled = ready, modifier = wide) {
            Text(stringResource(R.string.no_computer_start_again))
        }
        is SelfGrant.State.Failed -> OutlinedButton(onClick = { onStart(shown.job) }, enabled = ready, modifier = wide) {
            Text(stringResource(R.string.no_computer_start_again))
        }
        else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // The one thing this page is for: as big as the setup list's own button.
            if (missing) {
                Button(onClick = { onStart(SelfGrant.Job.GIVE) }, enabled = ready, modifier = wide) {
                    Text(stringResource(R.string.no_computer_start), style = MaterialTheme.typography.titleMedium)
                }
            }
            if (anyHeld) {
                OutlinedButton(onClick = { onStart(SelfGrant.Job.TAKE_BACK) }, enabled = ready, modifier = wide) {
                    Text(stringResource(R.string.no_computer_take_back))
                }
            }
            if (!ready) Body(stringResource(R.string.no_computer_start_needs))
        }
    }
}

/** The five steps, as How to connect writes its own: a number, what to do, then how. */
@Composable
private fun HowItGoes() {
    val steps = listOf(
        R.string.no_computer_how_1 to R.string.no_computer_how_1_detail,
        R.string.no_computer_how_2 to R.string.no_computer_how_2_detail,
        R.string.no_computer_how_3 to R.string.no_computer_how_3_detail,
        R.string.no_computer_how_4 to R.string.no_computer_how_4_detail,
        R.string.no_computer_how_5 to R.string.no_computer_how_5_detail,
    )
    SettingsSection(stringResource(R.string.no_computer_how_title)) {
        steps.forEachIndexed { index, (action, detail) ->
            if (index > 0) SettingsDivider()
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    "${index + 1}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.width(16.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(action), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Body(stringResource(detail))
                }
            }
        }
    }
}

/**
 * Where it stands, at the top: waiting for the code, each step, what Android answered, or what went wrong,
 * each with what can be done from there. Read out by TalkBack as it changes.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StateCard(state: SelfGrant.State, onOpen: () -> Unit, onCancel: () -> Unit) {
    val error = state is SelfGrant.State.Failed
    val container = if (error) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer
    val onContainer = if (error) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer

    @Composable
    fun Card(icon: ImageVector?, title: String, iconTint: Color = onContainer, content: @Composable ColumnScope.() -> Unit = {}) {
        Surface(
            color = container,
            contentColor = onContainer,
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (icon != null) {
                        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(24.dp))
                    } else {
                        // At work: something that moves.
                        CircularProgressIndicator(Modifier.padding(2.dp).size(20.dp), color = onContainer, strokeWidth = 2.dp)
                    }
                    Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                }
                content()
            }
        }
    }

    @Composable
    fun Actions(cancel: Boolean) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onOpen) { Text(stringResource(R.string.no_computer_open_wireless_debugging)) }
            if (cancel) TextButton(onClick = onCancel) { Text(stringResource(R.string.common_cancel)) }
        }
    }

    when (state) {
        SelfGrant.State.Idle -> Unit
        is SelfGrant.State.Gone -> Card(Icons.Filled.Info, stringResource(R.string.no_computer_state_gone))
        is SelfGrant.State.Waiting -> Card(Icons.Filled.Info, stringResource(R.string.no_computer_state_waiting)) { Actions(cancel = true) }
        is SelfGrant.State.Working -> Card(
            null,
            stringResource(
                when (state.step) {
                    SelfGrant.Step.FINDING -> R.string.no_computer_note_finding
                    SelfGrant.Step.PAIRING -> R.string.no_computer_note_pairing
                    SelfGrant.Step.RUNNING -> R.string.no_computer_note_running
                },
            ),
        )
        is SelfGrant.State.Done -> {
            val outcome = SelfGrant.outcome(state)
            Card(
                if (outcome == SelfGrant.Outcome.PARTLY) Icons.Filled.Warning else Icons.Filled.CheckCircle,
                iconTint = if (outcome == SelfGrant.Outcome.PARTLY) MaterialTheme.colorScheme.error else onContainer,
                title = stringResource(
                    when (outcome) {
                        SelfGrant.Outcome.GIVEN -> R.string.no_computer_state_given
                        SelfGrant.Outcome.TAKEN_BACK -> R.string.no_computer_state_taken_back
                        SelfGrant.Outcome.PARTLY -> R.string.no_computer_state_partly
                    },
                ),
            ) {
                Text(stringResource(R.string.no_computer_after), style = MaterialTheme.typography.bodyMedium)
                Actions(cancel = false)
                Answers(state.ran, onContainer)
            }
        }
        is SelfGrant.State.Failed -> Card(Icons.Filled.Warning, stringResource(R.string.no_computer_note_failed)) {
            Text(stringResource(SelfGrantNotice.why(state.why)), style = MaterialTheme.typography.bodyMedium)
            if (SelfGrantNotice.retryable(state.why)) Actions(cancel = true)
            Answers(state.ran, onContainer)
        }
    }
}

/** Each command, and what Android answered to it. */
@Composable
private fun Answers(ran: List<SelfGrant.Ran>, color: Color) {
    if (ran.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.no_computer_android_said), style = MaterialTheme.typography.labelLarge, color = color)
        ran.forEach { r ->
            Command(r.command)
            Text(
                (r.output.ifEmpty { stringResource(R.string.no_computer_nothing_said) }) +
                    (r.exitCode?.takeIf { it != 0 }?.let { " · " + stringResource(R.string.no_computer_exit, it) } ?: ""),
                style = MaterialTheme.typography.bodyMedium,
                color = color,
            )
        }
    }
}

@Composable
private fun HeldRow(held: Boolean, yes: String, no: String) {
    SettingsRow(
        if (held) yes else no,
        icon = if (held) Icons.Filled.CheckCircle else Icons.Filled.Info,
        tint = if (held) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** A thing the run needs, whether it's there (a tick, or a warning), and the button that gets it if not. */
@Composable
private fun NeedRow(title: String, ok: Boolean, okText: String, notText: String, fix: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Icon(
            if (ok) Icons.Filled.CheckCircle else Icons.Filled.Warning,
            contentDescription = null,
            tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Body(if (ok) okText else notText)
            if (!ok) fix()
        }
    }
}

@Composable
private fun TextSection(title: Int, body: String) {
    SettingsSection(stringResource(title)) {
        Padded { Body(body) }
    }
}

@Composable
private fun Padded(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable
private fun Heading(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun Body(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A command as it runs, word for word. */
@Composable
private fun Command(command: String) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
        Text(
            // A zero-width space after each dot, shown only: a line breaks there, not in the middle of a word.
            command.replace(".", ".\u200B"),
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}

private fun open(context: Context, intent: Intent) {
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private fun appDetails(context: Context): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))

private fun notificationSettings(context: Context): Intent =
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

private fun developerOptionsOn(context: Context): Boolean =
    Settings.Global.getInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1

/** On a Wi-Fi network: Wireless debugging works on one only. */
private fun onWifi(context: Context): Boolean = runCatching {
    val manager = context.getSystemService(ConnectivityManager::class.java)
    manager.allNetworks.any { manager.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true }
}.getOrDefault(false)
