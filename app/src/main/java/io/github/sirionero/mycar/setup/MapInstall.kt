package io.github.sirionero.mycar.setup

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import androidx.annotation.StringRes
import androidx.core.content.FileProvider
import io.github.sirionero.mycar.BuildConfig
import io.github.sirionero.mycar.MyCarLog
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.Words
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Gets Vela Maps for a phone with no map app for the car: one tap downloads the file of Vela's
 * latest release for this phone from GitHub, checks it, and hands it to Android's own installer,
 * which asks the driver before it installs anything (and, the first time, whether myCar may install
 * apps at all).
 *
 * Vela Maps is another developer's app (PimpinPumpkin/Vela, GPL-3.0); nothing of it is inside myCar.
 * Nothing is asked of GitHub before the tap, and the requests are the ones a browser makes for the
 * release's page. The file is checked against the size and SHA-256 GitHub lists for it and, above
 * all, against the certificate Vela publishes: a file signed by anyone else is not installed.
 */
object MapInstall {

    sealed interface State {
        data object Idle : State
        /** Asking GitHub which file. */
        data object Looking : State
        /** [done] of [total] bytes; [total] 0 when GitHub didn't say. */
        data class Downloading(val done: Long, val total: Long) : State
        /** Downloaded: its sum, and whose it is. */
        data object Checking : State
        /** Checked and handed to Android's installer, which asks the driver. */
        data class Ready(val apk: File) : State
        /** [page]: Vela's own page is a way out of it (not when the file that came wasn't Vela's). */
        data class Failed(val message: String, val page: Boolean = true) : State
    }

    private val flow = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = flow.asStateFlow()

    /** Where a person gets Vela Maps by hand: the page myCar's own download comes from. */
    const val PAGE = "https://github.com/PimpinPumpkin/Vela/releases/latest"
    private const val LATEST = "https://api.github.com/repos/PimpinPumpkin/Vela/releases/latest"
    /** GitHub's address for a file of the latest release by its name. */
    private const val BY_NAME = "https://github.com/PimpinPumpkin/Vela/releases/latest/download/"

    /**
     * Vela's signing certificate, SHA-256, as its README publishes it ("Verifying a download"): the
     * same key signs every one of its builds.
     */
    private const val SIGNER = "29:93:8B:48:58:06:3E:42:E6:77:FF:95:C9:01:CD:48:24:8A:7F:03:2A:3A:E8:5F:9B:9E:56:17:56:8B:0D:36"

    /**
     * Roughly what the download weighs on a phone, in MB (arm64, December 2026: 66 MB), for the words
     * that say so before the tap. The real size is shown as it downloads.
     */
    const val ABOUT_MB = 70

    private const val PREFS = "maps"
    private const val KEY_OPEN_HINT = "open_hint"

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /**
     * After an install from here, Home reminds the driver once to open Vela Maps, which asks for the
     * location only on the phone: until it's opened from there, or the reminder is put away.
     */
    fun hintDue(context: Context): Boolean = prefs(context).getBoolean(KEY_OPEN_HINT, false)

    fun hintSeen(context: Context) {
        prefs(context).edit().remove(KEY_OPEN_HINT).apply()
    }

    /** Counts the tries: a download that was cancelled, or outlived by another, changes nothing. */
    @Volatile private var run = 0

    private fun set(mine: Int, state: State): Boolean = synchronized(this) {
        if (mine != run) return false
        flow.value = state
        true
    }

    private class Cancelled : RuntimeException()

    /** What stopped it, already in the driver's words. [page] as in [State.Failed]. */
    private class Told(message: String, val page: Boolean = true) : RuntimeException(message)

    private fun told(@StringRes id: Int, vararg args: Any, page: Boolean = true): Nothing =
        throw Told(Words.get(id, *args), page)

    val busy: Boolean
        get() = flow.value.let { it is State.Looking || it is State.Downloading || it is State.Checking }

