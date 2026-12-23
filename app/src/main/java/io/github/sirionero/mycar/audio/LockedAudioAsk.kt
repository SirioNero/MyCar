package io.github.sirionero.mycar.audio

import android.app.Activity
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import io.github.sirionero.mycar.MyCarLog

/**
 * Android's audio question with the phone locked, for a phone that answers it with no window: the
 * driver allowed myCar for good from a computer (`appops set … PROJECT_MEDIA allow`, in How to
 * connect). Android then answers at once, but only to a screen in front, and myCar's own screen
 * behind the lock waited for the phone to be unlocked: no sound until then (issue #50).
 *
 * [AudioAskActivity] is a see-through screen over the lock screen that asks, takes the answer and goes.
 * Android lets myCar open it from behind the lock only with a reason of its own: myCar's
 * accessibility service on, or a car allowed to connect by itself (an app with a companion device).
 * Without one nothing opens, and the question waits for the phone to be unlocked, as before.
 */
object LockedAudioAsk {

    /** How long the screen over the lock has to come up before the question goes back to waiting. */
    private const val OPEN_MS = 3_000L

    /** When [AudioAskActivity] was asked for; 0 while it isn't (or it came, or didn't). */
    @Volatile private var askedAt = 0L

    /** Whether Android answers the audio question with no window: PROJECT_MEDIA allowed for myCar. */
    fun answeredWithoutWindow(context: Context): Boolean = runCatching {
        context.getSystemService(AppOpsManager::class.java)
            .unsafeCheckOpNoThrow("android:project_media", Process.myUid(), context.packageName) == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

    /**
     * Whether Android lets myCar open its screen over the lock from the background: myCar's
     * accessibility service on, or a car allowed to connect by itself (a companion device).
     */
    fun mayOpenOverLock(context: Context): Boolean =
        io.github.sirionero.mycar.mirror.TouchRelayService.enabled || io.github.sirionero.mycar.wireless.WirelessAuto.anyCar(context)

    /**
     * myCar's screen isn't in front, and Android would answer with no window: the question is asked
     * from over the lock screen now. True when tried; the caller keeps waiting for the unlock anyway,
     * in case Android doesn't let the screen open.
     */
    fun askOverLock(context: Context, noScreen: () -> Unit = {}): Boolean {
        if (!answeredWithoutWindow(context)) return false
        val now = SystemClock.elapsedRealtime()
        if (askedAt != 0L && now - askedAt < OPEN_MS) return true
        askedAt = now
        MyCarLog.i("audio: Android answers with no window (PROJECT_MEDIA) - asking from over the lock screen")
        runCatching {
            context.startActivity(
                Intent(context, AudioAskActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
            )
        }.onFailure {
            askedAt = 0L
            MyCarLog.w("audio: could not open the screen over the lock: ${it.message}")
            return false
        }
        Handler(Looper.getMainLooper()).postDelayed({
            if (askedAt == now) {
                askedAt = 0L
                MyCarLog.w(
                    "audio: Android didn't open myCar's screen over the lock (no accessibility service, no car " +
                        "allowed to connect by itself) - the question waits for the phone to be unlocked",
                )
                // The car says to open myCar, as without the permission.
                if (CarAudio.capture.value == CarAudio.Capture.ASKING) noScreen()
            }
        }, OPEN_MS)
        return true
    }

    internal fun opened() {
        askedAt = 0L
    }
}

/** See [LockedAudioAsk]: asks Android's audio question from over the lock screen, and goes. */
class AudioAskActivity : Activity() {

    private var asked = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LockedAudioAsk.opened()
        setShowWhenLocked(true)
        // The answer comes only to a screen in front, and a phone asleep in a pocket has none: lit for
        // a moment, as for the assistant (AssistantUnlockActivity). The lock stays.
        setTurnScreenOn(true)
        // A drive that no longer wants the sound (gone meanwhile), or a question already answered.
        if (!CarAudio.stillWanted || CarAudio.capture.value != CarAudio.Capture.ASKING) {
            MyCarLog.i("audio: nothing to ask over the lock screen any more")
            finish()
            return
        }
        ask()
    }

    private fun ask() {
        if (asked) return
        asked = true
        // Answered with no window (PROJECT_MEDIA): no choice shows, the whole screen as before.
        val intent = AudioQuestion.intent(getSystemService(MediaProjectionManager::class.java), oneApp = false)
        MyCarLog.i("audio: Android's question asked from over the lock screen")
        runCatching {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, REQUEST)
        }.onFailure {
            MyCarLog.e("audio: could not ask from over the lock screen", it)
            finish()
        }
    }

    @Deprecated("Activity result API of the platform Activity")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST) return
        if (resultCode == RESULT_OK && data != null) {
            MyCarLog.i("audio: Android said yes over the lock screen")
            if (CarAudio.stillWanted) {
                AudioCaptureService.start(this, resultCode, data)
                CarAudio.waitsForMyCar(false)
            } else {
                // The car went meanwhile: the yes is kept for the next drive ("Remember my choice").
                MyCarLog.i("audio: capture allowed with no drive wanting it - the yes is kept for the next one")
                AudioCaptureService.prepare(this, resultCode, data)
            }
        } else {
            // Not a "no" of the driver's: Android asked with a window after all (PROJECT_MEDIA taken
            // back meanwhile). The question waits for myCar's screen, as before.
            MyCarLog.w("audio: Android didn't answer over the lock screen - the question waits for the unlock")
        }
        finish()
    }

    private companion object {
        const val REQUEST = 7
    }
}
