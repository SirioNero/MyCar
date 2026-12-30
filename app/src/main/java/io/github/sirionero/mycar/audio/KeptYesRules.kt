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
     * restart at all, and "The phone restarted" came up at every opening.
     *
     * By Android's own count of the phone's starts where it can be read ([bootNow]; [bootAtCapture]
     * at the last capture, [bootOffered] at the last offer): exact, whatever the clock does. Where
     * it can't (null), by the clock: the phone started ([startedAt], on the wall clock: now less the
     * time since it started) after the last capture and after the last offer. With neither to go
     * by, it's taken for a restart, as before.
     */
    fun restarted(
        bootNow: Int?,
        bootAtCapture: Int?,
        bootOffered: Int?,
        startedAt: Long? = null,
        lastCaptureAt: Long = 0L,
        lastOfferAt: Long = 0L,
    ): Boolean = when {
        bootNow != null && bootAtCapture != null -> bootNow != bootAtCapture && bootNow != bootOffered
        startedAt != null -> startedAt > lastCaptureAt && startedAt > lastOfferAt
        else -> true
    }

    /**
     * Whether a kept yes can still serve a drive. [everyCar]: the car audio route chosen for every car
     * takes the sound through myCar (Automatic or Through myCar, not Bluetooth). [cars]: the same for
     * each car myCar knows, from the route kept for it, or null where it follows every car's. With
     * every car on Bluetooth no drive captures, and the yes is let go at once rather than kept, with
     * Android's sign of a shared screen on, for nothing. No car known yet: every car's route decides.
     */
    fun worthKeeping(everyCar: Boolean, cars: Collection<Boolean?>): Boolean =
        if (cars.isEmpty()) everyCar else cars.any { it ?: everyCar }

    /**
     * Whether a yes with no use now ([worth], from [worthKeeping]) goes at once. Not while a car is
     * connected ([carConnected]): a tap on the player's sound button puts this car on Bluetooth, the
     * capture stops and, with every car on Bluetooth, the yes went; the tap back to myCar a few seconds
     * later put Android's question up in the middle of the drive. Decided once the drive is over.
     */
    fun letGoUnused(worth: Boolean, carConnected: Boolean): Boolean = !worth && !carConnected

    /**
     * What works of the setting [keep] on this phone. Where Android answers the question with no window
     * (PROJECT_MEDIA allowed from a computer: [answeredWithoutWindow]) and myCar may ask it from over the
     * lock screen ([opensOverLock]: its accessibility service on, or a car allowed to connect by itself),
     * every drive gets a new yes with no tap and no unlock: one kept until a restart would only leave
     * Android's sign of a shared screen on, and the notifications' text hidden, for nothing. Then the
     * drive's own length (a dropped Wi-Fi, a short stop). Without [opensOverLock] the kept yes is what
     * starts the sound with the phone locked in a pocket: as set.
     */
    fun inEffect(keep: KeepYes, answeredWithoutWindow: Boolean, opensOverLock: Boolean): KeepYes =
        if (answeredWithoutWindow && opensOverLock) KeepYes.DRIVE else keep

    /**
     * Whether Android's question offers its own choice, with one app put first, rather than the whole
     * screen alone. A yes for one app takes the same sound (AudioService.canProjectAudio looks only at the
     * projection), and from Android 15 SystemUI hides the text of other apps' notifications for as long as a
     * share of the whole screen goes on, not for one of a single app. So where the yes is kept after the
     * drive ([keep], as in effect: HOURS or REBOOT), from Android 16 ([sdk] 36). Not on Android 15: decided
     * when the answer, which comes with the app picked in front, had Android refuse the capture's service its
     * microphone there every time. The service now comes up before the question and holds it on Android 15
     * too (AudioCaptureService.waitForAnswer, the CI's "kept-previews"); the rule is as it was decided. Not
     * where Android answers with no window ([answeredWithoutWindow]): no question shows. The rest asks for
     * the whole screen, one tap as before.
     */
    fun oneApp(sdk: Int, keep: KeepYes, answeredWithoutWindow: Boolean): Boolean =
        sdk >= 36 && keep != KeepYes.DRIVE && !answeredWithoutWindow
}
