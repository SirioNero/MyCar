package io.github.sirionero.mycar.update

/**
 * Which myCar is the newer one, going by its name, and which releases a channel takes. Pure, so it
 * is tested (ReleaseOrderTest).
 *
 * myCar comes out in two kinds of release. A normal one is "0.8.3-alpha": every one so far ends in
 * "-alpha", and one with no ending counts the same. An experimental one comes out before it, for
 * whoever wants to try it first, as "0.8.3-beta1", "0.8.3-beta2"…: the numbers of the normal
 * release it leads to. So with the same numbers a beta is the older one, whatever its count, and
 * between two betas the higher count is the newer.
 *
 * A beta and the release it leads to are built with the same version code (the Release workflow
 * names a beta after its tag, nothing else changes), so Android installs either over the other:
 * which one is offered is decided here alone.
 */
object ReleaseOrder {

    /** Stable: the normal releases. Beta: the experimental ones too, as they come out. */
    enum class Channel { STABLE, BETA }

    /** A release as GitHub lists it, as far as choosing one goes. */
    data class Listed(val version: String, val prerelease: Boolean = false, val draft: Boolean = false)

    fun isBeta(version: String): Boolean = "beta" in ending(version)

    /** Whether [candidate] is a newer myCar than [installed]. Never true for the same name. */
    fun isNewer(candidate: String, installed: String): Boolean {
        val a = numbers(candidate)
        val b = numbers(installed)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        val candidateBeta = isBeta(candidate)
        val installedBeta = isBeta(installed)
        // The normal release over its betas, never a beta over the normal release.
        if (candidateBeta != installedBeta) return installedBeta
        return candidateBeta && betaCount(candidate) > betaCount(installed)
    }

    /**
     * Whether [channel] takes [release]. Stable leaves out the pre-releases and, whatever GitHub
     * calls it, anything named a beta: one published as a normal release by mistake stays out too.
     */
    fun takes(channel: Channel, release: Listed): Boolean = when {
        release.draft -> false
        channel == Channel.BETA -> true
        else -> !release.prerelease && !isBeta(release.version)
    }

    /**
     * The newest of [releases] that [channel] takes, or null when it takes none. Between two with
     * the same place in the order, the one listed first stays (GitHub lists the newest first).
     */
    fun <T> newest(channel: Channel, releases: List<T>, listed: (T) -> Listed): T? =
        releases.filter { takes(channel, listed(it)) }
            .reduceOrNull { best, next -> if (isNewer(listed(next).version, listed(best).version)) next else best }

    /**
     * The channel in force. [saved] is the one the driver chose; "ALPHA", every pre-release, is from
     * before there were two, and is Beta now. With none chosen it's Beta for [oldSwitch] (the on/off
     * switch for pre-releases that came before the channels) and for a build that is a beta itself:
     * whoever installed one by hand hears about the next one, and is back on Stable once the normal
     * release is in. Stable for everyone else.
     */
    fun channel(saved: String?, oldSwitch: Boolean, installed: String): Channel = when (saved) {
        "STABLE" -> Channel.STABLE
        "BETA", "ALPHA" -> Channel.BETA
        else -> if (oldSwitch || isBeta(installed)) Channel.BETA else Channel.STABLE
    }

    private fun numbers(version: String) =
        version.removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }

    private fun ending(version: String) = version.substringAfter('-', "").lowercase()

    /** 2 for "0.8.3-beta2"; 0 for a beta with no count. */
    private fun betaCount(version: String): Int =
        ending(version).substringAfter("beta").dropWhile { !it.isDigit() }.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
}
