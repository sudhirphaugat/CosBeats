package com.cosbeats.music.data.sources

import java.util.Locale

/**
 * The quality tiers a configured source can name, and what they mean.
 *
 * Kept apart from any one source implementation so the resolver can sort every
 * source's rows on the same three rungs.
 */
internal object StreamTiers {

    /**
     * The three tiers every source speaks, whatever it calls them on the way
     * out: `LOSSLESS`, `FLAC 16-bit / 44.1kHz` and `hires-96` are one tier;
     * `320kbps` and `HIGH` are another.
     */
    const val LOSSLESS = "LOSSLESS"
    const val HIGH = "HIGH"
    const val LOW = "LOW"

    /** Worst to best, so a row's best available tier can be picked out by index. */
    val TIERS = listOf(LOW, HIGH, LOSSLESS)

    /** Below this, a capped connection is better served by the source's own small tier. */
    const val LOW_CEILING_KBPS = 128

    private val LOSSLESS_HINTS =
        listOf("LOSSLESS", "FLAC", "ALAC", "HI-RES", "HI_RES", "HIRES", "24-BIT", "16-BIT", "WAV")
    private val LOW_HINTS = listOf("LOW", "128", "96KBPS", "64")
    private val HIGH_HINTS = listOf("HIGH", "320", "MP3", "AAC", "M4A", "OPUS", "OGG")

    /**
     * Which tier a source's free-text quality label describes, or null when it
     * doesn't describe one.
     *
     * Order matters: `FLAC 16-bit / 44.1kHz` contains a bit depth *and* a
     * codec, and it is the codec that settles it.
     */
    fun qualityTier(label: String): String? {
        val text = label.uppercase(Locale.ROOT)
        return when {
            text.isBlank() -> null
            LOSSLESS_HINTS.any { it in text } -> LOSSLESS
            LOW_HINTS.any { it in text } -> LOW
            HIGH_HINTS.any { it in text } -> HIGH
            else -> null
        }
    }
}
