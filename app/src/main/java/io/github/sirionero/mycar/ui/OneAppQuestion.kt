package io.github.sirionero.mycar.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.DialogProperties
import io.github.sirionero.mycar.R

/**
 * Before Android's audio question offers one app or the whole screen (from Android 16, with the yes kept
 * after the drive: KeptYesRules.oneApp): what to pick, and what it means. Android's question speaks of one
 * app; the car gets the sound of every app all the same, and the notifications keep their text. Only Next:
 * Android's question has its own Cancel.
 */
@Composable
fun OneAppQuestionDialog(onNext: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        title = { Text(stringResource(R.string.audio_one_app_title)) },
        text = { Text(stringResource(R.string.audio_one_app_text)) },
        confirmButton = { TextButton(onClick = onNext) { Text(stringResource(R.string.common_next)) } },
    )
}
