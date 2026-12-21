package com.cosbeats.music.data.lyrics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LyricsRepositoryConfidenceTest {

    @Test
    fun `confidence follows what each provider can prove`() {
        assertEquals(LyricsConfidence.VERIFIED, LyricsRepository.confidenceOf(LyricsSource.LRCLIB))
        assertEquals(LyricsConfidence.VERIFIED, LyricsRepository.confidenceOf(LyricsSource.UNISON))
        assertEquals(LyricsConfidence.VIDEO, LyricsRepository.confidenceOf(LyricsSource.SIMP_MUSIC))
        assertEquals(LyricsConfidence.VIDEO, LyricsRepository.confidenceOf(LyricsSource.YOUTUBE_MUSIC))
    }

    @Test
    fun `a verified line beats a video-bound word-timed answer`() {
        val unverifiedWord = LyricsRepository.Result(
            source = LyricsSource.SIMP_MUSIC,
            lines = listOf(
                LyricLine(
                    timeMs = 0,
                    text = "wrong words",
                    words = listOf(LyricWord(0, 100, "wrong")),
                ),
            ),
            confidence = LyricsConfidence.VIDEO,
        )
        val verifiedLine = LyricsRepository.Result(
            source = LyricsSource.LRCLIB,
            lines = listOf(LyricLine(timeMs = 1_000, text = "right words")),
            confidence = LyricsConfidence.VERIFIED,
        )

        assertTrue(
            LyricsRepository.rank(verifiedLine, prioritizeSyllableSync = false) >
                LyricsRepository.rank(unverifiedWord, prioritizeSyllableSync = false),
        )
    }
}
