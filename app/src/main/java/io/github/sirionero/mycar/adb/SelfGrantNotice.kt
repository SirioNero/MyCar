package io.github.sirionero.mycar.adb

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import io.github.sirionero.mycar.MyCarActivity
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.StatusIcon
import io.github.sirionero.mycar.Words
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * myCar's notification while it gives itself the permissions (SelfGrant): the field for the pairing code.
 * Android's pairing window stays open only while Settings is in front, so the code is typed in the shade,
 * over it, not in myCar's own screen. Then each step, and the end: what to do next.
 */
internal object SelfGrantNotice {

    private const val CHANNEL = "mycar_wireless_debugging"
    private const val ID = 61
    const val KEY_CODE = "code"
    const val ACTION_CODE = "io.github.sirionero.mycar.adb.CODE"
    const val ACTION_CANCEL = "io.github.sirionero.mycar.adb.CANCEL"

    /** Which job the field is for: myCar's process may have ended while the driver was in Android's settings. */
    const val EXTRA_JOB = "job"

    /** Opens myCar's screen for it (MyCarActivity reads it). */
    const val ACTION_OPEN = "io.github.sirionero.mycar.WITHOUT_A_COMPUTER"

    private val asked = MutableStateFlow(0)

    /** Counts the opens from the notification: the phone's screen goes to "Without a computer" at each new one. */
    val openAsked: StateFlow<Int> = asked.asStateFlow()

    fun opened() {
        asked.value++
    }

