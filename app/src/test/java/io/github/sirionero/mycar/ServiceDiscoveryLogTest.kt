package io.github.sirionero.mycar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the log keeps of a head unit's ServiceDiscoveryResponse: all of it but what identifies the car. */
class ServiceDiscoveryLogTest {

    private val serial = "TESTVIN0000000042"
    private val address = "AA:BB:CC:DD:EE:01"

    /** A Bluetooth service (id 9, field 6 with the car's address) the way a car lists it in field 1. */
    private val bluetooth = Protobuf.varintField(1, 9) +
        Protobuf.bytesField(6, Protobuf.stringField(1, address) + Protobuf.varintField(2, 1))

    /** Newer units' head unit info, field 17: make 1, model 2, year 3, vehicle id 4, unit make 5. */
    private fun info(vehicleId: ByteArray) = Protobuf.stringField(1, "Dodge") + Protobuf.stringField(2, "Challenger") +
        Protobuf.stringField(3, "2018") + Protobuf.bytesField(4, vehicleId) + Protobuf.stringField(5, "Delphi")

    private fun response(vehicleId: ByteArray = serial.toByteArray()) =
        Protobuf.bytesField(1, bluetooth) +
            Protobuf.stringField(2, "Uconnect") + Protobuf.stringField(3, "Dodge Challenger") + Protobuf.stringField(4, "18") +
            Protobuf.stringField(5, serial) + Protobuf.varintField(6, 1) +
            Protobuf.stringField(7, "Delphi") + Protobuf.stringField(8, "VP2_R Uconnect 7") +
            Protobuf.bytesField(17, info(vehicleId))

    @Test fun `the car's serial is left out where it is twice, the rest stays`() {
        val shown = ServiceDiscovery.describeForLog(response())
        assertFalse(shown, shown.contains(serial))
        assertTrue(shown, shown.contains("  #5 = (car serial, ${serial.length} bytes, left out)\n"))
        // Field 4 of the head unit's info, at its own depth.
        assertTrue(shown, shown.contains("    #4 = (car serial, ${serial.length} bytes, left out)\n"))
        // What says which car and which unit it is stays: that's what the log is for.
        for (kept in listOf("\"Uconnect\"", "\"Dodge Challenger\"", "\"VP2_R Uconnect 7\"", "\"Dodge\"", "\"Challenger\"", "\"2018\"", "\"Delphi\"")) {
            assertTrue("$kept in $shown", shown.contains(kept))
        }
        // The year at the top is field 4 too: only the serial in field 17 goes.
        assertTrue(shown, shown.contains("  #4 string = \"18\"\n"))
    }

    @Test fun `the car's Bluetooth address is left out`() {
        val shown = ServiceDiscovery.describeForLog(response())
        assertFalse(shown, shown.contains(address))
        assertTrue(shown, shown.contains("(Bluetooth address, left out)"))
    }

    @Test fun `a serial that isn't all printable doesn't come out in pieces`() {
        // Read as a message, these bytes would show "fields" with the letters of a serial in them.
        val odd = Protobuf.stringField(1, "SECRETPART") + byteArrayOf(0x00)
        val shown = ServiceDiscovery.describeForLog(response(vehicleId = odd))
        assertFalse(shown, shown.contains("SECRETPART"))
        assertTrue(shown, shown.contains("    #4 = (car serial, ${odd.size} bytes, left out)\n"))
    }

    @Test fun `without leaving anything out, the dump is the one of before`() {
        val plain = Protobuf.stringField(1, "ab") + Protobuf.bytesField(2, Protobuf.varintField(1, 5))
        assertEquals("  #1 string = \"ab\"\n  #2 message/bytes (2)\n    #1 varint = 5\n", Protobuf.describe(plain))
        assertEquals(Protobuf.describe(plain), Protobuf.describe(plain) { null })
    }
}
