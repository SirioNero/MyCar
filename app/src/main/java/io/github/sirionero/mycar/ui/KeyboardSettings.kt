package io.github.sirionero.mycar.ui

import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.car.KeyboardLayout
import io.github.sirionero.mycar.car.KeyboardSetting

/** "Keyboard" on the phone, in Car screen: the letters of the car's keyboard (car/KeyboardSetting.kt). */
@Composable
internal fun KeyboardRow() {
    val context = LocalContext.current
    remember { KeyboardSetting.init(context) }
    val choice by KeyboardSetting.choice.collectAsState()
    var open by remember { mutableStateOf(false) }
    val options = listOf(Pick(KeyboardLayout.AUTO, stringResource(R.string.car_keyboard_auto))) +
        KeyboardLayout.entries.map { Pick(it.id, it.shownName) }
    SettingsRow(
        stringResource(R.string.car_keyboard_title),
        Modifier.clickable { open = true },
        subtitle = options.firstOrNull { it.value == choice }?.label ?: options.first().label,
    )
    if (open) {
        PickDialog(
            stringResource(R.string.car_keyboard_title),
            options,
            choice,
            onPick = {
                open = false
                KeyboardSetting.set(context, it)
            },
            onDismiss = { open = false },
            note = stringResource(R.string.car_keyboard_note),
        )
    }
}
