package io.github.sirionero.mycar.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.sirionero.mycar.MyCarLog
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.door.DoorPact
import io.github.sirionero.mycar.door.DoorSwitch

/**
 * In Music, with myGlass on this phone: whether its search may ask the services that are on here
 * (door/GlassDoor). The yes is mostly given in myGlass, on its own card, and shows here; this
 * switch says so, and turns it off. Without myGlass there is nothing to say, and no section.
 */
@Composable
internal fun GlassDoorSection() {
    val context = LocalContext.current
    val here = remember { DoorSwitch.myGlassIsHere(context) }
    if (!here) return
    remember { DoorSwitch.state(context) }
    val state by DoorSwitch.state.collectAsState()
    val on = state == DoorPact.READY
    SettingsSection("myGlass") {
        SwitchRow(
            stringResource(R.string.music_myglass_search),
            on,
            stringResource(if (on) R.string.music_myglass_on else R.string.music_myglass_off),
        ) {
            DoorSwitch.set(context, if (it) DoorPact.READY else DoorPact.OFF)
            MyCarLog.i("door: myGlass's search ${if (it) "let in" else "turned off"}, in Music")
        }
    }
}
