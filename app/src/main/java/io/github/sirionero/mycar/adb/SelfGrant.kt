package io.github.sirionero.mycar.adb

import android.content.Context
import android.os.SystemClock
import io.github.sirionero.mycar.MyCarLog
import io.github.sirionero.mycar.audio.LockedAudioAsk
import io.github.sirionero.mycar.audio.ScreenShareGuard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The two permissions that How to connect gives from a computer (adb), given by myCar itself through
 * Android's Wireless debugging, once the driver has read what they do and started it
 * (ui/NoComputerScreen.kt): PROJECT_MEDIA (no more "Share your screen with myCar?") and
 * WRITE_SECURE_SETTINGS (ScreenShareGuard: notifications keep their text while the sound goes through
 * myCar). Or both taken back the same way.
 *
 * The driver does every step on Android's side: turns Wireless debugging on, opens its pairing window,
 * reads the six digits and types them in myCar's notification (SelfGrantNotice). myCar then, on its own
 * phone only (127.0.0.1): pairs with a key made for this run and kept in memory only, runs these
 * commands and no other, reads back from Android whether they took, and drops the key. The code goes
 * nowhere but into the pairing: not into a log, not into a file.
 */
internal object SelfGrant {

    enum class Job { GIVE, TAKE_BACK }

    /** Where it stands, for the screen and the notification. */
    sealed class State {
        object Idle : State()

        /** Waiting for the code, since [since] (on the clock since boot). */
        class Waiting(val job: Job, val since: Long) : State()

        class Working(val job: Job, val step: Step) : State()

        class Done(val job: Job, val ran: List<Ran>, val now: Held) : State()

        class Failed(val job: Job, val why: Why, val ran: List<Ran> = emptyList()) : State()

        /** The notification went before a code came (swiped away, or its time was up): Start again. */
        class Gone(val job: Job) : State()
    }

    enum class Step { FINDING, PAIRING, RUNNING }

    enum class Why {
        /** Not six digits. */
        NOT_A_CODE,

        /** No pairing window open on this phone (or Android 17 without the home network permission). */
        NO_PAIRING_WINDOW,
        NO_LOCAL_NETWORK,

        /** The code wasn't the one in the window. */
        WRONG_CODE,

        /** Paired, but Wireless debugging's own connection wasn't there (turned off meanwhile?). */
        NO_CONNECTION,

        /** adbd refused our key, or the shell. */
        REFUSED,

        /** A command answered with an error. */
        COMMAND_FAILED,

        /** Anything else: the connection broke. */
        BROKE,
    }

    /** One command and what Android answered. */
    class Ran(val command: String, val exitCode: Int?, val output: String)

    /** What myCar holds now, as Android says. */
    data class Held(val projectMedia: Boolean, val secureSettings: Boolean)

    private val stateFlow = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = stateFlow.asStateFlow()

    /** How long the notification waits for the code. */
    const val WAIT_MS = 10 * 60_000L

    private const val FIND_MS = 10_000L

    /**
     * Offered from Android 14. On Android 13, in CI's emulator, myCar paired with the phone and then its search
     * never saw Wireless debugging's connection, which adbd registers there itself ("_adb-tls-connect: none on
     * this phone in 10 s (0 seen...)", run 52991865883), while from Android 14 it went the whole way. Android 12
     * finds services the same way as 13. There the screen says so, and gives the two commands for a computer.
     */
    val available: Boolean get() = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE

    /** The second permission matters from Android 15: before, Android hides nothing while the screen is shared. */
    val secureSettingsNeeded: Boolean get() = android.os.Build.VERSION.SDK_INT >= 35

    /** Something this phone needs is missing: Start has work to do. */
    fun missing(held: Held): Boolean = !held.projectMedia || (secureSettingsNeeded && !held.secureSettings)

    enum class Outcome { GIVEN, TAKEN_BACK, PARTLY }

    /** What a run left, as Android says: what was asked for, or only part of it. */
    fun outcome(done: State.Done): Outcome = when (done.job) {
        Job.GIVE -> if (missing(done.now)) Outcome.PARTLY else Outcome.GIVEN
        Job.TAKE_BACK -> if (done.now.projectMedia || done.now.secureSettings) Outcome.PARTLY else Outcome.TAKEN_BACK
    }

    fun held(context: Context): Held = Held(
        projectMedia = LockedAudioAsk.answeredWithoutWindow(context),
        secureSettings = ScreenShareGuard.canLift(context),
    )

    /** The commands, exactly as they run (the screen and the notification show these strings). */
    fun commands(context: Context, job: Job): List<String> {
        val pkg = context.packageName
        return when (job) {
            Job.GIVE -> listOf(
                "appops set $pkg PROJECT_MEDIA allow",
                "pm grant $pkg android.permission.WRITE_SECURE_SETTINGS",
            )
            Job.TAKE_BACK -> listOf(
                "appops set $pkg PROJECT_MEDIA default",
                "pm revoke $pkg android.permission.WRITE_SECURE_SETTINGS",
            )
        }
    }

    /** The driver tapped Start: the notification with the field for the code goes up. */
    fun start(context: Context, job: Job) {
        stateFlow.value = State.Waiting(job, SystemClock.elapsedRealtime())
        MyCarLog.i("wireless debugging: waiting for the pairing code (${job.name.lowercase()})")
        SelfGrantNotice.show(context.applicationContext, stateFlow.value)
    }

    fun cancel(context: Context) {
        stateFlow.value = State.Idle
        SelfGrantNotice.cancel(context.applicationContext)
    }

    /** Only for the debug build's CI shots (ui/NoComputerPreview.kt): the screen in a given state, nothing run. */
    internal fun preview(state: State) {
        stateFlow.value = state
    }

