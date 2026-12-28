package io.github.sirionero.mycar.door

import android.content.ComponentCallbacks2
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.webkit.CookieManager
import io.github.sirionero.mycar.MyCarLog
import io.github.sirionero.mycar.cinema.Cinema
import io.github.sirionero.mycar.cinema.SiteIcons
import io.github.sirionero.mycar.webmusic.WebMusic
import java.io.FileNotFoundException
import java.io.FileOutputStream

/**
 * The door myCar opens to the search of myGlass, the Home screen made by the same hands: which of
 * myCar's services are on, and what one of them finds for some words - a song's title, who it's by,
 * its cover, where it opens ([DoorPact]). The sign-ins stay here: a search runs in myCar, in the
 * web engine that has them ([DoorSearch]), and only its answers go out.
 *
 * It answers myGlass and nobody else, checked in every call by package name and signing
 * certificate; with no shortcut in debug builds, which end up on phones. What is looked for is
 * never written: not in the log, not in a file, not in the usage note.
 */
class GlassDoor : ContentProvider() {

    private var known = false

    override fun onCreate(): Boolean = true

    private fun onlyMyGlass() {
        val app = context ?: throw SecurityException()
        // Checked by Android against the caller's uid; null from inside myCar itself.
        val caller = callingPackage
        if (!DoorPact.mayCall(caller) { DoorSwitch.signedAsMyGlass(app, it) }) throw SecurityException()
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        onlyMyGlass()
        val app = context!!.applicationContext
        return when (method) {
            DoorPact.HELLO -> hello(extras)
            DoorPact.ALLOW -> Bundle().apply {
                DoorSwitch.set(app, DoorPact.allowed(extras?.getBoolean("on") == true))
                MyCarLog.i("door: myGlass's search ${if (DoorSwitch.state(app) == DoorPact.READY) "let in, from its own card" else "taken back, from myGlass"}")
                putString("state", DoorSwitch.state(app))
            }
            DoorPact.SEARCH -> search(extras)
            DoorPact.STOP -> Bundle().also { DoorSearch.stop() }
            else -> null
        }
    }

    private fun hello(extras: Bundle?): Bundle {
        val app = context!!.applicationContext
        val out = Bundle()
        out.putInt("version", minOf(DoorPact.VERSION, extras?.getInt("version", DoorPact.VERSION) ?: DoorPact.VERSION))
        val state = DoorSwitch.state(app)
        out.putString("state", state)
        if (state == DoorPact.OFF) return out
        out.putString("name", "myCar")
        out.putParcelableArrayList("services", ArrayList(services().map { (page, name, appPackage) ->
            Bundle().apply {
                putString("id", page.id)
                putString("name", name)
                putString("kind", if (page.video) DoorPact.VIDEO else DoorPact.MUSIC)
                putString("icon", uri("icon", page.id).toString())
                putInt("signed_in", signedIn(page))
                putInt("answers", if (page.reads) 1 else 0)
                appPackage?.let { putString("app", it) }
            }
        }))
        return out
    }

    /** The services on in myCar that the door knows a search page of: the music ones, then Cinema's sites. */
    private fun services(): List<Triple<DoorPage, String, String?>> {
        val app = context!!.applicationContext
        // A process woken only for this has read none of myCar's settings yet.
        if (!known) {
            // Once: what Music and Cinema have on is read from the settings, and kept up by them after that.
            WebMusic.init(app)
            Cinema.init(app)
            known = true
        }
        val music = WebMusic.enabled().mapNotNull { service -> DoorCatalog.byId(service.id)?.let { Triple(it, service.name, service.appPackage) } }
        val video = Cinema.sites.value.mapNotNull { site -> DoorCatalog.byId(DoorCatalog.cinema(site.host))?.let { Triple(it, site.name, null) } }
        return (music + video).distinctBy { it.first.id }
    }

    /** 1 with the cookie of a sign-in there, 0 without, -1 where the door can't tell. */
    private fun signedIn(page: DoorPage): Int {
        val (cookie, address) = page.account ?: return -1
        // Where the service has a site per country, the sign-in is on the one the person uses.
        val there = (listOf(address) + page.opens.map { "https://$it" }).distinct()
        val manager = runCatching { CookieManager.getInstance() }.getOrNull() ?: return -1
        return if (there.any { at -> manager.getCookie(at).orEmpty().split(';').any { it.substringBefore('=').trim() == cookie } }) 1 else 0
    }

