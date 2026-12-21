package com.cosbeats.music

import com.cosbeats.music.playback.WrongTrackVotes
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class WrongTrackVotesTest {

    @Before
    fun clearVotes() {
        WrongTrackVotes.clearAll()
    }

    @Test
    fun `votes accumulate and pin on the second report`() {
        assertEquals(0, WrongTrackVotes.count("video-1"))
        assertEquals(1, WrongTrackVotes.vote("video-1"))
        assertEquals(2, WrongTrackVotes.vote("video-1"))
        assertEquals(2, WrongTrackVotes.count("video-1"))
        assertEquals(2, WrongTrackVotes.PIN_THRESHOLD)
    }

    @Test
    fun `tracks are counted separately`() {
        WrongTrackVotes.vote("video-1")
        WrongTrackVotes.vote("video-2")
        WrongTrackVotes.vote("video-2")
        assertEquals(1, WrongTrackVotes.count("video-1"))
        assertEquals(2, WrongTrackVotes.count("video-2"))
    }

    @Test
    fun `clearing one track leaves the others`() {
        WrongTrackVotes.vote("video-1")
        WrongTrackVotes.vote("video-2")
        WrongTrackVotes.clear("video-1")
        assertEquals(0, WrongTrackVotes.count("video-1"))
        assertEquals(1, WrongTrackVotes.count("video-2"))
    }

    @Test
    fun `blank ids are ignored`() {
        assertEquals(0, WrongTrackVotes.vote(""))
        assertEquals(0, WrongTrackVotes.vote("   "))
    }
}
