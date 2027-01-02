package com.cosbeats.music

import com.cosbeats.music.ui.screens.LISTEN_NOW_VIDEO_MAX_ASPECT
import com.cosbeats.music.ui.screens.LISTEN_NOW_VIDEO_MIN_ASPECT
import com.cosbeats.music.ui.screens.listenNowCardAspect
import com.cosbeats.music.ui.screens.listenNowVideoVisible
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListenNowVideoTest {

    @Test
    fun `only the current track with a showable video becomes a video card`() {
        assertTrue(listenNowVideoVisible(isCurrent = true, songIsVideo = true, showsPicture = true))
        assertFalse(listenNowVideoVisible(isCurrent = false, songIsVideo = true, showsPicture = true))
        assertFalse(listenNowVideoVisible(isCurrent = true, songIsVideo = false, showsPicture = true))
        assertFalse(listenNowVideoVisible(isCurrent = true, songIsVideo = true, showsPicture = false))
        assertFalse(listenNowVideoVisible(isCurrent = false, songIsVideo = false, showsPicture = false))
    }

    @Test
    fun `audio tracks and non-video cards stay square`() {
        assertEquals(1f, listenNowCardAspect(videoVisible = false, squareVideo = false, videoAspect = 16f / 9f))
        assertEquals(1f, listenNowCardAspect(videoVisible = false, squareVideo = false, videoAspect = 4f / 3f))
    }

    @Test
    fun `a video card takes the picture's aspect within the full player's bounds`() {
        assertEquals(16f / 9f, listenNowCardAspect(true, false, 16f / 9f))
        assertEquals(LISTEN_NOW_VIDEO_MIN_ASPECT, listenNowCardAspect(true, false, 0.6f))
        assertEquals(LISTEN_NOW_VIDEO_MAX_ASPECT, listenNowCardAspect(true, false, 3.2f))
    }

    @Test
    fun `the square video setting keeps the card square`() {
        assertEquals(1f, listenNowCardAspect(videoVisible = true, squareVideo = true, videoAspect = 16f / 9f))
    }

    @Test
    fun `an invalid aspect falls back to widescreen`() {
        assertEquals(16f / 9f, listenNowCardAspect(true, false, Float.NaN))
        assertEquals(16f / 9f, listenNowCardAspect(true, false, 0f))
        assertEquals(16f / 9f, listenNowCardAspect(true, false, -2f))
        assertEquals(16f / 9f, listenNowCardAspect(true, false, Float.POSITIVE_INFINITY))
    }
}
