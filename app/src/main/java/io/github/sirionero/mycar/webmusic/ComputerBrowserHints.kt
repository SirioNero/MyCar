package io.github.sirionero.mycar.webmusic

import android.webkit.WebView
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import io.github.sirionero.mycar.MyCarLog

/**
 * A car's player page told the engine is a computer's browser in its client hints too ([ComputerBrowser]),
 * as its user agent already says. Issue #49: with a free Spotify account the page took the Play and
 * made no player, and the page said "mobile": true, "platform": "Android" under the computer's user
 * agent; in the phone's own browser with its desktop site, which says a computer in both, the same
 * account plays. Not for the sign-in ([phoneBrowserIdentity]): there Spotify wants a phone. Call it
 * after the user agent is set. A WebView without client hints of its own keeps just the user agent.
 */
internal fun WebView.computerClientHints(serviceId: String) {
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) return
    runCatching {
        val engine = WebSettingsCompat.getUserAgentMetadata(settings)
        val hints = ComputerBrowser.hints(engine.brandVersionList.map { HintBrand(it.brand, it.majorVersion, it.fullVersion) }, settings.userAgentString)
        WebSettingsCompat.setUserAgentMetadata(
            settings,
            UserAgentMetadata.Builder(engine)
                .setBrandVersionList(hints.brands.map {
                    UserAgentMetadata.BrandVersion.Builder().setBrand(it.brand).setMajorVersion(it.major).setFullVersion(it.full).build()
                })
                .setPlatform(hints.platform)
                .setPlatformVersion(hints.platformVersion)
                .setArchitecture(hints.architecture)
                .setBitness(hints.bitness)
                .setModel(hints.model)
                .setMobile(hints.mobile)
                .build(),
        )
    }.onFailure { MyCarLog.w("music: $serviceId: the page's client hints left as they were (${it.javaClass.simpleName})") }
}
