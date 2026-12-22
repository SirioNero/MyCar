package io.github.sirionero.mycar

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The phone's ServiceDiscoveryRequest: the icons and the id only for cars on protocol 1.0 and 1.1,
 * and for every other car byte for byte the request myCar has always sent.
 */
class DiscoveryRequestTest {

    private val icons = listOf(byteArrayOf(1, 2, 3), byteArrayOf(4, 5, 6, 7), ByteArray(300) { it.toByte() })

    @Test fun `only 1_0 and 1_1 get the icons`() {
        assertTrue(DiscoveryRequest.wantsIcons(1, 0))
        assertTrue(DiscoveryRequest.wantsIcons(1, 1))
        for ((major, minor) in listOf(1 to 2, 1 to 3, 1 to 5, 1 to 6, 1 to 7, 2 to 0, 2 to 1, 4 to 1, 0 to 0)) {
            assertFalse("$major.$minor", DiscoveryRequest.wantsIcons(major, minor))
        }
    }

    @Test fun `without icons and id it is the request of before`() {
        val before = Protobuf.stringField(4, "myCar") + Protobuf.stringField(5, "Pixel 10 Pro")
        assertArrayEquals(before, DiscoveryRequest.body("myCar", "Pixel 10 Pro"))
        assertArrayEquals(before, DiscoveryRequest.body("myCar", "Pixel 10 Pro", emptyList(), null))
    }

    @Test fun `an old car gets three icons, the label, the model and the id, in field order`() {
        val body = DiscoveryRequest.body("myCar", "Pixel 10 Pro", icons, "the-id")
        val fields = Wire.fields(body)
        assertEquals(listOf(1, 2, 3, 4, 5, 6), fields.map { it.number })
        icons.forEachIndexed { i, png -> assertArrayEquals(png, Wire.bytes(fields, i + 1)) }
        assertEquals("myCar", String(Wire.bytes(fields, 4)!!))
        assertEquals("Pixel 10 Pro", String(Wire.bytes(fields, 5)!!))
        val phoneInfo = Wire.fields(Wire.bytes(fields, 6)!!)
        assertEquals("the-id", String(Wire.bytes(phoneInfo, 1)!!))
        assertNull(Wire.bytes(phoneInfo, 2))
    }

    @Test fun `no more than three icons, and none when they could not be drawn`() {
        val four = DiscoveryRequest.body("myCar", "x", icons + listOf(byteArrayOf(9)), "id")
        assertEquals(listOf(1, 2, 3, 4, 5, 6), Wire.fields(four).map { it.number })
        val none = DiscoveryRequest.body("myCar", "x", emptyList(), "id")
        assertEquals(listOf(4, 5, 6), Wire.fields(none).map { it.number })
    }
    @Test fun `what a head unit did before decides, then the car's version`() {
        assertFalse(DiscoveryRequest.withIcons(1, 4, learned = null))
        assertTrue(DiscoveryRequest.withIcons(1, 4, learned = true))
        assertTrue(DiscoveryRequest.withIcons(1, 1, learned = null))
        // Dynavin N7 Pro on 1.1 (issue #53): it reset on the icons, so it gets the plain request.
        assertFalse(DiscoveryRequest.withIcons(1, 1, learned = false))
    }

    @Test fun `no answer to one request - the other next time, on every version`() {
        // Kia Telluride 2021 (issue #37): the plain request, no answer -> the icons next time.
        assertTrue(DiscoveryRequest.afterNoAnswer(sentIcons = false))
        // No answer with the icons either -> plain again: the two take turns.
        assertFalse(DiscoveryRequest.afterNoAnswer(sentIcons = true))
    }

    @Test fun `only what the version doesn't give by itself is remembered`() {
        assertEquals(true, DiscoveryRequest.toLearn(1, 4, icons = true))
        assertNull(DiscoveryRequest.toLearn(1, 4, icons = false))
        assertEquals(false, DiscoveryRequest.toLearn(1, 1, icons = false))
        assertNull(DiscoveryRequest.toLearn(1, 1, icons = true))
        assertNull(DiscoveryRequest.toLearn(1, 0, icons = true))
    }

    @Test fun `one connection that ends on the request is not enough, two in a row are`() {
        assertFalse(DiscoveryRequest.enoughHangUps(0))
        // A loose cable, or the car's Wi-Fi: a car that answers this request keeps it.
        assertFalse(DiscoveryRequest.enoughHangUps(1))
        assertTrue(DiscoveryRequest.enoughHangUps(2))
        assertTrue(DiscoveryRequest.enoughHangUps(3))
    }

