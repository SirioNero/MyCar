package io.github.sirionero.mycar.ui

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.SystemClock
import android.text.Html
import android.view.Choreographer
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.sirionero.mycar.AppSettings
import io.github.sirionero.mycar.BuildConfig
import io.github.sirionero.mycar.MyCarLog
import io.github.sirionero.mycar.places.Place
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.log.Logger
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.module.http.HttpRequestUtil
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

/**
 * The map behind the phone's Home: there to see a place and pick it, never to guide (the car's map
 * app does that). Drawn by MapLibre Native from OpenFreeMap's tiles, which the phone downloads
 * while the Home is on screen; nothing of the map is in myCar. The tiles the phone asks for say
 * which part of the map is looked at (as the Home opens, the part around the phone), and the Home's
 * credits say so; where the phone is exactly is never sent anywhere.
 *
 * It exists only while the Home is in view. With the phone locked, another app in front or another
 * of myCar's screens up, the map is taken down and its memory given back: a drive with the phone in
 * a pocket carries no map of myCar's.
 */

/** Whether the Home has its map: on, unless turned off in Settings or the phone can't draw one. */
internal object HomeMapSetting {

    private const val KEY = "home_map"
    private const val OFF = "off"

    /** MapLibre draws with Vulkan 1.0 (its manifest's own number), and nothing else in this build. */
    private const val VULKAN_1_0 = 0x400003

    @Volatile private var flow: MutableStateFlow<Boolean>? = null

    private fun flow(context: Context): MutableStateFlow<Boolean> =
        flow ?: synchronized(this) {
            flow ?: MutableStateFlow(AppSettings.getString(context, KEY, "") != OFF).also { flow = it }
        }

    /** The choice in Settings. */
    fun wanted(context: Context): StateFlow<Boolean> = flow(context)

    fun set(context: Context, on: Boolean) {
        AppSettings.putString(context, KEY, if (on) "" else OFF)
        flow(context).value = on
    }

    /** Whether this phone can draw the map at all. Nearly every phone with Android 12 can. */
    fun canDraw(context: Context): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION, VULKAN_1_0).also { can ->
            if (!can && !saidCannot) {
                saidCannot = true
                MyCarLog.i("this phone has no Vulkan 1.0: the Home has no map", "home map")
            }
        }

    @Volatile private var saidCannot = false
}

/** How the map looks: which of OpenFreeMap's styles, and the colours of what myCar draws on it. */
internal data class HomeMapLook(val dark: Boolean, val ground: Int, val accent: Int, val pin: Int)

/** What the Home asks of its map, and what the map says back. */
@Stable
internal class HomeMapState {
    /** The place under the pin: the one looked at, else the one that waits for the drive. */
    var pin: Place? by mutableStateOf(null)

    /** Where the phone is, when myCar may know: the blue dot. */
    var here: Here? by mutableStateOf(null)

    /** The map has nothing to draw: no network and nothing kept from before. */
    var failed: Boolean by mutableStateOf(false)

    /**
     * Whose map it is, in the words its style declares for itself, whole. OpenFreeMap's own until the
     * style has loaded and said them.
     */
    var credit: String by mutableStateOf(OPENFREEMAP_CREDIT)
        internal set

    /**
     * The middle of what the map shows and how close, as it last came to rest: what a search may
     * round into a zone ([io.github.sirionero.mycar.places.PlaceZone]). None until the map has come to rest once.
     */
    var centre: Move? by mutableStateOf(null)
        internal set

    /** Pixels of the map that the bar above and the console below cover: the camera aims between them. */
    var coveredTop: Int by mutableIntStateOf(0)
    var coveredBottom: Int by mutableIntStateOf(0)

    /** Where the camera is asked to go next; the map takes it. */
    internal var move: Move? by mutableStateOf(null)

    /** Brings [lat], [lng] to the middle of what shows of the map. */
    fun show(lat: Double, lng: Double, zoom: Double = PLACE_ZOOM) {
        move = Move(lat, lng, zoom)
    }

    class Here(val lat: Double, val lng: Double)
    internal class Move(val lat: Double, val lng: Double, val zoom: Double)

