package io.github.sirionero.mycar.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.car.DockDiagram
import io.github.sirionero.mycar.car.DockPlace
import io.github.sirionero.mycar.car.DockSetting

/**
 * Where the car's dock goes, from the phone: the same four pictures as in the car's Settings, on the
 * same key, so a choice here moves the dock on the car screen at once.
 */
@Composable
internal fun DockPlaceSection() {
    val current by DockSetting.place.collectAsState()
    SettingsSection(stringResource(R.string.car_dock_place), footer = stringResource(R.string.car_dock_place_detail)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DockPlace.entries.forEach { place ->
                val chosen = place == current
                val scheme = MaterialTheme.colorScheme
                val shape = RoundedCornerShape(12.dp)
                Column(
                    Modifier
                        .weight(1f)
                        .clip(shape)
                        .selectable(chosen, role = Role.RadioButton) { DockSetting.set(place) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .border(if (chosen) 3.dp else 1.dp, if (chosen) scheme.primary else scheme.outlineVariant, shape),
                        contentAlignment = Alignment.Center,
                    ) {
                        DockDiagram(place, if (chosen) scheme.primary else scheme.onSurfaceVariant, Modifier.size(width = 56.dp, height = 36.dp))
                    }
                    Text(
                        stringResource(place.label),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium,
                        color = if (chosen) scheme.primary else scheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
