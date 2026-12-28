package io.github.sirionero.mycar.door

import android.annotation.SuppressLint
import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import io.github.sirionero.mycar.MyCarLog
import io.github.sirionero.mycar.car.userAgentFor
import io.github.sirionero.mycar.webmusic.WebMusicPlayer
import org.json.JSONTokener
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

/**
 * A search for myGlass, asked of a service's own search page: loaded out of sight in myCar's web
 * engine - the one the services' players in the car use, with their cookies and a computer's user
 * agent, so signed in where the driver signed in - and read as the page shows it
 * (assets/door/read.js). One page for every search, one search at a time: a new one ends the one
 * before. Nothing plays in it, and the car's own pages are never touched: while myCar is on a
 * car's screen the door doesn't search at all.
 *
 * The page stays for a little after a search, emptied, so the next one finds the engine warm;
 * then it goes, and at once when the phone is short of memory or saving battery. Everything here
 * is on the main thread, but [ask], which waits on the caller's.
 */
internal object DoorSearch {

    class Answer(val error: String?, val rows: List<DoorRow> = emptyList())

    private class Ask(val page: DoorPage, val address: String, val limit: Int) {
        val done = CompletableFuture<Answer>()
        val started = SystemClock.uptimeMillis()
        var finished = false
        var failed: String? = null
        var read: DoorRead? = null
        var count = -1
        var same = 0
        var humans = 0
    }

    private val main = Handler(Looper.getMainLooper())
    private var web: WebView? = null
    private var reader: String? = null
    private var ask: Ask? = null
    private val poll = Runnable { poll() }
    private val giveUp = Runnable { ask?.let { end(it, it.read?.rows.orEmpty(), it.failed ?: DoorPact.NO_ANSWER) } }
    private val leave = Runnable { release("unused for a while") }

    /** What [page] finds for [words]: waits for it, no longer than [DoorPact.SEARCH_MS]. Never on the main thread. */
    fun ask(context: Context, page: DoorPage, words: String, limit: Int): Answer {
        val ask = Ask(page, page.pageFor(words), limit)
        val app = context.applicationContext
        main.post { start(app, ask) }
        return runCatching { ask.done.get(DoorPact.SEARCH_MS + SLACK_MS, TimeUnit.MILLISECONDS) }.getOrElse {
            main.post { end(ask, emptyList(), DoorPact.NO_ANSWER) }
            Answer(DoorPact.NO_ANSWER)
        }
    }

    /** The search under way ends now, answered [DoorPact.STOPPED]. From any thread. */
    fun stop() {
        main.post { ask?.let { end(it, emptyList(), DoorPact.STOPPED) } }
    }

    /** The phone wants memory back: the page goes, unless it's being read right now, and the covers with it. */
    fun trim(level: Int) {
        if (level < ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW || level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) return
        main.post {
            if (ask == null) release("the phone is short of memory")
            DoorArt.forget()
        }
    }

    private fun start(context: Context, ask: Ask) {
        this.ask?.let { end(it, emptyList(), DoorPact.STOPPED) }
        // On a car's screen myCar has its own pages of these services, playing: nothing is loaded beside them.
        if (WebMusicPlayer.pages != null) {
            release("myCar is on a car's screen")
            return answer(ask, Answer(DoorPact.DRIVING))
        }
        if (context.getSystemService(ConnectivityManager::class.java)?.activeNetwork == null) return answer(ask, Answer(DoorPact.OFFLINE))
        val page = web ?: runCatching { make(context) }.getOrElse {
            MyCarLog.w("door: no web engine for a search (${it.javaClass.simpleName})")
            return answer(ask, Answer(DoorPact.NO_ANSWER))
        }.also { web = it }
        if (reader == null) reader = runCatching { context.assets.open("door/read.js").bufferedReader().use { it.readText() } }.getOrNull()
        this.ask = ask
        main.removeCallbacks(leave)
        page.loadUrl(ask.address)
        main.postDelayed(poll, FIRST_POLL_MS)
        main.postDelayed(giveUp, DoorPact.SEARCH_MS)
    }

    private fun poll() {
        val ask = ask ?: return
        val page = web ?: return
        val reader = reader ?: return end(ask, emptyList(), DoorPact.NO_ANSWER)
        page.evaluateJavascript("$reader\n__door(${quote(ask.page.id)}, ${ask.limit})") { value ->
            if (this.ask !== ask || web !== page) return@evaluateJavascript
            val said = runCatching { JSONTokener(value).nextValue() as? String }.getOrNull()
            val read = DoorRows.read(said, ask.page, ask.limit)
            if (read.rows.isNotEmpty()) ask.read = read
            ask.same = if (read.rows.size == ask.count) ask.same + 1 else 0
            ask.count = read.rows.size
            ask.humans = if (read.state == DoorRows.HUMAN) ask.humans + 1 else 0
            val at = page.url.orEmpty()
            when {
                // All that was asked for, or what there is and no more coming.
                read.rows.size >= ask.limit || (read.rows.isNotEmpty() && ask.same >= SETTLED) -> end(ask, read.rows, null)
                read.state == DoorRows.WALL || signIn(ask.page, at) -> end(ask, emptyList(), DoorPact.SIGN_IN)
                ask.humans >= HUMAN_POLLS -> {
                    ask.failed = "asked whether a person is there"
                    end(ask, emptyList(), DoorPact.NO_ANSWER)
                }
                else -> main.postDelayed(poll, POLL_MS)
            }
        }
    }

