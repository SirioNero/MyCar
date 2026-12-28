package io.github.sirionero.mycar.audio

import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build

/** Android's question for the car's audio: what myCar asks Android to offer the driver. */
object AudioQuestion {

    /**
     * Debug builds only (the CI's "kept-previews"): true or false for Android's own choice or the whole
     * screen alone, whatever the rule; null for the rule (KeptYesRules.oneApp).
     */
    @Volatile var testChoice: Boolean? = null

    /** Debug builds only (the CI's "kept-previews"): the capture's service not brought up for the answer, as before. */
    @Volatile var testNoWait: Boolean = false

    /** Debug builds only (the CI's "kept-previews"): the answer handled this much later, the app picked surely in front. */
    @Volatile var testAnswerLateMs: Long = 0L

    /** Whether this question offers Android's choice, one app put first (see [KeptYesRules.oneApp]). */
    fun oneApp(context: Context): Boolean = testChoice ?: KeptYesRules.oneApp(
        Build.VERSION.SDK_INT,
        KeptYes.inEffect(context),
        answeredWithoutWindow = LockedAudioAsk.answeredWithoutWindow(context),
    )

    fun intent(manager: MediaProjectionManager, oneApp: Boolean): Intent = when {
        Build.VERSION.SDK_INT < 34 -> manager.createScreenCaptureIntent()
        oneApp -> manager.createScreenCaptureIntent(MediaProjectionConfig.createConfigForUserChoice())
        // The whole screen as the only choice: one tap on Start, with no list of apps to pick from first.
        else -> manager.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
    }
}
