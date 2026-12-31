package io.github.sirionero.mycar.webmusic

/**
 * What a computer's browser says it is, all through, for the car's player pages: their user agent is
 * a computer's on Linux ([OS], as userAgentFor writes it), and the client hints say the same. The
 * engine's own hints said a phone (mobile, Android) under that user agent. Pure, so tested without
 * Android.
 */
internal object ComputerBrowser {

    /** The system in the user agent: "Mozilla/5.0 ($OS) AppleWebKit/537.36 ...". */
    const val OS = "X11; Linux x86_64"

    /** Client hints that agree with [OS]: no model, no platform version given, as a Linux Chrome may send. */
    data class Hints(
        val brands: List<HintBrand>,
        val platform: String = "Linux",
        val platformVersion: String = "",
        val architecture: String = "x86",
        val bitness: Int = 64,
        val model: String = "",
        val mobile: Boolean = false,
    )

    /** The engine's brands without "Android WebView" (as [PhoneBrowser.brands]), and the rest a computer's. */
    fun hints(engine: List<HintBrand>, userAgent: String?): Hints = Hints(PhoneBrowser.brands(engine, userAgent))
}
