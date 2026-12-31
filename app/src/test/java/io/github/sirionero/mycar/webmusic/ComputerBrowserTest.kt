package io.github.sirionero.mycar.webmusic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The car's player pages say a computer in their client hints as in their user agent (issue #49). */
class ComputerBrowserTest {
    // The car's page's user agent as userAgentFor writes it, with the engine's Chrome.
    private val userAgent = "Mozilla/5.0 (${ComputerBrowser.OS}) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/159.0.0.0 Safari/537.36"

    // The engine's own brands, as WebView gives them.
    private val engine = listOf(
        HintBrand("Not:A-Brand", "99", "99.0.0.0"),
        HintBrand("Android WebView", "159", "159.0.7700.12"),
        HintBrand("Chromium", "159", "159.0.7700.12"),
    )

    @Test fun `a computer on Linux, not a phone`() {
        val hints = ComputerBrowser.hints(engine, userAgent)
        assertFalse(hints.mobile)
        assertEquals("Linux", hints.platform)
        assertEquals("", hints.model)
    }

    @Test fun `no Android WebView among the brands, the rest in their order`() {
        assertEquals(
            listOf(HintBrand("Not:A-Brand", "99", "99.0.0.0"), HintBrand("Chromium", "159", "159.0.7700.12")),
            ComputerBrowser.hints(engine, userAgent).brands,
        )
        // An engine that gives none still gets a Chromium that agrees with the user agent.
        assertEquals(HintBrand("Chromium", "159", "159.0.0.0"), ComputerBrowser.hints(emptyList(), userAgent).brands.first())
    }

    @Test fun `the hints agree with the user agent's system`() {
        val hints = ComputerBrowser.hints(engine, userAgent)
        assertTrue(ComputerBrowser.OS.contains(hints.platform))
        // x86_64: the architecture and its 64 bits.
        assertTrue(ComputerBrowser.OS.endsWith("${hints.architecture}_${hints.bitness}"))
    }
}
