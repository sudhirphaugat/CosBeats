package com.cosbeats.music

import com.cosbeats.music.data.sources.epochMillisOrNull
import com.cosbeats.music.playback.spanIntact
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The two quiet assumptions behind the mid-song EOF report: that a cache span
 * really holds the bytes its index claims, and that a signed URL is used only
 * until the catalogue says it dies.
 */
class CacheIntegrityTest {

    @Test
    fun `a span file at least as long as its index is intact`() {
        assertTrue(spanIntact(spanLength = 65_536, fileLength = 65_536))
        assertTrue(spanIntact(spanLength = 65_536, fileLength = 65_536 + 4_096))
    }

    @Test
    fun `a short or missing span file is not intact`() {
        assertFalse(spanIntact(spanLength = 65_536, fileLength = 32_768))
        assertFalse(spanIntact(spanLength = 65_536, fileLength = null))
    }

    @Test
    fun `an unset span length is not evidence of corruption`() {
        assertTrue(spanIntact(spanLength = 0, fileLength = null))
        assertTrue(spanIntact(spanLength = -1, fileLength = null))
    }

    @Test
    fun `expiry is normalised from seconds and milliseconds`() {
        assertEquals(1_788_633_325_000, epochMillisOrNull(1_788_633_325))
        assertEquals(1_788_633_325_000, epochMillisOrNull(1_788_633_325_000))
    }

    @Test
    fun `absent or nonsense expiry is not a deadline`() {
        assertNull(epochMillisOrNull(null))
        assertNull(epochMillisOrNull(0))
        assertNull(epochMillisOrNull(-1))
    }
}
