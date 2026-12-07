package io.github.sirionero.mycar.car

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DesktopHintsTest {
    private val desktopUa = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.7632.79 Safari/537.36"

    @Test
    fun theWebViewBrandGoesTheRestStaysInOrder() {
        val engine = listOf(
            HintBrand("Not:A-Brand", "99", "99.0.0.0"),
            HintBrand("Android WebView", "145", "145.0.7632.79"),
            HintBrand("Chromium", "145", "145.0.7632.79"),
        )
        assertEquals(
            listOf(HintBrand("Not:A-Brand", "99", "99.0.0.0"), HintBrand("Chromium", "145", "145.0.7632.79")),
            DesktopHints.brands(engine, desktopUa),
        )
    }

    @Test
    fun noChromiumBrandGetsOneFromTheUserAgent() {
        val engine = listOf(HintBrand("Android WebView", "145", "145.0.7632.79"), HintBrand("Not_A Brand", "8", "8.0.0.0"))
        assertEquals(
            listOf(HintBrand("Chromium", "145", "145.0.7632.79"), HintBrand("Not_A Brand", "8", "8.0.0.0")),
            DesktopHints.brands(engine, desktopUa),
        )
    }

    @Test
    fun nothingFromTheEngineStillAgreesWithTheUserAgent() {
        assertEquals(
            listOf(HintBrand("Chromium", "145", "145.0.7632.79"), HintBrand("Not_A Brand", "24", "24.0.0.0")),
            DesktopHints.brands(emptyList(), desktopUa),
        )
    }

    @Test
    fun noVersionAnywhereLeavesTheEngineBrandsButTheWebViews() {
        val engine = listOf(HintBrand("Android WebView", "145", "145.0.1.2"), HintBrand("Not_A Brand", "8", "8.0.0.0"))
        assertEquals(listOf(HintBrand("Not_A Brand", "8", "8.0.0.0")), DesktopHints.brands(engine, null))
    }

    @Test
    fun fullVersionComesFromChrome() {
        assertEquals("145.0.7632.79", DesktopHints.fullVersion(desktopUa))
        assertEquals("130.0.0.0", DesktopHints.fullVersion("Mozilla/5.0 (X11; Linux x86_64) Chrome/130.0.0.0 Safari/537.36"))
        assertNull(DesktopHints.fullVersion("Mozilla/5.0 (X11; Linux x86_64) Firefox/120.0"))
        assertNull(DesktopHints.fullVersion(null))
    }
}