    companion object {
        /** Streets around a place, with their names. */
        const val PLACE_ZOOM = 15.0

        /** The part of town around the phone. */
        const val HERE_ZOOM = 14.5

        /** The attribution OpenFreeMap asks for (its README), as its styles declare it. */
        const val OPENFREEMAP_CREDIT = "OpenFreeMap © OpenMapTiles Data from OpenStreetMap"
    }
}

/** The map itself, filling [modifier]'s box. Compose draws over it. */
@Composable
internal fun HomeMap(state: HomeMapState, look: HomeMapLook, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val map = remember { HomeMapView(context, state) }
    // Straight from the lifecycle, not through a recomposition: Compose stops recomposing with the
    // screen off, which is exactly when the map has to go.
    DisposableEffect(owner, map) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> map.start()
                Lifecycle.Event.ON_STOP -> map.stop()
                else -> Unit
            }
        }
        // Adding it replays ON_START to a screen already in view.
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            map.stop()
        }
    }
    LaunchedEffect(map, look) { map.look(look) }
    LaunchedEffect(map) { snapshotFlow { state.pin }.collect { map.pinChanged() } }
    LaunchedEffect(map) { snapshotFlow { state.here }.collect { map.hereChanged() } }
    LaunchedEffect(map) { snapshotFlow { state.move }.collect { map.moveAsked() } }
    LaunchedEffect(map) { snapshotFlow { state.coveredTop to state.coveredBottom }.collect { map.coveredChanged() } }
    AndroidView(factory = { map.container }, modifier = modifier)
}

/** MapLibre's view, made when the Home comes into view and destroyed when it leaves. */
private class HomeMapView(private val context: Context, private val state: HomeMapState) {

    private val log = MyCarLog.tagged("home map")

    /** Stays in the Home's layout; the map's view comes and goes inside it. */
    val container = FrameLayout(context)

    private var view: MapView? = null
    private var map: MapLibreMap? = null
    private var style: Style? = null
    private var look: HomeMapLook? = null

    /** Where the camera was when the map last went, for it to come back there. In memory alone. */
    private var camera: CameraPosition? = null

    /** The driver has moved the map with a finger: the phone's first position no longer recentres it. */
    private var moved = false

    /** What myCar last aimed the map at, until a finger moves it: aimed at again when what covers the map changes. */
    private var aim: HomeMapState.Move? = null

    /** Whether the Home is in view: the map is made then, as soon as it knows how to look. */
    private var inView = false

    fun start() {
        inView = true
        makeAfterTheHome()
    }

    /**
     * Makes the map once the Home has drawn a frame of its own. Its library and its graphics side
     * take a moment to start, on this thread (0.03 to 0.4 s in the CI's emulators; the log says how
     * long on each phone), and the bar and the console must not wait for them: this is the screen
     * myCar opens on, also when a car connects.
     */
    private fun makeAfterTheHome() {
        if (view != null || !inView || look == null) return
        val frames = Choreographer.getInstance()
        // A callback runs as its frame begins, before the drawing: at the second, the first is drawn.
        frames.postFrameCallback { frames.postFrameCallback { make() } }
    }

    fun stop() {
        inView = false
        unmake()
    }

