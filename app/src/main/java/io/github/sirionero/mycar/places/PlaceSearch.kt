package io.github.sirionero.mycar.places

import android.content.Context
import android.net.ConnectivityManager
import io.github.sirionero.mycar.AppSettings
import io.github.sirionero.mycar.BuildConfig
import io.github.sirionero.mycar.MyCarLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Looks a place up for the phone's Home: one question to the search service each time the driver
 * presses Search, and none while they type.
 *
 * The service is [Photon](https://github.com/komoot/photon) by komoot, which answers from
 * OpenStreetMap's data. Its public server is there for "very occasional searches" with "no
 * guarantees for availability" (its README): hence one question a press, never a suggestion at each
 * letter, and an address that can be changed in Settings ([PlaceService]).
 *
 * What leaves the phone with a question: the words, the language of myCar's texts, and a User-Agent
 * that says "myCar" and its version. If the driver said so at their first search ([PlaceNearby]), also
 * the zone the Home's map shows, to a tenth of a degree ([PlaceZone]), for places near it to come
 * first. Never where the phone is: the distance shown beside each place is worked out on the phone.
 *
 * What stays out of the log: the words, the zone, the places that come back, and the address of a
 * service someone runs themselves. The log says how many places came back, how long it took, and
 * whether a zone went with the words.
 */
object PlaceSearch {

    private const val KEY_SERVICE = "place_search_service"

    /** How many places are asked for: a list a thumb gets through. */
    private const val LIMIT = 8

    /** An answer longer than this isn't a list of a few places: it is left unread. */
    private const val MAX_ANSWER_BYTES = 512 * 1024L

    /** The words of one search: longer is no place's name. */
    const val MAX_WORDS = 200

    private val log = MyCarLog.tagged("places")

    sealed interface Answer {
        /** The places found, in the service's order; none is an answer too. */
        class Found(val places: List<Place>) : Answer

        /** The phone has no network: nothing was asked. */
        data object Offline : Answer

        /** The service didn't answer, or not with places. */
        data object Failed : Answer
    }

    /** The address searches go to: the one written in Settings, else Photon's public server. */
    fun service(context: Context): String =
        PlaceService.address(AppSettings.getString(context, KEY_SERVICE, "")) ?: PlaceService.PUBLIC

    /** Keeps [written] as the service's address; false, and nothing kept, when it isn't one. */
    fun setService(context: Context, written: String): Boolean {
        val address = PlaceService.address(written) ?: return false
        AppSettings.putString(context, KEY_SERVICE, if (PlaceService.isPublic(address)) "" else address)
        return true
    }

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .callTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    /** Asks the service for [words], once; with [zone], for places near it first. */
    suspend fun search(context: Context, words: String, zone: PlaceZone? = null): Answer {
        val asked = words.trim().take(MAX_WORDS)
        if (asked.isEmpty()) return Answer.Found(emptyList())
        if (!online(context)) {
            log.i("no network: nothing asked")
            return Answer.Offline
        }
        val address = service(context)
        val which = if (PlaceService.isPublic(address)) "Photon's public server" else "the service written in Settings"
        val url = "$address/api".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("q", asked)
            ?.addQueryParameter("limit", LIMIT.toString())
            ?.apply { zone?.parameters?.forEach { (name, value) -> addQueryParameter(name, value) } }
            ?.build()
            ?: return Answer.Failed
        val request = Request.Builder().url(url)
            // Who is asking, as the service's operators want to know it; nothing of the phone or its owner.
            .header("User-Agent", "myCar/${BuildConfig.VERSION_NAME} (https://github.com/SirioNero/MyCar)")
            .header("Accept", "application/json")
            // Names in myCar's language where the service has them (the pirate talk is no language of
            // its). That language alone, with no English after it: Photon's public server has English,
            // German and French, and for any other it then gives each place the name it has where it
            // is, the one on the signs ("Piazzetta Reale"), where an English to fall back on gave
            // "Small Royal Square". Not its "lang" parameter: that one refuses a language it lacks.
            .header("Accept-Language", Locale.getDefault().language)
            .build()
        val started = System.nanoTime()
        val places = try {
            ask(request)
        } catch (dropped: CancellationException) {
            throw dropped
        } catch (refused: Refused) {
            log.w("$which answered HTTP ${refused.code}")
            return Answer.Failed
        } catch (error: Exception) {
            // The class alone: an error's message can carry the address asked, words and all.
            log.w("$which didn't answer (${error.javaClass.simpleName})")
            return if (online(context)) Answer.Failed else Answer.Offline
        }
        if (places == null) {
            log.w("$which answered with no list of places")
            return Answer.Failed
        }
        val near = if (zone != null) ", near what the map shows" else ""
        log.i("${places.size} found in ${(System.nanoTime() - started) / 1_000_000} ms, asked of $which$near")
        return Answer.Found(places)
    }

    /** The places in the service's answer; null when it isn't a list of places. Throws when it doesn't answer. */
    private suspend fun ask(request: Request): List<Place>? = withContext(Dispatchers.IO) {
        val response = suspendCancellableCoroutine<Response> { waiting ->
            val call = client.newCall(request)
            waiting.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (waiting.isActive) waiting.resumeWithException(e)
                }

                // An answer that comes after the search was dropped is closed unread.
                override fun onResponse(call: Call, response: Response) {
                    if (waiting.isActive) waiting.resume(response) else response.close()
                }
            })
        }
        response.use {
            if (!it.isSuccessful) throw Refused(it.code)
            read(it.peekBody(MAX_ANSWER_BYTES).string())
        }
    }

    /** Photon's GeoJSON: `features`, each a point (`[lng, lat]`) with its `properties`. */
    private fun read(json: String): List<Place>? {
        val features = runCatching { JSONObject(json).optJSONArray("features") }.getOrNull() ?: return null
        val results = (0 until features.length()).mapNotNull { index ->
            val feature = features.optJSONObject(index) ?: return@mapNotNull null
            val point = feature.optJSONObject("geometry")?.optJSONArray("coordinates") ?: return@mapNotNull null
            val lng = point.optDouble(0)
            val lat = point.optDouble(1)
            if (lat.isNaN() || lng.isNaN()) return@mapNotNull null
            val properties = feature.optJSONObject("properties") ?: return@mapNotNull null
            val fields = properties.keys().asSequence()
                .mapNotNull { key -> (properties.opt(key) as? String)?.let { key to it } }
                .toMap()
            PhotonPlaces.Result(lat, lng, fields)
        }
        return PhotonPlaces.places(results)
    }

    /** The service answered, but not with places: its HTTP [code]. */
    private class Refused(val code: Int) : IOException()

    private fun online(context: Context): Boolean =
        context.getSystemService(ConnectivityManager::class.java)?.activeNetwork != null
}
