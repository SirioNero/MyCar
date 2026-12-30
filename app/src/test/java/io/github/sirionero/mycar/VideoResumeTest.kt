package io.github.sirionero.mycar

import io.github.sirionero.mycar.VideoResume.Admit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The picture after the car hands its screen back: from a keyframe on, and not held for long. */
class VideoResumeTest {

    @Test
    fun `with no wait every frame goes`() {
        val resume = VideoResume()
        assertEquals(Admit.SEND, resume.admit(keyFrame = false, now = 1_000))
        assertEquals(Admit.SEND, resume.admit(keyFrame = true, now = 1_033))
        assertFalse(resume.waiting)
    }

    @Test
    fun `after the car's screen the frames wait for a keyframe`() {
        val resume = VideoResume()
        resume.begin(now = 10_000)
        assertTrue(resume.waiting)
        // Frames already in the encoder: not keyframes, held back.
        assertEquals(Admit.HOLD, resume.admit(keyFrame = false, now = 10_020))
        assertEquals(Admit.HOLD, resume.admit(keyFrame = false, now = 10_053))
        assertEquals(2, resume.held)
        // The keyframe asked for: it goes, and the frames after it.
        assertEquals(Admit.RESUMED, resume.admit(keyFrame = true, now = 10_086))
        assertFalse(resume.waiting)
        assertEquals(Admit.SEND, resume.admit(keyFrame = false, now = 10_120))
    }

    @Test
    fun `a keyframe first goes at once`() {
        val resume = VideoResume()
        resume.begin(now = 0)
        assertEquals(Admit.RESUMED, resume.admit(keyFrame = true, now = 33))
        assertEquals(0, resume.held)
    }

    @Test
    fun `a late keyframe is asked for again, once`() {
        val resume = VideoResume()
        resume.begin(now = 5_000)
        assertFalse(resume.askAgain(now = 5_499))
        assertTrue(resume.askAgain(now = 5_500))
        assertFalse(resume.askAgain(now = 6_000))
        // No wait, nothing to ask.
        resume.admit(keyFrame = true, now = 6_100)
        assertFalse(resume.askAgain(now = 7_000))
    }

    @Test
    fun `with no keyframe in time the frames go as they come`() {
        val resume = VideoResume()
        resume.begin(now = 0)
        assertEquals(Admit.HOLD, resume.admit(keyFrame = false, now = VideoResume.GIVE_UP_MS - 1))
        assertEquals(Admit.GAVE_UP, resume.admit(keyFrame = false, now = VideoResume.GIVE_UP_MS))
        assertFalse(resume.waiting)
        assertEquals(Admit.SEND, resume.admit(keyFrame = false, now = VideoResume.GIVE_UP_MS + 33))
        // Past myCar's periodic keyframe (MyCarRunner.PERIODIC_KEYFRAME_MS, 5 s): that one comes first.
        assertTrue(VideoResume.GIVE_UP_MS > 5_000)
    }

    @Test
    fun `the car's screen again starts a new wait`() {
        val resume = VideoResume()
        resume.begin(now = 0)
        resume.admit(keyFrame = false, now = 10)
        assertTrue(resume.askAgain(now = 600))
        resume.begin(now = 1_000)
        assertEquals(0, resume.held)
        assertEquals(200L, resume.waitedMs(now = 1_200))
        assertTrue(resume.askAgain(now = 1_500))
    }
}
