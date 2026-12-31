package io.github.sirionero.mycar

import androidx.annotation.ArrayRes

/**
 * What changed in each release, newest first, shown on the car screen after an update (and on
 * the phone). Only the changes a driver would notice. Plain words, short lines: this is read in
 * a parked car. The lines are in res/values/strings_changelog.xml, one array per release, and
 * translated like every other text.
 */
object Changelog {

    /**
     * [own]: how many of its first lines are its own. After them come the lines of the versions before
     * it that came out only as experimental, repeated for whoever arrives from the normal release
     * before ("From 0.8.6 (experimental): ..."). The car shows only its own lines, the phone all of
     * them (the user, 31/12/2026: "Solo le 5 righe").
     */
    class Release(val versionCode: Int, name: String, @ArrayRes private val notes: Int, private val own: Int = Int.MAX_VALUE) {
        /**
         * The release's name; for the one this build is, the build's own. An experimental release has
         * the notes and the version code of the normal one it leads to, under its own name.
         */
        val versionName: String = if (versionCode == BuildConfig.VERSION_CODE) BuildConfig.VERSION_NAME else name

        /** The changes in myCar's language. */
        val changes: List<String> get() = Words.resources.getStringArray(notes).toList()

        /** Only the lines of this version, without those it repeats from the experimental ones before. */
        val ownChanges: List<String> get() = changes.take(own)
    }

    val releases = listOf(
        Release(63, "0.8.7", R.array.changelog_63, own = 5),
        Release(62, "0.8.6", R.array.changelog_62),
        Release(61, "0.8.5", R.array.changelog_61),
        Release(60, "0.8.4", R.array.changelog_60),
        Release(59, "0.8.3", R.array.changelog_59),
        Release(58, "0.8.2-alpha", R.array.changelog_58),
        Release(57, "0.8.1-alpha", R.array.changelog_57),
        Release(56, "0.8.0-alpha", R.array.changelog_56),
        Release(55, "0.7.9-alpha", R.array.changelog_55),
        Release(54, "0.7.8-alpha", R.array.changelog_54),
        Release(53, "0.7.7-alpha", R.array.changelog_53),
        Release(52, "0.7.6-alpha", R.array.changelog_52),
        Release(51, "0.7.5-alpha", R.array.changelog_51),
        Release(50, "0.7.4-alpha", R.array.changelog_50),
        Release(49, "0.7.3-alpha", R.array.changelog_49),
        Release(48, "0.7.2-alpha", R.array.changelog_48),
        Release(47, "0.7.1-alpha", R.array.changelog_47),
        Release(46, "0.7.0-alpha", R.array.changelog_46),
        Release(45, "0.6.9-alpha", R.array.changelog_45),
        Release(44, "0.6.8-alpha", R.array.changelog_44),
        Release(43, "0.6.7-alpha", R.array.changelog_43),
        Release(42, "0.6.6-alpha", R.array.changelog_42),
        Release(41, "0.6.5-alpha", R.array.changelog_41),
        Release(40, "0.6.4-alpha", R.array.changelog_40),
        Release(39, "0.6.3-alpha", R.array.changelog_39),
        Release(38, "0.6.2-alpha", R.array.changelog_38),
        Release(37, "0.6.1-alpha", R.array.changelog_37),
        Release(36, "0.6.0-alpha", R.array.changelog_36),
        Release(35, "0.5.22-alpha", R.array.changelog_35),
        Release(34, "0.5.21-alpha", R.array.changelog_34),
        Release(33, "0.5.20-alpha", R.array.changelog_33),
        Release(32, "0.5.19-alpha", R.array.changelog_32),
        Release(31, "0.5.18-alpha", R.array.changelog_31),
        Release(30, "0.5.17-alpha", R.array.changelog_30),
        Release(29, "0.5.16-alpha", R.array.changelog_29),
        Release(28, "0.5.15-alpha", R.array.changelog_28),
        Release(27, "0.5.14-alpha", R.array.changelog_27),
        Release(26, "0.5.13-alpha", R.array.changelog_26),
        Release(25, "0.5.12-alpha", R.array.changelog_25),
        Release(24, "0.5.11-alpha", R.array.changelog_24),
        Release(23, "0.5.10-alpha", R.array.changelog_23),
        Release(22, "0.5.09-alpha", R.array.changelog_22),
        Release(21, "0.5.08-alpha", R.array.changelog_21),
        Release(20, "0.5.07-alpha", R.array.changelog_20),
        Release(19, "0.5.06-alpha", R.array.changelog_19),
        Release(18, "0.5.05-alpha", R.array.changelog_18),
        Release(17, "0.5.04-alpha", R.array.changelog_17),
        Release(16, "0.5.03-alpha", R.array.changelog_16),
        Release(15, "0.5.02-alpha", R.array.changelog_15),
        Release(14, "0.5.01-alpha", R.array.changelog_14),
        Release(13, "0.5.00-alpha", R.array.changelog_13),
        Release(12, "0.4.00-alpha", R.array.changelog_12),
        Release(11, "0.3.02-alpha", R.array.changelog_11),
        Release(9, "0.3.00-alpha", R.array.changelog_9),
        Release(8, "0.2.00-alpha", R.array.changelog_8),
        Release(7, "0.1.10-alpha", R.array.changelog_7),
        Release(6, "0.1.0-alpha", R.array.changelog_6),
    )

    /** The release that matches this build, if it has notes. */
    val current: Release? get() = releases.firstOrNull { it.versionCode == BuildConfig.VERSION_CODE }
}