    /** Android's settings at Wireless debugging (Developer options, its row lit). */
    fun wirelessDebuggingIntent(): Intent =
        Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
            .putExtra(":settings:fragment_args_key", "toggle_adb_wireless")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun show(context: Context, state: SelfGrant.State) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (state is SelfGrant.State.Idle) {
            manager.cancel(ID)
            return
        }
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, Words.get(R.string.no_computer_channel), NotificationManager.IMPORTANCE_DEFAULT).apply {
                setSound(null, null)
                enableVibration(false)
            },
        )
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MyCarActivity::class.java).setAction(ACTION_OPEN),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val builder = Notification.Builder(context, CHANNEL)
            .setSmallIcon(StatusIcon.drive)
            .setContentIntent(open)
            .setOnlyAlertOnce(true)
            .setLocalOnly(true)
        when (state) {
            is SelfGrant.State.Waiting -> {
                val commands = SelfGrant.commands(context, state.job).joinToString("\n")
                builder.setContentTitle(Words.get(R.string.no_computer_note_type))
                    .setContentText(Words.get(R.string.no_computer_note_type_detail))
                    .setStyle(Notification.BigTextStyle().bigText(
                        Words.get(R.string.no_computer_note_type_detail) + "\n\n" + Words.get(R.string.no_computer_note_runs, commands),
                    ))
                    .setOngoing(true)
                    .setTimeoutAfter(SelfGrant.WAIT_MS)
                    .addAction(codeAction(context, state.job))
                    .addAction(cancelAction(context))
            }
            is SelfGrant.State.Working -> {
                builder.setContentTitle(Words.get(
                    when (state.step) {
                        SelfGrant.Step.FINDING -> R.string.no_computer_note_finding
                        SelfGrant.Step.PAIRING -> R.string.no_computer_note_pairing
                        SelfGrant.Step.RUNNING -> R.string.no_computer_note_running
                    },
                )).setProgress(0, 0, true).setOngoing(true)
            }
            is SelfGrant.State.Done -> {
                val title = if (state.job == SelfGrant.Job.GIVE) R.string.no_computer_note_given else R.string.no_computer_note_taken_back
                val detail = Words.get(R.string.no_computer_note_done_detail)
                builder.setContentTitle(Words.get(title))
                    .setContentText(detail)
                    .setStyle(Notification.BigTextStyle().bigText(detail))
                    .setAutoCancel(true)
                    .addAction(Notification.Action.Builder(
                        null, Words.get(R.string.no_computer_open_wireless_debugging),
                        PendingIntent.getActivity(context, 1, wirelessDebuggingIntent(), PendingIntent.FLAG_IMMUTABLE),
                    ).build())
            }
            is SelfGrant.State.Failed -> {
                val detail = Words.get(why(state.why))
                builder.setContentTitle(Words.get(R.string.no_computer_note_failed))
                    .setContentText(detail)
                    .setStyle(Notification.BigTextStyle().bigText(detail))
                if (retryable(state.why)) {
                    builder.setOngoing(true).setTimeoutAfter(SelfGrant.WAIT_MS).addAction(codeAction(context, state.job)).addAction(cancelAction(context))
                } else {
                    builder.setAutoCancel(true)
                }
            }
            SelfGrant.State.Idle -> Unit
        }
        runCatching { manager.notify(ID, builder.build()) }
    }

    fun cancel(context: Context) {
        context.getSystemService(NotificationManager::class.java).cancel(ID)
    }

    /** What went wrong, for the notification and the screen. */
    fun why(why: SelfGrant.Why): Int = when (why) {
        SelfGrant.Why.NOT_A_CODE -> R.string.no_computer_why_not_a_code
        SelfGrant.Why.NO_PAIRING_WINDOW -> R.string.no_computer_why_no_window
        SelfGrant.Why.NO_LOCAL_NETWORK -> R.string.no_computer_why_local_network
        SelfGrant.Why.WRONG_CODE -> R.string.no_computer_why_wrong_code
        SelfGrant.Why.NO_CONNECTION -> R.string.no_computer_why_no_connection
        SelfGrant.Why.REFUSED -> R.string.no_computer_why_refused
        SelfGrant.Why.COMMAND_FAILED -> R.string.no_computer_why_command
        SelfGrant.Why.BROKE -> R.string.no_computer_why_broke
    }

    /** Whether typing a code again can help, with Android's window open again. */
    fun retryable(why: SelfGrant.Why): Boolean = why != SelfGrant.Why.COMMAND_FAILED && why != SelfGrant.Why.NO_LOCAL_NETWORK

    private fun codeAction(context: Context, job: SelfGrant.Job): Notification.Action {
        val input = RemoteInput.Builder(KEY_CODE).setLabel(Words.get(R.string.no_computer_note_code_label)).build()
        // Mutable, so that Android can put the typed code in: explicit, to myCar's own receiver.
        val reply = PendingIntent.getBroadcast(
            context, 2,
            Intent(context, SelfGrantReceiver::class.java).setAction(ACTION_CODE).putExtra(EXTRA_JOB, job.name),
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return Notification.Action.Builder(null, Words.get(R.string.no_computer_note_type_action), reply)
            .addRemoteInput(input)
            .build()
    }

    private fun cancelAction(context: Context): Notification.Action {
        val cancel = PendingIntent.getBroadcast(
            context, 3,
            Intent(context, SelfGrantReceiver::class.java).setAction(ACTION_CANCEL),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Action.Builder(null, Words.get(R.string.common_cancel), cancel).build()
    }
}

/** The notification's field and its Cancel (not exported: only myCar's own PendingIntents reach it). */
class SelfGrantReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            SelfGrantNotice.ACTION_CODE -> {
                val text = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(SelfGrantNotice.KEY_CODE)?.toString().orEmpty()
                val job = runCatching { SelfGrant.Job.valueOf(intent.getStringExtra(SelfGrantNotice.EXTRA_JOB).orEmpty()) }.getOrNull()
                // The work takes a few seconds: the broadcast is held open until it's done, so Android keeps myCar running.
                val pending = goAsync()
                SelfGrant.codeTyped(context, text, job) { pending.finish() }
            }
            SelfGrantNotice.ACTION_CANCEL -> SelfGrant.cancel(context)
        }
    }
}
