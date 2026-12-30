package io.github.sirionero.mycar.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Remember my choice": how long Android's yes is kept after a drive, and the offer after a restart. */
class KeptYesTest {

    private val min = 60_000L
    private val hour = 60 * min
    private val day = 24 * hour

    @Test
    fun `during the drive keeps it ten minutes after the drive's end`() {
        val end = 1_000_000L
        assertEquals(end + 10 * min, KeptYesRules.goesAt(KeepYes.DRIVE, end))
        assertFalse(KeptYesRules.expired(KeepYes.DRIVE, end, end + 9 * min))
        assertTrue(KeptYesRules.expired(KeepYes.DRIVE, end, end + 10 * min))
    }

    @Test
    fun `a few hours keeps it four hours after the drive's end`() {
        val end = 5L
        assertFalse(KeptYesRules.expired(KeepYes.HOURS, end, end + 4 * hour - 1))
        assertTrue(KeptYesRules.expired(KeepYes.HOURS, end, end + 4 * hour))
    }

    @Test
    fun `until a restart never goes by itself`() {
        assertNull(KeptYesRules.goesAt(KeepYes.REBOOT, 0L))
        assertFalse(KeptYesRules.expired(KeepYes.REBOOT, 0L, 365 * day))
        // A shortened length (the CI's) doesn't make it go either.
        assertFalse(KeptYesRules.expired(KeepYes.REBOOT, 0L, 365 * day, afterDriveMs = 1L))
    }

    @Test
    fun `a shortened length counts from the same drive's end`() {
        assertEquals(120L + 20_000L, KeptYesRules.goesAt(KeepYes.DRIVE, 120L, afterDriveMs = 20_000L))
        assertTrue(KeptYesRules.expired(KeepYes.HOURS, 0L, 20_000L, afterDriveMs = 20_000L))
    }

    @Test
    fun `a shorter setting chosen later can end it at once`() {
        // Kept until a restart since a drive two hours ago, then "during the drive" chosen: it goes now.
        val end = 0L
        assertTrue(KeptYesRules.expired(KeepYes.DRIVE, end, end + 2 * hour))
        // "A few hours" instead: two more hours.
        assertFalse(KeptYesRules.expired(KeepYes.HOURS, end, end + 2 * hour))
    }

    @Test
    fun `after a restart the question is offered only to who keeps the yes until a restart`() {
        val now = 100 * day
        assertTrue(KeptYesRules.prepareAfterBoot(KeepYes.REBOOT, now - day, now))
        assertFalse(KeptYesRules.prepareAfterBoot(KeepYes.HOURS, now - day, now))
        assertFalse(KeptYesRules.prepareAfterBoot(KeepYes.DRIVE, now - day, now))
    }

    @Test
    fun `after a restart nobody whose sound never went through myCar lately is asked`() {
        val now = 100 * day
        assertFalse(KeptYesRules.prepareAfterBoot(KeepYes.REBOOT, 0L, now))
        assertFalse(KeptYesRules.prepareAfterBoot(KeepYes.REBOOT, now - 31 * day, now))
        assertTrue(KeptYesRules.prepareAfterBoot(KeepYes.REBOOT, now - 30 * day, now))
        // A clock set back since: still lately.
        assertTrue(KeptYesRules.prepareAfterBoot(KeepYes.REBOOT, now + hour, now))
    }

    @Test
    fun `a boot completed with no restart of the phone isn't taken for one`() {
        // The phone restarted since the last capture: its count of starts moved on.
        assertTrue(KeptYesRules.restarted(bootNow = 8, bootAtCapture = 7, bootOffered = null))
        // Android 15 on: myCar stopped by hand and opened again is sent "boot completed" in the same start.
        assertFalse(KeptYesRules.restarted(bootNow = 7, bootAtCapture = 7, bootOffered = null))
        // Offered once for this start: not again when myCar is stopped and opened later in it.
        assertFalse(KeptYesRules.restarted(bootNow = 8, bootAtCapture = 7, bootOffered = 8))
        // The next restart is offered for again.
        assertTrue(KeptYesRules.restarted(bootNow = 9, bootAtCapture = 7, bootOffered = 8))
    }

    @Test
    fun `where the count of the phone's starts can't be read the clock tells a restart`() {
        val capture = 50 * day
        // The phone started an hour after the last capture: a restart.
        assertTrue(KeptYesRules.restarted(null, null, null, startedAt = capture + hour, lastCaptureAt = capture))
        // It started before that capture: the same start, myCar only stopped and opened again.
        assertFalse(KeptYesRules.restarted(null, null, null, startedAt = capture - hour, lastCaptureAt = capture))
        // Offered since this start already: not again in it.
        assertFalse(
            KeptYesRules.restarted(null, null, null, startedAt = capture + hour, lastCaptureAt = capture, lastOfferAt = capture + 2 * hour),
        )
        // The start after that one is offered for again.
        assertTrue(
            KeptYesRules.restarted(null, null, null, startedAt = capture + day, lastCaptureAt = capture, lastOfferAt = capture + 2 * hour),
        )
        // A count kept at the capture but not readable now, or the other way round: the clock too.
        assertFalse(KeptYesRules.restarted(bootNow = null, bootAtCapture = 7, bootOffered = null, startedAt = capture - hour, lastCaptureAt = capture))
        assertTrue(KeptYesRules.restarted(bootNow = 8, bootAtCapture = null, bootOffered = null, startedAt = capture + hour, lastCaptureAt = capture))
        // The count wins over a clock set forward since: no restart.
        assertFalse(KeptYesRules.restarted(bootNow = 7, bootAtCapture = 7, bootOffered = null, startedAt = capture + hour, lastCaptureAt = capture))
        // Nothing to go by at all: a restart, as before.
        assertTrue(KeptYesRules.restarted(null, null, null))
    }

