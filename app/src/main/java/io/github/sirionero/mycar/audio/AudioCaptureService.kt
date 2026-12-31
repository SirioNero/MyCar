package io.github.sirionero.mycar.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.IBinder
import android.os.Process
import io.github.sirionero.mycar.MyCarLog
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.Words
import io.github.sirionero.mycar.car.CarServices
import io.github.sirionero.mycar.mirror.MirrorService
import io.github.sirionero.mycar.webmusic.WebMusic
import io.github.sirionero.mycar.xonos.Xonos
import kotlin.math.abs

/**
 * Hears one app's audio so it can be played on the car.
 *
 * Playback capture is the one public route to another app's sound, and it hangs off a
 * MediaProjection - so, as with [io.github.sirionero.mycar.mirror.MirrorService], the consent
 * result is carried into a foreground service of type mediaProjection before it can be redeemed.
 * Capture is scoped to media playback: notification pings, calls and alarms stay on the phone.
 * The grant lasts as long as this service does. When a drive ends, the service stays with the grant
 * and nothing else ([park]: nothing read, the phone's speaker given back) for as long as "Remember my
 * choice" says ([KeptYes]), and the next drive's capture starts on it with no question ([resumeKept]).
 * While the phone's screen is shared with the car, the capture runs on the sharing's projection, which
 * takes the place of its own: see [followSharing].
 */
class AudioCaptureService : Service() {

    @Volatile private var reading = false
    @Volatile private var projection: MediaProjection? = null
    private var thread: Thread? = null
    private var mutedPhone = false

    /** Kept between drives ([park]): the projection alive, no capture on it, the phone's speaker its own. */
    @Volatile private var parked = false

    /** [driveEnded] has asked for [park], which runs next on the main thread: a drive asking now finds the yes kept. */
    @Volatile private var parking = false

    /**
     * The service is on its way out (Stop, its time over): from [stopSelf] to onDestroy the yes is no longer
     * kept, and a drive asking meanwhile asks Android ([resumeKept] says no).
     */
    @Volatile private var ending = false

    /**
     * Up for Android's answer only ([waitForAnswer]): in the foreground with the microphone's type alone, no
     * projection yet, nothing read and nothing kept.
     */
    @Volatile private var waiting = false

    /** Android refused the microphone's type at the start, the answer having come with another app in front. */
    @Volatile private var micLeftOut = false

    /** When the drive that left the yes kept ended, on the clock since boot. */
    private var parkedAt = 0L

    /**
     * The screen sharing's projection, once the capture has moved onto it ([followSharing]): the
     * sharing's to stop, never this service's.
     */
    private var sharedProjection: MediaProjection? = null

    /** Whether the capture is moving, or has moved, onto the screen sharing's projection. */
    private val handOver = SharingHandOver()