    private fun make() {
        if (view != null || !inView) return
        val look = look ?: return
        // Written down before the native side starts: see HomeMapGuard.
        HomeMapGuard.starting(context)
        val began = SystemClock.elapsedRealtime()
        val made = try {
            MapLibre.getInstance(context.applicationContext)
            quiet()
            val options = MapLibreMapOptions.createFromAttributes(context)
                // myCar says where the map comes from in its own words, over the console.
                .logoEnabled(false)
                .attributionEnabled(false)
                .compassEnabled(false)
                // North up and flat: a map to find a place on, read at a glance.
                .rotateGesturesEnabled(false)
                .tiltGesturesEnabled(false)
                .foregroundLoadColor(if (look.dark) HomeMapNight.LAND else HomeMapDay.LAND)
                .camera(camera ?: firstCamera())
            MapView(context, options).apply { onCreate(null) }
        } catch (error: Throwable) {
            // A phone MapLibre can't run on (no library for its processor, say): the Home without a map.
            log.w("the map can't be made here (${error.javaClass.simpleName})")
            HomeMapGuard.putAway(context)
            state.failed = true
            return
        }
        view = made
        state.failed = false
        container.addView(made, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        // How long the Home's own thread was held: the one figure of the map's start a phone's log can't do without.
        log.i("the map's view made in ${SystemClock.elapsedRealtime() - began} ms")
        made.addOnDidFailLoadingMapListener {
            // Never the reason itself: MapLibre's words can hold the address it asked for.
            if (!state.failed) log.w("the map didn't load")
            state.failed = true
        }
        // Whatever failed (the style, a tile) has loaded since.
        made.addOnDidFinishLoadingStyleListener { state.failed = false }
        val madeAt = android.os.SystemClock.elapsedRealtime()
        // The view's first frame, said once a run: a log that ends between this line and "the map
        // drew" tells a fall while the map itself was being drawn from one before any frame at all.
        made.addOnDidFinishRenderingFrameListener(
            MapView.OnDidFinishRenderingFrameListener { fully, _, _ ->
                if (!firstFrameSaid) {
                    firstFrameSaid = true
                    val what = if (fully) "the map on it" else "nothing of the map on it yet"
                    log.i("the map's first frame, ${android.os.SystemClock.elapsedRealtime() - madeAt} ms after it was made, $what")
                }
            },
        )
        made.addOnDidFinishLoadingMapListener {
            state.failed = false
            // The map itself is on the screen, its streets and names drawn: the graphics side stands.
            // Not at the view's first frame, which comes before the style has loaded and has nothing
            // of the map on it: a driver that falls drawing the map falls after that one.
            HomeMapGuard.drew(context)
            readCredit()
            if (!drawnSaid) {
                drawnSaid = true
                log.i("the map drew, ${android.os.SystemClock.elapsedRealtime() - madeAt} ms after it was made")
            }
        }
        made.addOnSourceChangedListener { readCredit() }
        made.getMapAsync { ready ->
            if (view !== made) return@getMapAsync
            map = ready
            ready.setMaxZoomPreference(18.0)
            ready.addOnCameraIdleListener {
                val at = ready.cameraPosition
                at.target?.let { middle -> state.centre = HomeMapState.Move(middle.latitude, middle.longitude, at.zoom) }
            }
            ready.addOnCameraMoveStartedListener { reason ->
                if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                    moved = true
                    aim = null
                }
            }
            applyStyle()
            // The first camera was worked out before the bar and the console had their sizes: aimed
            // again now that they have, or the place stood behind the round button.
            coveredChanged()
        }
        made.onStart()
        made.onResume()
    }

    /**
     * MapLibre writes in Android's log the addresses it asks for, and a tile's address says where the
     * map was looked at. Not in a release build: there it says nothing at all.
     */
    private fun quiet() {
        HttpRequestUtil.setLogEnabled(false)
        HttpRequestUtil.setPrintRequestUrlOnFailure(false)
        Logger.setVerbosity(if (BuildConfig.DEBUG) Logger.WARN else Logger.NONE)
    }

    private fun unmake() {
        val gone = view ?: return
        camera = map?.cameraPosition ?: camera
        view = null
        map = null
        style = null
        runCatching {
            gone.onPause()
            gone.onStop()
            container.removeView(gone)
            gone.onDestroy()
        }.onFailure { log.w("taking the map down failed (${it.javaClass.simpleName})") }
        // Taken down with myCar still standing: whatever start was written down counts for nothing.
        HomeMapGuard.putAway(context)
    }

    fun look(look: HomeMapLook) {
        val before = this.look
        this.look = look
        // The first look arrives after the lifecycle's start: the map waited for it.
        if (view == null) makeAfterTheHome() else if (before != look) applyStyle()
    }

    private fun applyStyle() {
        val map = map ?: return
        val look = look ?: return
        style = null
        map.setStyle(Style.Builder().fromUri(if (look.dark) DARK_STYLE else LIGHT_STYLE)) { loaded ->
            if (this.map !== map) return@setStyle
            style = loaded
            // The map in myCar's colours, before its first tiles draw; see HomeMapNight and HomeMapDay.
            val which = if (look.dark) "dark" else "light"
            runCatching { if (look.dark) HomeMapNight.paint(loaded) else HomeMapDay.paint(loaded) }
                .onSuccess { if (which !in coloursSaid) log.i("the $which map took myCar's colours on $it of its layers") }
                .onFailure { if (which !in coloursSaid) log.w("the $which map keeps its own colours (${it.javaClass.simpleName})") }
            coloursSaid += which
            runCatching { addOurs(loaded, look) }
                .onFailure { log.w("the pin and the dot couldn't be added (${it.javaClass.simpleName})") }
            pinChanged()
            hereChanged()
            moveAsked()
        }
    }

