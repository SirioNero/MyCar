package io.github.sirionero.mycar.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.adb.SelfGrant
import io.github.sirionero.mycar.mirror.TouchRelayService

/**
 * Settings > Connection: Android's own permissions that help the car's audio through myCar. myCar touch in
 * Accessibility (issue #50: a link there, with what it's for), and the two permissions a computer gives,
 * given here without one (ui/NoComputerScreen.kt).
 */
@Composable
internal fun WithoutAComputerSection(onOpenNoComputer: () -> Unit) {
    val context = LocalContext.current
    var looked by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { looked++ }
    val touch = remember(looked) { TouchRelayService.enabled }
    val held = remember(looked) { SelfGrant.held(context) }
    SettingsSection(
        stringResource(R.string.settings_android_permissions),
        footer = stringResource(R.string.settings_touch_for) +
            if (touch) "" else " " + stringResource(R.string.settings_touch_restricted),
    ) {
        SettingsRow(
            stringResource(R.string.no_computer_row),
            Modifier.clickable(onClick = onOpenNoComputer),
            subtitle = stringResource(
                when {
                    // Before Android 14 it opens on the commands for a computer, and says why.
                    !SelfGrant.available && SelfGrant.missing(held) -> R.string.no_computer_row_from_14
                    !SelfGrant.missing(held) -> R.string.no_computer_row_given
                    held.projectMedia || held.secureSettings -> R.string.no_computer_row_partly
                    else -> R.string.no_computer_row_not_given
                },
            ),
            icon = ImageVector.vectorResource(R.drawable.sym_key),
            trailing = { Arrow() },
        )
        SettingsDivider()
        // Right above the note under the section, which is about it.
        SettingsRow(
            stringResource(R.string.settings_touch_title),
            Modifier.clickable { openTouchSettings(context) },
            subtitle = stringResource(if (touch) R.string.common_on else R.string.common_off),
            icon = ImageVector.vectorResource(R.drawable.sym_touch_app),
            trailing = { Arrow() },
        )
    }
}

@Composable
private fun Arrow() = Icon(
    Icons.AutoMirrored.Filled.KeyboardArrowRight,
    contentDescription = null,
    tint = MaterialTheme.colorScheme.onSurfaceVariant,
)

/** myCar touch's own page in Android's Accessibility, or the list if Android doesn't open it. */
private fun openTouchSettings(context: Context) {
    val component = ComponentName(context, TouchRelayService::class.java).flattenToString()
    // Settings.ACTION_ACCESSIBILITY_DETAILS_SETTINGS, by name: not in the public SDK. Settings opens the service's own
    // page for the app that owns it, and the list otherwise.
    val details = Intent("android.settings.ACCESSIBILITY_DETAILS_SETTINGS")
        .putExtra(Intent.EXTRA_COMPONENT_NAME, component)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(details) }.onFailure {
        runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
