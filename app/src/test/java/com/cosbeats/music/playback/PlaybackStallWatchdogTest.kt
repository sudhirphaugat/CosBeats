package com.cosbeats.music.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackStallWatchdogTest {

    /** A 15 s threshold, matching `PlaybackService.STALL_TIMEOUT_MS`, with one mutable player state. */
    private class Harness(thresholdMs: Long = 15_000L) {
        val watchdog = PlaybackStallWatchdog(thresholdMs)
        var token: Any = Any()
        var mediaId: String? = "song"
        var mediaIndex: Int? = 1
        var buffering = true
        var playWhenReady = true
        var suppressed = false
        var excluded = false
        var position = 0L
        var buffered = 0L

        fun tickAt(nowMs: Long): String? = watchdog.tick(
            nowMs = nowMs,
            playerToken = token,
            mediaId = mediaId,
            mediaIndex = mediaIndex,
            buffering = buffering,
            playWhenReady = playWhenReady,
            suppressed = suppressed,
            excluded = excluded,
            positionMs = position,
            bufferedMs = buffered,
        )
    }

    @Test
    fun `stuck buffering fires after the threshold, not before`() {
        val h = Harness()
        assertNull(h.tickAt(0))
        assertNull(h.tickAt(14_999))
        assertEquals("song", h.tickAt(15_000))
    }

    @Test
    fun `fires once per window and only after another full threshold`() {
        val h = Harness()
        assertNull(h.tickAt(0))
        assertEquals("song", h.tickAt(15_000))
        assertNull(h.tickAt(29_999))
        assertEquals("song", h.tickAt(30_000))
    }

    @Test
    fun `paused player never trips and starts fresh when play resumes`() {
        val h = Harness()
        h.playWhenReady = false
        assertNull(h.tickAt(0))
        assertNull(h.tickAt(120_000))

        h.playWhenReady = true
        assertNull(h.tickAt(120_000))
        assertNull(h.tickAt(134_000))
        assertEquals("song", h.tickAt(135_000))
    }

    @Test
    fun `audio focus suppression never trips and starts fresh when it ends`() {
        val h = Harness()
        h.suppressed = true
        assertNull(h.tickAt(0))
        assertNull(h.tickAt(60_000))

        h.suppressed = false
        assertNull(h.tickAt(60_000))
        assertNull(h.tickAt(74_000))
        assertEquals("song", h.tickAt(75_000))
    }

    @Test
    fun `excluded states never trip and start fresh when the exclusion ends`() {
        val h = Harness()
        h.excluded = true
        assertNull(h.tickAt(0))
        assertNull(h.tickAt(90_000))

        h.excluded = false
        assertNull(h.tickAt(90_000))
        assertNull(h.tickAt(104_000))
        assertEquals("song", h.tickAt(105_000))
    }

    @Test
    fun `buffered progress keeps a slow download alive`() {
        val h = Harness()
        assertNull(h.tickAt(0))
        for (step in 1..12) {
            h.buffered = step * 1_000L
            assertNull(h.tickAt(step * 5_000L))
        }
        // The download stops here; the window starts at the last progress tick.
        assertNull(h.tickAt(74_999))
        assertEquals("song", h.tickAt(75_000))
    }

    @Test
    fun `position progress resets the window`() {
        val h = Harness()
        assertNull(h.tickAt(0))
        h.position = 4_000L
        assertNull(h.tickAt(10_000))
        assertNull(h.tickAt(24_999))
        assertEquals("song", h.tickAt(25_000))
    }

    @Test
    fun `leaving buffer resets the window`() {
        val h = Harness()
        assertNull(h.tickAt(0))
        h.buffering = false
        assertNull(h.tickAt(14_000))
        assertNull(h.tickAt(14_500))
        h.buffering = true
        assertNull(h.tickAt(14_500))
        assertNull(h.tickAt(29_000))
        assertEquals("song", h.tickAt(29_500))
    }

    @Test
    fun `a new media item resets the window and reports its own id`() {
        val h = Harness()
        assertNull(h.tickAt(0))
        assertNull(h.tickAt(10_000))
        h.mediaId = "next"
        h.mediaIndex = 2
        h.buffered = 1_000L
        assertNull(h.tickAt(11_000))
        assertNull(h.tickAt(25_999))
        assertEquals("next", h.tickAt(26_000))
    }

    @Test
    fun `a player swap resets the window`() {
        val h = Harness()
        assertNull(h.tickAt(0))
        assertNull(h.tickAt(14_000))
        h.token = Any()
        assertNull(h.tickAt(15_000))
        assertNull(h.tickAt(29_000))
        assertEquals("song", h.tickAt(30_000))
    }

    @Test
    fun `null media id never fires`() {
        val h = Harness()
        h.mediaId = null
        assertNull(h.tickAt(0))
        assertNull(h.tickAt(60_000))
    }

    @Test
    fun `explicit reset starts the window over even with no position change`() {
        val h = Harness()
        assertNull(h.tickAt(0))
        assertNull(h.tickAt(14_000))
        h.watchdog.reset()
        assertNull(h.tickAt(15_000))
        assertNull(h.tickAt(29_000))
        assertEquals("song", h.tickAt(30_000))
    }
}
