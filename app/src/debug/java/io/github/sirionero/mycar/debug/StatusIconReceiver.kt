package io.github.sirionero.mycar.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.sirionero.mycar.MyCarLog
import io.github.sirionero.mycar.SessionService
import io.github.sirionero.mycar.SessionStatus
import io.github.sirionero.mycar.StatusIcon

/**
 * Debug builds only: the status bar's looks to compare (Car preview, "roger-status").
 *
 *   adb shell am broadcast -n io.github.sirionero.mycar.dev/io.github.sirionero.mycar.debug.StatusIconReceiver --es op look --es look roger
 *
 * op: look (--es look before|roger|chip|chip-text: the icons from before Roger; Roger with no chip, as
 * from 0.8.7; Roger with the chip beside the clock, as up to 0.8.6; the chip with a short text), drive (the drive's notification
 * as with the car showing myCar: SessionService started, with myCar on the phone's screen as when a
 * car arrives), end (the drive's notification gone).
 */
class StatusIconReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val op = intent.getStringExtra("op") ?: return
        MyCarLog.i("debug status icon: $op")
        when (op) {
            "look" -> {
                val look = intent.getStringExtra("look").orEmpty()
                StatusIcon.testBefore = look == "before"
                StatusIcon.testChip = look == "chip" || look == "chip-text"
                StatusIcon.testChipText = if (look == "chip-text") "myCar" else null
                MyCarLog.i("debug status icon: look $look")
            }
            "drive" -> {
                SessionStatus.projecting()
                SessionService.start(context.applicationContext)
            }
            "end" -> {
                SessionService.stop(context.applicationContext)
                SessionStatus.disconnected()
            }
        }
    }
}
