package com.cosbeats.music

import com.cosbeats.music.data.settings.AppSettings
import com.cosbeats.music.data.settings.AudioQuality
import com.cosbeats.music.data.settings.PlayerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSettingsDefaultsTest {

    @Test
    fun configuredProductDefaultsMatchSpec() {
        assertEquals(AudioQuality.HIGH, AppSettings.audioQualityWifi.value)
        assertEquals(AudioQuality.HIGH, AppSettings.audioQualityCellular.value)
        assertFalse(AppSettings.loudnessNormalization.value)
        assertEquals(8, AppSettings.crossfadeSeconds.value)
        assertTrue(AppSettings.fullBleedArtwork.value)
        assertTrue(AppSettings.fullBleedDetailArtwork.value)
        assertEquals(PlayerTheme.DEFAULT, AppSettings.playerTheme.value)
        assertFalse(AppSettings.hideVolumeBar.value)
        assertTrue(AppSettings.hideSongStatus.value)
        assertTrue(AppSettings.showLyricLine.value)
    }
}
