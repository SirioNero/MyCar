package io.github.sirionero.mycar.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.sirionero.mycar.AppSettings
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.wireless.WirelessLink

/**
 * What the wireless start-up needs: Bluetooth to reach the car, nearby Wi-Fi to join its network,
 * local network to talk to it. Location only before Android 13, where joining a Wi-Fi network
 * needs it: from 13 nearby Wi-Fi does it (declared never for location). Asked together with the
 * approximate one, since Android drops a request for the precise location alone.
 */
private val WIRELESS_PERMISSIONS = buildList {
    add(Manifest.permission.BLUETOOTH_CONNECT)
    if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.NEARBY_WIFI_DEVICES)
    // Android 17 silently drops traffic to local addresses, the car included, without it.
    if (Build.VERSION.SDK_INT >= 37) add("android.permission.ACCESS_LOCAL_NETWORK")
    if (Build.VERSION.SDK_INT < 33) {
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
    }
}.toTypedArray()

/**
 * Wireless Android Auto, from the Home: pick the paired car, and myCar connects to it over Bluetooth
 * and Wi-Fi. What the tap starts and what it may have to say, apart from what is tapped: the Home's
 * round status button and its "Connect wirelessly" both start it ([connect]), [WirelessStartNotes]
 * says what stands in the way, [WirelessStartDialog] asks which car.
 */
@Stable
internal class WirelessStart(
    private val granted: () -> Boolean,
    private val ask: () -> Unit,
    private val enabled: () -> Boolean,
    private val paired: () -> List<BluetoothDevice>,
) {
    var devices by mutableStateOf<List<BluetoothDevice>?>(null)
    var denied by mutableStateOf(false)
    // "Use myCar in the car" off: the car's network was joined and then dropped without a word,
    // and the card kept spinning on "reaching" the car.
    var switchedOff by mutableStateOf(false)

    /** The tap: the cars to pick from, or first what Android or myCar's own switch still hold back. */
    fun connect() {
        denied = false
        if (!enabled()) {
            switchedOff = true
            return
        }
        if (granted()) devices = paired() else ask()
    }
}

@Composable
internal fun rememberWirelessStart(): WirelessStart {
    val context = LocalContext.current
    fun granted() = WIRELESS_PERMISSIONS.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }
    val holder = remember { arrayOfNulls<WirelessStart>(1) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val start = holder[0] ?: return@rememberLauncherForActivityResult
        if (granted()) start.devices = WirelessLink.pairedDevices(context) else start.denied = true
    }
    val start = remember {
        WirelessStart(
            granted = { granted() },
            ask = { ask.launch(WIRELESS_PERMISSIONS) },
            enabled = { AppSettings.myCarEnabled(context) },
            paired = { WirelessLink.pairedDevices(context) },
        ).also { holder[0] = it }
    }
    // Allowed in Android's settings meanwhile: the note about the permission goes.
    LifecycleResumeEffect(Unit) {
        if (start.denied && granted()) start.denied = false
        if (start.switchedOff && AppSettings.myCarEnabled(context)) start.switchedOff = false
        onPauseOrDispose { }
    }
    return start
}

/** What stands in the way of a wireless start, with the way round it; nothing when nothing does. */
@Composable
internal fun WirelessStartNotes(start: WirelessStart) {
    val context = LocalContext.current
    if (start.denied) {
        // Named as Android names them: on Android 12 it can be the precise location still off (the
        // setup takes the approximate one), with Nearby devices already allowed.
        val ok = { p: String -> ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED }
        val location = setOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        val missing = buildList {
            if (WIRELESS_PERMISSIONS.any { it !in location && !ok(it) }) add(stringResource(R.string.setup_group_nearby_devices))
            if (WIRELESS_PERMISSIONS.any { it in location && !ok(it) }) {
                // Approximate allowed, precise not: Android shows Location as allowed, and its "Use
                // precise location" switch is what's off.
                add(stringResource(if (ok(Manifest.permission.ACCESS_COARSE_LOCATION)) R.string.setup_group_precise_location else R.string.setup_group_location))
            }
        }
        Text(
            if (missing.isEmpty() || missing == listOf(stringResource(R.string.setup_group_nearby_devices))) {
                stringResource(R.string.wireless_button_denied)
            } else {
                stringResource(R.string.setup_drive_still_off, missing.joinToString(stringResource(R.string.common_list_separator)))
            },
            style = MaterialTheme.typography.bodyMedium,
        )
        // Once Android stops asking, the only way back is the app's own permission settings.
        TextButton(
            onClick = {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                    )
                }
            },
            modifier = Modifier.padding(bottom = 4.dp),
        ) { Text(stringResource(R.string.wireless_button_enable_permission)) }
    }
    if (start.switchedOff) {
        Text(
            stringResource(R.string.wireless_button_switched_off),
            style = MaterialTheme.typography.bodyMedium,
        )
        TextButton(
            onClick = {
                AppSettings.setMyCarEnabled(context, true)
                start.switchedOff = false
            },
            modifier = Modifier.padding(bottom = 4.dp),
        ) { Text(stringResource(R.string.wireless_button_turn_on)) }
    }
}

/** Which car: the paired ones, as Android knows them. */
@Composable
internal fun WirelessStartDialog(start: WirelessStart) {
    val context = LocalContext.current
    start.devices?.let { list ->
        AlertDialog(
            onDismissRequest = { start.devices = null },
            title = { Text(stringResource(R.string.wireless_button_which_car)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (list.isEmpty()) {
                        // With Bluetooth off Android lists no paired device at all.
                        val off = context.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == false
                        Text(
                            if (off) {
                                stringResource(R.string.wireless_button_bluetooth_off)
                            } else {
                                stringResource(R.string.wireless_button_not_paired)
                            },
                        )
                    }
                    list.forEach { device ->
                        Text(
                            WirelessLink.shownName(device),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    start.devices = null
                                    // myCar is on screen at the tap: the car map's position, before the phone locks.
                                    io.github.sirionero.mycar.host.LocationKeepAlive.holdForDrive(context, untilStartUpEnds = true)
                                    WirelessLink.start(context, device)
                                }
                                .padding(vertical = 14.dp),
                        )
                    }
                    // The car has to be paired before it shows up here, and pairing happens in Android's settings.
                    if (list.isNotEmpty()) {
                        Text(
                            stringResource(R.string.wireless_button_not_listed),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    start.devices = null
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }) { Text(stringResource(R.string.home_bluetooth_settings)) }
            },
            confirmButton = { TextButton(onClick = { start.devices = null }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
}
