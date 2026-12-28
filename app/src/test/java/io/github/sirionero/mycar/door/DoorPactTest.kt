package io.github.sirionero.mycar.door

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DoorPactTest {

    @Test
    fun `only myGlass signed as myGlass comes in`() {
        assertTrue(DoorPact.mayCall("io.github.sirionero.myglass") { true })
        // The right name with another key: an impostor.
        assertFalse(DoorPact.mayCall("io.github.sirionero.myglass") { false })
        // Its debug build, whose key anybody has, also when signed as the real one.
        assertFalse(DoorPact.mayCall("io.github.sirionero.myglass.dev") { true })
        assertFalse(DoorPact.mayCall("com.android.shell") { true })
        assertFalse(DoorPact.mayCall("io.github.sirionero.mycar") { true })
        // From inside myCar itself Android names nobody.
        assertFalse(DoorPact.mayCall(null) { true })
    }

    @Test
    fun `the signature is asked only of the one name`() {
        var asked = 0
        DoorPact.mayCall("some.other.app") { asked++; true }
        assertEquals(0, asked)
    }

    @Test
    fun `the certificate is the one myCar and myGlass are signed with`() {
        val bytes = DoorPact.certificate()
        assertEquals(32, bytes.size)
        assertEquals("e477a4794b984927360e9ae4a31e87cb08a26c54e0e27e4334116d1c7cdccc31", bytes.joinToString("") { "%02x".format(it) })
        assertArrayEquals(byteArrayOf(0xe4.toByte(), 0x77, 0xa4.toByte(), 0x79), bytes.copyOf(4))
    }

    @Test
    fun `words are one line, cut, or nothing`() {
        assertEquals("bohemian rhapsody", DoorPact.words("  bohemian \n rhapsody\t"))
        assertNull(DoorPact.words(null))
        assertNull(DoorPact.words("   \n"))
        assertEquals(DoorPact.MAX_WORDS, DoorPact.words("a".repeat(500))!!.length)
        // Cut at a space: no space left at the end.
        assertEquals("a".repeat(99), DoorPact.words("a".repeat(99) + " " + "b".repeat(50)))
    }

    @Test
    fun `never more than ten answers`() {
        assertEquals(10, DoorPact.limit(0))
        assertEquals(10, DoorPact.limit(-3))
        assertEquals(10, DoorPact.limit(500))
        assertEquals(4, DoorPact.limit(4))
    }

    @Test
    fun `the door is closed until a yes, and a yes opens one turned off in myCar`() {
        assertEquals(DoorPact.ASK, DoorPact.state(null))
        assertEquals(DoorPact.ASK, DoorPact.state(""))
        assertEquals(DoorPact.ASK, DoorPact.state("on"))
        assertEquals(DoorPact.READY, DoorPact.state(DoorPact.READY))
        assertEquals(DoorPact.OFF, DoorPact.state(DoorPact.OFF))
        assertEquals(DoorPact.READY, DoorPact.allowed(true))
        assertEquals(DoorPact.ASK, DoorPact.allowed(false))
    }
}
