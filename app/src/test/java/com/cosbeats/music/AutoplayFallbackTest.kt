package com.cosbeats.music

import com.cosbeats.music.data.model.Song
import com.cosbeats.music.playback.autoplayQueueNeedsRefresh
import com.cosbeats.music.playback.loadAutoplayTracksWith
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoplayFallbackTest {
    @Test
    fun `enabled autoplay refreshes when current track has no queue after it`() {
        assertTrue(
            autoplayQueueNeedsRefresh(
                enabled = true,
                repeatAll = false,
                currentIndex = 2,
                itemCount = 3,
                loadInProgress = false,
            ),
        )
    }

    @Test
    fun `an existing queue or active load does not start a duplicate refresh`() {
        assertFalse(autoplayQueueNeedsRefresh(true, false, 1, 3, false))
        assertFalse(autoplayQueueNeedsRefresh(true, false, 2, 3, true))
    }

    @Test
    fun `disabled autoplay repeat all and a missing current track do not refresh`() {
        assertFalse(autoplayQueueNeedsRefresh(false, false, 0, 1, false))
        assertFalse(autoplayQueueNeedsRefresh(true, true, 0, 1, false))
        assertFalse(autoplayQueueNeedsRefresh(true, false, -1, 0, false))
    }

    @Test
    fun `direct YTM radio metadata wins and search fills in when radio is empty`() = runBlocking {
        val seed = song(videoId = "seed123", title = "Houdini", artist = "Dua Lipa")
        val radioTrack = song(
            videoId = "-5GI38vWew8",
            title = "Taste",
            artist = "Sabrina Carpenter",
            albumName = "Short n' Sweet",
        )
        var searchCalls = 0
        val primary = loadAutoplayTracksWith(
            existing = listOf(seed),
            seedSong = seed,
            limit = 25,
            seedResolver = { it.videoId },
            radioFetcher = { _, _ -> Result.success(listOf(seed, radioTrack)) },
            searchFallback = {
                searchCalls++
                listOf(song(videoId = "search1", title = "Fallback", artist = "Fallback Artist"))
            },
        ).getOrThrow()

        assertEquals(0, searchCalls)
        assertEquals(listOf("-5GI38vWew8"), primary.map { it.videoId })
        assertEquals("Sabrina Carpenter", primary.single().artist)
        assertEquals("Short n' Sweet", primary.single().albumName)

        // A failed radio request still resolves a queue through search.
        val fallback = loadAutoplayTracksWith(
            existing = listOf(seed),
            seedSong = seed,
            limit = 25,
            seedResolver = { it.videoId },
            radioFetcher = { _, _ -> Result.failure(IllegalStateException("offline")) },
            searchFallback = {
                searchCalls++
                listOf(song(videoId = "search1", title = "Fallback", artist = "Fallback Artist"))
            },
        ).getOrThrow()

        assertEquals(1, searchCalls)
        assertEquals(listOf("search1"), fallback.map { it.videoId })
    }

    private fun song(
        videoId: String,
        title: String,
        artist: String,
        albumName: String? = null,
    ) = Song(
        videoId = videoId,
        title = title,
        artist = artist,
        thumbnailUrl = null,
        albumName = albumName,
        fromAutoplay = false,
    )
}
