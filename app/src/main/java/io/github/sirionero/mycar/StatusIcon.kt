package io.github.sirionero.mycar

import android.app.Notification
import android.os.Build

/**
 * Roger in the status bar: the small icon of myCar's own notifications (the drive's, the car map's
 * position during it, the car's audio, the yes kept, the phone's screen shared), ic_stat_roger. The drive's
 * is an ongoing notification like any other (as OwnTracks' is): in the shade, its icon in the status bar
 * where the phone shows silent notifications' icons there.
 *
 * Until 0.8.6 the drive's notification asked Android 16 to promote it (Roger in a chip beside the clock).
 * From 0.8.7 it doesn't: in Android 17's SystemUI any chip beside the clock hides every other notification's
 * icon from the status bar (HomeStatusBarViewModel.isNotificationIconContainerVisible), and the chip was what
 * drivers found in the way. Debug builds can still ask for it, to compare ([testChip], the CI's "red-chip").
 */
object StatusIcon {

    /** Debug builds only (the CI's "roger-status"): the icons from before Roger, to compare. */
    @Volatile var testBefore: Boolean = false

    /** Debug builds only: the drive's notification asking for the chip beside the clock, as up to 0.8.6. */
    @Volatile var testChip: Boolean = false

    /** Debug builds only: a short text beside Roger in the chip, to compare. */
    @Volatile var testChipText: String? = null

    val drive: Int get() = if (testBefore) R.drawable.sym_directions_car else R.drawable.ic_stat_roger
    val audio: Int get() = if (testBefore) android.R.drawable.ic_lock_silent_mode_off else R.drawable.ic_stat_roger
    val location: Int get() = if (testBefore) android.R.drawable.ic_menu_mylocation else R.drawable.ic_stat_roger
    val mirror: Int get() = if (testBefore) android.R.drawable.ic_menu_view else R.drawable.ic_stat_roger

    /** The drive's notification while the car shows myCar: the chip beside the clock, in debug builds only ([testChip]). */
    fun promoteDrive(builder: Notification.Builder) {
        if (Build.VERSION.SDK_INT < 36 || !testChip) return
        // Notification.EXTRA_REQUEST_PROMOTED_ONGOING and EXTRA_SHORT_CRITICAL_TEXT, by name: the builder's
        // own methods for them depend on a flag of the platform.
        builder.extras.putBoolean("android.requestPromotedOngoing", true)
        testChipText?.let { builder.extras.putString("android.shortCriticalText", it) }
    }
}
