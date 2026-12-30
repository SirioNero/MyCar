package io.github.sirionero.mycar.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.sirionero.mycar.BenchAudioSink
import io.github.sirionero.mycar.MyCarLog
import io.github.sirionero.mycar.audio.AudioCaptureService
import io.github.sirionero.mycar.audio.CarAudio
import io.github.sirionero.mycar.audio.KeepYes
import io.github.sirionero.mycar.audio.KeptYes
import io.github.sirionero.mycar.audio.PrepareCarAudio

/**
 * Debug builds only: a drive's start and end for the car's audio, with no car (Car preview,
 * "remember-choice"). The bench sink stands in for the car's media channel, as with --ez audio of
 * the car preview; Android's question is asked by myCar's own screen (MyCarActivity), open first.
 *
 *   adb shell am broadcast -n io.github.sirionero.mycar.dev/io.github.sirionero.mycar.debug.AudioDriveReceiver --es op start
 *
 * op: start (the car offers its sink and wants the sound), end (the car goes), keep (--es keep
 * drive|hours|reboot, --el ms <how long DRIVE and HOURS last>), stop (the notification's Stop),
 * boot (what the phone's start does: the notification that offers the question at home), message (a
 * test message notification), state (the capture and what's kept, in the log), route (--es route
 * auto|bluetooth|car_link: the car audio route for every car, as chosen on the phone with no car),
 * question (--es question app|screen|rule: what Android's question offers, see AudioQuestion.testChoice),
 * answer (--el late <ms>: Android's answer handled that much later, the app picked surely in front by then;
 * --ez wait false: the capture's service not brought up for the answer, as before it was), mic (the phone's
 * microphone opened for 2 s as voice opens it: whether Android silences it for myCar now).
 */
class AudioDriveReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val op = intent.getStringExtra("op") ?: return
        MyCarLog.i("debug drive: $op")
        when (op) {
            "start" -> {
                CarAudio.attach(sink)
                CarAudio.request()
            }
            "end" -> {
                CarAudio.release()
                CarAudio.detach(sink)
            }
            "keep" -> {
                if (intent.hasExtra("ms")) KeptYes.testAfterDriveMs = intent.getLongExtra("ms", 0L)
                KeptYes.set(context, KeepYes.of(intent.getStringExtra("keep")))
                MyCarLog.i("debug drive: keep ${KeptYes.setting.value.id}, DRIVE and HOURS last ${KeptYes.testAfterDriveMs ?: "as set"} ms")
            }
            "stop" -> AudioCaptureService.stop()
            // As after a restart of the phone: the emulator's own count of starts doesn't move.
            "boot" -> PrepareCarAudio.offer(context.applicationContext, restarted = true)
            // A message notification, to see what Android shows of it while the yes is kept.
            "message" -> io.github.sirionero.mycar.notify.TestMessage.post(context.applicationContext)
            "state" -> MyCarLog.i("debug drive: capture ${CarAudio.capture.value}, kept ${KeptYes.kept.value}")
            // --es question app|screen|rule: Android's own choice of one app or the whole screen, the screen
            // alone, or as the rule says (KeptYesRules.oneApp).
            "question" -> {
                io.github.sirionero.mycar.audio.AudioQuestion.testChoice = when (intent.getStringExtra("question")) {
                    "app" -> true
                    "screen" -> false
                    else -> null
                }
                MyCarLog.i("debug drive: the question offers ${io.github.sirionero.mycar.audio.AudioQuestion.testChoice ?: "what the rule says"}")
            }
            "answer" -> {
                io.github.sirionero.mycar.audio.AudioQuestion.testAnswerLateMs = intent.getLongExtra("late", 0L)
                io.github.sirionero.mycar.audio.AudioQuestion.testNoWait = !intent.getBooleanExtra("wait", true)
                MyCarLog.i(
                    "debug drive: the answer handled ${io.github.sirionero.mycar.audio.AudioQuestion.testAnswerLateMs} ms late, " +
                        "the capture's service up for it: ${!io.github.sirionero.mycar.audio.AudioQuestion.testNoWait}",
                )
            }
            // What voice gets from the phone's microphone now (SpeechEngine.phoneMic): behind another app or with
            // the phone locked, Android silences it unless a foreground service holds the microphone's type.
            "mic" -> {
                val pending = goAsync()
                Thread {
                    MyCarLog.i("debug drive: the phone's microphone: ${runCatching { micProbe() }.getOrElse { "not opened ($it)" }}")
                    pending.finish()
                }.start()
            }
            "route" -> {
                val route = io.github.sirionero.mycar.audio.AudioRoute.of(intent.getStringExtra("route").orEmpty())
                    ?: io.github.sirionero.mycar.audio.AudioRoute.AUTO
                io.github.sirionero.mycar.car.CarSettings.setAudioRoute(route)
                MyCarLog.i("debug drive: route ${route.id}, a kept yes worth keeping: ${KeptYes.worthKeeping()}")
            }
            // --es car <key>: the drive's car says who it is, as a real one does after the service discovery
            // (CarSettings.carIdentified), so a route chosen now is that car's. "car-gone": it goes, as at a
            // session's end (CarSettings.forgetCarLink). "forget-car --es car <key>": its kept route goes too.
            "car" -> {
                io.github.sirionero.mycar.car.CarSettings.carIdentified(intent.getStringExtra("car") ?: "hu:debug-car")
                MyCarLog.i("debug drive: the drive's car is ${io.github.sirionero.mycar.audio.CarRoutes.car}")
            }
            "car-gone" -> {
                io.github.sirionero.mycar.car.CarSettings.forgetCarLink()
                MyCarLog.i("debug drive: the car went")
            }
            "forget-car" -> {
                io.github.sirionero.mycar.audio.CarRoutes.forget(intent.getStringExtra("car") ?: "hu:debug-car")
                MyCarLog.i("debug drive: the car's own route forgotten")
            }
        }
    }

    @android.annotation.SuppressLint("MissingPermission") // the CI grants it
    private fun micProbe(): String {
        val rate = 16_000
        val min = android.media.AudioRecord.getMinBufferSize(
            rate, android.media.AudioFormat.CHANNEL_IN_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT,
        )
        val recorder = android.media.AudioRecord(
            android.media.MediaRecorder.AudioSource.VOICE_RECOGNITION, rate,
            android.media.AudioFormat.CHANNEL_IN_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT, maxOf(min, 6400),
        )
        if (recorder.state != android.media.AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return "not opened"
        }
        try {
            recorder.startRecording()
            val frame = ShortArray(1600)
            var peak = 0
            var read = 0
            val until = android.os.SystemClock.elapsedRealtime() + 2_000L
            while (android.os.SystemClock.elapsedRealtime() < until) {
                val got = recorder.read(frame, 0, frame.size)
                if (got <= 0) break
                read += got
                for (i in 0 until got) peak = maxOf(peak, kotlin.math.abs(frame[i].toInt()))
            }
            // Android's own word for it: the recording goes on, and its samples are zeros.
            val silenced = recorder.activeRecordingConfiguration?.isClientSilenced
            return "silenced by Android: $silenced (peak $peak in $read samples)"
        } finally {
            runCatching { recorder.stop() }
            recorder.release()
        }
    }

    companion object {
        private val sink = BenchAudioSink()
    }
}
