package io.github.sirionero.mycar.places

import java.net.URI

/**
 * The address of the service places are looked up with, as written in Settings. No Android here
 * (PlaceServiceTest).
 *
 * myCar ships with Photon's public server, which komoot runs for "very occasional searches" and
 * promises nothing about. Whoever runs a Photon of their own (two files and a command, its README
 * says) writes its address instead: at home that is often plain `http://` with a port.
 */
object PlaceService {

    /** Photon's public server, by komoot. */
    const val PUBLIC = "https://photon.komoot.io"

    /**
     * [written] as the address searches go to: `http` or `https`, a host, a port and a path if it has
     * them; without the `/api` Photon's own examples end with, and without a slash at the end. Null
     * when it isn't an address of a service: another scheme, no host, a question or a name and
     * password in it. Nothing written is the public server.
     */
    fun address(written: String): String? {
        val text = written.trim()
        if (text.isEmpty()) return PUBLIC
        val uri = runCatching { URI(if ("://" in text) text else "https://$text") }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "https" && scheme != "http") return null
        val host = uri.host?.takeIf { it.isNotEmpty() } ?: return null
        if (uri.rawUserInfo != null || uri.rawQuery != null || uri.rawFragment != null) return null
        val port = if (uri.port >= 0) ":${uri.port}" else ""
        val path = (uri.rawPath ?: "").trimEnd('/').removeSuffix("/api").trimEnd('/')
        val shownHost = if (':' in host && !host.startsWith("[")) "[$host]" else host
        return "$scheme://${shownHost.lowercase()}$port$path"
    }

    /** Whether [address] is the server myCar ships with. */
    fun isPublic(address: String): Boolean = address == PUBLIC

    /** The host of [address], to tell the driver where the words go; the address itself if it has none. */
    fun host(address: String): String = runCatching { URI(address).host }.getOrNull() ?: address
}
