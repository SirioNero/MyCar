package io.github.sirionero.mycar.audio

/**
 * How long myCar keeps Android's yes to the audio question ("Remember my choice").
 *
 * The yes is a MediaProjection: it lives in the system, not in a file, for as long as myCar's
 * process keeps a foreground service of type mediaProjection with it, and goes with a restart of
 * the phone. Kept, the next drive's capture starts on it with no question: through drops of the
 * car's Wi-Fi, stops, and later drives.
 */
enum class KeepYes(val id: String, val afterDriveMs: Long?) {
    /** As before, plus the car coming back soon: a dropped Wi-Fi, a short stop. */
    DRIVE("drive", 10 * 60_000L),

    /** A few hours after the drive: the way back the same day. */
    HOURS("hours", 4 * 60 * 60_000L),

    /** Until the phone restarts. */
    REBOOT("reboot", null);

    companion object {
        val DEFAULT = REBOOT

        fun of(id: String?): KeepYes = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/** The rules, with no Android: tried on the JVM (KeptYesTest). */
object KeptYesRules {

    /** How recent a capture has to be for the question to be offered after the phone starts. */
    const val PREPARE_WITHIN_MS = 30L * 24 * 60 * 60_000L

    /**
     * When the yes kept since a drive ended at [endedAt] goes (both on the clock since boot), or
     * null for never: until the phone restarts. [afterDriveMs] replaces the setting's own length
     * (debug builds, for the CI).
     */
    fun goesAt(keep: KeepYes, endedAt: Long, afterDriveMs: Long? = keep.afterDriveMs): Long? =
        if (keep == KeepYes.REBOOT) null else afterDriveMs?.let { endedAt + it }

    /** The yes kept since [endedAt] has to go at [now]. */
    fun expired(keep: KeepYes, endedAt: Long, now: Long, afterDriveMs: Long? = keep.afterDriveMs): Boolean =
        goesAt(keep, endedAt, afterDriveMs)?.let { now >= it } ?: false

    /**
     * After the phone starts: offer to answer Android's question now, at home, rather than in the
     * car. Only when the yes is meant to last until a restart, and the sound has gone through myCar
     * lately ([lastCaptureAt], on the wall clock, 0 for never): a driver on Bluetooth is never asked.
     */
    fun prepareAfterBoot(keep: KeepYes, lastCaptureAt: Long, now: Long): Boolean =
        keep == KeepYes.REBOOT && lastCaptureAt > 0 && now - lastCaptureAt <= PREPARE_WITHIN_MS

    /**
     * Whether Android's "boot completed" is the phone restarted, and one not offered for yet. From
     * Android 15 an app taken out of the stopped state (stopped by hand in Android's settings, or by
     * a phone that stops the apps swiped away, then opened) is sent the same broadcast with no
     * restart at all, and "The phone restarted" came up at every opening. [bootNow] is Android's
     * count of the phone's starts, [bootAtCapture] that count at the last capture, [bootOffered] at
     * the last offer; null where it couldn't be read or was never kept, and then it's taken for a
     * restart, as before.
     */
    fun restarted(bootNow: Int?, bootAtCapture: Int?, bootOffered: Int?): Boolean =
        bootNow == null || (bootNow != bootAtCapture && bootNow != bootOffered)

    /**
     * Whether a kept yes can still serve a drive. [everyCar]: the car audio route chosen for every car
     * takes the sound through myCar (Automatic or Through myCar, not Bluetooth). [cars]: the same for
     * each car myCar knows, from the route kept for it, or null where it follows every car's. With
     * every car on Bluetooth no drive captures, and the yes is let go at once rather than kept, with
     * Android's sign of a shared screen on, for nothing. No car known yet: every car's route decides.
     */
    fun worthKeeping(everyCar: Boolean, cars: Collection<Boolean?>): Boolean =
        if (cars.isEmpty()) everyCar else cars.any { it ?: everyCar }
}
