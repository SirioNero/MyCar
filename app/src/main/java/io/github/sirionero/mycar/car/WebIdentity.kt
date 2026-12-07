package io.github.sirionero.mycar.car

import android.webkit.WebView
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import io.github.sirionero.mycar.MyCarLog

/**
 * What a page is told myCar's web engine is, whole. As a computer (Cinema's computer layout, the music
 * services in the car and their sign-in on the phone) the user agent says Chromium on Linux
 * ([userAgentFor]); left at that, WebView sends with it the phone's client hints - "Android WebView",
 * platform Android, mobile - and a page that sets one against the other takes the engine for a bot:
 * Spotify's sign-in stopped at "Oops! Something went wrong" after the address (issue #47). So the
 * hints agree with it ([DesktopHints]). As the phone, the engine's own user agent and hints. A WebView
 * too old for client hints of its own keeps just the user agent, as before.
 */
internal fun WebView.useIdentity(desktop: Boolean) {
    val userAgent = userAgentFor(this, desktop)
    settings.userAgentString = userAgent
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) return
    runCatching {
        val now = WebSettingsCompat.getUserAgentMetadata(settings)
        when {
            desktop -> WebSettingsCompat.setUserAgentMetadata(settings, desktopMetadata(now, userAgent))
            // Only a page that was a computer's goes back: the phone's own hints, untouched otherwise.
            now.platform == DesktopHints.PLATFORM -> WebSettingsCompat.setUserAgentMetadata(settings, UserAgentMetadata.Builder().build())
        }
    }.onFailure { MyCarLog.w("web: client hints left as they were (${it.javaClass.simpleName})") }
}

private fun desktopMetadata(engine: UserAgentMetadata, userAgent: String?): UserAgentMetadata {
    val brands = DesktopHints.brands(engine.brandVersionList.map { HintBrand(it.brand, it.majorVersion, it.fullVersion) }, userAgent)
    return UserAgentMetadata.Builder()
        .setBrandVersionList(brands.map {
            UserAgentMetadata.BrandVersion.Builder().setBrand(it.brand).setMajorVersion(it.major).setFullVersion(it.full).build()
        })
        .setFullVersion(DesktopHints.fullVersion(userAgent) ?: engine.fullVersion)
        .setPlatform(DesktopHints.PLATFORM)
        .setPlatformVersion("")
        .setArchitecture(DesktopHints.ARCHITECTURE)
        .setModel("")
        .setMobile(false)
        .setBitness(DesktopHints.BITNESS)
        .setWow64(false)
        .build()
}
