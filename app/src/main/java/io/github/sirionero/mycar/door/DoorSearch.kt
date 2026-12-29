package io.github.sirionero.mycar.door

import android.annotation.SuppressLint
import android.content.ComponentCallbacks2
import android.content.Context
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
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import io.github.sirionero.mycar.MyCarLog
import io.github.sirionero.mycar.car.userAgentFor
import io.github.sirionero.mycar.webmusic.WebMusicPlayer
import org.json.JSONTokener
import java.io.ByteArrayInputStream
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * A search for myGlass, asked of a service's own search page: loaded out of sight in myCar's web
 * engine - the one the services' players in the car use, with their cookies and a computer's user
 * agent, so signed in where the driver signed in - and read as the page shows it
 * (assets/door/read.js). One page for every search, one search at a time: a new one ends the one
 * before. Nothing plays in it, and the car's own pages are never touched: while myCar is on a
 * car's screen the door doesn't search at all, and when a car's screen comes the page goes before
 * the car's own are made ([carCame]).
 *
 * Where the service's page takes the words by itself ([DoorPage.home]) its own router is told them,
 * as when somebody types in its search field: no request with the words in its address leaves, so
 * the web engine's cache keeps none. Where the words have to go in an address, the engine's cache
 * is emptied when the search ends: what somebody looked for is not left in a file.
 *
 * The page stays for a few seconds after a search, without results, so the next one finds it ready;
 * then it goes, and at once when the phone is short of memory or saving battery. Everything here
 * is on the main thread, but [ask], which waits on the caller's.
 */
internal object DoorSearch {

    class Answer(val error: String?, val rows: List<DoorRow> = emptyList())

    private class Ask(val page: DoorPage, val words: String, val limit: Int) {
        val address = page.pageFor(words)
        var phase = LOADING
        var routed = 0L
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
    /** The service whose wordless search page is loaded and ready for its router, if any. */
    private var home: String? = null
    /** Everything this page has been asked for since it was made, for the thread that sees its requests: it may tell any of it later. */
    @Volatile private var sought: Set<String> = emptySet()
    @Volatile private var asked: DoorPage? = null
    /** The page's requests that got nothing, since the search began: only counted. */
    private val stopped = AtomicInteger()
    /** [unwritten] as the web engine runs it in every document of the page before the page's own scripts, where it can. */
    private var keeper: ScriptHandler? = null
    /** The host of a request that carried the words in its address, since the cache was last emptied. */
    @Volatile private var written: String? = null
    private val poll = Runnable { poll() }
    private val giveUp = Runnable { ask?.let { end(it, it.read?.rows.orEmpty(), it.failed ?: DoorPact.NO_ANSWER) } }
    private val leave = Runnable { release("unused for a while") }

    /** What [page] finds for [words]: waits for it, no longer than [DoorPact.SEARCH_MS]. Never on the main thread. */
    fun ask(context: Context, page: DoorPage, words: String, limit: Int): Answer {
        val ask = Ask(page, words, limit)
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

    /**
     * myCar is on a car's screen from now: the search under way ends, answered [DoorPact.DRIVING], and the page goes
     * at once - before the car's own pages are made, so it is never beside the ones that play. On the main thread.
     */
    fun carCame() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            main.post { carCame() }
            return
        }
        ask?.let { end(it, emptyList(), DoorPact.DRIVING) }
        release(ON_A_CAR)
    }

    /** The phone wants memory back: the page goes, unless it's being read right now, and the covers with it. */
    fun trim(level: Int) {
        // Android says "in the background" to every app nobody is looking at, which the door always is: that isn't it.
        if (level < ComponentCallbacks2.TRIM_MEMORY_COMPLETE) return
        main.post {
            if (ask == null) release("the phone is short of memory")
            DoorArt.forget()
        }
    }

    private fun start(context: Context, ask: Ask) {
        this.ask?.let { end(it, emptyList(), DoorPact.STOPPED) }
        // On a car's screen myCar has its own pages of these services, playing: nothing is loaded beside them.
        if (WebMusicPlayer.pages != null) {
            release(ON_A_CAR)
            return answer(ask, Answer(DoorPact.DRIVING))
        }
        this.ask = ask
        main.removeCallbacks(leave)
        begin(context, ask, SystemClock.uptimeMillis() + NETWORK_MS)
    }