    /** The phone's dot under the place's pin, both over everything the style draws. */
    private fun addOurs(style: Style, look: HomeMapLook) {
        style.addSource(GeoJsonSource(HERE))
        style.addSource(GeoJsonSource(PIN))
        style.addLayer(
            CircleLayer(HERE_HALO, HERE).withProperties(
                PropertyFactory.circleRadius(24f),
                PropertyFactory.circleColor(look.accent),
                PropertyFactory.circleOpacity(0.17f),
            ),
        )
        style.addLayer(
            CircleLayer(HERE, HERE).withProperties(
                PropertyFactory.circleRadius(8f),
                PropertyFactory.circleColor(look.accent),
                PropertyFactory.circleStrokeColor(android.graphics.Color.WHITE),
                PropertyFactory.circleStrokeWidth(2.8f),
            ),
        )
        style.addImage(PIN, pinImage(context, look.pin))
        style.addLayer(
            SymbolLayer(PIN, PIN).withProperties(
                PropertyFactory.iconImage(PIN),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                // The picture's last few dp are the pin's shadow on the ground: the tip is on the place.
                PropertyFactory.iconOffset(arrayOf(0f, PIN_UNDER_TIP)),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
            ),
        )
    }

    /**
     * The attribution each of the style's sources declares, as text: the tags taken out, nothing
     * else changed. A source says it once its description has loaded.
     */
    private fun readCredit() {
        val declared = runCatching {
            style?.sources.orEmpty()
                .mapNotNull { it.attribution }
                .map { Html.fromHtml(it, Html.FROM_HTML_MODE_COMPACT).toString().replace(Regex("\\s+"), " ").trim() }
                .filter { it.isNotEmpty() }
                .distinct()
        }.getOrDefault(emptyList())
        if (declared.isNotEmpty()) state.credit = declared.joinToString(" · ")
    }

    fun pinChanged() {
        val source = style?.getSourceAs<GeoJsonSource>(PIN) ?: return
        val place = state.pin
        if (place == null) source.setGeoJson(NOTHING) else source.setGeoJson(Feature.fromGeometry(Point.fromLngLat(place.lng, place.lat)))
    }

    fun hereChanged() {
        val here = state.here
        val source = style?.getSourceAs<GeoJsonSource>(HERE) ?: return
        if (here == null) {
            source.setGeoJson(NOTHING)
            return
        }
        source.setGeoJson(Feature.fromGeometry(Point.fromLngLat(here.lng, here.lat)))
        // The first time the phone knows where it is, the map goes there: unless a place has the
        // pin, the driver has already moved the map, or it came back to where it was left.
        if (!moved && camera == null && state.pin == null && state.move == null) {
            moved = true
            go(here.lat, here.lng, HomeMapState.HERE_ZOOM, animate = true)
        }
    }

    fun moveAsked() {
        val move = state.move ?: return
        if (map == null) return
        state.move = null
        moved = true
        go(move.lat, move.lng, move.zoom, animate = true)
    }

    /**
     * What covers the map changed (a card came over it, the console grew, the keyboard rose): what
     * the map was aimed at comes back to the middle of what is left, unless a finger has moved it since.
     */
    fun coveredChanged() {
        val aim = aim ?: return
        go(aim.lat, aim.lng, aim.zoom, animate = false)
    }

    private fun go(lat: Double, lng: Double, zoom: Double, animate: Boolean) {
        val map = map ?: return
        aim = HomeMapState.Move(lat, lng, zoom)
        val (top, bottom) = covered()
        val position = CameraPosition.Builder()
            .target(LatLng(lat, lng))
            .zoom(zoom)
            .padding(0.0, top, 0.0, bottom)
            .build()
        val update = CameraUpdateFactory.newCameraPosition(position)
        if (animate) map.animateCamera(update, 700) else map.moveCamera(update)
    }

