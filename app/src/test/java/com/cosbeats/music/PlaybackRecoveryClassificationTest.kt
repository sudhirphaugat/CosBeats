package com.cosbeats.music

import androidx.media3.common.util.UnstableApi
import com.cosbeats.music.data.innertube.StreamResolver
import com.cosbeats.music.playback.AudioCache
import com.cosbeats.music.playback.shouldFailFastOnLoadError
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException

@UnstableApi
class PlaybackRecoveryClassificationTest {

    @Test
    fun `StreamMismatchException and CacheOnlyMissException skip default retries immediately`() {
        val mismatch = AudioCache.StreamMismatchException(
            key = "4MOV2I1QVoU#alt",
            mediaId = "4MOV2I1QVoU",
            previous = "/206/a.mp4",
            incoming = "/304/b.mp4",
            position = 0L,
            complete = false,
            message = "mismatch",
        )
        val cacheMiss = AudioCache.CacheOnlyMissException(
            key = "4MOV2I1QVoU#alt",
            uri = null,
            position = 1234L,
            message = "evicted",
        )
        val permanent = StreamResolver.PermanentlyUnplayableException("unplayable")

        assertTrue(shouldFailFastOnLoadError(IOException("wrapped", mismatch)))
        assertTrue(shouldFailFastOnLoadError(IOException("wrapped", cacheMiss)))
        assertTrue(shouldFailFastOnLoadError(IOException("wrapped", permanent)))
    }

    @Test
    fun `ordinary transient network errors still use Media3 retry backoff`() {
        assertFalse(shouldFailFastOnLoadError(SocketTimeoutException("timeout")))
        assertFalse(shouldFailFastOnLoadError(IOException("transient io error")))
    }
}
