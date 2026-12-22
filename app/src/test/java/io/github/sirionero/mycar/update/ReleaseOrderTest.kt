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
        assertTrue(newer("0.8.3-beta1", "0.8.2-alpha"))
        assertTrue(newer("0.9.0-beta1", "0.8.9-alpha"))
        assertTrue(newer("0.10.0-alpha", "0.9.9-alpha"))
        assertTrue(newer("v0.8.3-alpha", "0.8.2-alpha"))
        assertFalse(newer("0.8.2-alpha", "0.8.3-beta1"))
        assertFalse(newer("0.8.2-alpha", "0.8.3-alpha"))
        assertFalse(newer("0.8.9-alpha", "0.9.0-beta1"))
    }

    @Test fun `with the same numbers the normal release is newer than its betas`() {
        assertTrue(newer("0.8.3-alpha", "0.8.3-beta1"))
        assertTrue(newer("0.8.3-alpha", "0.8.3-beta12"))
        assertTrue(newer("0.8.3", "0.8.3-beta2"))
    }

    @Test fun `a beta is never newer than the normal release with its numbers`() {
        assertFalse(newer("0.8.3-beta1", "0.8.3-alpha"))
        assertFalse(newer("0.8.3-beta2", "0.8.3-alpha"))
        assertFalse(newer("0.8.3-beta99", "0.8.3-alpha"))
        assertFalse(newer("0.8.3-beta9", "0.8.3"))
    }

    @Test fun `between two betas the higher count is newer`() {
        assertTrue(newer("0.8.3-beta2", "0.8.3-beta1"))
        assertTrue(newer("0.8.3-beta10", "0.8.3-beta9"))
        assertTrue(newer("0.8.3-beta1", "0.8.3-beta"))
        assertFalse(newer("0.8.3-beta1", "0.8.3-beta2"))
        assertFalse(newer("0.8.3-beta9", "0.8.3-beta10"))
        assertFalse(newer("0.8.3-beta", "0.8.3-beta1"))
    }

    @Test fun `a beta is told by its name, however it is written`() {
        assertTrue(ReleaseOrder.isBeta("0.8.3-beta1"))
        assertTrue(ReleaseOrder.isBeta("v0.8.3-BETA2"))
        assertTrue(ReleaseOrder.isBeta("0.8.3-beta"))
        assertFalse(ReleaseOrder.isBeta("0.8.3-alpha"))
        assertFalse(ReleaseOrder.isBeta("0.8.3"))
        assertTrue(newer("0.8.3-BETA2", "0.8.3-beta1"))
        assertTrue(newer("0.8.3-beta.2", "0.8.3-beta.1"))
        assertTrue(newer("0.8.3-beta-3", "0.8.3-beta2"))
    }

    @Test fun `the same version is never newer than itself`() {
        for (version in listOf("0.8.3-alpha", "0.8.3", "0.8.3-beta", "0.8.3-beta1", "0.8.3-beta2", "v0.8.3-beta2")) {
            assertFalse(version, newer(version, version))
        }
    }

    @Test fun `alpha and no ending are the same normal release`() {
        assertFalse(newer("0.8.3", "0.8.3-alpha"))
        assertFalse(newer("0.8.3-alpha", "0.8.3"))
        assertFalse(newer("0.8.3.0-alpha", "0.8.3-alpha"))
    }

    @Test fun `the whole run of releases keeps one order`() {
        val run = listOf(
            "0.8.2-alpha", "0.8.3-beta1", "0.8.3-beta2", "0.8.3-alpha", "0.8.4-beta1", "0.8.4-beta2", "0.8.4-alpha", "0.9.0-beta1",
        )
        for (i in run.indices) for (j in run.indices) {
            assertEquals("${run[j]} newer than ${run[i]}", j > i, newer(run[j], run[i]))
        }
    }

    // --- what a channel takes ---

    @Test fun `stable takes the normal releases only`() {
        assertTrue(ReleaseOrder.takes(Channel.STABLE, Listed("0.8.3-alpha")))
        assertFalse(ReleaseOrder.takes(Channel.STABLE, Listed("0.8.3-beta1", prerelease = true)))
        assertFalse(ReleaseOrder.takes(Channel.STABLE, Listed("0.8.4-alpha", prerelease = true)))
        assertFalse(ReleaseOrder.takes(Channel.STABLE, Listed("0.8.3-alpha", draft = true)))
    }

    @Test fun `stable leaves out a beta published as a normal release by mistake`() {
        assertFalse(ReleaseOrder.takes(Channel.STABLE, Listed("0.8.3-beta1", prerelease = false)))
    }

    @Test fun `beta takes every release but the drafts`() {
        assertTrue(ReleaseOrder.takes(Channel.BETA, Listed("0.8.3-alpha")))
        assertTrue(ReleaseOrder.takes(Channel.BETA, Listed("0.8.3-beta1", prerelease = true)))
        assertTrue(ReleaseOrder.takes(Channel.BETA, Listed("0.8.4-alpha", prerelease = true)))
        assertFalse(ReleaseOrder.takes(Channel.BETA, Listed("0.8.3-beta1", prerelease = true, draft = true)))
    }

    @Test fun `nothing to pick from an empty list or one of drafts`() {
        assertNull(ReleaseOrder.newest(Channel.BETA, emptyList<Listed>()) { it })
        assertNull(ReleaseOrder.newest(Channel.BETA, listOf(Listed("0.8.3-alpha", draft = true))) { it })
        assertNull(ReleaseOrder.newest(Channel.STABLE, listOf(Listed("0.8.3-beta1", prerelease = true))) { it })
    }

    // --- the channel in force ---

    @Test fun `the channel the driver chose stays`() {
        assertEquals(Channel.STABLE, ReleaseOrder.channel("STABLE", oldSwitch = true, installed = "0.8.3-beta1"))
        assertEquals(Channel.BETA, ReleaseOrder.channel("BETA", oldSwitch = false, installed = "0.8.3-alpha"))
    }

    @Test fun `alpha from before the two channels is beta now`() {
        assertEquals(Channel.BETA, ReleaseOrder.channel("ALPHA", oldSwitch = false, installed = "0.8.3-alpha"))
    }

    @Test fun `the old switch for pre-releases, left on, is the beta channel`() {
        assertEquals(Channel.BETA, ReleaseOrder.channel(null, oldSwitch = true, installed = "0.8.3-alpha"))
    }

    @Test fun `with nothing chosen a beta build is on beta and the normal release on stable`() {
        assertEquals(Channel.BETA, ReleaseOrder.channel(null, oldSwitch = false, installed = "0.8.3-beta1"))
        assertEquals(Channel.STABLE, ReleaseOrder.channel(null, oldSwitch = false, installed = "0.8.3-alpha"))
        assertEquals(Channel.STABLE, ReleaseOrder.channel("something else", oldSwitch = false, installed = "0.8.3-alpha"))
    }

    // --- an update, start to end: what GitHub lists at each moment, and what a phone is offered ---

    private val before = listOf(Listed("0.8.2-alpha"), Listed("0.8.1-alpha"))
    /** GitHub lists the newest first. */
    private val beta1Out = listOf(Listed("0.8.3-beta1", prerelease = true)) + before
    private val beta2Out = listOf(Listed("0.8.3-beta2", prerelease = true)) + beta1Out
    private val releaseOut = listOf(Listed("0.8.3-alpha")) + beta2Out
    private val releaseOutBetasGone = listOf(Listed("0.8.3-alpha")) + before
    private val nextBetaOut = listOf(Listed("0.8.4-beta1", prerelease = true)) + releaseOut

    /** GitHub's "latest": the newest release that is neither a pre-release nor a draft. */
    private fun latest(listing: List<Listed>) = listing.firstOrNull { !it.prerelease && !it.draft }

    /** What this code offers a phone running [installed], as UpdateChecker asks GitHub. */
    private fun offered(installed: String, listing: List<Listed>, saved: String? = null, oldSwitch: Boolean = false): String? {
        val channel = ReleaseOrder.channel(saved, oldSwitch, installed)
        val asked = if (channel == Channel.STABLE) listOfNotNull(latest(listing)) else listing
        return ReleaseOrder.newest(channel, asked) { it }?.version?.takeIf { ReleaseOrder.isNewer(it, installed) }
    }

    @Test fun `a beta goes on to the next beta`() {
        assertEquals("0.8.3-beta2", offered("0.8.3-beta1", beta2Out))
        assertNull(offered("0.8.3-beta2", beta2Out))
    }

    @Test fun `a beta with stable chosen waits for the normal release`() {
        assertNull(offered("0.8.3-beta1", beta2Out, saved = "STABLE"))
        assertEquals("0.8.3-alpha", offered("0.8.3-beta1", releaseOut, saved = "STABLE"))
    }

    @Test fun `a beta goes on to the normal release, not to another beta`() {
        assertEquals("0.8.3-alpha", offered("0.8.3-beta1", releaseOut))
        assertEquals("0.8.3-alpha", offered("0.8.3-beta2", releaseOut))
        assertEquals("0.8.3-alpha", offered("0.8.3-beta2", releaseOutBetasGone))
    }

    @Test fun `the normal release is never offered one of its betas`() {
        assertNull(offered("0.8.3-alpha", releaseOut))
        assertNull(offered("0.8.3-alpha", releaseOut, saved = "BETA"))
        assertNull(offered("0.8.3-alpha", releaseOut, oldSwitch = true))
    }

    @Test fun `the next version's beta reaches the beta channel alone`() {
        assertNull(offered("0.8.3-alpha", nextBetaOut))
        assertEquals("0.8.4-beta1", offered("0.8.3-alpha", nextBetaOut, saved = "BETA"))
        assertEquals("0.8.4-beta1", offered("0.8.3-alpha", nextBetaOut, oldSwitch = true))
    }

    @Test fun `stable is offered the normal release with the betas still listed`() {
        assertNull(offered("0.8.2-alpha", beta1Out))
        assertNull(offered("0.8.2-alpha", beta2Out))
        assertEquals("0.8.3-alpha", offered("0.8.2-alpha", releaseOut))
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
     * What 0.8.2 offers itself. It has no channel to choose: Stable (GitHub's "latest"), or, with the
     * switch for pre-releases from before left on, every release that isn't a draft.
     */
    private fun offeredTo082(listing: List<Listed>, oldSwitch: Boolean): String? {
        val asked = if (oldSwitch) listing.filterNot { it.draft } else listOfNotNull(latest(listing))
        return asked.map { it.version }
            .reduceOrNull { best, next -> if (newerIn082(next, best)) next else best }
            ?.takeIf { newerIn082(it, "0.8.2-alpha") }
    }

    @Test fun `a phone on 0_8_2 is not offered a beta`() {
        assertNull(offeredTo082(beta1Out, oldSwitch = false))
        assertNull(offeredTo082(beta2Out, oldSwitch = false))
    }

    @Test fun `a phone on 0_8_2 is offered the normal release with the betas still listed`() {
        assertEquals("0.8.3-alpha", offeredTo082(releaseOut, oldSwitch = false))
    }

    @Test fun `a phone on 0_8_2 with the old switch on is offered the betas`() {
        assertEquals("0.8.3-beta1", offeredTo082(beta1Out, oldSwitch = true))
        assertEquals("0.8.3-beta2", offeredTo082(beta2Out, oldSwitch = true))
    }

    /**
     * The one case that takes a step more. 0.8.2 puts a beta above an alpha with the same numbers, so
     * with the old switch on and the betas still listed it picks the last beta, not the release. From
     * that beta, this code goes on to the release. With the betas taken off GitHub when the release
     * comes out, 0.8.2 goes straight to it.
     */
    @Test fun `a phone on 0_8_2 with the old switch on reaches the release through the last beta`() {
        assertEquals("0.8.3-beta2", offeredTo082(releaseOut, oldSwitch = true))
        assertEquals("0.8.3-alpha", offered("0.8.3-beta2", releaseOut, oldSwitch = true))
        assertEquals("0.8.3-alpha", offeredTo082(releaseOutBetasGone, oldSwitch = true))
    }
}
