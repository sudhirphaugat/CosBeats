package com.cosbeats.music

import com.cosbeats.music.playback.AudioCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** The cache must not append bytes from two different renditions under one key. */
class AudioCacheStreamIdentityTest {

    @Test
    fun `expiring signature parameters do not change the stream identity`() {
        val a = "https://rr1.googlevideo.com/videoplayback?itag=251&mime=audio%2Fwebm&expire=1&sig=abc"
        val b = "https://rr1.googlevideo.com/videoplayback?itag=251&mime=audio%2Fwebm&expire=2&sig=def"
        assertEquals(AudioCache.streamIdentity(a), AudioCache.streamIdentity(b))
    }

    @Test
    fun `rotating CDN hosts do not change the stream identity`() {
        val a = "https://rr1---sn-a.googlevideo.com/videoplayback?itag=251&mime=audio%2Fwebm&clen=100"
        val b = "https://rr2---sn-b.googlevideo.com/videoplayback?itag=251&mime=audio%2Fwebm&clen=100"
        assertEquals(AudioCache.streamIdentity(a), AudioCache.streamIdentity(b))
    }

    @Test
    fun `different YouTube renditions are different streams`() {
        val opus = "https://rr1.googlevideo.com/videoplayback?itag=251&mime=audio%2Fwebm"
        val aac = "https://rr1.googlevideo.com/videoplayback?itag=140&mime=audio%2Fmp4"
        assertNotEquals(AudioCache.streamIdentity(opus), AudioCache.streamIdentity(aac))
    }

    @Test
    fun `different catalogue files are different streams`() {
        val one = "https://aac.saavncdn.com/063/one.mp4?token=old"
        val two = "https://aac.saavncdn.com/063/two.mp4?token=new"
        assertNotEquals(AudioCache.streamIdentity(one), AudioCache.streamIdentity(two))
    }

    @Test
    fun `re-signed catalogue URLs are the same stream`() {
        val one = "https://aac.saavncdn.com/063/one.mp4?Expires=1&Signature=old"
        val two = "https://aac.saavncdn.com/063/one.mp4?Expires=2&Signature=new"
        assertEquals(AudioCache.streamIdentity(one), AudioCache.streamIdentity(two))
    }

    @Test
    fun `a malformed URL does not throw`() {
        assertEquals("not a url", AudioCache.streamIdentity("not a url"))
    }
}
