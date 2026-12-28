package io.github.sirionero.mycar.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeMapFallsTest {

    @Test
    fun `a run that crashed with the map starting is a fall`() {
        assertEquals(1, HomeMapFalls.after(falls = 0, standing = true, crashed = true))
        assertEquals(2, HomeMapFalls.after(falls = 1, standing = true, crashed = true))
    }

    @Test
    fun `a run stopped on request with the map starting is not`() {
        // Force-stopped, updated, closed for memory: Android doesn't call it a crash.
        assertEquals(0, HomeMapFalls.after(falls = 0, standing = true, crashed = false))
        assertEquals(1, HomeMapFalls.after(falls = 1, standing = true, crashed = false))
    }

    @Test
    fun `a crash with no map starting isn't the map's`() {
        assertEquals(0, HomeMapFalls.after(falls = 0, standing = false, crashed = true))
        assertEquals(1, HomeMapFalls.after(falls = 1, standing = false, crashed = true))
    }

    @Test
    fun `two falls in a row leave the map off, one doesn't`() {
        assertFalse(HomeMapFalls.leftOff(0))
        assertFalse(HomeMapFalls.leftOff(1))
        assertTrue(HomeMapFalls.leftOff(HomeMapFalls.MOST))
        assertTrue(HomeMapFalls.leftOff(3))
    }
}