    private fun search(extras: Bundle?): Bundle {
        val app = context!!.applicationContext
        val out = Bundle()
        if (DoorSwitch.state(app) != DoorPact.READY) return out.apply { putString("error", DoorPact.OFF) }
        val page = DoorCatalog.byId(extras?.getString("service"))
        val words = DoorPact.words(extras?.getString("words"))
        if (page == null || words == null) return out.apply { putString("error", DoorPact.UNKNOWN) }
        if (services().none { it.first.id == page.id }) return out.apply { putString("error", DoorPact.OFF) }
        out.putString("page", page.pageFor(words))
        // A service the door only knows the page of: found nothing, and the page is where to look.
        if (!page.reads) return out.apply { putParcelableArrayList("results", ArrayList<Bundle>()) }
        val answer = DoorSearch.ask(app, page, words, DoorPact.limit(extras?.getInt("limit") ?: 0))
        if (answer.error != null) return out.apply { putString("error", answer.error) }
        out.putParcelableArrayList("results", ArrayList(answer.rows.map { row ->
            Bundle().apply {
                putString("title", row.title)
                if (row.by.isNotEmpty()) putString("by", row.by)
                putLong("duration", row.durationMs)
                row.art?.let { putString("art", uri("art", DoorArt.keep(it)).toString()) }
                putString("open", row.open)
                putString("kind", if (page.video) DoorPact.VIDEO else DoorPact.SONG)
            }
        }))
        return out
    }

    private fun uri(kind: String, name: String): Uri =
        Uri.Builder().scheme("content").authority(context!!.packageName + ".myglass").appendPath(kind).appendPath(name).build()

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        onlyMyGlass()
        val app = context!!.applicationContext
        if (mode != "r" || DoorSwitch.state(app) == DoorPact.OFF) throw FileNotFoundException()
        val path = uri.pathSegments
        if (path.size != 2) throw FileNotFoundException()
        return when (path[0]) {
            "art" -> {
                val jpeg = DoorArt.jpeg(path[1]) ?: throw FileNotFoundException()
                openPipeHelper(uri, "image/jpeg", null, jpeg) { pipe, _, _, _, bytes ->
                    runCatching { FileOutputStream(pipe.fileDescriptor).use { it.write(bytes!!) } }
                }
            }
            "icon" -> {
                // The icon the site gives of itself, as myCar keeps it for its tile in the car; none until it has come.
                val host = services().firstOrNull { it.first.id == path[1] }?.first?.let(::iconHost) ?: throw FileNotFoundException()
                val file = SiteIcons.kept(app, host)
                if (!file.isFile) {
                    if (DoorSwitch.state(app) == DoorPact.READY) fetchIcon(path[1])
                    throw FileNotFoundException()
                }
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            }
            else -> throw FileNotFoundException()
        }
    }

    private fun iconHost(page: DoorPage): String =
        if (page.video) page.id.removePrefix(DoorPact.CINEMA) else WebMusic.byId(page.id)?.host.orEmpty()

    /** Asked of the site in the background, as when its tile shows in the car: there the next time. */
    private fun fetchIcon(id: String) {
        val app = context!!.applicationContext
        val site = WebMusic.byId(id)?.site ?: Cinema.sites.value.firstOrNull { DoorCatalog.cinema(it.host) == id } ?: return
        SiteIcons.load(app, listOf(site))
    }

    override fun getType(uri: Uri): String? = when (uri.pathSegments.firstOrNull()) {
        "art" -> "image/jpeg"
        "icon" -> "image/png"
        else -> null
    }

    override fun onTrimMemory(level: Int) {
        DoorSearch.trim(level)
    }

    override fun onLowMemory() {
        DoorSearch.trim(ComponentCallbacks2.TRIM_MEMORY_COMPLETE)
    }

    // Nothing here is a table.
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? {
        onlyMyGlass()
        return null
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? {
        onlyMyGlass()
        return null
    }

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int {
        onlyMyGlass()
        return 0
    }

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int {
        onlyMyGlass()
        return 0
    }
}
