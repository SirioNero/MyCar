package io.github.sirionero.mycar

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** The icon handed to the car with fewer colours, until its PNGs keep to the budget. */
class IconDepthTest {

    private fun argb(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r shl 16) or (g shl 8) or b

    @Test fun `eight bits is the picture as it is`() {
        val pixels = intArrayOf(argb(255, 1, 2, 3), argb(17, 200, 100, 50))
        assertSame(pixels, IconDepth.reduce(pixels, 8))
    }

    @Test fun `black, white and the transparency stay`() {
        for (bits in IconDepth.STEPS) {
            val out = IconDepth.reduce(intArrayOf(argb(255, 0, 0, 0), argb(255, 255, 255, 255), argb(37, 255, 0, 255), 0), bits)
            assertArrayEquals("$bits bits", intArrayOf(argb(255, 0, 0, 0), argb(255, 255, 255, 255), argb(37, 255, 0, 255), 0), out)
        }
    }

    @Test fun `each colour goes to the nearest of its levels`() {
        for (bits in listOf(6, 5, 4, 3, 2)) {
            val top = (1 shl bits) - 1
            val levels = (0..top).map { it * 255 / top }
            val seen = HashSet<Int>()
            for (value in 0..255) {
                val out = IconDepth.reduce(intArrayOf(argb(255, value, value, value)), bits)[0]
                val red = (out shr 16) and 0xFF
                assertEquals(red, (out shr 8) and 0xFF)
                assertEquals(red, out and 0xFF)
                assertTrue("$bits bits: $value -> $red", red in levels)
                val nearest = levels.minOf { kotlin.math.abs(it - value) }
                assertTrue("$bits bits: $value -> $red", kotlin.math.abs(red - value) <= nearest + 1)
                seen += red
            }
            assertEquals("$bits bits", top + 1, seen.size)
        }
    }

    @Test fun `the grain of a flat area stays in one level`() {
        // myCar's icon has a dark ground of 0x31 with a little grain: cut to the level below, 0x2F and
        // 0x30 fell either side of a step at 5 bits and the ground came out speckled.
        val out = IconDepth.reduce(IntArray(5) { argb(255, 0x2F + it, 0x2F + it, 0x2F + it) }, 5)
        assertEquals(1, out.toSet().size)
    }

    @Test fun `the finest step that fits is taken, and nothing is made past it`() {
        val made = ArrayList<Int>()
        val (bits, pngs) = IconDepth.fit(12_000) { step ->
            made += step
            listOf(ByteArray(step * 100), ByteArray(step * 400), ByteArray(step * 1_600))
        }
        // 8 bits: 16800, 6 bits: 12600, 5 bits: 10500.
        assertEquals(5, bits)
        assertEquals(listOf(8, 6, 5), made)
        assertEquals(10_500, pngs.sumOf { it.size })
    }

    @Test fun `an icon that fits as it is keeps all its colours`() {
        var calls = 0
        val (bits, pngs) = IconDepth.fit(12_000) { calls++; listOf(ByteArray(500), ByteArray(1_500), ByteArray(4_000)) }
        assertEquals(8, bits)
        assertEquals(1, calls)
        assertEquals(3, pngs.size)
    }

    @Test fun `an icon that never fits comes at the coarsest step`() {
        val (bits, pngs) = IconDepth.fit(1_000) { listOf(ByteArray(5_000)) }
        assertEquals(IconDepth.STEPS.last(), bits)
        assertEquals(1, pngs.size)
    }
}
