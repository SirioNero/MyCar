package io.github.sirionero.mycar

/**
 * Fewer colours for the icon myCar hands the car, so that its PNGs keep to
 * [DiscoveryRequest.ICONS_MAX_BYTES]: a PNG of a photo-like picture is large because nearly every
 * pixel has a colour of its own, and with fewer levels of red, green and blue it packs far smaller
 * at the same size in pixels. See [PhoneIcons].
 */
internal object IconDepth {

    /** The bits a colour tried in turn, finest first: 8 is the picture as it is. */
    val STEPS = listOf(8, 6, 5, 4, 3, 2)

    /**
     * [pixels] (ARGB) with red, green and blue each moved to the nearest of the levels [bits] bits
     * give, spread over 0..255 so that black stays black and white stays white. The nearest, not the
     * one below: the grain of a flat area then stays inside one level instead of speckling across two.
     * The transparency is left as it is: the icon's edge is smooth because of it.
     */
    fun reduce(pixels: IntArray, bits: Int): IntArray {
        if (bits >= 8) return pixels
        val top = (1 shl bits.coerceAtLeast(1)) - 1
        fun level(value: Int) = (value * top + 127) / 255 * 255 / top
        return IntArray(pixels.size) { i ->
            val p = pixels[i]
            (p and 0xFF000000.toInt()) or
                (level((p shr 16) and 0xFF) shl 16) or
                (level((p shr 8) and 0xFF) shl 8) or
                level(p and 0xFF)
        }
    }

    /**
     * The PNGs [encode] makes at the first of [STEPS] where they weigh no more than [maxBytes]
     * together, with that step; at the coarsest when they never do.
     */
    fun fit(maxBytes: Int, encode: (bits: Int) -> List<ByteArray>): Pair<Int, List<ByteArray>> {
        var made = STEPS.first() to encode(STEPS.first())
        for (bits in STEPS.drop(1)) {
            if (made.second.sumOf { it.size } <= maxBytes) break
            made = bits to encode(bits)
        }
        return made
    }
}