    /**
     * The tap: downloads, checks and opens Android's installer. With the file already here (the
     * installer was closed without installing), only the installer again.
     */
    fun get(context: Context) {
        val app = context.applicationContext
        val mine = synchronized(this) {
            val current = flow.value
            if (busy) return
            if (current is State.Ready && current.apk.isFile) null else {
                flow.value = State.Looking
                ++run
            }
        }
        if (mine == null) {
            install(app)
            return
        }
        Thread({
            // What an earlier try left goes; each try has a file of its own, so one that was stopped
            // and only notices later can't take this one's file away.
            val folder = dir(app)
            val started = synchronized(this) {
                if (mine == run) {
                    folder.deleteRecursively()
                    folder.mkdirs()
                }
                mine == run
            }
            if (!started) return@Thread
            val apk = File(folder, "vela-maps-$mine.apk")
            val result = runCatching {
                val asset = find()
                MyCarLog.i("maps: getting ${asset.name}" + if (asset.size > 0) " (${asset.size} bytes)" else "")
                fetch(asset, apk, mine)
                if (!set(mine, State.Checking)) throw Cancelled()
                verify(app, apk)
            }
            val failure = result.exceptionOrNull()
            when {
                failure is Cancelled || mine != run -> apk.delete()
                failure != null -> {
                    apk.delete()
                    MyCarLog.w("maps: could not get Vela Maps: ${failure.javaClass.simpleName}: ${failure.message}")
                    set(mine, problem(failure))
                }
                set(mine, State.Ready(apk)) -> {
                    MyCarLog.i("maps: downloaded and checked, over to Android's installer")
                    install(app)
                }
                else -> apk.delete()
            }
        }, "mycar-maps").start()
    }

    /** Stops a download under way, or puts away what went wrong. The file goes too. */
    fun cancel(context: Context) {
        val mine = synchronized(this) {
            flow.value = State.Idle
            ++run
        }
        val app = context.applicationContext
        // Unless another try began in the meantime: the folder is that one's then.
        Thread({ synchronized(this) { if (mine == run) runCatching { dir(app).deleteRecursively() } } }, "mycar-maps").start()
    }

    /**
     * myCar is in front again: with Vela Maps on the phone now, nothing is left to do and the
     * download can go. Returns whether that was the case.
     */
    fun settle(context: Context): Boolean {
        if (flow.value !is State.Ready || !MapApps.installed(context, MapApps.VELA)) return false
        MyCarLog.i("maps: Vela Maps is on the phone")
        prefs(context).edit().putBoolean(KEY_OPEN_HINT, true).apply()
        cancel(context)
        return true
    }

