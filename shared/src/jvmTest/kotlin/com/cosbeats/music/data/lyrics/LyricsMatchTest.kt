package com.cosbeats.music.data.lyrics

import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class LyricsMatchTest {

    private val title = "Daddy Cool - KING Version (From “KING”)"
    private val artist = "Sachin-Jigar, Boney M., Arijit Singh, Shilpa Rao"

    @Test
    fun `the KING version matches its own catalogue row`() {
        assertNotNull(
            LyricsMatch.score(
                title = title,
                artist = artist,
                durationMs = 200_000,
                album = "KING",
                candidateTitle = "Daddy Cool - KING Version",
                candidateArtist = "Sachin-Jigar、Boney M.、Arijit Singh、Shilpa Rao、Kumaar",
                candidateDurationMs = 200_000,
                candidateAlbum = "Daddy Cool - KING Version (From \"KING\")",
            ),
        )
    }

    @Test
    fun `the cleaned title used by LRCLIB still matches the full catalogue title`() {
        assertNotNull(
            LyricsMatch.score(
                title = "Daddy Cool - KING Version",
                artist = artist,
                durationMs = 200_000,
                album = null,
                candidateTitle = "Daddy Cool - KING Version (From “KING”)",
                candidateArtist = "Sachin-Jigar, Boney M., Arijit Singh & Shilpa Rao",
                candidateDurationMs = 200_000,
                candidateAlbum = "Daddy Cool - KING Version (From \"KING\")",
            ),
        )
    }

    @Test
    fun `Boney M's original is not accepted for the KING version`() {
        assertNull(
            LyricsMatch.score(
                title = title,
                artist = artist,
                durationMs = 200_000,
                album = "KING",
                candidateTitle = "Daddy Cool",
                candidateArtist = "boney m.",
                candidateDurationMs = 207_000,
                candidateAlbum = "Original Album Classics",
            ),
        )
    }

    @Test
    fun `Boney M is still rejected when the target title has no version word`() {
        assertNull(
            LyricsMatch.score(
                title = "Daddy Cool",
                artist = artist,
                durationMs = 201_000,
                album = "KING",
                candidateTitle = "Daddy Cool",
                candidateArtist = "boney m.",
                candidateDurationMs = 207_000,
                candidateAlbum = "Original Album Classics",
            ),
        )
    }

    @Test
    fun `a different take of the same title is not accepted`() {
        assertNull(
            LyricsMatch.score(
                title = title,
                artist = artist,
                durationMs = 200_000,
                album = "KING",
                candidateTitle = "Daddy Cool (Live)",
                candidateArtist = "Sachin-Jigar",
                candidateDurationMs = 200_000,
            ),
        )
    }
}
