package io.github.sirionero.mycar

import android.app.Notification
import android.os.Build

/**
 * Roger in the status bar: the small icon of myCar's own notifications (the drive's, the car map's
 * position during it, the car's audio, the yes kept, the phone's screen shared), ic_stat_roger. From
 * Android 16 the drive's notification also asks to be promoted while the car shows myCar: Android
 * then puts Roger in a chip of its own beside the clock (a promoted ongoing
 * notification: ongoing, a title, no custom view, not colorized, a channel above IMPORTANCE_MIN and
 * POST_PROMOTED_NOTIFICATIONS, which the driver can turn off for myCar). Android hides the chip while
 * myCar is on the phone's screen and with the phone locked.
 */
object StatusIcon {

    /** Debug builds only (the CI's "roger-status"): the icons from before Roger, to compare. */
    @Volatile var testBefore: Boolean = false

    /** Debug builds only: the drive's notification not asking for the chip, to compare. */
    @Volatile var testNoChip: Boolean = false

    /** Debug builds only: a short text beside Roger in the chip, to compare. */
    @Volatile var testChipText: String? = null

    val drive: Int get() = if (testBefore) R.drawable.sym_directions_car else R.drawable.ic_stat_roger
    val audio: Int get() = if (testBefore) android.R.drawable.ic_lock_silent_mode_off else R.drawable.ic_stat_roger
    val location: Int get() = if (testBefore) android.R.drawable.ic_menu_mylocation else R.drawable.ic_stat_roger
    val mirror: Int get() = if (testBefore) android.R.drawable.ic_menu_view else R.drawable.ic_stat_roger

    /** The drive's notification while the car shows myCar: asks Android 16 for the chip beside the clock. */
    fun promoteDrive(builder: Notification.Builder) {
        if (Build.VERSION.SDK_INT < 36 || testNoChip) return
        // Notification.EXTRA_REQUEST_PROMOTED_ONGOING and EXTRA_SHORT_CRITICAL_TEXT, by name: the builder's
        // own methods for them depend on a flag of the platform.
        builder.extras.putBoolean("android.requestPromotedOngoing", true)
        testChipText?.let { builder.extras.putString("android.shortCriticalText", it) }
    }
}
