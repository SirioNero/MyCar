package io.github.sirionero.mycar.car

/**
 * The car keyboard's letters for myCar's languages ([CarKeyboard]): the letter rows of each language's
 * own computer keyboard, and its accented letters on a page of their own behind one key, so that no
 * row has more than 12 keys and every key stays at least 44 dp wide on a 800x480 screen. Greek and Russian
 * also have QWERTY's Latin letters behind one more key. Chinese types Latin letters (QWERTY), with no
 * characters to pick from. No Android: tried on the JVM (KeyboardLayoutsTest).
 */
enum class KeyboardLayout(val id: String, letterRows: List<String>, accentRows: List<String> = emptyList()) {
    /** English, and Chinese with Latin letters. */
    QWERTY("qwerty", listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")),

    /** German: ü, ö, ä and ß where a German keyboard has them. */
    QWERTZ("qwertz", listOf("qwertzuiopü", "asdfghjklöä", "yxcvbnmß")),

    /** French. */
    AZERTY("azerty", listOf("azertyuiop", "qsdfghjklm", "wxcvbn"), listOf("éèêëàâ", "çùûüîï", "ôœæÿ")),

    ITALIAN("it", listOf("qwertyuiop", "asdfghjkl", "zxcvbnm"), listOf("àèéìòù", "îíóú", "")),

    /** Spanish: ñ where a Spanish keyboard has it. */
    SPANISH("es", listOf("qwertyuiop", "asdfghjklñ", "zxcvbnm"), listOf("áéíóú", "ü¿¡", "")),

    /** Portuguese (Brazil's ABNT2): ç where it has it. */
    PORTUGUESE("pt", listOf("qwertyuiop", "asdfghjklç", "zxcvbnm"), listOf("áàâã", "éêíóôõ", "úü")),

    /** Greek, its accented vowels on their page. */
    GREEK("el", listOf("ςερτυθιοπ", "ασδφγηξκλ", "ζχψωβνμ"), listOf("άέήίό", "ύώϊϋ", "ΐΰ")),

    /** Russian, ЙЦУКЕН. */
    RUSSIAN("ru", listOf("йцукенгшщзхъ", "фывапролджэ", "ячсмитьбюё"));

    /** Three rows of letters, one key each. */
    val letters: List<List<String>> = letterRows.map(::keys)

    /** The accented letters' page, three rows (some may be empty), or none. */
    val accents: List<List<String>> = accentRows.map(::keys)

    val hasAccents: Boolean get() = accents.any { it.isNotEmpty() }

    /**
     * Whether its letters are Latin ones. Greek and Russian aren't: their keyboard has a page of Latin
     * letters (QWERTY's) behind one more key, for addresses, e-mail and passwords.
     */
    val latin: Boolean = letters.flatten().all { Character.UnicodeScript.of(it.codePointAt(0)) == Character.UnicodeScript.LATIN }

    /** The keys beside ?123 that change page: to the accents, where it has them, and to Latin letters, where it isn't Latin. */
    val pageKeys: Int get() = (if (hasAccents) 1 else 0) + (if (latin) 0 else 1)

    /**
     * The free room in the accents' row [row], in keys: those of the letters' row above it less its own, so
     * that its keys (and Shift and Backspace, on the last one) are as wide as on the letters' page.
     */
    fun accentsPad(row: Int): Int =
        ((letters.getOrNull(row)?.size ?: 0) - (accents.getOrNull(row)?.size ?: 0)).coerceAtLeast(0)

    /** What the key to the accents' page shows: its first two letters. */
    val accentsLabel: String get() = accents.flatten().take(2).joinToString("")

    /** Its name in the "Keyboard" choice: the language's own name, and the layout's where it has one. Not translated. */
    val shownName: String
        get() = when (this) {
            QWERTY -> "English · QWERTY"
            QWERTZ -> "Deutsch · QWERTZ"
            AZERTY -> "Français · AZERTY"
            ITALIAN -> "Italiano"
            SPANISH -> "Español"
            PORTUGUESE -> "Português"
            GREEK -> "Ελληνικά"
            RUSSIAN -> "Русский · ЙЦУКЕН"
        }

    /** What the key back to the letters shows, from the symbols or the accents: the alphabet's first three. */
    val lettersLabel: String
        get() = when (this) {
            GREEK -> "αβγ"
            RUSSIAN -> "абв"
            else -> "abc"
        }

    companion object {
        /** The layout of myCar's language [code] ("de", "zh-CN"...): QWERTY for English, Chinese and any other. */
        fun forLanguage(code: String): KeyboardLayout = when (code.substringBefore('-').substringBefore('_').lowercase()) {
            "de" -> QWERTZ
            "fr" -> AZERTY
            "it" -> ITALIAN
            "es" -> SPANISH
            "pt" -> PORTUGUESE
            "el" -> GREEK
            "ru" -> RUSSIAN
            else -> QWERTY
        }

        /** The setting's value: a layout's id, or anything else (AUTO) for myCar's language. */
        const val AUTO = "auto"

        /** How wide a key that changes page is, beside ?123 (to the accents, to Latin letters), in keys. */
        const val PAGE_KEY_WEIGHT = 1.2f

        /**
         * The space bar's width on the bottom row, in keys: narrower by the [pageKeys] beside ?123, so the
         * keys around keep their size, but never under 1.6 keys (Greek, with two of them and the key that
         * hides the keyboard).
         */
        fun spaceWeight(dismiss: Boolean, pageKeys: Int): Float =
            ((if (dismiss) 3.2f else 4f) - pageKeys * PAGE_KEY_WEIGHT).coerceAtLeast(1.6f)

        fun of(id: String?, languageCode: String): KeyboardLayout =
            entries.firstOrNull { it.id == id } ?: forLanguage(languageCode)

        /**
         * A key's letter with Shift: its capital, unless that isn't one letter (ß gives "SS": it stays
         * ß, as on a German keyboard without Caps Lock).
         */
        fun shifted(key: String): String {
            val up = key.uppercase()
            return if (up.codePointCount(0, up.length) == key.codePointCount(0, key.length)) up else key
        }
    }
}

/** A row's keys, one letter each. Outside the class: its entries are made before its companion object. */
private fun keys(row: String): List<String> {
    val out = ArrayList<String>()
    var i = 0
    while (i < row.length) {
        val next = row.offsetByCodePoints(i, 1)
        out += row.substring(i, next)
        i = next
    }
    return out
}
