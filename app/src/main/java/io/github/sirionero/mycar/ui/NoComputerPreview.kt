package io.github.sirionero.mycar.ui

import android.app.Activity
import android.os.SystemClock
import io.github.sirionero.mycar.BuildConfig
import io.github.sirionero.mycar.adb.SelfGrant

/**
 * The debug build's CI shots of Permissions without a computer in each state, with nothing run
 * (.github/no-computer.sh): --es noComputerState waiting|working|done|partly|taken-back|failed|failed-command|gone.
 */
internal object NoComputerPreview {

    fun apply(from: Activity?) {
        if (!BuildConfig.DEBUG) return
        val activity = from ?: return
        val name = activity.intent?.getStringExtra("noComputerState") ?: return
        val give = SelfGrant.Job.GIVE
        val commands = SelfGrant.commands(activity, give)
        val ran = commands.map { SelfGrant.Ran(it, 0, "") }
        val state = when (name) {
            "waiting" -> SelfGrant.State.Waiting(give, SystemClock.elapsedRealtime())
            "working" -> SelfGrant.State.Working(give, SelfGrant.Step.PAIRING)
            "done" -> SelfGrant.State.Done(give, ran, SelfGrant.Held(projectMedia = true, secureSettings = true))
            "partly" -> SelfGrant.State.Done(give, ran, SelfGrant.Held(projectMedia = true, secureSettings = false))
            "taken-back" -> SelfGrant.State.Done(
                SelfGrant.Job.TAKE_BACK,
                SelfGrant.commands(activity, SelfGrant.Job.TAKE_BACK).map { SelfGrant.Ran(it, 0, "") },
                SelfGrant.Held(projectMedia = false, secureSettings = false),
            )
            "failed" -> SelfGrant.State.Failed(give, SelfGrant.Why.WRONG_CODE)
            "failed-command" -> SelfGrant.State.Failed(
                give,
                SelfGrant.Why.COMMAND_FAILED,
                listOf(
                    SelfGrant.Ran(commands[0], 0, ""),
                    SelfGrant.Ran(commands[1], 255, "Exception occurred while executing 'grant': java.lang.SecurityException: grant: not allowed"),
                ),
            )
            "gone" -> SelfGrant.State.Gone(give)
            else -> return
        }
        SelfGrant.preview(state)
    }
}
