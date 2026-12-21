package com.cosbeats.music.data.lyrics

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** How much a provider's answer proves about the recording it describes. */
enum class LyricsConfidence(val rank: Int) {
    /** The provider matched the recording's title/version, artist and length. */
    VERIFIED(2),
    /** The exact video is known, but its attached lyrics are not independently checked. */
    VIDEO(1),
    /** The provider returned a document without metadata this app can check. */
    UNVERIFIED(0),
}

/**
 * Where the player gets its lyrics.
 *
 * Sources are tried in [order] — the user's own priority list in Settings,
 * defaulting to [LyricsSource.offered]:
 *
 *  - [SimpMusicLyrics] — keyed on the video id, so it can't fetch the wrong edit.
 *  - [Unison] — contributed rather than licensed; thin, and occasionally the
 *    only place a track exists.
 *  - [LrcLib] — line-synced only, but almost always up.
 *  - YouTube's own transcript and standard lyrics.
 *
 * Every enabled source is asked *at the same time*, but their answers are
 * taken in [order]: the loop awaits them one at a time in that sequence, so a
 * lower-priority source finishing first never preempts one still pending
 * ahead of it. Asked one after another instead, a miss on each source would
 * cost its own round trip before the next was even tried, and a track with no
 * lyrics anywhere would spend the best part of a minute finding that out with
 * eight of them. Run together, a miss costs whatever the slowest one needed
 * to still be waited on took.
 *
 * A verified word-timed answer wins outright. A verified line-timed answer wins
 * over an unverified word-timed one — better the right words a line at a time
 * than the wrong words in perfect sync.
 */
object LyricsRepository {

    /** Lyrics, which source they came from, and how much that source proved. */
    data class Result(
        val source: LyricsSource,
        val lines: List<LyricLine>,
        val confidence: LyricsConfidence = LyricsConfidence.UNVERIFIED,
    )

    /**
     * [sources] is the user's pick from Settings; anything not in it is not
     * contacted at all. An empty set means no lyrics, which is the same answer
     * as switching the feature off. [order] is tried first-to-last; a source
     * missing from it (an upgrade that added one after the order was last
     * saved) falls in after everything named, in [LyricsSource]'s own order.
     *
     * [prioritizeSyllableSync] decides what happens once *something* has come
     * back: off, the highest-priority source's own answer is taken as-is,
     * word-synced or not — priority is priority. On, a merely line-synced answer
     * is kept only as a fallback, and the search keeps going through the rest
     * of [order] for a word-synced one.
     */
    suspend fun lyrics(
        videoId: String,
        title: String,
        artist: String,
        durationMs: Long,
        album: String? = null,
        sources: Set<LyricsSource> = LyricsSource.entries.toSet(),
        order: List<LyricsSource> = LyricsSource.entries,
        prioritizeSyllableSync: Boolean = false,
        /** Called from the provider job itself, including for lazily-started providers. */
        onSourceStarted: ((LyricsSource) -> Unit)? = null,
        /**
         * Reports a completed provider attempt. A null result is a genuine miss;
         * a cancelled race loser is deliberately not reported as one.
         */
        onSourceResult: ((LyricsSource, Result?) -> Unit)? = null,
        /** Lets callers turn a cancelled race loser back into "not fetched". */
        onSourceCancelled: ((LyricsSource) -> Unit)? = null,
    ): Result? = coroutineScope {
        val sequence = (order + LyricsSource.offered)
            .distinct()
            .filter { it in sources }

        // Every source but [SimpMusicLyrics] is asked for a name, and
        // YouTube's is not the name anyone catalogued. Cleaned once, here,
        // rather than by whichever source thought to do it for itself.
        val searchTitle = title.forLyricsSearch()
        val searchArtist = artist.artistForLyricsSearch()

        val racing: List<Pair<LyricsSource, Deferred<Result?>>> = sequence.map { source ->
            source to async(Dispatchers.IO) {
                onSourceStarted?.invoke(source)
                try {
                    val found = fetch(
                        source,
                        videoId,
                        searchTitle,
                        searchArtist,
                        durationMs,
                        album,
                    )?.let { result(source, it) }
                    onSourceResult?.invoke(source, found)
                    found
                } catch (cancelled: CancellationException) {
                    onSourceCancelled?.invoke(source)
                    throw cancelled
                } catch (_: Exception) {
                    onSourceResult?.invoke(source, null)
                    null
                }
            }
        }

        try {
            var best: Result? = null
            for ((source, job) in racing) {
                // A lower-confidence provider cannot improve on a result that
                // has already proved which recording it is. Skip its wait but
                // leave the coroutine to be cancelled in the finally block.
                val sourceConfidence = confidenceOf(source)
                if ((best?.confidence?.rank ?: -1) > sourceConfidence.rank) continue

                val found = runCatching { job.await() }.getOrNull() ?: continue
                if (best == null || rank(found, prioritizeSyllableSync) > rank(best, prioritizeSyllableSync)) {
                    best = found
                }
                if (found.confidence == LyricsConfidence.VERIFIED) {
                    if (found.lines.any { it.isWordSynced }) return@coroutineScope found
                    if (!prioritizeSyllableSync && found.lines.any { it.timeMs > 0 }) {
                        return@coroutineScope found
                    }
                }
            }
            best
        } finally {
            // Whoever lost the race is no longer worth waiting on, and
            // coroutineScope will not return while they are still running.
            racing.forEach { it.second.cancel() }
        }
    }

    private suspend fun fetch(
        source: LyricsSource,
        videoId: String,
        title: String,
        artist: String,
        durationMs: Long,
        album: String?,
    ): List<LyricLine>? = when (source) {
        LyricsSource.UNISON -> Unison.lyrics(title, artist, durationMs, album)
        LyricsSource.SIMP_MUSIC -> SimpMusicLyrics.lyrics(videoId, durationMs)
        LyricsSource.YOUTUBE_TRANSCRIPT -> YouTubeTranscriptLyrics.lyrics(videoId)
        LyricsSource.YOUTUBE_MUSIC -> YouTubeMusicLyrics.lyrics(videoId)
        LyricsSource.LRCLIB -> LrcLib.lyrics(title, artist, durationMs)
    }

    /**
     * Whichever source won, its lines get the same last pass: the answering
     * vocal split off the lead so it can be drawn under it. Done here rather
     * than in each parser because most of them write it as a bracket and only
     * [TtmlLyrics] knows it structurally — [withBackgroundVocals] leaves that
     * one's own split alone.
     */
    private fun result(source: LyricsSource, lines: List<LyricLine>) =
        Result(source, lines.withBackgroundVocals(), confidenceOf(source))

    /**
     * How much a source's answer proves about the recording rather than only
     * its title. Providers that match metadata themselves are verified; the
     * video-bound ones know the exact video but not that YouTube's lyrics are
     * correct.
     */
    internal fun confidenceOf(source: LyricsSource): LyricsConfidence = when (source) {
        LyricsSource.UNISON,
        LyricsSource.LRCLIB,
        -> LyricsConfidence.VERIFIED

        LyricsSource.SIMP_MUSIC,
        LyricsSource.YOUTUBE_TRANSCRIPT,
        LyricsSource.YOUTUBE_MUSIC,
        -> LyricsConfidence.VIDEO
    }

    internal fun rank(result: Result, prioritizeSyllableSync: Boolean): Int {
        val timed = if (result.lines.any { it.timeMs > 0 }) 2 else 0
        val word = if (prioritizeSyllableSync && result.lines.any { it.isWordSynced }) 1 else 0
        return result.confidence.rank * 4 + timed + word
    }
}