    /** The service sent the page to its sign-in: the results are behind an account. */
    private fun signIn(page: DoorPage, at: String): Boolean {
        val host = DoorCatalog.host(at) ?: return false
        return host !in page.opens && SIGN_IN.containsMatchIn(at)
    }

    private fun end(ask: Ask, rows: List<DoorRow>, error: String?) {
        if (ask.finished) return
        val took = SystemClock.uptimeMillis() - ask.started
        // Never the words, nor the address they are in.
        if (rows.isNotEmpty()) MyCarLog.i("door: ${ask.page.id}: ${rows.size} answers in $took ms")
        else if (error != DoorPact.STOPPED) MyCarLog.i("door: ${ask.page.id}: $error after $took ms${ask.failed?.let { " ($it)" }.orEmpty()}")
        answer(ask, if (rows.isNotEmpty()) Answer(null, rows) else Answer(error ?: DoorPact.NO_ANSWER))
    }

    private fun answer(ask: Ask, answer: Answer) {
        ask.finished = true
        ask.done.complete(answer)
        if (this.ask !== ask) return
        this.ask = null
        main.removeCallbacks(poll)
        main.removeCallbacks(giveUp)
        val page = web ?: return
        // The page goes, the engine stays warm for the next search: nothing of the service is left running.
        page.stopLoading()
        page.loadUrl(BLANK)
        main.removeCallbacks(leave)
        val saving = page.context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
        main.postDelayed(leave, if (saving) 0 else KEEP_MS)
    }

    private fun release(why: String) {
        main.removeCallbacks(leave)
        val page = web ?: return
        ask?.let { end(it, emptyList(), DoorPact.NO_ANSWER) }
        web = null
        page.stopLoading()
        page.destroy()
        MyCarLog.i("door: the search's page is gone ($why)")
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun make(context: Context): WebView {
        val page = WebView(context)
        val s = page.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        // Nothing plays here, whatever the page tries.
        s.mediaPlaybackRequiresUserGesture = true
        s.useWideViewPort = true
        s.loadWithOverviewMode = true
        s.userAgentString = userAgentFor(page, desktop = true)
        page.webViewClient = Client()
        // What the page writes on its console stays there: Android would copy it, addresses and all, into the phone's log.
        page.webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(message: ConsoleMessage): Boolean = true
        }
        // Never on a screen: laid out by hand, a computer's window tall enough for ten rows.
        page.measure(View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY))
        page.layout(0, 0, WIDTH, HEIGHT)
        MyCarLog.i("door: a page for myGlass's searches, out of sight")
        return page
    }

    private class Client : WebViewClient() {
        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) = Unit

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (!request.isForMainFrame || view !== web) return
            val ask = ask ?: return
            val offline = view.context.getSystemService(ConnectivityManager::class.java)?.activeNetwork == null ||
                error.errorCode in listOf(ERROR_HOST_LOOKUP, ERROR_CONNECT, ERROR_IO)
            ask.failed = "the page didn't load: ${error.errorCode}"
            end(ask, emptyList(), if (offline) DoorPact.OFFLINE else DoorPact.NO_ANSWER)
        }

        override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
            if (!request.isForMainFrame || view !== web || response.statusCode < 400) return
            val ask = ask ?: return
            ask.failed = "the page answered ${response.statusCode}"
            end(ask, emptyList(), DoorPact.NO_ANSWER)
        }

        // A link of the page that would leave for an app (spotify:, intent:): nowhere.
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
            request.url.scheme != "https" && request.url.scheme != "about"

        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            if (view === web) {
                ask?.failed = "the web engine's process went"
                release("its process went")
            } else {
                view.destroy()
            }
            return true
        }
    }

    private fun quote(text: String): String = "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

    private val SIGN_IN = Regex("accounts\\.|login|signin|sign-in|ServiceLogin", RegexOption.IGNORE_CASE)
    private const val BLANK = "about:blank"
    private const val WIDTH = 1280
    private const val HEIGHT = 1800
    private const val FIRST_POLL_MS = 500L
    private const val POLL_MS = 300L
    /** Polls with the same rows before fewer than asked are taken for all there is. */
    private const val SETTLED = 3
    private const val HUMAN_POLLS = 8
    /** How long the engine stays after a search, for the next one. */
    private const val KEEP_MS = 60_000L
    private const val SLACK_MS = 1_500L
}