    @Test
    fun `with every car on Bluetooth the yes isn't worth keeping`() {
        // No car known yet: every car's route decides.
        assertTrue(KeptYesRules.worthKeeping(everyCar = true, cars = emptyList()))
        assertFalse(KeptYesRules.worthKeeping(everyCar = false, cars = emptyList()))
        // Cars that follow every car's route.
        assertTrue(KeptYesRules.worthKeeping(everyCar = true, cars = listOf(null, null)))
        assertFalse(KeptYesRules.worthKeeping(everyCar = false, cars = listOf(null, null)))
        // One car of its own through myCar, the rest on Bluetooth: kept for that car.
        assertTrue(KeptYesRules.worthKeeping(everyCar = false, cars = listOf(null, true)))
        assertTrue(KeptYesRules.worthKeeping(everyCar = false, cars = listOf(false, true)))
        // The only car set to Bluetooth from its own screen, every car's route still Automatic: nothing to keep it for.
        assertFalse(KeptYesRules.worthKeeping(everyCar = true, cars = listOf(false)))
        // Two cars, one on Bluetooth and one following Automatic: kept.
        assertTrue(KeptYesRules.worthKeeping(everyCar = true, cars = listOf(false, null)))
        assertFalse(KeptYesRules.worthKeeping(everyCar = true, cars = listOf(false, false)))
    }

    @Test
    fun `a yes with no use goes only once the drive is over`() {
        // The car still connected: the sound moved to Bluetooth by a tap may come back by the next one.
        assertFalse(KeptYesRules.letGoUnused(worth = false, carConnected = true))
        // The drive over with every car on Bluetooth: it goes, as before.
        assertTrue(KeptYesRules.letGoUnused(worth = false, carConnected = false))
        // Worth keeping: it stays, with a car or without.
        assertFalse(KeptYesRules.letGoUnused(worth = true, carConnected = true))
        assertFalse(KeptYesRules.letGoUnused(worth = true, carConnected = false))
    }

    @Test
    fun `an unknown or missing setting is the default`() {
        assertEquals(KeepYes.DEFAULT, KeepYes.of(null))
        assertEquals(KeepYes.DEFAULT, KeepYes.of("forever"))
        assertEquals(KeepYes.HOURS, KeepYes.of("hours"))
        assertEquals(KeepYes.DRIVE, KeepYes.of("drive"))
    }

    @Test
    fun `with the permission from a computer and the screen over the lock, the yes lasts the drive`() {
        for (keep in KeepYes.entries) {
            assertEquals(KeepYes.DRIVE, KeptYesRules.inEffect(keep, answeredWithoutWindow = true, opensOverLock = true))
        }
    }

    @Test
    fun `without one of the two, the yes is kept as set`() {
        for (keep in KeepYes.entries) {
            // No permission: Android asks, and the kept yes spares the question.
            assertEquals(keep, KeptYesRules.inEffect(keep, answeredWithoutWindow = false, opensOverLock = true))
            assertEquals(keep, KeptYesRules.inEffect(keep, answeredWithoutWindow = false, opensOverLock = false))
            // The permission, but no screen over the lock: the kept yes is what starts the sound in a pocket.
            assertEquals(keep, KeptYesRules.inEffect(keep, answeredWithoutWindow = true, opensOverLock = false))
        }
    }

    @Test
    fun `from Android 16, a yes kept after the drive is asked for one app`() {
        for (sdk in listOf(36, 37)) {
            assertTrue(KeptYesRules.oneApp(sdk, KeepYes.HOURS, answeredWithoutWindow = false))
            assertTrue(KeptYesRules.oneApp(sdk, KeepYes.REBOOT, answeredWithoutWindow = false))
            // Kept for the drive only: the whole screen, one tap as before.
            assertFalse(KeptYesRules.oneApp(sdk, KeepYes.DRIVE, answeredWithoutWindow = false))
            // Android answers with no window: no question shows.
            assertFalse(KeptYesRules.oneApp(sdk, KeepYes.REBOOT, answeredWithoutWindow = true))
        }
    }

    @Test
    fun `up to Android 15 the question is for the whole screen`() {
        for (sdk in 31..35) {
            for (keep in KeepYes.entries) assertFalse(KeptYesRules.oneApp(sdk, keep, answeredWithoutWindow = false))
        }
    }
}
