package io.github.sirionero.mycar

/**
 * The picture's start again when the car hands its screen back (MyCarRunner.onVideoFocus), made like the
 * first start: Start and the codec config go out before any frame, and the frames go from a keyframe on, as
 * at the first start, whose first frame is the new encoder's keyframe. Frames already in the encoder when
 * the car came back are not keyframes, and a car whose decoder the Stop reset has nothing to decode them
 * from. Issue 61's Golf VIII (MIB3) confirmed none of the frames after its screen came back, though it was
 * switching off then: a change to try, not proven on a MIB3. No Android here, so it's tried on the JVM.
 *
 * A keyframe that's late doesn't hold the picture long: asked for again after [ASK_AGAIN_MS], and myCar's
 * periodic keyframe (every 5 s) comes too; past [GIVE_UP_MS] the frames go as they come, as before.
 */
internal class VideoResume(private val giveUpMs: Long = GIVE_UP_MS) {

    enum class Admit {
        /** Not waiting: the frame goes. */
        SEND,
        /** Waiting for a keyframe: held back. */
        HOLD,
        /** The keyframe the wait was for: it goes, and so do the frames after it. */
        RESUMED,
        /** None came in time: this frame goes, and the frames after it, as before this wait. */
        GAVE_UP,
    }

    /** When the wait began, on the clock the caller gives; null when there's none. */
    private var since: Long? = null
    private var askedAgain = false

    /** Frames held back in this wait. */
    var held = 0
        private set

    /** The car handed its screen back at [now]: frames wait for a keyframe. */
    @Synchronized
    fun begin(now: Long) {
        since = now
        held = 0
        askedAgain = false
    }

    @get:Synchronized
    val waiting: Boolean get() = since != null

    /** How long the wait has lasted at [now]; 0 with none. */
    @Synchronized
    fun waitedMs(now: Long): Long = since?.let { now - it } ?: 0L

    /** A frame from the encoder at [now]: whether it goes. */
    @Synchronized
    fun admit(keyFrame: Boolean, now: Long): Admit {
        val began = since ?: return Admit.SEND
        return when {
            keyFrame -> {
                since = null
                Admit.RESUMED
            }
            now - began >= giveUpMs -> {
                since = null
                Admit.GAVE_UP
            }
            else -> {
                held++
                Admit.HOLD
            }
        }
    }

    /** At [now]: whether to ask the encoder for its keyframe again (once a wait, [ASK_AGAIN_MS] in). */
    @Synchronized
    fun askAgain(now: Long): Boolean {
        val began = since ?: return false
        if (askedAgain || now - began < ASK_AGAIN_MS) return false
        askedAgain = true
        return true
    }

    companion object {
        /** A keyframe asked for comes in a frame or two: at 30 fps, half a second is many. */
        const val ASK_AGAIN_MS = 500L

        /** Past myCar's periodic keyframe (5 s) and a second more: the frames go as they come. */
        const val GIVE_UP_MS = 6_000L
    }
}
