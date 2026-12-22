package io.github.sirionero.mycar.update

/**
 * Whether this opening of myCar is the first after an update, for the flag (ui/UpdateSplash).
 * Pure, so it is tested (UpdateSeenTest).
 *
 * By the build's version code and, since an experimental release and the normal one it leads to
 * share one (ReleaseOrder), by its name too: going from the one to the other is an update like any
 * other.
 */
object UpdateSeen {

    /** Nothing was noted before this opening. */
    const val NOTHING = -1

    /**
     * [seenCode] and [seenName] are what the opening before noted ([NOTHING] and null when it noted
     * nothing; versions up to 0.8.2 noted the code alone). False for a new install, which only notes
     * its version, and for a big release whose intro is showing ([introDue]). Before 0.5.21 nothing
     * was noted: then it's an update if myCar had been used ([usedBefore]).
     */
    fun firstAfterUpdate(
        seenCode: Int,
        seenName: String?,
        nowCode: Int,
        nowName: String,
        introDue: Boolean,
        usedBefore: () -> Boolean,
    ): Boolean = when {
        same(seenCode, seenName, nowCode, nowName) -> false
        introDue -> false
        seenCode == NOTHING -> usedBefore()
        // The same code under another name: an experimental release, then the next one or the normal one it led to.
        else -> seenCode <= nowCode
    }

    /** Whether the build noted before is this one: nothing to note again, no flag. */
    fun same(seenCode: Int, seenName: String?, nowCode: Int, nowName: String): Boolean =
        seenCode == nowCode && (seenName == null || seenName == nowName)
}
