package io.github.sirionero.mycar

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.KeyStore
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * A head unit that doesn't answer the ServiceDiscoveryRequest: it hangs up on it, or it starts over
 * on the same connection, as one does behind a wireless adapter (issue #53, a Dynavin N7 Pro on
 * protocol 1.1 that reset when the request with myCar's icons reached it). The session against
 * [FakeHeadUnit], a head unit that shows a certificate and is the TLS client, as a real one.
 */
class HeadUnitStartsOverTest {

    /** What [SdrIconCars] would hold, by the head unit's key: true for the icons or false for the plain request, and the hang-ups in a row. */
    private val learned = ConcurrentHashMap<String, Boolean>()
    private val hangUps = ConcurrentHashMap<String, Int>()

    /** Three PNGs' worth of bytes that keep to the budget, as [PhoneIcons] makes them. */
    private val icons = listOf(ByteArray(900) { 1 }, ByteArray(2_800) { 2 }, ByteArray(6_900) { 3 })

    private val withIcons = listOf(1, 2, 3, 4, 5, 6)
    private val plain = listOf(4, 5)

    @Before fun words() {
        TestWords.install()
    }

    private fun identity(): CertProvider.Identity {
        val generated = SelfSignedCert.generate()
        return CertProvider.Identity(
            generated.keyStore, generated.certificate, SelfSignedCert.PASSWORD, "generated test identity",
        )
    }

    private fun certificate(): KeyStore = SelfSignedCert.generate("head unit", "tests").keyStore

    /** The runner of the last [session]. */
    private lateinit var runner: MyCarRunner

    /** A session on [unit]'s connection, on a thread of its own, as the app runs one. */
    private fun session(
        unit: FakeHeadUnit,
        icons: List<ByteArray> = this.icons,
        closed: AtomicBoolean = AtomicBoolean(),
    ): Thread {
        val runner = MyCarRunner(
            unit.input, unit.output, ::identity,
            closeTransport = { closed.set(true) },
            phoneIcons = { icons },
            sdrIconsLearned = { learned[it] },
            rememberSdrIcons = { key, value -> if (value == null) learned.remove(key) else learned[key] = value },
            sdrHangUps = { hangUps[it] ?: 0 },
            rememberSdrHangUps = { key, inARow -> if (inARow == 0) hangUps.remove(key) else hangUps[key] = inARow },
        )
        this.runner = runner
        return Thread { runner.run() }.apply { isDaemon = true; start() }
    }

    private fun ended(session: Thread) {
        session.join(30_000)
        assertFalse("the session ended", session.isAlive)
    }

    /** One connection on which the head unit hangs up once the request has reached it: the request's fields. */
    private fun hungUpOn(certificate: KeyStore, major: Int = 1, minor: Int = 1): List<Int> {
        val unit = FakeHeadUnit(certificate)
        val session = session(unit)
        val (fields, frames) = unit.start(major, minor)
        assertEquals("one frame", 1, frames)
        unit.hangUp()
        ended(session)
        return fields
    }

    private val saysAnotherWay: Boolean
        get() = SessionStatus.state.value.detail.endsWith("myCar will ask the car in another way.")

    @Test(timeout = 120_000)
    fun `a head unit on 1_1 that starts over on the icons twice gets a new TLS session each time, then the plain request`() {
        val unit = FakeHeadUnit()
        val session = session(unit)

        // The icons, as its version asks, and in one frame.
        assertEquals(withIcons to 1, unit.start(1, 1))

        // It resets and starts over on the same connection: the handshake must go through again,
        // which it didn't while the phone kept the finished TLS session of before. Once may be
        // the link between the adapter and the head unit: the same request.
        assertEquals(withIcons to 1, unit.start(1, 1))
        assertTrue(learned.isEmpty())
        assertEquals(listOf(1), hangUps.values.toList())

        // Twice in a row: the plain request.
        assertEquals(plain to 1, unit.start(1, 1))
        assertEquals(listOf(false), learned.values.toList())
        assertTrue(hangUps.isEmpty())

        // A hang-up on that one, the first: it stays.
        unit.hangUp()
        ended(session)
        assertEquals(listOf(false), learned.values.toList())
        assertEquals(listOf(1), hangUps.values.toList())
        assertEquals("The car hung up after the certificate", SessionStatus.state.value.headline)
        assertFalse(saysAnotherWay)
    }

    @Test(timeout = 120_000)
    fun `a head unit on 1_3 that starts over on the plain request twice gets the icons`() {
        val unit = FakeHeadUnit()
        val session = session(unit)
        assertEquals(plain to 1, unit.start(1, 3))
        assertEquals(plain to 1, unit.start(1, 3))
        assertEquals(withIcons to 1, unit.start(1, 3))
        assertEquals(listOf(true), learned.values.toList())
        unit.hangUp()
        ended(session)
    }

    @Test(timeout = 120_000)
    fun `two hang-ups in a row on the icons, and the head unit's next connection gets the plain request`() {
        // Over the cable the head unit comes back as a new connection each time.
        val certificate = certificate()
        assertEquals(withIcons, hungUpOn(certificate))
        assertTrue(learned.isEmpty())
        assertEquals(listOf(1), hangUps.values.toList())
        assertFalse(saysAnotherWay)

        assertEquals(withIcons, hungUpOn(certificate))
        assertEquals(listOf(false), learned.values.toList())
        assertTrue(hangUps.isEmpty())
        assertEquals("The car hung up after the certificate", SessionStatus.state.value.headline)
        assertTrue(saysAnotherWay)

        assertEquals(plain, hungUpOn(certificate))
    }

    @Test(timeout = 120_000)
    fun `a car on 1_3 keeps its request after one hang-up, and an answer forgets the hang-up`() {
        // The cable, just as the request went: a car that answers the plain request must keep it.
        val certificate = certificate()
        assertEquals(plain, hungUpOn(certificate, 1, 3))
        assertEquals(listOf(1), hangUps.values.toList())

        // It answers the same request on the next connection (what the answer settles, without the
        // drive that follows it).
        val unit = FakeHeadUnit(certificate)
        val session = session(unit)
        assertEquals(plain to 1, unit.start(1, 3))
        MyCarRunner::class.java.getDeclaredMethod("noteSdrAnswered").apply { isAccessible = true }.invoke(runner)
        assertTrue("the answer forgot the hang-up", hangUps.isEmpty())
        assertTrue(learned.isEmpty())
        // The drive is stopped from the phone, so its end is no hang-up on the request.
        runner.stop()
        unit.hangUp()
        ended(session)

        // So another hang-up later is the first again, and nothing was learned.
        assertEquals(plain, hungUpOn(certificate, 1, 3))
        assertEquals(listOf(1), hangUps.values.toList())
        assertTrue(learned.isEmpty())
    }

    @Test(timeout = 120_000)
    fun `another head unit is not sent what this one taught`() {
        val one = certificate()
        hungUpOn(one)
        hungUpOn(one)
        assertEquals(listOf(false), learned.values.toList())
        assertEquals(plain, hungUpOn(one))

        assertEquals(withIcons, hungUpOn(certificate()))
        assertEquals(listOf(false), learned.values.toList())
    }

    @Test(timeout = 120_000)
    fun `a head unit that keeps starting over ends the session, each request tried twice`() {
        val unit = FakeHeadUnit()
        val closed = AtomicBoolean()
        val session = session(unit, closed = closed)
        assertEquals(withIcons to 1, unit.start(1, 1))
        assertEquals(withIcons to 1, unit.start(1, 1))
        assertEquals(plain to 1, unit.start(1, 1))
        assertEquals(plain to 1, unit.start(1, 1))

        // Once more: no answer this time, the connection is closed and the session is over.
        unit.send(FakeHeadUnit.message(1, byteArrayOf(0, 1, 0, 1)))
        ended(session)
        assertTrue(closed.get())
        assertTrue(unit.quiet(200))
        assertEquals(SessionStatus.Phase.FAILED, SessionStatus.state.value.phase)
        assertEquals("The car hung up after the certificate", SessionStatus.state.value.headline)
        assertFalse(saysAnotherWay)
        // The plain request went unanswered twice too: its next connection starts from the icons again.
        assertTrue(learned.isEmpty())
    }

    @Test(timeout = 120_000)
    fun `a VersionRequest sent twice before any TLS is answered twice and starts nothing over`() {
        // Open Headunit asks for one version, then for another when it gets a third back.
        val unit = FakeHeadUnit()
        val session = session(unit)
        unit.version(1, 6)
        // The second request's version counts: 1.1, so the icons.
        assertEquals(withIcons to 1, unit.start(1, 1))
        // And it wasn't counted as a start over: all three are still to come.
        repeat(3) { unit.start(1, 1) }
        unit.hangUp()
        ended(session)
    }

    @Test fun `a head unit that starts over in the middle of a drive ends the session`() {
        val closed = AtomicBoolean()
        val output = ByteArrayOutputStream()
        val runner = MyCarRunner(ByteArrayInputStream(byteArrayOf()), output, ::identity, closeTransport = { closed.set(true) })
        fun field(name: String) = MyCarRunner::class.java.getDeclaredField(name).apply { isAccessible = true }
        val state = field("state")
        state.set(runner, state.type.enumConstants.first { (it as Enum<*>).name == "DONE" })
        try {
            MyCarRunner::class.java.getDeclaredMethod("onVersionRequest", ByteArray::class.java)
                .apply { isAccessible = true }.invoke(runner, byteArrayOf(0, 1, 0, 1))
            // No answer: the drive can't be taken up again in place, the next call starts a clean one.
            assertFalse(field("running").get(runner) as Boolean)
            assertTrue(closed.get())
            Thread.sleep(100)
            assertEquals(0, output.size())
        } finally {
            runner.stop()
        }
    }

    @Test(timeout = 120_000)
    fun `icons too large for one frame are left out rather than split`() {
        // What myCar's icon weighed at full colour: 26 KB, which went out in two frames.
        val unit = FakeHeadUnit()
        val session = session(unit, icons = listOf(ByteArray(1_900) { 1 }, ByteArray(5_700) { 2 }, ByteArray(18_700) { 3 }))
        assertEquals(listOf(1, 2, 4, 5, 6) to 1, unit.start(1, 1))
        unit.hangUp()
        ended(session)
    }
}
