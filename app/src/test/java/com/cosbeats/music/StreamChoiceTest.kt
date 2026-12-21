package com.cosbeats.music

import com.cosbeats.music.data.sources.SourceStream
import com.cosbeats.music.data.sources.StreamFormat
import com.cosbeats.music.playback.StreamChoice
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/**
 * The promise [StreamChoice] makes: a track being served from one copy keeps
 * being served from that copy.
 *
 * Every live entry stands behind a half-filled cache entry on disk, and the
 * cost of breaking one is not a wrong bitrate but a corrupt file — the middle
 * of an MP4 appended to a WebM. So the tests here are about what happens under
 * pressure, which is where that promise was breakable.
 */
class StreamChoiceTest {

    private fun stream(host: String) = SourceStream(
        url = "https://$host/track.mp4",
        format = StreamFormat(codec = "mp4", kbps = 320),
    )

    @Before
    @After
    fun reset() {
        StreamChoice.resetForTest()
    }

    @Test
    fun `a remembered choice is handed back`() {
        StreamChoice.remember("track-1", stream("aac.saavncdn.com"), substituted = true)
        assertEquals("https://aac.saavncdn.com/track.mp4", StreamChoice.of("track-1")?.url)
    }

    @Test
    fun `a track nothing has chosen for is free to resolve`() {
        assertNull(StreamChoice.of("track-2"))
    }

    /** Only the substituted ones, so the recovery path can tell them apart. */
    @Test
    fun `remembers whether the copy came from a substitute`() {
        StreamChoice.remember("track-3", stream("aac.saavncdn.com"), substituted = true)
        StreamChoice.remember("track-4", stream("googlevideo.com"), substituted = false)
        assertEquals(true, StreamChoice.isSubstitute("track-3"))
        assertEquals(false, StreamChoice.isSubstitute("track-4"))
    }

    /**
     * The eviction that mattered. Overflow used to `clear()` the whole map,
     * which releases every track being served — including ones with bytes
     * half-written under a key only their own stream may finish.
     *
     * Read-ahead made this reachable: it pins the next track and caches its
     * bytes before the listener gets there, so a pin now has to survive other
     * tracks being remembered in between. The most recent entries must still be
     * honoured after the map has been pushed well past its limit.
     */
    @Test
    fun `overflow drops the oldest choice rather than all of them`() {
        repeat(40) { StreamChoice.remember("track-$it", stream("host-$it.example"), substituted = true) }

        // The newest write is always honoured under either policy: it is the
        // track being read right now.
        assertNotNull(StreamChoice.of("track-39"))
        assertEquals("https://host-39.example/track.mp4", StreamChoice.of("track-39")?.url)

        // This is the assertion that separates evicting-the-oldest from
        // emptying the map. `track-20` is one of the twenty most recent writes,
        // so any bounded map worth the name still holds it — but a `clear()` on
        // overflow throws it out along with everything else, and the cache entry
        // it was standing behind becomes free for another source to finish.
        assertNotNull(
            "a recent choice was evicted, so overflow is still emptying the map wholesale",
            StreamChoice.of("track-20"),
        )
        assertEquals("https://host-20.example/track.mp4", StreamChoice.of("track-20")?.url)
    }

    /** Releasing a track lets the next resolve decide afresh. */
    @Test
    fun `forgetting a choice reopens the question`() {
        StreamChoice.remember("track-5", stream("aac.saavncdn.com"), substituted = true)
        StreamChoice.forget("track-5")
        assertNull(StreamChoice.of("track-5"))
    }

    /**
     * The failure this guards: a URL minted by read-ahead before a track is
     * reused by the continuation fetch after its signature has died, which
     * surfaces as an EOF at the end of the cached head. The generic fifteen
     * minute TTL is not the source's expiry; [SourceStream.expiresAtMs] is.
     */
    @Test
    fun `a choice past the source's expiry is not reused`() {
        val expired = stream("aac.saavncdn.com")
            .copy(expiresAtMs = System.currentTimeMillis() - 1_000)
        StreamChoice.remember("track-6", expired, substituted = true)
        assertNull(StreamChoice.of("track-6"))
    }

    /** Nor one about to die while the request is in flight. */
    @Test
    fun `a choice inside the expiry margin is not reused`() {
        val nearly = stream("aac.saavncdn.com")
            .copy(expiresAtMs = System.currentTimeMillis() + 10_000)
        StreamChoice.remember("track-7", nearly, substituted = true)
        assertNull(StreamChoice.of("track-7"))
    }

    /** A comfortably live URL is still handed back. */
    @Test
    fun `a choice inside its lifetime is reused`() {
        val live = stream("aac.saavncdn.com")
            .copy(expiresAtMs = System.currentTimeMillis() + 10 * 60_000)
        StreamChoice.remember("track-8", live, substituted = true)
        assertNotNull(StreamChoice.of("track-8"))
    }

    @Test
    fun `live playing pin survives past the generic fifteen-minute TTL`() {
        var elapsed = 1_000L
        StreamChoice.elapsedMsProvider = { elapsed }
        StreamChoice.remember("track-live", stream("aac.saavncdn.com"), substituted = true)
        StreamChoice.remember("track-idle", stream("aac.saavncdn.com"), substituted = true)
        StreamChoice.noteLiveMediaIds(setOf("track-live"))

        // Advance 20 minutes (> TTL_MS = 15m).
        elapsed += 20 * 60_000L

        assertNotNull(StreamChoice.of("track-live"))
        assertNull(StreamChoice.of("track-idle"))
    }

    @Test
    fun `overflow eviction preserves live media ids`() {
        var elapsed = 1_000L
        StreamChoice.elapsedMsProvider = { elapsed }
        StreamChoice.remember("track-pinned-live", stream("pinned.example"), substituted = true)
        StreamChoice.noteLiveMediaIds(setOf("track-pinned-live"))

        repeat(45) { idx ->
            elapsed += 10L
            StreamChoice.remember("track-$idx", stream("host-$idx.example"), substituted = true)
        }

        assertEquals("https://pinned.example/track.mp4", StreamChoice.of("track-pinned-live")?.url)
    }

    @Test
    fun `rememberIfAbsent does not overwrite an existing valid pin`() {
        val first = stream("first.saavncdn.com")
        val second = stream("second.saavncdn.com")
        StreamChoice.remember("track-race", first, substituted = true)

        val (winner, inserted) = StreamChoice.rememberIfAbsent("track-race", second, substituted = true)

        assertEquals(false, inserted)
        assertEquals(first.url, winner.url)
        assertEquals(first.url, StreamChoice.of("track-race")?.url)
    }
}