    /**
     * Silence the phone's own speaker while the car is being fed.
     *
     * Playback capture copies the stream instead of moving it, so without this the music plays in
     * two places at once. Muting the stream does not affect what is captured - the tap sits before
     * the volume the speaker gets - so the car still receives full-level audio.
     */
    private fun mutePhone() {
        if (mutedPhone) return
        runCatching {
            getSystemService(android.media.AudioManager::class.java)
                .adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.ADJUST_MUTE, 0)
            mutedPhone = true
            // Remembered past this process: killed mid-drive, nothing here runs to unmute, and the
            // next start does it instead (see restorePhoneIfLeftMuted).
            io.github.sirionero.mycar.AppSettings.putString(this, KEY_LEFT_MUTED, "true")
            MyCarLog.i("audio: muted the phone's speaker for the drive")
        }.onFailure { MyCarLog.w("audio: could not mute the phone: ${it.message}") }
    }

    private fun unmutePhone() {
        if (!mutedPhone) return
        mutedPhone = false
        unmute(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    /** The capture was started again once after ending on its own; see beginCapture. */
    private var restarted = false

    /**
     * Android ended the projection: sharing the phone's screen took it (Android keeps one), or the
     * driver stopped it. Nothing more can be recorded on it, and no question is asked now.
     */
    @Volatile private var projectionStopped = false

    /** Which capture is the current one, so an old capture's end doesn't stop a new one. */
    @Volatile private var captureRun = 0

    override fun onCreate() {
        super.onCreate()
        running = true
        current = this
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            // The notification's Stop, or no keeping it: Android's yes goes with the service.
            if (parked) MyCarLog.i("audio: Stop - Android's yes for the car's audio is no longer kept")
            // While still in the foreground: Android 17 ignores volume calls from an app that
            // isn't, and the phone stayed muted after the drive.
            unmutePhone()
            end()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_EXPIRE) {
            // The alarm of a yes no longer kept, with the service started again just for it (myCar's process
            // ended meanwhile): it goes. A capture under way, even on the screen sharing's projection, stays.
            if (projection == null && sharedProjection == null && thread == null && !waiting) stopSelf() else expireIfDue()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_WAIT) {
            // With a yes kept or a capture here already, only the microphone's type, if it was left out.
            if (projection != null && !projectionStopped) takeMicrophone() else waitInForeground()
            return START_NOT_STICKY
        }
        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
        val data = intent?.let { androidx.core.content.IntentCompat.getParcelableExtra(it, EXTRA_RESULT_DATA, Intent::class.java) }
        if (data == null) {
            MyCarLog.e("audio: started without a consent result")
            // Nothing new to start: one kept from before carries on as it was.
            if (projection == null) {
                CarAudio.denied()
                stopSelf()
            }
            return START_NOT_STICKY
        }
        // Answered with no drive wanting the sound (at home, from the notification after a restart, or
        // once the car had gone): kept for the next drive, nothing captured now.
        val prepare = intent.getBooleanExtra(EXTRA_PREPARE, false) || !CarAudio.stillWanted

        // Android silences the microphone for apps in the background unless a running service
        // claims it. Claiming it here lets voice replies hear the driver with the phone locked.
        // Without the permission, claiming it would crash, so it's left off.
        val micGranted = checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION or
            (if (micGranted) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0)
        // The answer is here: no longer up for it alone (waitForAnswer).
        val waited = waiting
        waiting = false
        main.removeCallbacks(waitOver)
        try {
            startForeground(NOTIFICATION_ID, notification(kept = prepare), type)
            micLeftOut = false
            if (waited) MyCarLog.i("audio: the capture's service, up for the answer, keeps the microphone with the projection")
        } catch (refused: RuntimeException) {
            // The microphone's type wants myCar in front, and an answer can come with another app there (one app
            // shared: the app picked is opened first). For that the service comes up before the question, with
            // myCar still in front (waitForAnswer). Refused all the same, the capture runs without it, and
            // takes it the next time myCar is on the phone's screen (takeMicrophone).
            if (type == ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION ||
                (refused !is SecurityException && refused !is IllegalStateException)
            ) throw refused
            MyCarLog.w("audio: Android refused the capture's service the microphone (${refused.javaClass.simpleName}) - started without it")
            startForeground(NOTIFICATION_ID, notification(kept = prepare), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
            micLeftOut = true
        }
        // SystemUI decides what to hide as the projection starts, and reads the protection's setting only some
        // time after it's written: a projection started at once was decided on the old value (seen in the CI,
        // "red-chip", Android 16 and 17). Just switched off, the projection starts once SystemUI has read it.
        val settle = ScreenShareGuard.liftAndSettle(this)
        if (settle > 0L) {
            val run = ++startRun
            MyCarLog.i("audio: the projection starts in $settle ms, once SystemUI has read the notifications' protection")
            // The car gone meanwhile: kept for the next drive, as an answer with no drive wanting the sound.
            main.postDelayed({ if (run == startRun && !ending) startProjection(resultCode, data, prepare || !CarAudio.stillWanted) }, settle)
            return START_NOT_STICKY
        }
        startRun++
        startProjection(resultCode, data, prepare)
        return START_NOT_STICKY
    }

    /** Which answer is starting its projection: one coming after it, or Stop, leaves an older one waiting. */
    private var startRun = 0

    /** The projection from Android's answer, and the capture on it (or the yes kept, [prepare]). */
    private fun startProjection(resultCode: Int, data: Intent, prepare: Boolean) {
        // Asked again while a capture was still here (the last one's reading had ended): let it go
        // first. Android stops it anyway for the new one, and its end used to stop this service,
        // the new capture with it.
        projection?.let { old ->
            reading = false
            runCatching { thread?.join(500) }
            projection = null
            runCatching { old.stop() }
        }
        unpark()
        projection = try {
            getSystemService(MediaProjectionManager::class.java).getMediaProjection(resultCode, data)
        } catch (t: Throwable) {
            MyCarLog.e("audio: getMediaProjection failed", t)
            null
        }
        val token = projection
        if (token == null) {
            // Asked at home, with no drive: not a drive's "no" (the next drive asks, as with none kept).
            if (!prepare) CarAudio.denied()
            stopSelf()
            return
        }
        projectionStopped = false
        token.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                if (token !== projection) return
                if (handOver.ownStopped()) {
                    // The screen sharing took it, Android keeping one: the capture moves onto the
                    // sharing's once its picture is up (follow), the phone still muted meanwhile.
                    MyCarLog.i("audio: the screen sharing took the projection - the capture moves onto it")
                    projection = null
                    return
                }
                if (parked) {
                    // Another app shared the screen (Android keeps one), the status bar's Stop, a cast to
                    // a screen: the yes is gone, and the next drive asks once.
                    MyCarLog.w("audio: Android ended the kept projection - the next drive asks again")
                } else {
                    MyCarLog.w("audio: projection stopped")
                }
                projectionStopped = true
                unmutePhone()
                stopSelf()
            }
        }, null)
        if (prepare) {
            MyCarLog.i("audio: Android said yes with no drive under way - kept for the next one")
            park(justStarted = true)
        } else {
            beginCapture(token)
        }
    }

    // --- The microphone's type ---------------------------------------------------------------

    /**
     * [waitForAnswer]: into the foreground with the microphone's type alone, while myCar is still on the phone's
     * screen. Android gives that type only then, and a service that holds it keeps it when the answer brings the
     * projection's type too. Nothing is read from the microphone here, or anywhere in this service.
     */
    private fun waitInForeground() {
        try {
            startForeground(NOTIFICATION_ID, notification(waiting = true), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } catch (refused: RuntimeException) {
            if (refused !is SecurityException && refused !is IllegalStateException) throw refused
            // Started as a plain service, so one that can't enter the foreground may simply go.
            MyCarLog.w("audio: the capture's service couldn't come up for the answer (${refused.javaClass.simpleName})")
            stopSelf()
            return
        }
        waiting = true
        main.removeCallbacks(waitOver)
        main.postDelayed(waitOver, WAIT_MS)
        MyCarLog.i("audio: the capture's service is up for Android's answer, with the microphone's type")
        // The question went meanwhile (it couldn't be asked): nothing stays on.
        if (waitOff) endWait("Android's question went with no yes")
    }

    private val waitOver = Runnable { endWait("no answer to Android's question in ${WAIT_MS / 60_000} minutes") }

    /** The question went with no yes, or stayed unanswered: a service up only for the answer goes. */
    private fun endWait(why: String) {
        if (!waiting) return
        waiting = false
        main.removeCallbacks(waitOver)
        MyCarLog.i("audio: $why - the capture's service, up for the answer, goes")
        end()
    }

    /**
     * myCar is on the phone's screen ([myCarInFront]), and the service runs without the microphone's type,
     * refused at its start: Android gives it now.
     */
    private fun takeMicrophone() {
        if (!micLeftOut || ending || projection == null || projectionStopped) return
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return
        try {
            startForeground(
                NOTIFICATION_ID, notification(kept = parked),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
            )
            micLeftOut = false
            MyCarLog.i("audio: myCar is on the phone's screen - the capture's service has the microphone now")
        } catch (refused: RuntimeException) {
            if (refused !is SecurityException && refused !is IllegalStateException) throw refused
            if (!micRefusedAgain) MyCarLog.w("audio: the capture's service still has no microphone (${refused.javaClass.simpleName})")
            micRefusedAgain = true
        }
    }

    /** [takeMicrophone] was refused once already: said once in the log. */
    private var micRefusedAgain = false

    // --- Kept between drives ("Remember my choice") -------------------------------------------

    /**
     * The drive is over ([driveEnded]), or the yes came with none under way: the capture stops, the
     * phone's speaker is its own again, and the projection stays, with this service and its
     * notification, for as long as [KeptYes] says. Nothing of its own to keep (the capture moved onto
     * the screen sharing's projection, or Android ended it): the service goes, as before.
     */
    private fun park(justStarted: Boolean = false) {
        parking = false
        // Up only for Android's answer (waitForAnswer): nothing to keep or to end yet. The answer, or its
        // time running out, says what happens to it.
        if (waiting && projection == null) return
        // Kept already (myCar's screen closed at home, the sound moved to Bluetooth): its time still counts
        // from the drive's end.
        if (parked || ending) return
        val token = projection
        val keep = KeptYes.inEffect(this)
        val now = android.os.SystemClock.elapsedRealtime()
        if (token == null || projectionStopped || handOver.stage != SharingHandOver.Stage.OWN ||
            KeptYesRules.expired(keep, now, now, KeptYes.afterDriveMs(keep))
        ) {
            // Nothing of its own to keep. The speaker given back while the service is still in the
            // foreground: Android 17 ignores volume calls from an app that isn't.
            unmutePhone()
            end()
            return
        }
        // Every car on Bluetooth: no drive would use it, and Android's sign of a shared screen would stay on
        // for nothing. Not while the car is still connected (the sound moved to Bluetooth by the player's
        // button may come back in a moment): decided as the drive ends (CarSettings.forgetCarLink).
        val worth = KeptYes.worthKeeping()
        val carConnected = CarRoutes.car != null
        if (KeptYesRules.letGoUnused(worth, carConnected)) {
            MyCarLog.i("audio: every car takes its sound over Bluetooth - Android's yes isn't kept")
            unmutePhone()
            end()
            return
        }
        if (!worth) MyCarLog.i("audio: the sound went over Bluetooth with the car still connected - Android's yes is kept for now")
        // The capture's own end gives the speaker back and says the capture stopped (see beginCapture).
        reading = false
        runCatching { thread?.join(500) }
        thread = null
        unmutePhone()
        parked = true
        parkedAt = now
        // The notifications' protection back on for the projections to come: another app's screen sharing
        // started meanwhile has it. SystemUI decides for a projection as it starts, so this one stays as it
        // was; one that has just started (asked at home) waits for SystemUI to have read it first.
        if (justStarted) main.postDelayed(restoreGuard, GUARD_SETTLE_MS) else ScreenShareGuard.restore(this)
        showKept()
        MyCarLog.i("audio: Android's yes is kept ${keptFor(keep)} - nothing is captured meanwhile")
    }

    private val restoreGuard = Runnable { if (parked) ScreenShareGuard.restore(this) }

    /** The service goes, the yes with it: from now on a drive asks Android. */
    private fun end() {
        ending = true
        unpark()
        stopSelf()
    }

    /** "for 10 min after the drive", "until the phone restarts": for the log. */
    private fun keptFor(keep: KeepYes): String =
        KeptYes.afterDriveMs(keep)?.takeIf { keep != KeepYes.REBOOT }?.let { "for ${it / 60_000} min after the drive" }
            ?: "until the phone restarts"

    /** The notification, the screens and the alarm that ends it say what's kept now. */
    private fun showKept() {
        val keep = KeptYes.inEffect(this)
        val goesAt = KeptYesRules.goesAt(keep, parkedAt, KeptYes.afterDriveMs(keep))
        KeptYes.showKept(KeptYes.Kept(keep, goesAt))
        runCatching { getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(kept = true)) }
        val alarms = getSystemService(android.app.AlarmManager::class.java)
        main.removeCallbacks(expireCheck)
        if (goesAt == null) {
            alarms.cancel(expiry())
        } else {
            // On time while the phone is awake (this process lives on, with its service); the alarm, which
            // Android may run late (inexact), for a phone asleep meanwhile.
            main.postDelayed(expireCheck, (goesAt - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0L))
            runCatching { alarms.setAndAllowWhileIdle(android.app.AlarmManager.ELAPSED_REALTIME_WAKEUP, goesAt, expiry()) }
                .onFailure { MyCarLog.w("audio: could not set when the kept yes goes: ${it.message}") }
        }
    }

    private val expireCheck = Runnable { expireIfDue() }

    private fun expiry(): PendingIntent = PendingIntent.getService(
        this, 1,
        Intent(this, AudioCaptureService::class.java).setAction(ACTION_EXPIRE),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** No longer kept between drives: the alarm and what the screens say go. */
    private fun unpark() {
        main.removeCallbacks(expireCheck)
        main.removeCallbacks(restoreGuard)
        if (!parked) return
        parked = false
        KeptYes.showKept(null)
        runCatching { getSystemService(android.app.AlarmManager::class.java).cancel(expiry()) }
    }

    /** The car audio routes changed: with every car on Bluetooth now, the kept yes goes at once. */
    private fun letGoIfNoUse() {
        // A car still connected: once the drive is over (see park).
        if (!parked || !KeptYesRules.letGoUnused(KeptYes.worthKeeping(), carConnected = CarRoutes.car != null)) return
        MyCarLog.i("audio: every car takes its sound over Bluetooth now - Android's yes goes")
        end()
    }

    /** The alarm, or the setting changed: past its time the kept yes goes. */
    private fun expireIfDue() {
        if (!parked) return
        val keep = KeptYes.inEffect(this)
        if (KeptYesRules.expired(keep, parkedAt, android.os.SystemClock.elapsedRealtime(), KeptYes.afterDriveMs(keep))) {
            MyCarLog.i("audio: Android's yes was kept ${keptFor(keep)} - it goes now")
            end()
        } else {
            // Not yet (an alarm early, or a longer setting): when it goes, from the same drive's end.
            showKept()
        }
    }

    /**
     * A drive wants the car's audio, and the yes is kept: the capture starts on it, with no question.
     * False when there's none to start on (the projection went), and Android is asked as before.
     */
    private fun resume(): Boolean {
        val token = projection ?: return false
        if (projectionStopped || !parked || ending) return false
        // Past its time (the phone asleep, its alarm late): it goes, and Android is asked.
        val keep = KeptYes.inEffect(this)
        if (KeptYesRules.expired(keep, parkedAt, android.os.SystemClock.elapsedRealtime(), KeptYes.afterDriveMs(keep))) {
            MyCarLog.i("audio: Android's yes was kept ${keptFor(keep)} - its time is over, asking again")
            end()
            return false
        }
        unpark()
        restarted = false
        runCatching { getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(kept = false)) }
        MyCarLog.i("audio: a drive wants the car's audio - capturing on the kept yes, with no question")
        beginCapture(token, kept = true)
        return true
    }

    private fun beginCapture(token: MediaProjection, again: Boolean = false, onSharing: Boolean = false, kept: Boolean = false) {
        val rate = CarAudio.sampleRate
        val channels = CarAudio.channels
        val record = try {
            // Matched by usage, not by app. A uid filter would have to be rebuilt every time the
            // driver changed media app, and rebuilding means a fresh consent dialog - so the
            // filter is what the sound is for, and any app playing media reaches the car.
            val config = AudioPlaybackCaptureConfiguration.Builder(token)
                .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                .addMatchingUsage(AudioAttributes.USAGE_GAME)
                .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                .build()
            val mask = if (channels == 1) AudioFormat.CHANNEL_IN_MONO else AudioFormat.CHANNEL_IN_STEREO
            val format = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(rate)
                .setChannelMask(mask)
                .build()
            val minimum = AudioRecord.getMinBufferSize(rate, mask, AudioFormat.ENCODING_PCM_16BIT)
            AudioRecord.Builder()
                .setAudioPlaybackCaptureConfig(config)
                .setAudioFormat(format)
                .setBufferSizeInBytes(maxOf(minimum, CHUNK_BYTES * BUFFER_CHUNKS))
                .build()
        } catch (t: Throwable) {
            MyCarLog.e("audio: could not set up playback capture", t)
            // On the screen sharing's projection: the music pauses for the sharing, as before the
            // capture could follow it. Not the driver's "no" either.
            if (onSharing) {
                endWithSharing("no capture on the screen sharing's projection")
                return
            }
            // The yes kept from an earlier drive no longer serves: Android is asked, as with none kept.
            if (kept) {
                projectionStopped = true
                stopSelf()
                CarAudio.keptGone()
                return
            }
            stopSelf()
            // Started again after ending on its own: this isn't the driver's "no", and DENIED would
            // leave the car without music for the rest of the drive. The question starts clean instead.
            if (!again) CarAudio.denied() else if (!MirrorService.sharing) CarAudio.captureNow()
            return
        }

        reading = true
        val run = ++captureRun
        thread = Thread({
            // A busy phone (a map app drawing, the video encoder) would otherwise starve this
            // loop, and the car hears every late read as a skip.
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            val buffer = ByteArray(CHUNK_BYTES)
            var peak = 0
            var heardAt = System.currentTimeMillis()
            val silent = SilentCapture(startedAt = heardAt)
            try {
                record.startRecording()
                MyCarLog.i("audio: capturing media playback at ${rate}Hz x$channels")
                mutePhone()
                CarAudio.captureStarted()
                // The sound goes through myCar on this phone: after a restart, the question can be
                // answered at home (KeptYesRules.prepareAfterBoot).
                KeptYes.noteCapture(this)
                // Its own run: a capture started after this one (the next drive, on the kept yes) ends it,
                // even if its stop came late.
                while (reading && run == captureRun) {
                    val n = record.read(buffer, 0, buffer.size)
                    if (n <= 0) {
                        MyCarLog.e("audio: AudioRecord.read returned $n - capture has stopped")
                        break
                    }
                    var piecePeak = 0
                    for (i in 0 until n - 1 step 2) {
                        val sample = (buffer[i].toInt() and 0xFF) or (buffer[i + 1].toInt() shl 8)
                        piecePeak = maxOf(piecePeak, abs(sample.toShort().toInt()))
                    }
                    peak = maxOf(peak, piecePeak)
                    val now = System.currentTimeMillis()
                    val level = peak / 32768f
                    if (now - heardAt >= LEVEL_LOG_MS) {
                        MyCarLog.i("audio: peak %.3f".format(level))
                        heardAt = now
                        peak = 0
                    }
                    // Capture never fails for an app that opts out; it just hands back digital
                    // silence. Say so, because the symptom is identical to a broken car link - but
                    // only once the car's music says it plays (SilentCapture): before, every start
                    // said it, while the music's page was still loading.
                    if (silent.piece(now, sound = piecePeak > 0, playing = carMusicPlays())) {
                        MyCarLog.w(
                            "audio: ${carMusicName()} has said it plays for ${SilentCapture.HOLD_MS / 1000} s, and every " +
                                "captured sample is zero: the app may not allow its audio to be captured.",
                        )
                    }
                    CarAudio.deliver(buffer, n, level)
                }
            } catch (t: Throwable) {
                MyCarLog.e("audio: capture loop ended", t)
            } finally {
                runCatching { record.stop() }
                record.release()
                when (handOver.captureEnded(onSharing, stoppedHere = !reading)) {
                    // Moving onto the screen sharing's projection, or there already: that capture keeps
                    // the phone muted and the car's sound.
                    SharingHandOver.End.NOTHING -> return@Thread
                    // On the sharing's projection, ended without a stop from here: as its projection
                    // went, or the audio server restarted. It ends with the sharing.
                    SharingHandOver.End.WITH_SHARING -> {
                        main.post { if (run == captureRun) endWithSharing("the capture on the screen sharing's projection ended") }
                        return@Thread
                    }
                    SharingHandOver.End.AS_BEFORE -> Unit
                }
                // A newer capture on the same projection (the next drive, on the kept yes) already has
                // the phone muted and the car's sound: this one's end says nothing.
                if (run != captureRun) return@Thread
                unmutePhone()
                CarAudio.captureStopped()
                // Ended on its own (the audio server restarted). Once, a new recorder on the same
                // projection carries on, with no new question and the microphone kept for voice
                // replies. Otherwise the service goes, so the next question starts clean - and it's
                // asked now, not only when a music app is opened again. Not when Android ended the
                // projection: then the question comes with the next music app, or when the screen
                // sharing that took it ends (asked during it, it would end the sharing).
                if (reading && run == captureRun) main.post {
                    if (run != captureRun) return@post
                    val token = projection
                    val ended = projectionStopped || MirrorService.sharing
                    if (token != null && !restarted && !ended) {
                        restarted = true
                        MyCarLog.w("audio: capture ended on its own - starting it again on the same projection")
                        beginCapture(token, again = true)
                    } else {
                        stopSelf()
                        if (!ended) CarAudio.captureNow()
                    }
                }
            }
        }, "mycar-audio").apply { isDaemon = true; start() }
    }

    /**
     * The car's music says it plays, and it's another app's, which the capture should hear: not
     * myCar's own (Xonos inside myCar), which goes straight to the car while the capture reads zeros.
     * Read on the capture's thread.
     */
    private fun carMusicPlays(): Boolean {
        val app = CarServices.mediaApp.value ?: return false
        if (CarServices.mediaOrNull()?.now?.value?.playing != true) return false
        return !Xonos.isInside(app.component) && !CarAudio.ownMusicFeeding
    }

    /** The car's music for the log: a service's page in myCar, or an app on the phone (by package, no titles). */
    private fun carMusicName(): String {
        val app = CarServices.mediaApp.value ?: return "The car's music"
        val web = WebMusic.serviceFor(app.component)
        return if (web != null) "${web.name} in myCar's web player" else "${app.label} (the phone's app ${app.component.packageName})"
    }

    override fun onDestroy() {
        super.onDestroy()
        ending = true
        main.removeCallbacks(giveUp)
        // Stopped while up for Android's answer (the notification's Stop): its wait ends with it.
        waiting = false
        main.removeCallbacks(waitOver)
        unpark()
        reading = false
        runCatching { thread?.join(500) }
        // Belt and braces: a phone left muted after the drive is a bug the driver blames on their
        // phone, not on myCar, so unmute on every way out of here.
        unmutePhone()
        // Waiting for the screen sharing's projection, no capture's reading is left to say it ended:
        // unsaid, the car kept its speakers and the capture read as on for the rest of the drive.
        if (handOver.serviceEnds()) CarAudio.captureStopped()
        // The service's own only: the screen sharing's, if the capture runs on it, stays the sharing's.
        runCatching { projection?.stop() }
        projection = null
        sharedProjection = null
        ScreenShareGuard.restore(this)
        running = false
        started = false
        if (current === this) current = null
    }

    // --- Screen sharing -----------------------------------------------------------------

    /** See [followSharing]. */
    private fun prepareHandOver(): Boolean {
        // Only a capture that runs: a yes kept between drives (the drive's sound on Bluetooth) goes
        // with the sharing's projection, as with another app's, and the next drive asks once.
        if (!handOver.sharingStarts(ownAlive = projection != null && !parked && !parking)) return false
        // Notifications stay hidden in the shared screen, as Android has them while a screen is shown:
        // the guard is for the sound alone. Back on before the sharing's projection starts.
        ScreenShareGuard.restore(this)
        main.postDelayed(giveUp, HAND_OVER_MS)
        MyCarLog.i("audio: the screen sharing starts - the capture moves onto its projection")
        return true
    }

    /** See [follow]. */
    private fun takeSharing(token: MediaProjection) {
        if (!handOver.sharingUp()) return
        main.removeCallbacks(giveUp)
        // The service's own projection is gone, whether its stop has reached here or not: Android
        // stopped it for this one, keeping one. Stopped from here too (for a stopped one it's nothing),
        // so that two captures could never feed the car at once.
        val own = projection
        projection = null
        runCatching { own?.stop() }
        sharedProjection = token
        token.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                if (token === sharedProjection) endWithSharing("the screen sharing's projection stopped")
            }
        }, null)
        MyCarLog.i("audio: capturing on the screen sharing's projection - the music carries on in the car")
        beginCapture(token, onSharing = true)
    }

    /** The sharing's projection hasn't reached the capture in time: it ends, or stays on its own. */
    private val giveUp = Runnable {
        if (handOver.stage == SharingHandOver.Stage.MOVING) endWithSharing("the screen sharing's projection didn't come")
    }

    /**
     * The capture that followed the screen sharing ends with it: the sharing is over, its projection
     * stopped or never came, or the capture on it couldn't go on. The phone's music pauses first: with
     * the capture gone the phone isn't muted any more, and the music would play out of its speaker
     * until Android's question is answered again, which comes when the sharing is over ([sharingEnded]).
     */
    private fun endWithSharing(why: String) {
        when (handOver.sharingOver(ownAlive = projection != null)) {
            SharingHandOver.Over.NOTHING -> return
            SharingHandOver.Over.STAY -> {
                // The sharing never took the service's own projection: the capture goes on there.
                main.removeCallbacks(giveUp)
                MyCarLog.i("audio: $why - the capture stays on its own projection")
                ScreenShareGuard.lift(this)
                return
            }
            SharingHandOver.Over.END -> Unit
        }
        main.removeCallbacks(giveUp)
        reading = false
        sharedProjection = null
        askAfterSharing = true
        MyCarLog.i("audio: $why - the capture ends with the screen sharing")
        io.github.sirionero.mycar.car.CarServices.pausePhoneMedia("screen sharing", keep = packageName)
        unmutePhone()
        CarAudio.captureStopped()
        stopSelf()
    }

    /**
     * While the sound goes to the car, or, [kept], while only Android's yes is kept between drives, or,
     * [waiting], while Android's question is up ([waitForAnswer]): what myCar's note before it said.
     */
    private fun notification(kept: Boolean = false, waiting: Boolean = false): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, Words.get(R.string.channel_audio), NotificationManager.IMPORTANCE_LOW),
        )
        val stop = PendingIntent.getService(
            this, 0,
            Intent(this, AudioCaptureService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val text = if (waiting) {
            Words.get(R.string.audio_one_app_text)
        } else if (kept) {
            when (KeptYes.inEffect(this)) {
                KeepYes.DRIVE -> Words.get(R.string.keep_yes_notification_drive)
                KeepYes.HOURS -> Words.get(R.string.keep_yes_notification_hours)
                KeepYes.REBOOT -> Words.get(R.string.keep_yes_notification_reboot)
            }
        } else {
            Words.get(R.string.audio_notification_text)
        }
        val title = when {
            waiting -> R.string.audio_one_app_title
            kept -> R.string.keep_yes_notification_title
            else -> R.string.audio_notification_title
        }
        return Notification.Builder(this, CHANNEL)
            .setContentTitle(Words.get(title))
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setSmallIcon(io.github.sirionero.mycar.StatusIcon.audio)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, Words.get(R.string.service_notification_stop), stop).build())
            .build()
    }

    companion object {
        internal const val CHANNEL = "mycar_audio"
        private const val NOTIFICATION_ID = 43
        private const val ACTION_STOP = "io.github.sirionero.mycar.STOP_AUDIO"
        private const val ACTION_EXPIRE = "io.github.sirionero.mycar.KEPT_AUDIO_EXPIRES"
        private const val ACTION_WAIT = "io.github.sirionero.mycar.AUDIO_ANSWER_WAIT"

        /** How long a service up only for Android's answer waits for it. */
        private const val WAIT_MS = 5 * 60_000L

        /** [questionGone] came before the service asked for by [waitForAnswer] was up. */
        @Volatile private var waitOff = false
        private const val EXTRA_RESULT_CODE = "resultCode"
        private const val EXTRA_RESULT_DATA = "resultData"
        private const val EXTRA_PREPARE = "prepare"

        /** About 21 ms of 48 kHz stereo: small enough for lip-sync, big enough not to flood the link. */
        private const val CHUNK_BYTES = 4096
        /** About half a second: room to wait out a slow ack from the car without losing sound. */
        private const val BUFFER_CHUNKS = 24
        private const val LEVEL_LOG_MS = 3_000L

        private var appContext: Context? = null

        private const val KEY_LEFT_MUTED = "audio_phone_left_muted"

        /** How long SystemUI has to read the notifications' protection for a projection just started. */
        private const val GUARD_SETTLE_MS = 5_000L

        /** How long the capture waits for the screen sharing's projection, from the sharing's Start. */
        private const val HAND_OVER_MS = 10_000L

        /** The running service, for the screen sharing's calls below: all on the main thread. */
        @Volatile private var current: AudioCaptureService? = null

        /** A capture ended with the screen sharing: Android's question comes back once the sharing is over. */
        private var askAfterSharing = false

        /**
         * The phone's screen is about to be shared with the car (the driver tapped Start), with the
         * capture on. Android keeps one projection, and the sharing's takes the place of this one: the
         * capture moves onto it ([follow]) rather than end, so the car's music carries on through the
         * sharing, and ends with it ([sharingEnded]). False when there's no capture to move.
         */
        fun followSharing(): Boolean = current?.prepareHandOver() ?: false

        /** The sharing's projection is up, its picture made: the capture waiting for it moves onto it. */
        fun follow(token: MediaProjection) {
            current?.takeSharing(token)
        }

        /**
         * The screen sharing is over (its service gone), before its projection is stopped: a capture
         * on it ends with it, the phone's music paused first. Then Android's question comes back for
         * the car, as the car's screen asks it when it comes back - and when it doesn't need to.
         */
        fun sharingEnded() {
            current?.endWithSharing("the screen sharing ended")
            if (!askAfterSharing) return
            askAfterSharing = false
            android.os.Handler(android.os.Looper.getMainLooper()).post { if (CarAudio.stillWanted) CarAudio.request() }
        }

        private fun unmute(context: Context) {
            runCatching {
                val audio = context.getSystemService(android.media.AudioManager::class.java)
                audio.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.ADJUST_UNMUTE, 0)
                // Android 17 can ignore the call without a word: the flag stays, for the next try.
                if (audio.isStreamMute(android.media.AudioManager.STREAM_MUSIC)) {
                    MyCarLog.w("audio: the phone's speaker is still muted - trying again when myCar opens")
                } else {
                    io.github.sirionero.mycar.AppSettings.putString(context, KEY_LEFT_MUTED, "false")
                    MyCarLog.i("audio: gave the phone's speaker back")
                }
            }.onFailure { MyCarLog.w("audio: could not unmute the phone: ${it.message}") }
        }

        /**
         * A capture that ended without its service shutting down - myCar closed by a crash, or by
         * Android - left the phone's music muted. Gives it back at the next start.
         */
        fun restorePhoneIfLeftMuted(context: Context) {
            // A capture reading now has the phone muted on purpose; a yes kept between drives doesn't.
            if (current?.reading == true) return
            if (io.github.sirionero.mycar.AppSettings.getString(context, KEY_LEFT_MUTED, "false") != "true") return
            MyCarLog.i("audio: the phone was left muted by an earlier drive")
            unmute(context.applicationContext)
        }

        /** True between onCreate and onDestroy; lets the activity tell a live capture from a crashed one. */
        @Volatile var running = false
            private set

        /** From [start] until the service ends, so [stop] knows there's something to stop. */
        @Volatile private var started = false

        fun start(context: Context, resultCode: Int, data: Intent) {
            appContext = context.applicationContext
            started = true
            context.startForegroundService(
                Intent(context, AudioCaptureService::class.java)
                    .putExtra(EXTRA_RESULT_CODE, resultCode)
                    .putExtra(EXTRA_RESULT_DATA, data),
            )
        }

        /**
         * Android said yes with no drive under way (asked at home, from the notification after a
         * restart): the yes is kept for the next drive, and nothing is captured now.
         */
        fun prepare(context: Context, resultCode: Int, data: Intent) {
            appContext = context.applicationContext
            started = true
            context.startForegroundService(
                Intent(context, AudioCaptureService::class.java)
                    .putExtra(EXTRA_RESULT_CODE, resultCode)
                    .putExtra(EXTRA_RESULT_DATA, data)
                    .putExtra(EXTRA_PREPARE, true),
            )
        }

        /**
         * Android's question is about to offer one app ([AudioQuestion.oneApp]), with myCar on the phone's
         * screen: the service comes up now, in the foreground with the microphone's type alone, and waits for
         * the answer. The answer reaches myCar with the app picked in front, and Android gives a service the
         * microphone's type only with myCar in front: asked for then it was refused, and for as long as that
         * yes was kept voice couldn't hear the driver through the phone's microphone with the phone locked. A
         * service that holds the type already keeps it. Nothing is recorded; a "no" ends it ([questionGone]).
         */
        fun waitForAnswer(context: Context) {
            if (AudioQuestion.testNoWait) return
            if (context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return
            appContext = context.applicationContext
            waitOff = false
            // A plain start: one that can't enter the foreground after all may go without closing myCar.
            runCatching {
                context.startService(Intent(context, AudioCaptureService::class.java).setAction(ACTION_WAIT))
                started = true
            }.onFailure { MyCarLog.w("audio: could not bring the capture's service up for the answer: $it") }
        }

        /** Android's question went with no yes (a no, Cancel, or it couldn't be asked): a service up only for the answer goes. */
        fun questionGone() {
            waitOff = true
            val service = current ?: return
            main().post { if (current === service) service.endWait("Android's question went with no yes") }
        }

        /** myCar is on the phone's screen: a service refused the microphone's type at its start takes it now. */
        fun myCarInFront() {
            current?.takeMicrophone()
        }

        /** The service's Stop: the capture, and Android's yes with it. */
        fun stop() {
            // Starting the service only to stop it, when it never ran, is refused while myCar is in
            // the background (Android 12 on) - as at the end of a drive with the phone locked - and
            // the refusal is an exception that would close myCar.
            if (!started) return
            val context = appContext ?: return
            runCatching { context.startService(Intent(context, AudioCaptureService::class.java).setAction(ACTION_STOP)) }
                .onFailure { MyCarLog.w("audio: could not stop the capture service: $it") }
        }

        /**
         * The drive no longer wants the car's audio (the car went, the sound moved to Bluetooth): the
         * capture stops, and Android's yes is kept as "Remember my choice" says ([park]). Not yet
         * started (the yes still on its way): the service, once up, finds the drive over and keeps it.
         */
        fun driveEnded() {
            // None up yet: one on its way finds no drive wanting the sound, and keeps the yes (onStartCommand).
            val service = current ?: return
            service.parking = true
            main().post { if (current === service) service.park() else service.parking = false }
        }

        /**
         * A drive wants the car's audio: true when Android's yes is kept from before, and the capture
         * starts on it with no question (CarAudio waits for captureStarted, or keptGone if it fails).
         */
        fun resumeKept(): Boolean {
            val service = current ?: return false
            if (!(service.parked || service.parking) || service.ending || service.projection == null || service.projectionStopped) return false
            main().post {
                if (current !== service || !service.resume()) CarAudio.keptGone()
            }
            return true
        }

        /** "Remember my choice" changed: a yes kept now goes, or stays longer, from its drive's end. */
        fun keepChanged() {
            val service = current ?: return
            main().post { if (current === service) service.expireIfDue() }
        }

        /**
         * A car audio route changed (every car's, one car's, or a car was forgotten): a yes kept now
         * goes if no car takes the sound through myCar any more ([KeptYes.worthKeeping]).
         */
        fun routesChanged() {
            val service = current ?: return
            main().post { if (current === service) service.letGoIfNoUse() }
        }

        private fun main() = android.os.Handler(android.os.Looper.getMainLooper())
    }
}