    /**
     * Hands the checked file to Android's installer. Android asks the driver before it installs,
     * and the first time sends them to allow installs from myCar, then carries on by itself.
     */
    fun install(context: Context) {
        val ready = flow.value as? State.Ready ?: return
        if (!ready.apk.isFile) {
            // Android cleared the cache in the meantime: from the start, at the next tap.
            flow.value = State.Idle
            return
        }
        // Off the main thread too: a throw here (no installer to hand it to) would end myCar.
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.logshare", ready.apk)
            context.startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }.onFailure {
            MyCarLog.w("maps: couldn't open Android's installer: ${it.message}")
            flow.value = State.Failed(Words.get(R.string.maps_error_installer))
        }
    }

    /** Vela's own page in the browser: the way by hand when the tap doesn't work. */
    fun openPage(context: Context): Boolean = runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PAGE)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess

    // --- GitHub ------------------------------------------------------------------------------

    /** The file for this phone: from the release's list, or by the name Vela gives it. */
    private fun find(): MapAsset.Asset {
        val abis = Build.SUPPORTED_ABIS.toList()
        val listed = runCatching { listed() }
        listed.exceptionOrNull()?.let { MyCarLog.w("maps: GitHub's list of the release couldn't be read (${it.message})") }
        listed.getOrNull()?.let { assets -> MapAsset.pick(assets, abis) }?.let { return it }
        // The list unread, or with no file for this phone: GitHub limits how often one address may
        // ask for it, and phones behind one address share that. The file by its name still comes,
        // with no size or sum to check it against; whose it is gets checked all the same.
        val name = MapAsset.nameFor(abis)
        return MapAsset.Asset(name, BY_NAME + name, size = -1, sha256 = null)
    }

    private fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 30_000
        setRequestProperty("User-Agent", "myCar/${BuildConfig.VERSION_NAME}")
    }

    private fun listed(): List<MapAsset.Asset> {
        val conn = open(LATEST).apply { setRequestProperty("Accept", "application/vnd.github+json") }
        try {
            if (conn.responseCode !in 200..299) error("GitHub answered ${conn.responseCode}")
            val assets = JSONObject(conn.inputStream.bufferedReader().use { it.readText() }).optJSONArray("assets")
                ?: return emptyList()
            return (0 until assets.length()).map { assets.getJSONObject(it) }.map { asset ->
                MapAsset.Asset(
                    name = asset.optString("name"),
                    url = asset.optString("browser_download_url"),
                    size = asset.optLong("size", -1),
                    sha256 = asset.optString("digest").takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:"),
                )
            }.filter { it.url.startsWith("https://") }
        } finally {
            conn.disconnect()
        }
    }

    private fun fetch(asset: MapAsset.Asset, into: File, mine: Int) {
        val conn = open(asset.url)
        try {
            val code = conn.responseCode
            if (code == 404) told(R.string.maps_error_no_file)
            if (code !in 200..299) told(R.string.maps_error_not_sent, code)
            val total = asset.size.takeIf { it > 0 } ?: conn.contentLengthLong.coerceAtLeast(0)
            val digest = MessageDigest.getInstance("SHA-256")
            var done = 0L
            var shown = -1L
            if (!set(mine, State.Downloading(0, total))) throw Cancelled()
            try {
                conn.inputStream.use { input ->
                    into.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            if (mine != run) throw Cancelled()
                            output.write(buffer, 0, n)
                            digest.update(buffer, 0, n)
                            done += n
                            // Whole percents only (or megabytes, with no total), so the screen isn't redrawn for every buffer.
                            val step = if (total > 0) done * 100 / total else done / 1_000_000
                            if (step != shown) {
                                shown = step
                                if (!set(mine, State.Downloading(done, total))) throw Cancelled()
                            }
                        }
                    }
                }
            } catch (e: IOException) {
                if (mine != run) throw Cancelled()
                // The file had begun to come: what broke is the download (the network went, or Android
                // put myCar to sleep behind another app), not the way to GitHub. A full phone says so itself.
                MyCarLog.w("maps: the download broke off after $done bytes: ${e.javaClass.simpleName}: ${e.message}")
                if (noSpace(e)) throw e
                told(R.string.maps_error_stopped)
            }
            if (asset.size > 0 && done != asset.size) told(R.string.maps_error_stopped)
            val hex = digest.digest().joinToString("") { "%02x".format(it) }
            if (asset.sha256 != null && !hex.equals(asset.sha256, ignoreCase = true)) told(R.string.maps_error_damaged)
        } finally {
            conn.disconnect()
        }
    }

    // --- Whose file it is --------------------------------------------------------------------

    /**
     * The downloaded file is Vela Maps, signed by Vela: Android reads the file's own signature
     * (and checks the file against it), and one of its certificates must be the one Vela publishes.
     */
    private fun verify(context: Context, apk: File) {
        val info = archiveInfo(context.packageManager, apk)
        val signing = info?.signingInfo
        // The file's signers, and the keys before them if the app changed its key over the years.
        val certificates: List<Signature> =
            signing?.apkContentsSigners.orEmpty().toList() + signing?.signingCertificateHistory.orEmpty().toList()
        val signers = certificates.map { certificate ->
            MessageDigest.getInstance("SHA-256").digest(certificate.toByteArray()).joinToString("") { "%02x".format(it) }
        }
        if (info?.packageName != MapApps.VELA || !MapAsset.signedBy(signers, SIGNER)) {
            MyCarLog.w("maps: the file isn't Vela's own (package ${info?.packageName}, ${signers.size} certificate(s): ${signers.joinToString { it.take(16) }})")
            // Not with the way to Vela's page under it: that page is where this file came from.
            told(R.string.maps_error_not_vela, page = false)
        }
    }

    private fun archiveInfo(manager: PackageManager, apk: File): PackageInfo? =
        if (Build.VERSION.SDK_INT >= 33) {
            manager.getPackageArchiveInfo(apk.path, PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()))
        } else {
            @Suppress("DEPRECATION")
            manager.getPackageArchiveInfo(apk.path, PackageManager.GET_SIGNING_CERTIFICATES)
        }

    /**
     * What stopped it, in the driver's words: myCar's own sentences ([Told]) as they are, Java's
     * ("Unable to resolve host…", "timeout", "ENOSPC…") as what they mean.
     */
    private fun problem(e: Throwable): State.Failed = when {
        e is Told -> State.Failed(e.message.orEmpty(), e.page)
        noSpace(e) -> State.Failed(Words.get(R.string.maps_error_no_space, ABOUT_MB))
        else -> State.Failed(Words.get(R.string.maps_error_no_github))
    }

    private fun noSpace(e: Throwable): Boolean =
        e.message.orEmpty().let { "ENOSPC" in it || it.contains("no space", ignoreCase = true) }

    private fun dir(context: Context) = File(context.cacheDir, "maps")
}