    private fun begin(context: Context, ask: Ask, until: Long) {
        if (this.ask !== ask || ask.finished) return
        if (WebMusicPlayer.pages != null) return carCame()
        if (context.getSystemService(ConnectivityManager::class.java)?.activeNetwork == null) {
            // An app nobody was using has no network for a moment after it is woken (Android 15 and later keep it
            // from the ones in the background): "offline" only if it is still so a little later.
            if (SystemClock.uptimeMillis() >= until) return answer(ask, Answer(DoorPact.OFFLINE))
            main.postDelayed({ begin(context, ask, until) }, NETWORK_POLL_MS)
            return
        }
        val page = web ?: runCatching { make(context) }.getOrElse {
            MyCarLog.w("door: no web engine for a search (${it.javaClass.simpleName})")
            return answer(ask, Answer(DoorPact.NO_ANSWER))
        }.also { web = it }
        if (reader == null) reader = runCatching { context.assets.open("door/read.js").bufferedReader().use { it.readText() } }.getOrNull()
        sought = sought + ask.words
        asked = ask.page
        stopped.set(0)
        main.removeCallbacks(leave)
        // Before anything of the page runs, in every document and frame it loads from here on: the reading comes too
        // late for what its scripts write as they start.
        runCatching { keeper?.remove() }
        keeper = null
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            keeper = runCatching { WebViewCompat.addDocumentStartJavaScript(page, unwritten(sought), setOf("*")) }.getOrNull()
        }
        val wordless = ask.page.home
        when {
            wordless == null -> whole(page, ask)
            home == ask.page.id -> ask.phase = CLEARING
            else -> {
                home = null
                page.loadUrl(wordless)
            }
        }
        main.postDelayed(poll, if (ask.phase == CLEARING) 0 else FIRST_POLL_MS)
        main.postDelayed(giveUp, DoorPact.SEARCH_MS)
    }

    private fun poll() {
        val ask = ask ?: return
        val page = web ?: return
        // A car's screen came meanwhile, however it did: nothing of the door stays beside its pages.
        if (WebMusicPlayer.pages != null) return carCame()
        val reader = reader ?: return end(ask, emptyList(), DoorPact.NO_ANSWER)
        if (ask.phase == LOADING) {
            // The wordless page is still coming (onPageFinished says when), unless the service sent it to its sign-in.
            if (signIn(ask.page, page.url.orEmpty())) end(ask, emptyList(), DoorPact.SIGN_IN) else main.postDelayed(poll, POLL_MS)
            return
        }
        page.evaluateJavascript("${unwritten(sought)}\n$reader\n__door(${quote(ask.page.id)}, ${ask.limit})") { value ->
            if (this.ask !== ask || web !== page) return@evaluateJavascript
            val said = runCatching { JSONTokener(value).nextValue() as? String }.getOrNull()
            val read = DoorRows.read(said, ask.page, ask.limit)
            if (ask.phase == CLEARING) {
                // The rows of the search before are still there until the page has taken them away: they aren't this one's.
                if (read.rows.isEmpty()) {
                    ask.phase = ROUTED
                    ask.routed = SystemClock.uptimeMillis()
                    route(page, ask.page.route(ask.address))
                } else {
                    ask.page.home?.let { route(page, ask.page.route(it)) }
                }
                main.postDelayed(poll, POLL_MS)
                return@evaluateJavascript
            }
            if (ask.phase == ROUTED && read.rows.isEmpty() && SystemClock.uptimeMillis() - ask.routed > ROUTER_MS) {
                // The page's router didn't take the words (the page changed): the address with the words in it, then.
                MyCarLog.i("door: ${ask.page.id}: its page didn't take the words by itself, loading the results' address")
                whole(page, ask)
                main.postDelayed(poll, FIRST_POLL_MS)
                return@evaluateJavascript
            }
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
        val others = stopped.get().let { if (it > 0) "; $it of its page's requests to others got nothing" else "" }
        if (rows.isNotEmpty()) MyCarLog.i("door: ${ask.page.id}: ${rows.size} answers in $took ms$others")
        else if (error != DoorPact.STOPPED) MyCarLog.i("door: ${ask.page.id}: $error after $took ms${ask.failed?.let { " ($it)" }.orEmpty()}$others")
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
        val wordless = ask.page.home
        if (wordless != null && home == ask.page.id && ask.phase != WHOLE && (answer.error == null || answer.error == DoorPact.STOPPED)) {
            // The page stays, without its results, for the next words.
            route(page, ask.page.route(wordless))
        } else {
            // The page goes, the engine stays warm for the next search: nothing of the service is left running.
            home = null
            page.stopLoading()
            page.loadUrl(BLANK)
        }
        written?.let { host ->
            // A request had the words in its address, and the engine's cache keeps addresses: nothing of it stays.
            written = null
            page.clearCache(true)
            MyCarLog.i("door: ${ask.page.id}: the web engine's cache emptied, the words were in an address of $host")
        }
        main.removeCallbacks(leave)
        val saving = page.context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
        main.postDelayed(leave, if (saving || WebMusicPlayer.pages != null) 0 else KEEP_MS)
    }

    private fun release(why: String) {
        main.removeCallbacks(leave)
        val page = web ?: return
        ask?.let { end(it, emptyList(), DoorPact.NO_ANSWER) }
        main.removeCallbacks(leave)
        web = null
        home = null
        sought = emptySet()
        asked = null
        runCatching { keeper?.remove() }
        keeper = null
        if (written != null) {
            written = null
            page.clearCache(true)
        }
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

    /** The service's page loaded whole at the address with the words in it. */
    private fun whole(page: WebView, ask: Ask) {
        ask.phase = WHOLE
        home = null
        page.loadUrl(ask.address)
    }

    /**
     * The page doesn't get to keep the words: what it would write of them in its own stores on the phone (the last
     * searches, where it was, what it means to tell its counters later) isn't written, as when the store is full. Its
     * other notes, the ones its player in the car lives on, go as always. Run by the web engine at the start of every
     * document and frame, before the page's own scripts ([keeper]), and said again at every reading, which is what
     * tells a page that stays (Spotify's) the words of the next search; where the engine can't run a script at the
     * start, only at every reading, as before.
     *
     * [words] is everything the page has been asked: it may write the words before as well as the ones now.
     *
     * What this doesn't cover: a note written as a property (`localStorage.x = ...`, not `setItem`); what a worker of
     * the page writes (a worker has its own IndexedDB and runs none of this); a frame that was there before the words
     * (only the page itself is told the next ones); the cookies. The emulator's check of myCar's files is what says
     * whether a page does any of it.
     */
    private fun unwritten(words: Set<String>): String = "(function(a){" +
        "function flat(t){t=String(t).toLowerCase();for(var i=0;i<4;i++)t=t.replace(/%25/g,'%');return t.replace(/%20|%2b|\\+/g,' ');}" +
        "var s=[];for(var j=0;j<a.length;j++)s.push(flat(a[j]),flat(encodeURIComponent(a[j])));" +
        "window.__doorWords=s;if(window.__doorKeeps)return;window.__doorKeeps=true;" +
        "function has(t){t=flat(t);var s=window.__doorWords||[];" +
        "for(var i=0;i<s.length;i++)if(s[i]&&t.indexOf(s[i])>=0)return true;return false;}" +
        "function full(){return new DOMException('The quota has been exceeded.','QuotaExceededError');}" +
        "var set=Storage.prototype.setItem;Storage.prototype.setItem=function(k,v){if(has(k+' '+v))throw full();return set.apply(this,arguments);};" +
        "function guard(o,n){var f=o&&o.prototype&&o.prototype[n];if(!f)return;o.prototype[n]=function(v,k){" +
        "var t='';try{t=JSON.stringify([v,k])||'';}catch(x){}if(has(t))throw full();return f.apply(this,arguments);};}" +
        "guard(window.IDBObjectStore,'put');guard(window.IDBObjectStore,'add');guard(window.IDBCursor,'update');" +
        "})([${words.joinToString(",") { quote(it.trim().lowercase()) }}]);"

    /** Tells the page's own router an address of its site, as its links do. */
    private fun route(page: WebView, path: String) {
        page.evaluateJavascript("history.pushState(null,'',${quote(path)});window.dispatchEvent(new PopStateEvent('popstate',{state:null}));", null)
    }

    private class Client : WebViewClient() {
        override fun onPageFinished(view: WebView, url: String?) {
            val ask = ask ?: return
            if (view !== web || ask.phase != LOADING) return
            val wordless = ask.page.home ?: return
            if (DoorCatalog.host(url.orEmpty()) != DoorCatalog.host(wordless)) return
            home = ask.page.id
            ask.phase = CLEARING
        }

        /**
         * On the engine's own thread. The words are for the service: its page doesn't get to pass them on. While the
         * page lives, (1) a request with any of the words it was asked in its address, to a host that isn't the
         * service's, gets an empty answer - a counter of visits is told the page's address; (2) so does every request
         * of the page that sends something (not a GET) to a host that is neither the service's nor one of its covers',
         * whether the words show or not: what such a request carries can't be seen from here; (3) the page itself
         * doesn't leave for another host ([shouldOverrideUrlLoading]). What this doesn't see: the requests of a
         * service worker of the page, which don't come this way, and what goes to the service itself. The empty answer
         * is one the page's script may read, so that the engine has no error to write about it ([DoorPage.nothingFor]).
         */
        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            val page = asked ?: return null
            val address = request.url.toString()
            val words = sought
            if (page.stops(address, request.isForMainFrame, request.method.orEmpty(), words)) {
                stopped.incrementAndGet()
                // Nothing, in an answer the page's script may read: see [DoorPage.nothingFor] for why.
                return WebResourceResponse("text/plain", "utf-8", 200, "OK", page.nothingFor(request.requestHeaders.orEmpty()), ByteArrayInputStream(ByteArray(0)))
            }
            // To the service itself, with the words in the address: the engine's cache keeps addresses.
            if (written == null && words.any { DoorCatalog.says(address, it) }) {
                written = request.url.host.orEmpty().lowercase() + if (request.isForMainFrame) ", a page" else ""
            }
            return null
        }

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

        // A link of the page that would leave for an app (spotify:, intent:): nowhere. And the page itself doesn't go
        // to a host that isn't the service's, where it could take the words along: the search ends there - at the
        // sign-in of the service, if that is where it was sent.
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            if (request.url.scheme == "about") return false
            if (request.url.scheme != "https") return true
            if (!request.isForMainFrame || view !== web) return false
            val page = asked ?: return true
            if (DoorCatalog.host(request.url.toString())?.let(page::own) == true) return false
            ask?.let {
                val signIn = signIn(it.page, request.url.toString())
                if (!signIn) it.failed = "its page was leaving for another site"
                // Not from inside the engine's question: ending a search loads another page.
                main.post { end(it, emptyList(), if (signIn) DoorPact.SIGN_IN else DoorPact.NO_ANSWER) }
            }
            return true
        }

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
    private const val ON_A_CAR = "myCar is on a car's screen"
    private const val LOADING = 0
    private const val CLEARING = 1
    private const val ROUTED = 2
    private const val WHOLE = 3
    /** How long the page's own router has to show a first row before the results' address is loaded instead. */
    private const val ROUTER_MS = 4_000L
    /** How long a search waits for the phone to have a network before it says there is none. */
    private const val NETWORK_MS = 1_500L
    private const val NETWORK_POLL_MS = 150L
    private const val BLANK = "about:blank"
    private const val WIDTH = 1280
    private const val HEIGHT = 1800
    private const val FIRST_POLL_MS = 500L
    private const val POLL_MS = 300L
    /** Polls with the same rows before fewer than asked are taken for all there is. */
    private const val SETTLED = 5
    private const val HUMAN_POLLS = 8
    /**
     * How long the page stays after a search, for the next one. Short: once nobody asks, Android stops myCar's clocks
     * about ten seconds later (a cached app is frozen), and a page still there then would stay until myCar is woken.
     */
    private const val KEEP_MS = 6_000L
    private const val SLACK_MS = 1_500L
}
