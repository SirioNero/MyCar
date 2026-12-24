package io.github.sirionero.mycar.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.sirionero.mycar.MyCarActivity
import io.github.sirionero.mycar.MyCarLog
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.Words

/**
 * After the phone restarts, Android's yes to the car's audio is gone: it lives in the system, and a
 * restart ends it. With "Remember my choice" set to keep it until a restart, and the sound gone
 * through myCar lately (KeptYesRules.prepareAfterBoot), a notification offers to answer Android's
 * question now, at home, rather than in the car: a tap opens myCar, which asks, and the yes is kept
 * for the next drive (MyCarActivity.prepareCarAudio).
 */
object PrepareCarAudio {

    /** MyCarActivity's action for the notification's tap. */
    const val ACTION = "io.github.sirionero.mycar.PREPARE_CAR_AUDIO"

    private const val NOTIFICATION_ID = 44

    /**
     * Android says it has just started, with the phone unlocked once (BOOT_COMPLETED): offered if it's
     * due. [restarted]: the phone did restart, and nothing was offered for this start yet. From
     * Android 15 the same broadcast comes when myCar leaves the stopped state (stopped by hand, then
     * opened) with no restart, and the notification said "The phone restarted" all the same.
     */
    fun offer(context: Context, restarted: Boolean = KeptYes.restartedSinceCapture(context)) {
        val keep = KeptYes.inEffect(context)
        val last = KeptYes.lastCaptureAt(context)
        if (!KeptYesRules.prepareAfterBoot(keep, last, System.currentTimeMillis())) return
        if (KeptYes.kept.value != null) return
        if (!restarted) {
            MyCarLog.i("audio: Android started myCar again with no restart of the phone - the question isn't offered")
            return
        }
        // Once for this start of the phone, whatever comes of it.
        KeptYes.noteOffered(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        // Notifications off for myCar (Android 13 on: the permission; Android 12: the switch in its settings).
        if (!manager.areNotificationsEnabled()) {
            MyCarLog.i("audio: the phone restarted - no notifications allowed, so the question waits for the next drive")
            return
        }
        manager.createNotificationChannel(
            NotificationChannel(AudioCaptureService.CHANNEL, Words.get(R.string.channel_audio), NotificationManager.IMPORTANCE_LOW),
        )
        val open = PendingIntent.getActivity(
            context, 2,
            Intent(context, MyCarActivity::class.java).setAction(ACTION).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val text = Words.get(R.string.keep_yes_prepare_text)
        val notification = Notification.Builder(context, AudioCaptureService.CHANNEL)
            .setContentTitle(Words.get(R.string.keep_yes_prepare_title))
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { manager.notify(NOTIFICATION_ID, notification) }
            .onSuccess { MyCarLog.i("audio: the phone restarted - offered to answer Android's question now, at home") }
            .onFailure { MyCarLog.w("audio: could not offer the question after the restart: ${it.message}") }
    }

    fun dismiss(context: Context) {
        runCatching { context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID) }
    }
}

/** The phone has started and been unlocked once: see [PrepareCarAudio]. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        PrepareCarAudio.offer(context.applicationContext)
    }
}
