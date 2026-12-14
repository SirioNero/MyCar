package io.github.sirionero.mycar.car

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The car keyboard's letters per language: rows that fit, every letter once, Shift that keeps ß. */
class KeyboardLayoutsTest {

    @Test
    fun `each of myCar's languages gets its own keyboard`() {
        assertEquals(KeyboardLayout.QWERTY, KeyboardLayout.forLanguage("en"))
        assertEquals(KeyboardLayout.QWERTZ, KeyboardLayout.forLanguage("de"))
        assertEquals(KeyboardLayout.AZERTY, KeyboardLayout.forLanguage("fr"))
        assertEquals(KeyboardLayout.ITALIAN, KeyboardLayout.forLanguage("it"))
        assertEquals(KeyboardLayout.SPANISH, KeyboardLayout.forLanguage("es"))
        assertEquals(KeyboardLayout.PORTUGUESE, KeyboardLayout.forLanguage("pt"))
        assertEquals(KeyboardLayout.GREEK, KeyboardLayout.forLanguage("el"))
        assertEquals(KeyboardLayout.RUSSIAN, KeyboardLayout.forLanguage("ru"))
        // Chinese types Latin letters.
        assertEquals(KeyboardLayout.QWERTY, KeyboardLayout.forLanguage("zh-CN"))
        assertEquals(KeyboardLayout.QWERTY, KeyboardLayout.forLanguage("zh"))
        // Region and pirate speak don't change it.
        assertEquals(KeyboardLayout.QWERTZ, KeyboardLayout.forLanguage("de-XP"))
        assertEquals(KeyboardLayout.PORTUGUESE, KeyboardLayout.forLanguage("pt_PT"))
        assertEquals(KeyboardLayout.QWERTY, KeyboardLayout.forLanguage("ja"))
    }

    @Test
    fun `a layout chosen by hand wins, automatic follows the language`() {
        assertEquals(KeyboardLayout.AZERTY, KeyboardLayout.of("azerty", "de"))
        assertEquals(KeyboardLayout.QWERTZ, KeyboardLayout.of(KeyboardLayout.AUTO, "de"))
        assertEquals(KeyboardLayout.QWERTZ, KeyboardLayout.of(null, "de"))
        assertEquals(KeyboardLayout.RUSSIAN, KeyboardLayout.of("unknown", "ru"))
    }

    @Test
    fun `three rows of letters and three of accents, none longer than twelve keys`() {
        for (layout in KeyboardLayout.entries) {
            assertEquals(layout.name, 3, layout.letters.size)
            assertTrue(layout.name, layout.letters.all { it.size in 6..12 })
            if (layout.hasAccents) {
                assertEquals(layout.name, 3, layout.accents.size)
                assertTrue(layout.name, layout.accents.all { it.size <= 12 })
            }
        }
    }

    @Test
    fun `the widest row fits a 800x480 screen with keys of 44 dp`() {
        // The narrowest the keyboard gets at 800x480 at Normal size: the screen less the dock and the padding.
        val width = 800 - 96 - 12
        for (layout in KeyboardLayout.entries) {
            for ((i, row) in layout.letters.withIndex()) {
                // The last row has Shift and Backspace, 1.6 keys wide each.
                val keys = row.size + if (i == layout.letters.lastIndex) 3.2 else 0.0
                val gaps = (row.size + if (i == layout.letters.lastIndex) 2 else 0) - 1
                val key = (width - gaps * 4) / keys
                assertTrue("${layout.name} row $i: $key dp", key >= 44.0)
            }
        }
    }

    @Test
    fun `every letter once, and each key one letter`() {
        for (layout in KeyboardLayout.entries) {
            val all = (layout.letters + layout.accents).flatten()
            assertEquals(layout.name, all.size, all.toSet().size)
            assertTrue(layout.name, all.all { it.codePointCount(0, it.length) == 1 })
        }
    }

    @Test
    fun `the letters each language needs are there`() {
        fun has(layout: KeyboardLayout, letters: String) {
            val all = (layout.letters + layout.accents).flatten().toSet()
            letters.forEach { assertTrue("${layout.name} has $it", it.toString() in all) }
        }
        has(KeyboardLayout.QWERTZ, "äöüß")
        has(KeyboardLayout.AZERTY, "éèêàçù")
        has(KeyboardLayout.ITALIAN, "àèéìòù")
        has(KeyboardLayout.SPANISH, "ñáéíóú¿¡")
        has(KeyboardLayout.PORTUGUESE, "çãõáéíóúâêô")
        has(KeyboardLayout.GREEK, "ςάέήίόύώ")
        has(KeyboardLayout.RUSSIAN, "йцукенгшщзхъфывапролджэячсмитьбюё")
        assertFalse(KeyboardLayout.QWERTY.hasAccents)
        assertFalse(KeyboardLayout.QWERTZ.hasAccents)
        assertFalse(KeyboardLayout.RUSSIAN.hasAccents)
        assertTrue(KeyboardLayout.GREEK.hasAccents)
    }

    @Test
    fun `shift gives capitals, and keeps a letter that has no single one`() {
        assertEquals("Q", KeyboardLayout.shifted("q"))
        assertEquals("Ü", KeyboardLayout.shifted("ü"))
        assertEquals("ß", KeyboardLayout.shifted("ß"))
        assertEquals("Σ", KeyboardLayout.shifted("ς"))
        assertEquals("Ά", KeyboardLayout.shifted("ά"))
        assertEquals("Ё", KeyboardLayout.shifted("ё"))
        assertEquals("Ñ", KeyboardLayout.shifted("ñ"))
        assertEquals("¿", KeyboardLayout.shifted("¿"))
    }

    @Test
    fun `the keys between the pages say where they go`() {
        assertEquals("éè", KeyboardLayout.AZERTY.accentsLabel)
        assertEquals("άέ", KeyboardLayout.GREEK.accentsLabel)
        assertEquals("αβγ", KeyboardLayout.GREEK.lettersLabel)
        assertEquals("абв", KeyboardLayout.RUSSIAN.lettersLabel)
        assertEquals("abc", KeyboardLayout.QWERTZ.lettersLabel)
    }
}
