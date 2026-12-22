package io.github.sirionero.mycar.ui

import android.content.Context
import android.net.Uri
import android.widget.Toast
import io.github.sirionero.mycar.MyCarLog
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.SessionReport
import io.github.sirionero.mycar.Words
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * "Save as file" on the logs screen (issue #58): Android's own file picker (ACTION_CREATE_DOCUMENT)
 * puts a copy of a log where the driver chooses, for a phone whose share sheet offers no app that
 * keeps a file. No permission and no new dependency: the picker hands myCar the one document to write.
 */
internal object LogSave {
    /** What the picker suggests: the current log named for when it's saved, an earlier one for when it started. */
    fun suggestedName(past: File?, now: Date = Date()): String =
        if (past == null) "mycar-log-${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(now)}.txt"
        else "mycar-log-${past.name.removePrefix("mycar-").removeSuffix(".log")}.txt"

    /**
     * Writes the log into [target]: the current one with the session report on top, as Share sends it,
     * or the earlier [past] one as it is. Straight from the log, not through Share's copy in the cache,
     * which a new copy deletes while an app it was shared with may still be reading it.
     */
    suspend fun write(context: Context, target: Uri, past: File?) {
        val saved = try {
            withContext(Dispatchers.IO) {
                val resolver = context.contentResolver
                // "wt" empties a file picked to be replaced; a few providers only take "w".
                val output = runCatching { resolver.openOutputStream(target, "wt") }.getOrNull()
                    ?: resolver.openOutputStream(target)
                checkNotNull(output).use { out ->
                    if (past == null) {
                        out.write((SessionReport.render() + "\n\n" + MyCarLog.fullText()).toByteArray())
                    } else {
                        past.inputStream().use { it.copyTo(out) }
                    }
                }
            }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // A full phone, or a provider that refuses: myCar stays up and says so.
            MyCarLog.w("logs: couldn't save the log: ${e.javaClass.simpleName}")
            false
        }
        tell(context, saved)
    }

    /** "Log saved." or "Couldn't save the log." on the phone. */
    fun tell(context: Context, saved: Boolean) {
        Toast.makeText(
            context,
            Words.get(if (saved) R.string.logs_saved else R.string.logs_save_failed),
            Toast.LENGTH_SHORT,
        ).show()
    }
}
