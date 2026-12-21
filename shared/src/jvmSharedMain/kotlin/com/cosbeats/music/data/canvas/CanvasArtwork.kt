package com.cosbeats.music.data.canvas

import java.text.Normalizer
import java.util.Locale

/**
 * Strips a trailing `, <album>` suffix from [artist] when that trailing segment
 * matches [album], repairing flattened queue metadata (e.g. `"Sabrina Carpenter, Short n' Sweet"`).
 * Genuine co-artist collaborations whose last credit differs from [album] remain untouched.
 */
fun stripTrailingAlbumSuffix(artist: String, album: String?): String {
    val rawArtist = artist.trim()
    val rawAlbum = album?.trim().orEmpty()
    if (rawArtist.isEmpty() || rawAlbum.isEmpty()) return rawArtist
    val commaIdx = rawArtist.lastIndexOf(',')
    if (commaIdx <= 0) return rawArtist
    val head = rawArtist.substring(0, commaIdx).trim()
    val tail = rawArtist.substring(commaIdx + 1).trim()
    if (head.isEmpty() || tail.isEmpty()) return rawArtist
    val albumNorm = rawAlbum.normalizeForMatch()
    val tailNorm = tail.normalizeForMatch()
    if (albumNorm.isNotBlank() &&
        (tailNorm == albumNorm || stripAlbumEdition(tail) == stripAlbumEdition(rawAlbum))
    ) {
        return head
    }
    return rawArtist
}

private val EDITION_SUFFIX_REGEX = Regex(
    """\s*[\(\[]\s*(?:deluxe|expanded|complete|anniversary|special|super deluxe|platinum|collector'?s?|standard|bonus track|legacy|international|clean|explicit|single|ep)[^\)\]]*[\)\]]\s*$""",
    RegexOption.IGNORE_CASE,
)

private val TRAILING_SINGLE_DASH_REGEX = Regex(
    """\s*[-–—]\s*single\s*$""",
    RegexOption.IGNORE_CASE,
)

private fun stripAlbumEdition(album: String): String {
    var current = album.trim()
    while (true) {
        val noDashSingle = TRAILING_SINGLE_DASH_REGEX.replace(current, "").trim()
        val stripped = EDITION_SUFFIX_REGEX.replace(noDashSingle, "").trim()
        if (stripped == current || stripped.isBlank()) break
        current = stripped
    }
    return current.normalizeForMatch()
}

/**
 * Case, accents and punctuation all differ between YouTube Music, Apple and
 * Tidal for the same release — "Beyoncé - CRAZY IN LOVE (feat. JAY-Z)" against
 * "Beyonce Crazy in Love feat Jay Z". Fold all three away before comparing.
 */
fun String.normalizeForMatch(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD)
        .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        .lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9\\s]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
