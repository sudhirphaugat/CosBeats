package com.cosbeats.music.playback

import com.cosbeats.music.data.TrackLog
import com.cosbeats.music.data.innertube.StreamResolver
import com.cosbeats.music.data.model.Song
import com.cosbeats.music.data.sources.SourceRegistry
import com.cosbeats.music.data.sources.SourceResolver
import com.cosbeats.music.data.sources.TrackMatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Resolves the track the listener is looking at before they tap it.
 *
 * The queue's read-ahead only starts once something is already playing, so the
 * very first track of a session has never had its stream resolved. That one
 * tap therefore paid for the whole cold path — the JioSaavn first look and a
 * cold YouTube walk — while every later track started from a warm pin.
 *
 * Warming here asks the same JioSaavn path playback asks, records the answer
 * in [StreamChoice] exactly as read-ahead does, and otherwise warms only the
 * YouTube fallback URL. No audio bytes are downloaded: the goal is to make the
 * tap start from a resolved stream, not to cache a song nobody may play.
 */
object PlaybackWarmup {

    private const val TAG = "CosBeats"

    /**
     * Best-effort and safe to call repeatedly. A track already pinned, a file
     * on the device, or a source-backed id has nothing to gain here and is
     * left alone. All network work is off the main thread because the
     * JioSaavn client uses a blocking HTTP call under its suspend surface.
     */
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
            if (!OriginalVersion.isPinned(videoId) && SourceResolver.jioFirstEligible()) {
                // Never swallow cancellation: the effect is cancelled the
                // moment playback claims a song, and this work must stop then.
                val first = try {
                    withTimeoutOrNull(SourceResolver.JIO_FIRST_TIMEOUT_MS) {
                        SourceResolver.jioFirst(target)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Throwable) {
                    null
                }
                val wrongLength = first != null &&
                    SourceResolver.knownWrongLength(target.durationSec, first.durationSec)
                if (first != null && !wrongLength) {
                    val (_, stored) = StreamChoice.rememberIfAbsent(
                        videoId,
                        first,
                        substituted = true,
                    )
                    if (stored) {
                        TrackLog.d(
                            TAG,
                            "warmed first tap: '${target.title}' from ${first.format.summary}",
                            about = videoId,
                        )
                    }
                    return@withContext
                }
            }

            // No quick high-quality answer. Warm the standard stream URL so the
            // fallback can open immediately once playback asks for it.
            try {
                StreamResolver.resolve(videoId)
                TrackLog.d(
                    TAG,
                    "warmed first-tap fallback for '${target.title}'",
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
