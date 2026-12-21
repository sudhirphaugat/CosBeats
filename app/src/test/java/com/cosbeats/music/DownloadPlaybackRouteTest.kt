package com.cosbeats.music

import com.cosbeats.music.data.settings.AudioQuality
import com.cosbeats.music.playback.AudioCache
import com.cosbeats.music.playback.AudioCache.DownloadPlaybackRoute
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Downloaded songs are always YouTube standard quality. Low/Medium and
 * offline play them straight from disk; High Quality online still asks
 * JioSaavn first and uses the download only as the fallback.
 */
class DownloadPlaybackRouteTest {

    private fun route(
        quality: AudioQuality,
        offline: Boolean = false,
        jioEligible: Boolean = true,
        hasPinnedJio: Boolean = false,
        jioAlreadyAnswered: Boolean = false,
        directOriginal: Boolean = false,
    ) = AudioCache.chooseDownloadPlaybackRoute(
        quality = quality,
        offline = offline,
        jioEligible = jioEligible,
        hasPinnedJio = hasPinnedJio,
        jioAlreadyAnswered = jioAlreadyAnswered,
        directOriginal = directOriginal,
    )

    @Test
    fun `medium and low quality play the downloaded copy without resolving JioSaavn`() {
        assertEquals(DownloadPlaybackRoute.DOWNLOAD_DIRECT, route(AudioQuality.MEDIUM))
        assertEquals(DownloadPlaybackRoute.DOWNLOAD_DIRECT, route(AudioQuality.LOW))
    }

    @Test
    fun `offline plays the downloaded copy even on high quality`() {
        assertEquals(
            DownloadPlaybackRoute.DOWNLOAD_DIRECT,
            route(AudioQuality.HIGH, offline = true),
        )
    }

    @Test
    fun `high quality online asks JioSaavn first when nothing is pinned yet`() {
        assertEquals(
            DownloadPlaybackRoute.TRY_JIO_FIRST,
            route(AudioQuality.HIGH),
        )
    }

    @Test
    fun `high quality online respects a pinned JioSaavn choice`() {
        assertEquals(
            DownloadPlaybackRoute.JIO_PINNED,
            route(AudioQuality.HIGH, hasPinnedJio = true),
        )
    }

    @Test
    fun `medium quality ignores an old pinned JioSaavn choice`() {
        assertEquals(
            DownloadPlaybackRoute.DOWNLOAD_DIRECT,
            route(AudioQuality.MEDIUM, hasPinnedJio = true),
        )
    }

    @Test
    fun `high quality falls back to the downloaded copy once JioSaavn has answered`() {
        assertEquals(
            DownloadPlaybackRoute.DOWNLOAD_DIRECT,
            route(AudioQuality.HIGH, jioAlreadyAnswered = true),
        )
    }

    @Test
    fun `no eligible JioSaavn source and explicit YouTube reverts go to the download`() {
        assertEquals(
            DownloadPlaybackRoute.DOWNLOAD_DIRECT,
            route(AudioQuality.HIGH, jioEligible = false),
        )
        assertEquals(
            DownloadPlaybackRoute.DOWNLOAD_DIRECT,
            route(AudioQuality.HIGH, directOriginal = true),
        )
    }
}
