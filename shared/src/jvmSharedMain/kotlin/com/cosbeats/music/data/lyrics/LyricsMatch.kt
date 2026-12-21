package com.cosbeats.music.data.lyrics

import com.cosbeats.music.data.model.Song
import com.cosbeats.music.data.sources.TrackMatcher
import kotlin.math.abs

/**
 * The stricter recording check lyric catalogues need before their result is
 * allowed to replace the playing track's lyrics.
 *
 * Lyric search endpoints rank by text, and a common title is exactly where
 * that ranking is least trustworthy: "Daddy Cool" by Boney M. and the KING
 * version by Sachin-Jigar share a title, a near-identical length and even a
 * credit, but not their words. This reuses [TrackMatcher]'s title/version,
 * artist and duration rules so a candidate has to describe the same recording,
 * not merely the same name. A null answer is the safe one; the lookup moves on
 * to the next source rather than showing another song's words.
 */
internal object LyricsMatch {

    fun score(
        title: String,
        artist: String,
        durationMs: Long,
        album: String?,
        candidateTitle: String?,
        candidateArtist: String?,
        candidateDurationMs: Long?,
        candidateAlbum: String? = null,
    ): Int? {
        if (candidateTitle.isNullOrBlank() || candidateArtist.isNullOrBlank()) return null
        val targetSeconds = durationMs.takeIf { it > 0 }?.let { (it / 1000).toInt() }
        val candidateSeconds = candidateDurationMs?.takeIf { it > 0 }?.let { (it / 1000).toInt() }
        val normalizedArtist = candidateArtist.replace('、', ',').replace('，', ',')
        // A shared secondary credit is not enough when a title is common: the
        // KING version credits Boney M. as the original act, so Boney M's own
        // recording shares a credit with it. Require the primary credit unless
        // the title/version and runtime are exact enough to stand on their own.
        val primary = TrackMatcher.primaryArtist(artist)
        if (primary.isNotBlank() && !TrackMatcher.sharesArtist(primary, normalizedArtist)) {
            val wanted = TrackMatcher.parseTitle(title, artist)
            val got = TrackMatcher.parseTitle(candidateTitle, normalizedArtist)
            val sameTitle = wanted.core == got.core && wanted.versions == got.versions
            val sameDuration = targetSeconds != null && candidateSeconds != null &&
                abs(targetSeconds - candidateSeconds) <= 2
            if (!sameTitle || !sameDuration) return null
        }
        val target = TrackMatcher.Target(
            title = title,
            artist = artist,
            durationSec = targetSeconds,
            album = album,
        )
        val candidate = Song(
            videoId = "",
            title = candidateTitle,
            artist = normalizedArtist,
            thumbnailUrl = null,
            durationText = candidateSeconds?.let(::durationText),
            albumName = candidateAlbum,
        )
        return TrackMatcher.score(candidate, target)
    }

    private fun durationText(seconds: Int): String =
        "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}