    /** The notification went (swiped away, or its time was up) while it waited for a code. */
    fun noticeGone(context: Context) {
        val s = stateFlow.value
        val job = when {
            s is State.Waiting -> s.job
            s is State.Failed && SelfGrantNotice.retryable(s.why) -> s.job
            else -> return
        }
        MyCarLog.i("wireless debugging: the notification went before a code came")
        stateFlow.value = State.Gone(job)
    }

    /** The screen was looked at after the end: the result stays there, the notification goes. */
    fun seen(context: Context) {
        if (stateFlow.value is State.Done) SelfGrantNotice.cancel(context.applicationContext)
    }

    /**
     * The driver typed [text] in the notification: everything from here on a thread of its own, the
     * notification following each step. [finished] when done.
     */
    fun codeTyped(context: Context, text: String, fromNotice: Job?, finished: () -> Unit) {
        val app = context.applicationContext
        val job = when (val s = stateFlow.value) {
            is State.Waiting -> s.job
            is State.Failed -> s.job
            // myCar's process ended while the driver was in Android's settings: the notification says what for.
            State.Idle -> fromNotice
            else -> null
        }
        if (job == null) {
            // Typed again while it works, or after it's done: nothing to do.
            SelfGrantNotice.show(app, stateFlow.value)
            finished()
            return
        }
        val typed = PairingText.parse(text)
        if (typed == null) {
            fail(app, job, Why.NOT_A_CODE)
            finished()
            return
        }
        step(app, job, Step.FINDING)
        Thread({
            try {
                run(app, job, typed)
            } catch (t: Throwable) {
                MyCarLog.w("wireless debugging: ${t.javaClass.simpleName}")
                fail(app, job, Why.BROKE)
            } finally {
                finished()
            }
        }, "myCar-wireless-debugging").start()
    }

    private fun run(context: Context, job: Job, typed: PairingText.Typed) {
        val finder = AdbServiceFinder(context)
        var refused = false
        val pairing = finder.find(AdbServiceFinder.PAIRING, null, FIND_MS) { why -> refused = why == "permission" }
        val pairingPort = pairing?.port ?: typed.port
        if (pairingPort == null) {
            MyCarLog.i("wireless debugging: no pairing window found on this phone${if (refused) " (no home network permission)" else ""}")
            fail(context, job, if (refused) Why.NO_LOCAL_NETWORK else Why.NO_PAIRING_WINDOW)
            return
        }
        step(context, job, Step.PAIRING)
        // Made for this run and never written anywhere: it goes with this function.
        val key = AdbKey.generate()
        try {
            // It answers with the phone's GUID for Wireless debugging: not needed, the connection is found on this phone.
            WirelessDebug.pair(pairingPort, typed.code, key)
        } catch (e: PairingExchange.Refused) {
            MyCarLog.i("wireless debugging: pairing refused (${e.reason.name.lowercase()})")
            fail(context, job, if (e.reason == PairingExchange.Reason.WRONG_CODE) Why.WRONG_CODE else Why.REFUSED)
            return
        } catch (e: java.io.IOException) {
            MyCarLog.i("wireless debugging: pairing broke off (${e.javaClass.simpleName})")
            fail(context, job, if (pairing == null) Why.NO_PAIRING_WINDOW else Why.BROKE)
            return
        }
        MyCarLog.i("wireless debugging: paired with this phone")
        // Wireless debugging's own connection on this phone. It's named after the GUID the pairing gave, but on Android 13
        // the search found none by that name (CI): any on this phone will do, there is one, and myCar connects to
        // 127.0.0.1 all the same.
        val connect = finder.find(AdbServiceFinder.CONNECT, null, FIND_MS)
        if (connect == null) {
            MyCarLog.i("wireless debugging: its connection isn't there")
            fail(context, job, Why.NO_CONNECTION)
            return
        }
        step(context, job, Step.RUNNING)
        // Taking back the permission for protected settings while myCar has the protection of notifications
        // switched off (a capture or a kept yes) would leave it off for every app's screen share: put it back
        // first, while myCar may still write it. A capture under way keeps what Android decided at its start.
        if (job == Job.TAKE_BACK) ScreenShareGuard.restore(context)
        val commands = commands(context, job)
        val results = try {
            WirelessDebug.run(connect.port, key, commands)
        } catch (e: AdbProtocol.Failed) {
            MyCarLog.i("wireless debugging: the connection refused (${e.reason.name.lowercase()})")
            fail(context, job, Why.REFUSED)
            return
        } catch (e: java.io.IOException) {
            MyCarLog.i("wireless debugging: the connection broke off (${e.javaClass.simpleName})")
            fail(context, job, Why.BROKE)
            return
        }
        val ran = commands.zip(results) { command, r -> Ran(command, r.exitCode, (r.stdout + r.stderr).trim()) }
        val now = held(context)
        MyCarLog.i(
            "wireless debugging: ran ${ran.size} commands, exit ${ran.joinToString { it.exitCode?.toString() ?: "?" }}; " +
                "PROJECT_MEDIA allowed: ${now.projectMedia}, WRITE_SECURE_SETTINGS: ${now.secureSettings}",
        )
        if (ran.any { it.exitCode != 0 }) {
            fail(context, job, Why.COMMAND_FAILED, ran)
            return
        }
        stateFlow.value = State.Done(job, ran, now)
        SelfGrantNotice.show(context, stateFlow.value)
    }

    private fun step(context: Context, job: Job, step: Step) {
        stateFlow.value = State.Working(job, step)
        SelfGrantNotice.show(context, stateFlow.value)
    }

    private fun fail(context: Context, job: Job, why: Why, ran: List<Ran> = emptyList()) {
        stateFlow.value = State.Failed(job, why, ran)
        SelfGrantNotice.show(context, stateFlow.value)
    }
}
