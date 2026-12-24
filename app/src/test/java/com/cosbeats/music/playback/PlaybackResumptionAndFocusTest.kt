package com.cosbeats.music.playback

import androidx.media3.common.Player
import com.cosbeats.music.data.history.RecentHistoryStore
import com.cosbeats.music.data.model.Song
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackResumptionAndFocusTest {

    @Test
    fun shouldMirrorPlayingOnlyWhenReadyAndNotSuppressed() {
        assertTrue(shouldMirrorPlaying(playWhenReady = true, Player.PLAYBACK_SUPPRESSION_REASON_NONE))
        assertFalse(shouldMirrorPlaying(playWhenReady = false, Player.PLAYBACK_SUPPRESSION_REASON_NONE))
        assertFalse(
            shouldMirrorPlaying(
                playWhenReady = true,
                Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS,
            ),
        )
        assertFalse(
            shouldMirrorPlaying(
                playWhenReady = true,
                Player.PLAYBACK_SUPPRESSION_REASON_UNSUITABLE_AUDIO_ROUTE,
            ),
        )
        assertFalse(
            shouldMirrorPlaying(
                playWhenReady = true,
                Player.PLAYBACK_SUPPRESSION_REASON_UNSUITABLE_AUDIO_OUTPUT,
            ),
        )
        assertFalse(
            shouldMirrorPlaying(
                playWhenReady = true,
                Player.PLAYBACK_SUPPRESSION_REASON_SCRUBBING,
            ),
        )
    }

    @Test
    fun recentHistoryResumableFilterSkipsSmbAndWebDavWithoutLocalUri() {
        val youtube = Song(videoId = "dQw4w9WgXcQ", title = "Song", artist = "Artist", thumbnailUrl = null, fromAutoplay = false)
        val contentLocal = Song(videoId = "content://media/external/audio/media/42", title = "Local", artist = "A", thumbnailUrl = null, fromAutoplay = false)
        val fileLocal = Song(videoId = "file:///storage/emulated/0/Music/a.flac", title = "File", artist = "A", thumbnailUrl = null, fromAutoplay = false)
        val smbMissingUri = Song(videoId = "smb:host/share/track.flac", title = "SMB", artist = "A", thumbnailUrl = null, fromAutoplay = false)
        val webdavMissingUri = Song(videoId = "webdav:https://example.com/a.flac", title = "WebDAV", artist = "A", thumbnailUrl = null, fromAutoplay = false)
        val smbWithUri = smbMissingUri.copy(localUri = "smb://host/share/track.flac")
        val webdavWithUri = webdavMissingUri.copy(localUri = "https://example.com/a.flac")

        assertTrue(RecentHistoryStore.isDirectlyResolvable(youtube))
        assertTrue(RecentHistoryStore.isDirectlyResolvable(contentLocal))
        assertTrue(RecentHistoryStore.isDirectlyResolvable(fileLocal))
        assertFalse(RecentHistoryStore.isDirectlyResolvable(smbMissingUri))
        assertFalse(RecentHistoryStore.isDirectlyResolvable(webdavMissingUri))
        assertTrue(RecentHistoryStore.isDirectlyResolvable(smbWithUri))
        assertTrue(RecentHistoryStore.isDirectlyResolvable(webdavWithUri))
    }
}
