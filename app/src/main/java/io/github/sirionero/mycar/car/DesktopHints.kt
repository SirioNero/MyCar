package io.github.sirionero.mycar.car

/** One brand of the client hints: its name, major version and full version. */
internal data class HintBrand(val brand: String, val major: String, val full: String)

/**
 * The client hints that agree with myCar's computer user agent (Chromium on Linux, [userAgentFor]),
 * for [useIdentity]: the engine's own brands without the WebView's, Linux, x86, 64 bit, not mobile.
 * Pure, so tested without Android.
 */
internal object DesktopHints {
    const val PLATFORM = "Linux"
    const val ARCHITECTURE = "x86"
    const val BITNESS = 64

    /**
     * The engine's brands as a computer's Chromium would say them: "Android WebView" out, the rest
     * (Chromium and the made-up brand every Chromium adds, in its order) kept. An engine that gives no
     * Chromium brand gets one from the user agent's version, and a made-up one if it gave none at all.
     */
    fun brands(engine: List<HintBrand>, userAgent: String?): List<HintBrand> {
        val kept = engine.filterNot { it.brand == WEBVIEW }
        if (kept.any { it.brand == CHROMIUM }) return kept
        val full = fullVersion(userAgent) ?: return kept
        return listOf(HintBrand(CHROMIUM, full.substringBefore('.'), full)) +
            kept.ifEmpty { listOf(HintBrand(MADE_UP, "24", "24.0.0.0")) }
    }

    /** The Chrome version a user agent says ("145.0.7632.79"), if any. */
    fun fullVersion(userAgent: String?): String? = userAgent?.let { CHROME.find(it)?.groupValues?.get(1) }

    private const val WEBVIEW = "Android WebView"
    private const val CHROMIUM = "Chromium"
    private const val MADE_UP = "Not_A Brand"
    private val CHROME = Regex("Chrome/(\\d+(?:\\.\\d+)*)")
}
