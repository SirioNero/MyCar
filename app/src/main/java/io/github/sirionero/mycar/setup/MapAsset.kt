package io.github.sirionero.mycar.setup

/**
 * Which file of a Vela Maps release goes on this phone. No Android here ([MapInstall] reads the
 * phone and GitHub).
 *
 * A release holds one APK per kind of processor, the kind at the end of its name
 * ("vela-maps-arm64.apk", "-armv7", "-x86", "-x86_64"), and one for all of them
 * ("vela-maps-all.apk", twice the size). Older releases held a single "vela-maps-v….apk".
 */
object MapAsset {

    /** A file of a release as GitHub lists it; [sha256] in hex, when GitHub gives one. */
    data class Asset(val name: String, val url: String, val size: Long, val sha256: String?)

    /** Android's names for the kinds of processor, and the word Vela ends its file's name with. */
    private val CHIPS = linkedMapOf(
        "arm64-v8a" to "arm64",
        "armeabi-v7a" to "armv7",
        "x86_64" to "x86_64",
        "x86" to "x86",
    )

    private fun String.isFor(chip: String) = endsWith("-$chip.apk", ignoreCase = true)

    /**
     * The file for a phone whose processor runs [abis], the kind it prefers first (Build.SUPPORTED_ABIS):
     * the one made for the first kind that has one, else the one for all of them, else none.
     */
    fun pick(assets: List<Asset>, abis: List<String>): Asset? {
        val apks = assets.filter { it.name.endsWith(".apk", ignoreCase = true) && !it.name.contains("debug", ignoreCase = true) }
        for (abi in abis) {
            val chip = CHIPS[abi] ?: continue
            apks.firstOrNull { it.name.isFor(chip) }?.let { return it }
        }
        // For every kind: named so, or with no kind in its name at all (the older releases).
        return apks.firstOrNull { it.name.isFor("all") }
            ?: apks.firstOrNull { apk -> CHIPS.values.none { apk.name.isFor(it) } }
    }

    /**
     * The name Vela gives the file for this phone, for asking GitHub for it by name when its list of
     * the release can't be read: the first kind of [abis] Vela builds for, else the one for all.
     */
    fun nameFor(abis: List<String>): String =
        "vela-maps-${abis.firstNotNullOfOrNull { CHIPS[it] } ?: "all"}.apk"

    /**
     * Whether a file signed by [signers] (SHA-256 of each certificate, in hex) is Vela's own: one of
     * them is the certificate Vela publishes ([pinned]). Colons, spaces and case don't count.
     */
    fun signedBy(signers: List<String>, pinned: String): Boolean {
        val wanted = plain(pinned)
        return wanted.isNotEmpty() && signers.any { plain(it) == wanted }
    }

    private fun plain(hex: String) = hex.filter { it.isLetterOrDigit() }.lowercase()
}
