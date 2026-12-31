package io.github.sirionero.mycar.adb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What the driver types in myCar's notification: the code, and the port only when it's written after it. */
class PairingTextTest {

    @Test
    fun theCodeAlone() {
        val typed = PairingText.parse(" 482913 ")!!
        assertEquals("482913", typed.code)
        assertNull(typed.port)
    }

    @Test
    fun theCodeAndThePort() {
        assertEquals(37123, PairingText.parse("482913 37123")!!.port)
        // As Android writes it under IP address & Port.
        assertEquals(37123, PairingText.parse("482913 192.168.1.5:37123")!!.port)
        assertEquals(37123, PairingText.parse("482913, 10.0.2.16:37123")!!.port)
    }

    @Test
    fun notACode() {
        assertNull(PairingText.parse(""))
        assertNull(PairingText.parse("48291"))
        assertNull(PairingText.parse("4829133"))
        assertNull(PairingText.parse("code"))
    }

    @Test
    fun aNumberThatIsntAPortIsLeftOut() {
        assertNull(PairingText.parse("482913 12")!!.port)
        assertNull(PairingText.parse("482913 192.168.1.5")!!.port)
        assertNull(PairingText.parse("482913 99999")!!.port)
    }
}
