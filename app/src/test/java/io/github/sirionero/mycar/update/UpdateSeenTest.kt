package io.github.sirionero.mycar.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateSeenTest {

    private fun first(
        seenCode: Int,
        seenName: String?,
        nowCode: Int,
        nowName: String,
        introDue: Boolean = false,
        usedBefore: Boolean = true,
    ) = UpdateSeen.firstAfterUpdate(seenCode, seenName, nowCode, nowName, introDue) { usedBefore }

    @Test fun `a new install only notes its version`() {
        assertFalse(first(UpdateSeen.NOTHING, null, 59, "0.8.3-alpha", usedBefore = false))
    }

    @Test fun `nothing noted but myCar was used before is an update`() {
        assertTrue(first(UpdateSeen.NOTHING, null, 59, "0.8.3-alpha", usedBefore = true))
    }

    @Test fun `from 0_8_2, which noted its code alone, to the release`() {
        assertTrue(first(58, null, 59, "0.8.3-alpha"))
        assertFalse(first(59, "0.8.3-alpha", 59, "0.8.3-alpha"))
    }

    @Test fun `from 0_8_2 to a beta`() {
        assertTrue(first(58, null, 59, "0.8.3-beta1"))
        assertFalse(first(59, "0.8.3-beta1", 59, "0.8.3-beta1"))
    }

    @Test fun `from a beta to the next, with the same code`() {
        assertTrue(first(59, "0.8.3-beta1", 59, "0.8.3-beta2"))
    }

    @Test fun `from a beta to the release it led to, with the same code`() {
        assertTrue(first(59, "0.8.3-beta2", 59, "0.8.3-alpha"))
        assertFalse(first(59, "0.8.3-alpha", 59, "0.8.3-alpha"))
    }

    @Test fun `the same code with no name noted is the same build`() {
        assertFalse(first(59, null, 59, "0.8.3-alpha"))
        assertTrue(UpdateSeen.same(59, null, 59, "0.8.3-alpha"))
    }

    @Test fun `a big release's intro takes the flag's place`() {
        assertFalse(first(58, null, 59, "0.8.3-alpha", introDue = true))
        assertFalse(first(59, "0.8.3-beta1", 59, "0.8.3-alpha", introDue = true))
        assertFalse(first(UpdateSeen.NOTHING, null, 59, "0.8.3-alpha", introDue = true))
    }

    @Test fun `an older build put back by hand is no update`() {
        assertFalse(first(60, "0.8.4-alpha", 59, "0.8.3-alpha"))
    }
}
