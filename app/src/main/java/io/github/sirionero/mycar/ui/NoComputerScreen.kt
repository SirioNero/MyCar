package io.github.sirionero.mycar.ui

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.sirionero.mycar.LocalNetwork
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.adb.SelfGrant
import io.github.sirionero.mycar.adb.SelfGrantNotice
import io.github.sirionero.mycar.audio.LockedAudioAsk

/**
 * "Without a computer" (Settings > Connection, and How to connect): everything about the two permissions
 * and Android's Wireless debugging first, the exact commands, then what's needed and Start. myCar presses
 * nothing in Android's settings: the driver turns Wireless debugging on, opens its pairing window and types
 * the code in myCar's notification (adb/SelfGrant.kt).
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
    val askNearby = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { looked++ }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { looked++ }
    LaunchedEffect(state) { if (state is SelfGrant.State.Done) SelfGrant.seen(context) }
    val busy = state is SelfGrant.State.Working
    val ready = developer && wifi && nearby && notifications && !busy

    fun begin(job: SelfGrant.Job) {
        SelfGrant.start(context, job)
        runCatching { context.startActivity(SelfGrantNotice.wirelessDebuggingIntent()) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.no_computer_title)) },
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
            Text(stringResource(R.string.no_computer_intro), style = MaterialTheme.typography.bodyLarge)

            SettingsSection(stringResource(R.string.no_computer_commands_title)) {
                Padded {
                    val commands = SelfGrant.commands(context, SelfGrant.Job.GIVE)
                    Command(commands[0])
                    Body(stringResource(R.string.no_computer_cmd_media))
                    if (!overLock) Body(stringResource(R.string.no_computer_lock_note))
                    Spacer(Modifier.height(4.dp))
                    Command(commands[1])
                    Body(stringResource(R.string.no_computer_cmd_settings))
                }
            }
            TextSection(R.string.no_computer_what_title, R.string.no_computer_what)
            TextSection(R.string.no_computer_risks_title, R.string.no_computer_risks)
            SettingsSection(stringResource(R.string.no_computer_once_title)) {
                Padded {
                    Body(stringResource(R.string.no_computer_once))
                    SelfGrant.commands(context, SelfGrant.Job.TAKE_BACK).forEach { Command(it) }
                }
            }

            SettingsSection(stringResource(R.string.no_computer_held_title)) {
                HeldRow(held.projectMedia, R.string.no_computer_held_media_yes, R.string.no_computer_held_media_no)
                SettingsDivider()
                HeldRow(held.secureSettings, R.string.no_computer_held_settings_yes, R.string.no_computer_held_settings_no)
            }

            SettingsSection(stringResource(R.string.no_computer_steps_title), footer = stringResource(R.string.no_computer_start_how)) {
                NeedRow(R.string.no_computer_step_dev, developer, R.string.no_computer_step_dev_on, R.string.no_computer_step_dev_off) {
                    FilledTonalButton(onClick = { open(context, Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)) }) {
                        Text(stringResource(R.string.no_computer_open_about))
                    }
                }
                SettingsDivider()
                NeedRow(R.string.no_computer_step_wifi, wifi, R.string.no_computer_step_wifi_on, R.string.no_computer_step_wifi_off) {
                    FilledTonalButton(onClick = { open(context, Intent(Settings.ACTION_WIFI_SETTINGS)) }) {
                        Text(stringResource(R.string.common_open))
                    }
                }
                if (LocalNetwork.asked) {
                    SettingsDivider()
                    NeedRow(R.string.setup_group_nearby_devices, nearby, R.string.no_computer_step_nearby_on, R.string.no_computer_step_nearby_off) {
                        FilledTonalButton(onClick = { askNearby.launch(LocalNetwork.PERMISSION) }) {
                            Text(stringResource(R.string.common_allow))
                        }
                    }
                }
                if (!notifications) {
                    SettingsDivider()
                    NeedRow(R.string.no_computer_step_notifications, false, R.string.no_computer_step_nearby_on, R.string.no_computer_step_notifications_off) {
                        FilledTonalButton(onClick = { askNotifications.launch(android.Manifest.permission.POST_NOTIFICATIONS) }) {
                            Text(stringResource(R.string.common_allow))
                        }
                    }
                }
            }

            StateCard(state)

            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { begin(SelfGrant.Job.GIVE) }, enabled = ready) {
                    Text(stringResource(R.string.no_computer_start))
                }
                if (held.projectMedia || held.secureSettings) {
                    OutlinedButton(onClick = { begin(SelfGrant.Job.TAKE_BACK) }, enabled = ready) {
                        Text(stringResource(R.string.no_computer_take_back))
                    }
                }
                if (state is SelfGrant.State.Waiting || state is SelfGrant.State.Failed) {
                    OutlinedButton(onClick = { SelfGrant.cancel(context) }) { Text(stringResource(R.string.common_cancel)) }
                }
            }

            TextSection(R.string.no_computer_after_title, R.string.no_computer_after) {
                FilledTonalButton(
                    onClick = { open(context, SelfGrantNotice.wirelessDebuggingIntent()) },
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                ) { Text(stringResource(R.string.no_computer_open_wireless_debugging)) }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** Where it stands: waiting for the code, each step, what Android answered, or what went wrong. */
@Composable
private fun StateCard(state: SelfGrant.State) {
    when (state) {
        SelfGrant.State.Idle -> Unit
        // The notification goes after SelfGrant.WAIT_MS: so does the wait.
        is SelfGrant.State.Waiting -> if (android.os.SystemClock.elapsedRealtime() - state.since < SelfGrant.WAIT_MS) {
            Card { Body(stringResource(R.string.no_computer_state_waiting)) }
        }
        is SelfGrant.State.Working -> Card {
            Body(stringResource(
                when (state.step) {
                    SelfGrant.Step.FINDING -> R.string.no_computer_note_finding
                    SelfGrant.Step.PAIRING -> R.string.no_computer_note_pairing
                    SelfGrant.Step.RUNNING -> R.string.no_computer_note_running
                },
            ))
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        is SelfGrant.State.Done -> Card {
            Text(
                stringResource(if (state.job == SelfGrant.Job.GIVE) R.string.no_computer_state_given else R.string.no_computer_state_taken_back),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Answers(state.ran)
        }
        is SelfGrant.State.Failed -> Card {
            Text(stringResource(R.string.no_computer_note_failed), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Body(stringResource(SelfGrantNotice.why(state.why)))
            Answers(state.ran)
        }
    }
}

/** Each command, and what Android answered to it. */
@Composable
private fun Answers(ran: List<SelfGrant.Ran>) {
    if (ran.isEmpty()) return
    Text(stringResource(R.string.no_computer_android_said), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    ran.forEach { r ->
        Command(r.command)
        Body(
            (r.output.ifEmpty { stringResource(R.string.no_computer_nothing_said) }) +
                (r.exitCode?.takeIf { it != 0 }?.let { " · " + stringResource(R.string.no_computer_exit, it) } ?: ""),
        )
    }
}

@Composable
private fun HeldRow(held: Boolean, yes: Int, no: Int) {
    SettingsRow(
        stringResource(if (held) yes else no),
        icon = if (held) Icons.Filled.CheckCircle else Icons.Filled.Info,
        tint = if (held) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** A thing the run needs, whether it's there, and the button that gets it if not. */
@Composable
private fun NeedRow(title: Int, ok: Boolean, okText: Int, notText: Int, fix: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        Body(stringResource(if (ok) okText else notText))
        if (!ok) fix()
    }
}

@Composable
private fun TextSection(title: Int, body: Int, after: @Composable ColumnScope.() -> Unit = {}) {
    SettingsSection(stringResource(title)) {
        Padded { Body(stringResource(body)) }
        after()
    }
}

@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) {
    SettingsCard { Padded(content) }
}

@Composable
private fun Padded(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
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
            command,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}

private fun open(context: Context, intent: Intent) {
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private fun developerOptionsOn(context: Context): Boolean =
    Settings.Global.getInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1

/** On a Wi-Fi network: Wireless debugging works on one only. */
private fun onWifi(context: Context): Boolean = runCatching {
    val manager = context.getSystemService(ConnectivityManager::class.java)
    manager.allNetworks.any { manager.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true }
}.getOrDefault(false)
