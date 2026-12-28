package io.github.sirionero.mycar.door

import android.content.Context
import android.content.pm.PackageManager
import io.github.sirionero.mycar.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Whether myGlass's search may ask myCar's services: [DoorPact.ASK] until somebody says yes - on
 * myGlass's own card, or with the switch in the phone's Music settings - and off once turned off
 * there. Kept with myCar's settings.
 */
object DoorSwitch {
    private const val KEY = "myglass_door"
    private val flow = MutableStateFlow(DoorPact.ASK)
    private var read = false

    val state: StateFlow<String> = flow.asStateFlow()

    fun state(context: Context): String {
        if (!read) {
            read = true
            flow.value = DoorPact.state(AppSettings.everyCar(context, KEY, ""))
        }
        return flow.value
    }

    fun set(context: Context, state: String) {
        read = true
        flow.value = DoorPact.state(state)
        AppSettings.putString(context, KEY, flow.value)
    }

    /** Whether the myGlass the door would answer is on this phone: the real one, signed as myCar is. */
    fun myGlassIsHere(context: Context): Boolean = signedAsMyGlass(context, DoorPact.MYGLASS)

    fun signedAsMyGlass(context: Context, caller: String): Boolean = runCatching {
        context.packageManager.hasSigningCertificate(caller, DoorPact.certificate(), PackageManager.CERT_INPUT_SHA256)
    }.getOrDefault(false)
}