    @Test fun `a head unit on 1_1 that hangs up on the icons settles on the plain request`() {
        // The version gives the icons, the head unit resets, and again on the next connection.
        var learned: Boolean? = null
        assertTrue(DiscoveryRequest.withIcons(1, 1, learned))
        learned = DiscoveryRequest.toLearn(1, 1, DiscoveryRequest.afterNoAnswer(sentIcons = true))
        assertEquals(false, learned)
        // Second: plain. It answers, and plain it stays.
        assertFalse(DiscoveryRequest.withIcons(1, 1, learned))
        val kept = DiscoveryRequest.afterAnswer(sentIcons = false, learned = learned, noted = false)
        assertEquals(false, DiscoveryRequest.toLearn(1, 1, kept!!))
    }

    @Test fun `a head unit on 1_0 that needs the icons goes back to them after one plain request`() {
        // A cable pulled just then, two connections in a row: plain next time, which it never answers.
        var learned = DiscoveryRequest.toLearn(1, 0, DiscoveryRequest.afterNoAnswer(sentIcons = true))
        assertFalse(DiscoveryRequest.withIcons(1, 0, learned))
        learned = DiscoveryRequest.toLearn(1, 0, DiscoveryRequest.afterNoAnswer(sentIcons = false))
        assertNull(learned)
        assertTrue(DiscoveryRequest.withIcons(1, 0, learned))
    }

    @Test fun `an answer keeps the request it answered, only when it settles something`() {
        // Every car that answers at once, as ever: nothing written.
        assertNull(DiscoveryRequest.afterAnswer(sentIcons = false, learned = null, noted = false))
        assertNull(DiscoveryRequest.afterAnswer(sentIcons = true, learned = null, noted = false))
        // Answered the icons it got for its silence: they stay.
        assertEquals(true, DiscoveryRequest.afterAnswer(sentIcons = true, learned = true, noted = false))
        // A slow head unit that answered the plain request after the silence was noted: plain it stays.
        assertEquals(false, DiscoveryRequest.afterAnswer(sentIcons = false, learned = null, noted = true))
        // The same on 1.1 with the icons: they are what its version gives, so nothing stays written.
        assertNull(DiscoveryRequest.toLearn(1, 1, DiscoveryRequest.afterAnswer(sentIcons = true, learned = null, noted = true)!!))
    }

    private fun frames(body: ByteArray): Int = Frames.writeMessage(
        java.io.ByteArrayOutputStream(), Frames.CHANNEL_CONTROL, true, Frames.MESSAGE_SPECIFIC, byteArrayOf(0, 5) + body,
    ) { it + ByteArray(29) }

    @Test fun `icons within the budget leave the request in one frame`() {
        val id = "123e4567-e89b-12d3-a456-426614174000"
        val most = listOf(ByteArray(1_000), ByteArray(3_000), ByteArray(DiscoveryRequest.ICONS_MAX_BYTES - 4_000))
        val body = DiscoveryRequest.body("myCar", "A phone with a model name longer than any: " + "x".repeat(84), most, id)
        assertTrue(DiscoveryRequest.oneFrame(body))
        assertEquals(1, frames(body))
        assertEquals(most, DiscoveryRequest.fitting("myCar", "Pixel 6a", most, id))
    }

    @Test fun `myCar's icon at full colour took two frames`() {
        // Issue #53: 26391 bytes, and the head unit reset when the first of the two frames reached it.
        val was = DiscoveryRequest.body("myCar", "Pixel 6a", listOf(ByteArray(1_900), ByteArray(5_700), ByteArray(18_700)), "id")
        assertFalse(DiscoveryRequest.oneFrame(was))
        assertEquals(2, frames(was))
    }

    @Test fun `icons too large for one frame are left out, the largest first`() {
        val small = ByteArray(2_000)
        val medium = ByteArray(6_000)
        val large = ByteArray(19_000)
        assertEquals(listOf(small, medium), DiscoveryRequest.fitting("myCar", "x", listOf(small, medium, large), "id"))
        assertEquals(emptyList<ByteArray>(), DiscoveryRequest.fitting("myCar", "x", listOf(ByteArray(17_000)), "id"))
        val kept = DiscoveryRequest.fitting("myCar", "x", listOf(small, medium, large), "id")
        assertTrue(DiscoveryRequest.oneFrame(DiscoveryRequest.body("myCar", "x", kept, "id")))
    }

    @Test fun `a request exactly one frame long is one frame, a byte more is two`() {
        val exact = ByteArray(Frames.MAX_FRAME_PAYLOAD - 2)
        assertTrue(DiscoveryRequest.oneFrame(exact))
        assertEquals(1, frames(exact))
        assertFalse(DiscoveryRequest.oneFrame(exact + 0))
        assertEquals(2, frames(exact + 0))
    }
}
