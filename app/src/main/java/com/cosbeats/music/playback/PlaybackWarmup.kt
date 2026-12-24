package com.cosbeats.music.playback

import com.cosbeats.music.data.TrackLog
import com.cosbeats.music.data.innertube.StreamResolver
import com.cosbeats.music.data.model.Song
import com.cosbeats.music.data.sources.SourceRegistry
import com.cosbeats.music.data.sources.TrackMatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Resolves the track the listener is looking at before they tap it.
 *
 * The queue's read-ahead only starts once something is already playing, so the
 * very first track of a session would pay the whole cold YouTube walk on the
 * tap. Warming its stream URL here makes playback open from a resolved URL.
 * No audio bytes are downloaded.
 */
object PlaybackWarmup {

    private const val TAG = "CosBeats"

    /** Best-effort and safe to call repeatedly. */
    suspend fun warmForFirstTap(song: Song) {
        val videoId = song.videoId
        if (videoId.isBlank() ||
            videoId.startsWith("content://") ||
            videoId.startsWith("file://") ||
            SourceRegistry.parseTrackKey(videoId) != null ||
            StreamChoice.of(videoId) != null
        ) {
            return
        }

        withContext(Dispatchers.IO) {
            // A play request may have claimed this track between the cheap
            // check above and this coroutine actually running.
            if (StreamChoice.of(videoId) != null) return@withContext

            val target = TrackMatcher.targetOf(song)
            try {
                StreamResolver.resolve(videoId)
                TrackLog.d(
                    TAG,
                    "warmed first-tap stream URL for '${target.title}'",
                    about = videoId,
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                TrackLog.d(
                    TAG,
                    "first-tap warm-up skipped for '${target.title}': ${error.message}",
                    about = videoId,
                )
            }
        }
    }
}
