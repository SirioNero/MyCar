package io.github.sirionero.mycar.audio

import android.content.Intent
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build

/** Android's question for the car's audio: what myCar asks Android to offer the driver. */
object AudioQuestion {

    /**
     * Debug builds only (the CI's "kept-previews"): Android's own choice between one app and the
     * whole screen, to see what each yes does to the phone's notifications.
     */
    @Volatile var testChoice: Boolean = false

    fun intent(manager: MediaProjectionManager): Intent = when {
        Build.VERSION.SDK_INT < 34 -> manager.createScreenCaptureIntent()
        testChoice -> manager.createScreenCaptureIntent(MediaProjectionConfig.createConfigForUserChoice())
        // The whole screen as the only choice: one tap on Start, with no list of apps to pick from first.
        else -> manager.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
    }
}