    /** Before anything is known: the place with the pin, else where the phone is, else the whole world. */
    private fun firstCamera(): CameraPosition {
        val builder = CameraPosition.Builder()
        val pin = state.pin
        val here = state.here
        when {
            pin != null -> builder.target(LatLng(pin.lat, pin.lng)).zoom(HomeMapState.PLACE_ZOOM)
            here != null -> builder.target(LatLng(here.lat, here.lng)).zoom(HomeMapState.HERE_ZOOM)
            else -> builder.target(LatLng(25.0, 10.0)).zoom(0.6)
        }
        aim = when {
            pin != null -> HomeMapState.Move(pin.lat, pin.lng, HomeMapState.PLACE_ZOOM)
            here != null -> HomeMapState.Move(here.lat, here.lng, HomeMapState.HERE_ZOOM)
            else -> null
        }
        if (pin != null || here != null) {
            moved = true
            val (top, bottom) = covered()
            builder.padding(0.0, top, 0.0, bottom)
        }
        return builder.build()
    }

    /**
     * What the bar above and the console below cover, for the camera to aim between them. On a
     * small phone with a card open they can leave next to nothing: then each gives way in proportion,
     * so that a strip of map is always left to aim at.
     */
    private fun covered(): Pair<Double, Double> {
        val top = state.coveredTop.toDouble()
        val bottom = state.coveredBottom.toDouble()
        val height = container.height.toDouble()
        val strip = 24 * context.resources.displayMetrics.density
        if (height <= 0 || top + bottom <= height - strip) return top to bottom
        val room = (height - strip).coerceAtLeast(0.0)
        return top * room / (top + bottom) to bottom * room / (top + bottom)
    }

    private companion object {
        /** Said once a run: how each map's colours went on, and that the map drew. */
        private val coloursSaid = mutableSetOf<String>()
        private var drawnSaid = false
        private var firstFrameSaid = false

        /** OpenFreeMap's own styles: no key, no account. The dark one for myCar's dark themes. */
        const val DARK_STYLE = "https://tiles.openfreemap.org/styles/dark"
        const val LIGHT_STYLE = "https://tiles.openfreemap.org/styles/positron"

        const val HERE = "mycar-here"
        const val HERE_HALO = "mycar-here-halo"
        const val PIN = "mycar-pin"

        val NOTHING: FeatureCollection = FeatureCollection.fromFeatures(emptyList<Feature>())

        /** dp of the pin's picture under its tip: the shadow it casts on the ground. */
        const val PIN_UNDER_TIP = 5f

        /** The pin: a drop with a white edge and a white eye, and a little shadow where its tip stands. */
        fun pinImage(context: Context, color: Int): Bitmap {
            val d = context.resources.displayMetrics.density
            val bitmap = Bitmap.createBitmap((38 * d).toInt(), (56 * d).toInt(), Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            // Drawn around its tip, as the sketch has it: the tip in the middle, PIN_UNDER_TIP from the bottom edge.
            canvas.translate(19 * d, (56 - PIN_UNDER_TIP) * d)
            canvas.scale(d, d)
            val drop = Path().apply {
                moveTo(0f, 0f)
                cubicTo(-4.4f, -12f, -17f, -17f, -17f, -31f)
                arcTo(RectF(-17f, -48f, 17f, -14f), 180f, 180f)
                cubicTo(17f, -17f, 4.4f, -12f, 0f, 0f)
                close()
            }
            val shadow = Paint(Paint.ANTI_ALIAS_FLAG)
            shadow.color = android.graphics.Color.argb(115, 0, 0, 0)
            canvas.drawOval(RectF(-9f, -1.9f, 9f, 4.9f), shadow)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.style = Paint.Style.FILL
            paint.color = color
            canvas.drawPath(drop, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.2f
            paint.strokeJoin = Paint.Join.ROUND
            paint.color = android.graphics.Color.WHITE
            canvas.drawPath(drop, paint)
            paint.style = Paint.Style.FILL
            canvas.drawCircle(0f, -31f, 6f, paint)
            return bitmap
        }
    }
}
