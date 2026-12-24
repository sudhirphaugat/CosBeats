package com.cosbeats.music

import com.cosbeats.music.playback.smart.AnalysisSource
import com.cosbeats.music.playback.QualityUpgrade
import com.cosbeats.music.data.sources.StreamFormat
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class AnalysisSourceTest {
    @Test
    fun `YouTube analysis accepts only its canonical Opus cache key`() {
        assertTrue(AnalysisSource.isCanonicalYouTubeRendition("video", "video"))
        assertFalse(AnalysisSource.isCanonicalYouTubeRendition("video", "video#alt"))
        assertFalse(AnalysisSource.isCanonicalYouTubeRendition("video", "video#hifi"))
    }

    @Test
    fun `analysis URI asks the resolver to bypass playback substitutions`() {
        assertTrue(AnalysisSource.opusUri("video").contains("v=video&analysis_opus=1"))
        assertTrue(AnalysisSource.requestsYouTubeOpus("1"))
        assertFalse(AnalysisSource.requestsYouTubeOpus(null))
        assertFalse(AnalysisSource.requestsYouTubeOpus("0"))
    }

    @Test
    fun `second quality upgrade gets a new rendition marker`() {
        val upgraded = QualityUpgrade.upgradedUri("cosbeats://watch?v=video")
        val lossless = QualityUpgrade.upgradedUri(upgraded)
        assertTrue(upgraded.endsWith("q=hifi"))
        assertTrue(lossless.endsWith("q=hifi-2"))
    }
}
