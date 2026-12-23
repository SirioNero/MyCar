package io.github.sirionero.mycar.update

import io.github.sirionero.mycar.update.ReleaseOrder.Channel
import io.github.sirionero.mycar.update.ReleaseOrder.Listed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseOrderTest {

    private fun newer(candidate: String, installed: String) = ReleaseOrder.isNewer(candidate, installed)

    // --- the order ---

    @Test fun `the numbers decide first, whatever the ending`() {
        assertTrue(newer("0.8.3-alpha", "0.8.2-alpha"))
        assertTrue(newer("0.8.3-beta", "0.8.2-alpha"))
        assertTrue(newer("0.9.0-alpha", "0.8.9-beta"))
        assertTrue(newer("0.10.0-alpha", "0.9.9-beta"))
        assertTrue(newer("v0.8.3-alpha", "0.8.2-alpha"))
        assertFalse(newer("0.8.2-beta", "0.8.3-alpha"))
        assertFalse(newer("0.8.2-alpha", "0.8.3-alpha"))
        assertFalse(newer("0.8.9-beta", "0.9.0-alpha"))
    }

    @Test fun `with the same numbers no ending beats beta, beta beats alpha, alpha beats the rest`() {
        val up = listOf("0.8.3-test1", "0.8.3-alpha", "0.8.3-beta", "0.8.3")
        for (i in up.indices) for (j in up.indices) {
            assertEquals("${up[j]} newer than ${up[i]}", j > i, newer(up[j], up[i]))
        }
    }

    @Test fun `between two with the same ending the higher count is newer`() {
        assertTrue(newer("0.8.3-alpha2", "0.8.3-alpha"))
        assertTrue(newer("0.8.3-alpha1", "0.8.3-alpha"))
        assertTrue(newer("0.8.3-alpha2", "0.8.3-alpha1"))
        assertTrue(newer("0.8.3-alpha10", "0.8.3-alpha9"))
        assertTrue(newer("0.8.3-test2", "0.8.3-test1"))
        assertTrue(newer("0.8.3-beta2", "0.8.3-beta"))
        assertFalse(newer("0.8.3-alpha", "0.8.3-alpha2"))
        assertFalse(newer("0.8.3-alpha", "0.8.3-alpha1"))
        assertFalse(newer("0.8.3-alpha9", "0.8.3-alpha10"))
        assertFalse(newer("0.8.3-test1", "0.8.3-test2"))
    }

    @Test fun `the count is read however the ending is written`() {
        assertTrue(newer("0.8.3-ALPHA2", "0.8.3-alpha"))
        assertTrue(newer("0.8.3-alpha.2", "0.8.3-alpha.1"))
        assertTrue(newer("0.8.3-alpha-3", "0.8.3-alpha2"))
        assertTrue(newer("v0.8.3-alpha2", "0.8.3-alpha"))
    }

    @Test fun `a count never lifts a release over one of a higher ending`() {
        assertFalse(newer("0.8.3-alpha99", "0.8.3-beta"))
        assertFalse(newer("0.8.3-test99", "0.8.3-alpha"))
        assertFalse(newer("0.8.3-beta9", "0.8.3"))
        assertTrue(newer("0.8.3-beta", "0.8.3-alpha99"))
        assertTrue(newer("0.8.3-alpha", "0.8.3-test99"))
    }

    @Test fun `the same version is never newer than itself`() {
        for (version in listOf("0.8.3-alpha", "0.8.3", "0.8.3-beta", "0.8.3-alpha2", "0.8.3-test1", "v0.8.3-alpha2")) {
            assertFalse(version, newer(version, version))
        }
        assertFalse(newer("0.8.3.0-alpha", "0.8.3-alpha"))
        assertFalse(newer("0.8.3-alpha", "0.8.3.0-alpha"))
    }

    /** Every name a release could have, to hold this order against the one 0.8.2 goes by. */
    private val names = listOf(
        "0.8.1-alpha", "0.8.2-alpha", "0.8.3-test1", "0.8.3-test2", "0.8.3-alpha", "0.8.3-alpha1", "0.8.3-alpha2",
        "0.8.3-beta", "0.8.3-beta2", "0.8.3", "0.8.4-test1", "0.8.4-alpha", "0.8.4-beta", "0.9.0-alpha", "0.10.0",
    )

    /**
     * A phone still on 0.8.2 and one with this code must not disagree on which of two releases is
     * the newer: where 0.8.2 says one is, this says so too, and this never says the opposite. It
     * only says more, between two names that are a tie for 0.8.2 (the count).
     */
    @Test fun `this order never contradicts the one 0_8_2 goes by`() {
        for (a in names) for (b in names) {
            if (newerIn082(a, b)) assertTrue("$a over $b, as 0.8.2 has it", newer(a, b))
            if (newer(a, b)) assertFalse("$a over $b here, $b over $a in 0.8.2", newerIn082(b, a))
        }
    }

    @Test fun `the order is one line, with no two names each newer than the other`() {
        for (a in names) for (b in names) {
            assertFalse("$a and $b each newer than the other", newer(a, b) && newer(b, a))
            for (c in names) {
                if (newer(a, b) && newer(b, c)) assertTrue("$a over $b over $c", newer(a, c))
            }
        }
    }

    // --- what a channel takes ---

    @Test fun `stable takes the normal releases only`() {
        assertTrue(ReleaseOrder.takes(Channel.STABLE, Listed("0.8.3-beta")))
        assertTrue(ReleaseOrder.takes(Channel.STABLE, Listed("0.8.2-alpha")))
        assertFalse(ReleaseOrder.takes(Channel.STABLE, Listed("0.8.3-alpha", prerelease = true)))
        assertFalse(ReleaseOrder.takes(Channel.STABLE, Listed("0.8.3-beta", prerelease = true)))
        assertFalse(ReleaseOrder.takes(Channel.STABLE, Listed("0.8.3-beta", draft = true)))
    }

    @Test fun `experimental takes every release but the drafts`() {
        assertTrue(ReleaseOrder.takes(Channel.EXPERIMENTAL, Listed("0.8.3-beta")))
        assertTrue(ReleaseOrder.takes(Channel.EXPERIMENTAL, Listed("0.8.3-alpha", prerelease = true)))
        assertFalse(ReleaseOrder.takes(Channel.EXPERIMENTAL, Listed("0.8.3-alpha", prerelease = true, draft = true)))
    }

    @Test fun `nothing to pick from an empty list or one of drafts`() {
        assertNull(ReleaseOrder.newest(Channel.EXPERIMENTAL, emptyList<Listed>()) { it })
        assertNull(ReleaseOrder.newest(Channel.EXPERIMENTAL, listOf(Listed("0.8.3-beta", draft = true))) { it })
        assertNull(ReleaseOrder.newest(Channel.STABLE, listOf(Listed("0.8.3-alpha", prerelease = true))) { it })
    }

    @Test fun `between two in the same place the one listed first stays`() {
        val listing = listOf(Listed("0.8.3-alpha", prerelease = true), Listed("0.8.3.0-alpha", prerelease = true))
        assertEquals("0.8.3-alpha", ReleaseOrder.newest(Channel.EXPERIMENTAL, listing) { it }?.version)
        assertEquals("0.8.3.0-alpha", ReleaseOrder.newest(Channel.EXPERIMENTAL, listing.reversed()) { it }?.version)
    }

    // --- the channel in force ---

    @Test fun `the channel the driver chose stays`() {
        assertEquals(Channel.STABLE, ReleaseOrder.channel("STABLE", oldSwitch = true, experimentalBuild = true))
        assertEquals(Channel.EXPERIMENTAL, ReleaseOrder.channel("EXPERIMENTAL", oldSwitch = false, experimentalBuild = false))
    }

    @Test fun `the pre-release channels from before the two are experimental now`() {
        assertEquals(Channel.EXPERIMENTAL, ReleaseOrder.channel("ALPHA", oldSwitch = false, experimentalBuild = false))
        assertEquals(Channel.EXPERIMENTAL, ReleaseOrder.channel("BETA", oldSwitch = false, experimentalBuild = false))
    }

    @Test fun `the old switch for pre-releases, left on, is the experimental channel`() {
        assertEquals(Channel.EXPERIMENTAL, ReleaseOrder.channel(null, oldSwitch = true, experimentalBuild = false))
    }

    @Test fun `with nothing chosen an experimental build is on experimental and a normal one on stable`() {
        assertEquals(Channel.EXPERIMENTAL, ReleaseOrder.channel(null, oldSwitch = false, experimentalBuild = true))
        assertEquals(Channel.STABLE, ReleaseOrder.channel(null, oldSwitch = false, experimentalBuild = false))
        assertEquals(Channel.STABLE, ReleaseOrder.channel("something else", oldSwitch = false, experimentalBuild = false))
    }

    // --- an update, start to end: what GitHub lists at each moment, and what a phone is offered ---

    /**
     * The names of one version's releases - two experimental ones, then the normal one - and of the
     * next version's first experimental one, with what GitHub lists at each moment, newest first.
     */
    private class Names(val first: String, val second: String, val normal: String, val next: String) {
        /** Every release before 0.8.3 was a normal one, named "-alpha". */
        val before = listOf(Listed("0.8.2-alpha"), Listed("0.8.1-alpha"))
        val firstOut = listOf(Listed(first, prerelease = true)) + before
        val secondOut = listOf(Listed(second, prerelease = true)) + firstOut
        val normalOut = listOf(Listed(normal)) + secondOut
        val normalOutOthersGone = listOf(Listed(normal)) + before
        val nextOut = listOf(Listed(next, prerelease = true)) + normalOut
        override fun toString() = "$first, $second, $normal"
    }

    /**
     * The names in use and the other way they could go. Nothing in the code goes by either: an
     * experimental release only has to be named below the normal one it leads to.
     */
    private val namings = listOf(
        Names(first = "0.8.3-alpha", second = "0.8.3-alpha2", normal = "0.8.3-beta", next = "0.8.4-alpha"),
        Names(first = "0.8.3-test1", second = "0.8.3-test2", normal = "0.8.3-alpha", next = "0.8.4-test1"),
    )

    /** GitHub's "latest": the newest release that is neither a pre-release nor a draft. */
    private fun latest(listing: List<Listed>) = listing.firstOrNull { !it.prerelease && !it.draft }

    /**
     * What this code offers a phone running [installed], as UpdateChecker asks GitHub.
     * [experimental] is whether that build is an experimental release, as the workflow built it.
     */
    private fun offered(
        installed: String,
        listing: List<Listed>,
        experimental: Boolean = false,
        saved: String? = null,
        oldSwitch: Boolean = false,
    ): String? {
        val channel = ReleaseOrder.channel(saved, oldSwitch, experimental)
        val asked = if (channel == Channel.STABLE) listOfNotNull(latest(listing)) else listing
        return ReleaseOrder.newest(channel, asked) { it }?.version?.takeIf { ReleaseOrder.isNewer(it, installed) }
    }

    @Test fun `an experimental build goes on to the next one`() = namings.forEach { n ->
        assertEquals("$n", n.second, offered(n.first, n.secondOut, experimental = true))
        assertNull("$n", offered(n.second, n.secondOut, experimental = true))
    }

    @Test fun `an experimental build with stable chosen waits for the normal release`() = namings.forEach { n ->
        assertNull("$n", offered(n.first, n.secondOut, experimental = true, saved = "STABLE"))
        assertEquals("$n", n.normal, offered(n.first, n.normalOut, experimental = true, saved = "STABLE"))
    }

    @Test fun `an experimental build goes on to the normal release, not to another experimental one`() = namings.forEach { n ->
        assertEquals("$n", n.normal, offered(n.first, n.normalOut, experimental = true))
        assertEquals("$n", n.normal, offered(n.second, n.normalOut, experimental = true))
        assertEquals("$n", n.normal, offered(n.second, n.normalOutOthersGone, experimental = true))
    }

    @Test fun `the normal release is never offered an experimental one with its numbers`() = namings.forEach { n ->
        assertNull("$n", offered(n.normal, n.normalOut))
        assertNull("$n", offered(n.normal, n.normalOut, saved = "EXPERIMENTAL"))
        assertNull("$n", offered(n.normal, n.normalOut, oldSwitch = true))
    }

    @Test fun `the next version's experimental release reaches the experimental channel alone`() = namings.forEach { n ->
        assertNull("$n", offered(n.normal, n.nextOut))
        assertEquals("$n", n.next, offered(n.normal, n.nextOut, saved = "EXPERIMENTAL"))
        assertEquals("$n", n.next, offered(n.normal, n.nextOut, oldSwitch = true))
    }

    // --- the same moments for a phone still on 0.8.2: its own code, copied here as it was ---

    /** UpdateChecker.isNewer as 0.8.2 has it: with the same numbers plain beats beta, beta beats alpha. */
    private fun newerIn082(candidate: String, installed: String): Boolean {
        fun parts(v: String) = v.removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        fun stage(v: String): Int {
            val tag = v.substringAfter('-', "").lowercase()
            return when {
                tag.isEmpty() -> 3
                "beta" in tag -> 2
                "alpha" in tag -> 1
                else -> 0
            }
        }
        val a = parts(candidate)
        val b = parts(installed)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return stage(candidate) > stage(installed)
    }

    /**
     * What 0.8.2 offers itself, by the channel it is on. It has no channel to choose, so it is on
     * "STABLE" (GitHub's "latest") unless something older left it on "ALPHA" (the switch for
     * pre-releases from before, left on: every release that isn't a draft) or on "BETA" (the
     * normal releases and the pre-releases with "beta" in the tag).
     */
    private fun offeredTo082(listing: List<Listed>, channel: String = "STABLE"): String? {
        val asked = when (channel) {
            "STABLE" -> listOfNotNull(latest(listing))
            else -> listing.filterNot { it.draft }
                .filter { channel == "ALPHA" || !it.prerelease || it.version.contains("beta", ignoreCase = true) }
        }
        return asked.map { it.version }
            .reduceOrNull { best, next -> if (newerIn082(next, best)) next else best }
            ?.takeIf { newerIn082(it, "0.8.2-alpha") }
    }

    @Test fun `a phone on 0_8_2 is not offered an experimental release`() = namings.forEach { n ->
        assertNull("$n", offeredTo082(n.firstOut))
        assertNull("$n", offeredTo082(n.secondOut))
    }

    @Test fun `a phone on 0_8_2 is offered the normal release with the experimental ones still listed`() = namings.forEach { n ->
        assertEquals("$n", n.normal, offeredTo082(n.normalOut))
        assertEquals("$n", n.normal, offeredTo082(n.normalOutOthersGone))
        assertEquals("$n", n.normal, offeredTo082(n.nextOut))
    }

    @Test fun `a phone on 0_8_2 with the old switch on is offered the experimental releases`() = namings.forEach { n ->
        assertEquals("$n", n.first, offeredTo082(n.firstOut, "ALPHA"))
        assertEquals("$n", n.second, offeredTo082(n.secondOut, "ALPHA"))
    }

    /** The normal release has the higher ending, so 0.8.2 picks it over the experimental ones in one step. */
    @Test fun `a phone on 0_8_2 with the old switch on goes straight to the normal release`() = namings.forEach { n ->
        assertEquals("$n", n.normal, offeredTo082(n.normalOut, "ALPHA"))
        assertEquals("$n", n.normal, offeredTo082(n.normalOutOthersGone, "ALPHA"))
    }

    @Test fun `a phone on 0_8_2 left on its old beta channel gets the normal release`() = namings.forEach { n ->
        assertNull("$n", offeredTo082(n.firstOut, "BETA"))
        assertEquals("$n", n.normal, offeredTo082(n.normalOut, "BETA"))
    }
}
