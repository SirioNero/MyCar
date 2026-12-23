package io.github.sirionero.mycar.update

/**
 * Which myCar is the newer one, going by its name, and which releases a channel takes. Pure, so it
 * is tested (ReleaseOrderTest).
 *
 * myCar comes out in two kinds of release. An experimental one comes out first, for whoever wants
 * to try it: on GitHub it is a pre-release. The normal one follows, for everyone: on GitHub it is
 * the "latest". Which kind a release is, GitHub says (the Release workflow sets it from the tag,
 * .github/release-kind.sh), and a build knows its own from the workflow too
 * (BuildConfig.EXPERIMENTAL): nothing here goes by what a kind is called.
 *
 * The order of two names is the one myCar always had, the one 0.8.2 and before go by: the numbers
 * first; with the same numbers no ending beats "beta", "beta" beats "alpha", and "alpha" beats any
 * other ending. New here: between two with the same ending the higher count is the newer, "alpha2"
 * over "alpha". So an experimental release is named below the normal one it leads to, whatever the
 * names are: "0.8.3-alpha", "0.8.3-alpha2", then "0.8.3-beta".
 *
 * An experimental release and the normal one it leads to are built with the same version code (the
 * workflow names a build after its tag, nothing else changes), so Android installs either over the
 * other: which one is offered is decided here alone.
 */
object ReleaseOrder {

    /** Stable: the normal releases. Experimental: the experimental ones too, as they come out. */
    enum class Channel { STABLE, EXPERIMENTAL }

    /** A release as GitHub lists it, as far as choosing one goes. */
    data class Listed(val version: String, val prerelease: Boolean = false, val draft: Boolean = false)

    /** Whether [candidate] is a newer myCar than [installed]. Never true for the same name. */
    fun isNewer(candidate: String, installed: String): Boolean {
        val a = numbers(candidate)
        val b = numbers(installed)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        val candidateStage = stage(candidate)
        val installedStage = stage(installed)
        if (candidateStage != installedStage) return candidateStage > installedStage
        return count(candidate) > count(installed)
    }

    /** Whether [channel] takes [release]: never a draft, and on Stable never a pre-release. */
    fun takes(channel: Channel, release: Listed): Boolean = when {
        release.draft -> false
        channel == Channel.EXPERIMENTAL -> true
        else -> !release.prerelease
    }

    /**
     * The newest of [releases] that [channel] takes, or null when it takes none. Between two with
     * the same place in the order, the one listed first stays (GitHub lists the newest first).
     */
    fun <T> newest(channel: Channel, releases: List<T>, listed: (T) -> Listed): T? =
        releases.filter { takes(channel, listed(it)) }
            .reduceOrNull { best, next -> if (isNewer(listed(next).version, listed(best).version)) next else best }

    /**
     * The channel in force. [saved] is the one the driver chose; "BETA" and "ALPHA" are the
     * pre-release channels from before there were two, and are Experimental now. With none chosen
     * it's Experimental for [oldSwitch] (the on/off switch for pre-releases that came before the
     * channels) and for a build that is an experimental release itself ([experimentalBuild]):
     * whoever installed one by hand hears about the next one, and is back on Stable once the
     * normal release is in. Stable for everyone else.
     */
    fun channel(saved: String?, oldSwitch: Boolean, experimentalBuild: Boolean): Channel = when (saved) {
        "STABLE" -> Channel.STABLE
        "EXPERIMENTAL", "BETA", "ALPHA" -> Channel.EXPERIMENTAL
        else -> if (oldSwitch || experimentalBuild) Channel.EXPERIMENTAL else Channel.STABLE
    }

    private fun numbers(version: String) =
        version.removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }

    private fun ending(version: String) = version.substringAfter('-', "").lowercase()

    /** As in 0.8.2 and before, so a phone that hasn't updated yet puts two names in the same order. */
    private fun stage(version: String): Int {
        val ending = ending(version)
        return when {
            ending.isEmpty() -> 3
            "beta" in ending -> 2
            "alpha" in ending -> 1
            else -> 0
        }
    }

    /** 2 for "0.8.3-alpha2"; 0 for an ending with no count, the first of its kind. */
    private fun count(version: String): Int = ending(version).takeLastWhile { it.isDigit() }.toIntOrNull() ?: 0
}
