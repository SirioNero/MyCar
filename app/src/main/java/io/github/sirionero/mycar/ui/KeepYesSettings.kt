package io.github.sirionero.mycar.ui

import android.content.Intent
import android.os.SystemClock
import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.sirionero.mycar.MyCarActivity
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.SessionStatus
import io.github.sirionero.mycar.audio.AudioCaptureService
import io.github.sirionero.mycar.audio.AudioRoute
import io.github.sirionero.mycar.audio.CarAudio
import io.github.sirionero.mycar.audio.KeepYes
import io.github.sirionero.mycar.audio.KeptYes
import io.github.sirionero.mycar.audio.LockedAudioAsk
import io.github.sirionero.mycar.audio.PrepareCarAudio

/**
 * "Remember my choice" on the phone, under the car's audio route (Settings > Connection > Car
 * audio): how long myCar keeps Android's yes after a drive (audio/KeptYes.kt), the yes kept now with
 * Stop, or, with none kept and no drive, the question asked now, at home.
 */
@Composable
internal fun KeepYesRows(route: AudioRoute) {
    val context = LocalContext.current
    remember { KeptYes.init(context) }
    val keep by KeptYes.setting.collectAsState()
    val kept by KeptYes.kept.collectAsState()
    val capture by CarAudio.capture.collectAsState()
    val session by SessionStatus.state.collectAsState()
    var open by remember { mutableStateOf(false) }
    val options = listOf(
        Pick(KeepYes.DRIVE, stringResource(R.string.keep_yes_drive)),
        Pick(KeepYes.HOURS, stringResource(R.string.keep_yes_hours)),
        Pick(KeepYes.REBOOT, stringResource(R.string.keep_yes_reboot)),
    )
    // Android answers with no window and myCar asks over the lock: kept only around the drive (KeptYesRules.inEffect).
    val inEffect = remember(keep, kept) { KeptYes.inEffect(context) }
    // Android answers with no window, but myCar can't ask over the lock: the yes kept is what starts the sound with
    // the phone in a pocket, and with it Android's red sign stays. myCar touch (or a car that connects by itself) is
    // what lets it go with the drive: said here, where the red sign is chosen.
    val noWindowOnly = remember(keep, kept) {
        keep != KeepYes.DRIVE && LockedAudioAsk.answeredWithoutWindow(context) && !LockedAudioAsk.mayOpenOverLock(context)
    }
    SettingsRow(
        stringResource(R.string.keep_yes_title),
        Modifier.clickable { open = true },
        subtitle = when {
            inEffect != keep -> stringResource(R.string.keep_yes_no_window, stringResource(R.string.keep_yes_drive))
            noWindowOnly -> options.firstOrNull { it.value == keep }?.label.orEmpty() + "\n" + stringResource(
                R.string.keep_yes_no_window_touch,
                stringResource(R.string.accessibility_touch_label),
                stringResource(R.string.settings_android_permissions),
                stringResource(R.string.settings_wireless_auto),
            )
            else -> options.firstOrNull { it.value == keep }?.label
        },
    )
    if (open) {
        PickDialog(
            stringResource(R.string.keep_yes_title),
            options,
            keep,
            onPick = {
                open = false
                KeptYes.set(context, it)
            },
            onDismiss = { open = false },
            note = stringResource(R.string.keep_yes_phone_note),
        )
    }
    val now = kept
    // A drive under way asks for itself, and its capture runs on the yes: nothing to answer here.
    val driving = session.phase == SessionStatus.Phase.PROJECTING || session.phase == SessionStatus.Phase.CONNECTING
    if (now != null) {
        SettingsDivider()
        SettingsRow(
            stringResource(R.string.keep_yes_kept_now),
            subtitle = now.goesAt?.let { goesAt ->
                // On the clock since boot: as a time of day, as the phone writes it.
                val at = System.currentTimeMillis() + (goesAt - SystemClock.elapsedRealtime())
                stringResource(R.string.keep_yes_kept_until, android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(at)))
            } ?: stringResource(R.string.keep_yes_kept_reboot),
            trailing = {
                TextButton(onClick = { AudioCaptureService.stop() }) { Text(stringResource(R.string.service_notification_stop)) }
            },
        )
    } else if (route != AudioRoute.BLUETOOTH && capture == CarAudio.Capture.OFF && !driving) {
        SettingsDivider()
        // With the permission given once Android asks nothing: the yes is only prepared.
        val noQuestion = remember(keep, kept) { LockedAudioAsk.answeredWithoutWindow(context) }
        SettingsRow(
            stringResource(if (noQuestion) R.string.keep_yes_prepare_title else R.string.keep_yes_ask_now),
            Modifier.clickable {
                // myCar's own screen asks Android's question (MyCarActivity.prepareCarAudio).
                context.startActivity(Intent(context, MyCarActivity::class.java).setAction(PrepareCarAudio.ACTION))
            },
            subtitle = stringResource(if (noQuestion) R.string.keep_yes_prepare_now_detail else R.string.keep_yes_ask_now_detail),
        )
    }
}
