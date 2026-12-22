package io.github.sirionero.mycar.audio

import android.content.Context
import io.github.sirionero.mycar.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The setting, what's kept now (for the screens), and the record of the last capture. */
object KeptYes {

    private const val KEY = "audio_keep_yes"
    private const val KEY_LAST_CAPTURE = "audio_last_capture_at"

    private val settingFlow = MutableStateFlow(KeepYes.DEFAULT)

    /** "Remember my choice": how long Android's yes is kept after a drive. */
    val setting: StateFlow<KeepYes> = settingFlow.asStateFlow()

    /** What's kept now, between drives; null while nothing is, or while the capture runs on it. */
    data class Kept(val keep: KeepYes, val goesAt: Long?)

    private val keptFlow = MutableStateFlow<Kept?>(null)
    val kept: StateFlow<Kept?> = keptFlow.asStateFlow()

    /** Debug builds only: the length of DRIVE and HOURS, shortened for the CI. */
    @Volatile var testAfterDriveMs: Long? = null

    @Volatile private var loaded = false

    fun init(context: Context) {
        if (loaded) return
        settingFlow.value = KeepYes.of(AppSettings.getString(context, KEY, KeepYes.DEFAULT.id))
        loaded = true
    }

    fun current(context: Context): KeepYes {
        init(context)
        return settingFlow.value
    }

    fun set(context: Context, keep: KeepYes) {
        init(context)
        if (settingFlow.value == keep) return
        settingFlow.value = keep
        AppSettings.putString(context, KEY, keep.id)
        // Kept from a drive already: the new length counts from that drive's end.
        AudioCaptureService.keepChanged()
    }

    /** The length of DRIVE and HOURS now (shortened in debug builds by the CI). */
    fun afterDriveMs(keep: KeepYes): Long? = testAfterDriveMs?.takeIf { keep != KeepYes.REBOOT } ?: keep.afterDriveMs

    /**
     * Whether any car can still take the sound through myCar (see [KeptYesRules.worthKeeping]): the
     * cars myCar has been in and those a route is kept for, each by its own route or every car's.
     */
    fun worthKeeping(): Boolean = runCatching {
        val everyCar = io.github.sirionero.mycar.car.CarSettings.everyCarRoute() != AudioRoute.BLUETOOTH
        val cars = io.github.sirionero.mycar.car.CarProfiles.cars.value.map { it.key }.toSet() + CarRoutes.keys()
        KeptYesRules.worthKeeping(everyCar, cars.map { key -> CarRoutes.routeFor(key)?.let { it != AudioRoute.BLUETOOTH } })
    }.getOrDefault(true)   // The settings not read yet: kept, as before.

    internal fun showKept(kept: Kept?) {
        keptFlow.value = kept
    }

    /** The capture has started: the sound goes through myCar on this phone (see KeptYesRules.prepareAfterBoot). */
    fun noteCapture(context: Context) {
        AppSettings.putString(context, KEY_LAST_CAPTURE, System.currentTimeMillis().toString())
    }

    fun lastCaptureAt(context: Context): Long =
        AppSettings.getString(context, KEY_LAST_CAPTURE, "0").toLongOrNull() ?: 0L
}
