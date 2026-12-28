package io.github.sirionero.mycar.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.places.NearbyChoice
import io.github.sirionero.mycar.places.PlaceNearby
import io.github.sirionero.mycar.places.PlaceSearch
import io.github.sirionero.mycar.places.PlaceService

/**
 * Settings > General > Home: the map behind the Home on or off, the service a place is looked up
 * with, and whether the zone the map shows goes with a search's words. Each says what leaves the
 * phone: the map is downloaded from OpenFreeMap while the Home shows, the words of a search go to
 * the service when Search is pressed, the zone goes with them only if the driver said so.
 */
@Composable
internal fun HomeMapSection() {
    val context = LocalContext.current
    val wanted by remember { HomeMapSetting.wanted(context) }.collectAsStateWithLifecycle()
    val canDraw = remember { HomeMapSetting.canDraw(context) }
    val leftOff by remember { HomeMapGuard.leftOff(context) }.collectAsStateWithLifecycle()
    var service by remember { mutableStateOf(PlaceSearch.service(context)) }
    var writing by remember { mutableStateOf(false) }
    SettingsSection(stringResource(R.string.settings_home_title)) {
        SwitchRow(
            stringResource(R.string.settings_home_map),
            checked = wanted && canDraw && !leftOff,
            subtitle = stringResource(
                when {
                    !canDraw -> R.string.settings_home_map_cannot
                    wanted && leftOff -> R.string.home_map_left_off
                    wanted -> R.string.settings_home_map_on
                    else -> R.string.settings_home_map_off
                },
            ),
            // A phone that can't draw the map has nothing to turn on.
            enabled = canDraw,
        ) {
            if (canDraw) {
                // Turned on again after it was left off: tried again.
                if (it) HomeMapGuard.tryAgain(context)
                HomeMapSetting.set(context, it)
            }
        }
        SettingsDivider()
        SettingsRow(
            stringResource(R.string.settings_place_search),
            Modifier.clickable { writing = true },
            // An address someone wrote themselves is shown as its host alone.
            subtitle = PlaceService.host(service).let { host ->
                if (PlaceService.isPublic(service)) stringResource(R.string.settings_place_search_public, host) else host
            },
        )
        SettingsDivider()
        // The answer to the question the Home asks at the first search, to change here. With no map
        // there is no zone to send, whatever was answered.
        val nearby by remember { PlaceNearby.choice(context) }.collectAsStateWithLifecycle()
        val mapOn = wanted && canDraw && !leftOff
        SwitchRow(
            stringResource(R.string.settings_place_near),
            checked = mapOn && nearby == NearbyChoice.NEAR,
            subtitle = stringResource(
                when {
                    !mapOn -> R.string.settings_place_near_no_map
                    nearby == NearbyChoice.NEAR -> R.string.settings_place_near_on
                    else -> R.string.settings_place_near_off
                },
            ),
            enabled = mapOn,
        ) { if (mapOn) PlaceNearby.set(context, it) }
    }
    if (writing) {
        PlaceServiceDialog(
            service = service,
            onKeep = { written ->
                val kept = PlaceSearch.setService(context, written)
                if (kept) {
                    service = PlaceSearch.service(context)
                    writing = false
                }
                kept
            },
            onDismiss = { writing = false },
        )
    }
}

/** Where searches go: the address written, or Photon's public server again. */
@Composable
private fun PlaceServiceDialog(service: String, onKeep: (String) -> Boolean, onDismiss: () -> Unit) {
    var written by remember { mutableStateOf(if (PlaceService.isPublic(service)) "" else service) }
    var refused by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_place_search)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.settings_place_search_text), style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = written,
                    onValueChange = { written = it; refused = false },
                    singleLine = true,
                    label = { Text(stringResource(R.string.settings_place_search_address)) },
                    placeholder = { Text(PlaceService.PUBLIC) },
                    isError = refused,
                    supportingText = if (refused) {
                        { Text(stringResource(R.string.settings_place_search_bad)) }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { if (!onKeep(written)) refused = true }) { Text(stringResource(R.string.common_ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        },
    )
}
