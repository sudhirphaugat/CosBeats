package com.cosbeats.music.playback

import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import com.cosbeats.music.data.TrackLog
import com.cosbeats.music.data.sources.SourceStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Which copy of a track is being served, remembered for as long as the track
 * is being served from it.
 *
 * ExoPlayer opens a source many times over one play: the initial read, a seek
 * past the buffer, a resume, and — the one that matters here — the
 * continuation fetch when playback reaches the end of what the cache holds.
 * Every one of those goes back through the resolving data source, and until
 * this existed, every one of them was free to come back with a *different*
 * answer.
 *
 * That is not a hypothetical. Measured on this device: a track started on
 * YouTube with 57 seconds pre-buffered, played to the end of those 57 seconds,
 * and its continuation fetch resolved — correctly, by its own lights — to a
 * module's 320kbps AAC instead. The player was handed the middle of an MP4
 * where it expected the rest of a WebM, and `MatroskaExtractor` threw
 * `EOFException`:
 *
 * ```
 *   12:09:04  first audio          (YouTube Opus, buffered position 57761)
 *   12:10:12  Source error
 *             Caused by: java.io.EOFException
 *               at MatroskaExtractor.read
 * ```
 *
 * Two sources cannot share one cache entry, and [AudioCache]'s key factory
 * cannot tell them apart: it runs *before* the resolve, off the
 * `cosbeats://watch?v=…` URI, and at that point which server will answer is
 * not yet known. So the fix goes the other way round — the entry does not
 * learn who is filling it, the resolver is held to whoever filled it first.
 *
 * [QualityUpgrade] already worked this way for the streams it swaps in, for
 * exactly the same reason, and the reasoning simply hadn't been carried back
 * to the first resolve.
 *
 * ### Why a time limit
 *
 * A module's stream URL is signed and expires — around five hours, on the
 * catalogues in use here. Holding one indefinitely would eventually hand the
 * player a dead URL rather than a wrong one, which is no better. [TTL_MS] is
 * far inside every expiry seen, so a choice is either reused while it is
 * certainly still good or made again from scratch.
 */
object StreamChoice {

    private class Choice(val stream: SourceStream, @Volatile var at: Long, val substituted: Boolean)

    private val chosen = ConcurrentHashMap<String, Choice>()

    /** Live media IDs across active/standby current and preloaded next items. */
    @Volatile
    private var liveMediaIds: Set<String> = emptySet()

    internal var elapsedMsProvider: () -> Long = SystemClock::elapsedRealtime
    internal var nowMsProvider: () -> Long = System::currentTimeMillis

    /**
     * Marks the media IDs currently owned by the active or standby players
     * (current and preloaded next). A live item's pin is protected from generic
     * [TTL_MS] expiry and [MAX_REMEMBERED] eviction so long pauses or slow
     * transitions never release a half-cached entry to a different stream.
     */
    fun noteLiveMediaIds(mediaIds: Set<String>) {
        liveMediaIds = if (mediaIds.isEmpty()) emptySet() else mediaIds.toSet()
        if (liveMediaIds.isEmpty()) return
        val now = elapsedMsProvider()
        for (id in liveMediaIds) {
            chosen[id]?.at = now
        }
    }

    /**
     * Stable file identity of the stream currently pinned for [videoId], or null
     * if nothing usable is pinned.
     */
    @OptIn(UnstableApi::class)
    fun pinnedStreamId(videoId: String): String? =
        of(videoId)?.let { AudioCache.streamIdentity(it.url) }

    /**
     * The stream already serving [videoId], or null if this is the first read
     * for it — or the last one was long enough ago that its URL is no longer
     * worth trusting.
     */
    fun of(videoId: String): SourceStream? {
        val choice = chosen[videoId] ?: return null
        val elapsedNow = elapsedMsProvider()
        val isLive = videoId in liveMediaIds
        val age = elapsedNow - choice.at
        if (!isLive && age > TTL_MS) {
            chosen.remove(videoId)
            return null
        }
        if (isLive) {
            choice.at = elapsedNow
        }
        // The source's own expiry wins over the generic TTL. A URL pinned by
        // read-ahead before a track can be several minutes old by the time the
        // player reaches the end of the cached head; reusing it there hands the
        // continuation fetch a signed URL that has already died, which surfaces
        // as an EOF mid-song — see SourceStream.expiresAtMs. The margin covers
        // the open and the first range request, not the whole stream: by the
        // time this is read the bytes are either on disk or being fetched now.
        val expiresAt = choice.stream.expiresAtMs
        val now = nowMsProvider()
        if (expiresAt != null && now + EXPIRY_MARGIN_MS >= expiresAt) {
            chosen.remove(videoId)
            TrackLog.d(
                "CosBeats",
                if (now >= expiresAt) {
                    "choice for $videoId expired ${(now - expiresAt) / 1000}s ago; resolving again"
                } else {
                    "choice for $videoId expires in ${(expiresAt - now) / 1000}s; resolving again"
                },
                about = videoId,
            )
            return null
        }
        return choice.stream
    }

    /**
     * Records [stream] as the one copy of [videoId] this play is reading.
     *
     * @param substituted whether this came from a source standing in for
     *   YouTube rather than from YouTube itself. Only the resolver knows, and
     *   only [refuseSubstitutes] needs it — a substitution that turns out to be
     *   unplayable has somewhere else to fall back to, and a YouTube stream
     *   that fails has not.
     */
    fun remember(videoId: String, stream: SourceStream, substituted: Boolean) {
        val elapsedNow = elapsedMsProvider()
        if (chosen.size >= MAX_REMEMBERED) {
            // Drop expired non-live entries first, and only then the oldest
            // non-live entry so active/preloading pins are never displaced.
            val live = liveMediaIds
            chosen.entries.removeIf { it.key !in live && elapsedNow - it.value.at > TTL_MS }
            if (chosen.size >= MAX_REMEMBERED) {
                val victim = chosen.entries
                    .filter { it.key !in live }
                    .minByOrNull { it.value.at }
                    ?: chosen.entries.minByOrNull { it.value.at }
                victim?.let { chosen.remove(it.key) }
            }
        }
        chosen[videoId] = Choice(stream, elapsedNow, substituted)
    }

    /**
     * Atomically records [stream] only when no valid active choice already owns
     * [videoId]. Returns `(winningStream, wasInserted)` so background read-ahead
     * never overwrites a choice just pinned by ExoPlayer's loader thread.
     */
    @Synchronized
    fun rememberIfAbsent(
        videoId: String,
        stream: SourceStream,
        substituted: Boolean,
    ): Pair<SourceStream, Boolean> {
        of(videoId)?.let { existing -> return existing to false }
        remember(videoId, stream, substituted)
        return stream to true
    }

    /**
     * Whether the copy currently serving [videoId] came from a source standing
     * in for YouTube.
     *
     * Read on the recovery path, before [forget], to tell a track that died on
     * a substitution from one that died on YouTube's own stream. The two have
     * opposite right answers: the first should stop substituting, the second
     * has nothing better to try.
     */
    fun isSubstitute(videoId: String): Boolean = chosen[videoId]?.substituted == true

    /** Whether [videoId] has been settled on YouTube's own copy; false when nothing has been chosen. */
    fun isYouTube(videoId: String): Boolean = chosen[videoId]?.substituted == false

    /**
     * Releases [videoId] to be resolved afresh.
     *
     * Called when the bytes behind the choice are gone or were never any good:
     * the queue moved past the track, its cache entry was discarded after a
     * read error, or [QualityUpgrade] replaced the whole stream with a better
     * one.
     */
    fun forget(videoId: String) {
        chosen.remove(videoId)
    }

    /**
     * Releases every choice [drop] says no longer stands — a lowered quality
     * ceiling, which an addon pinned under the old one must not outlive.
     *
     * Only safe for tracks nothing is reading yet. A track already being read
     * has a half-filled cache entry that only its own stream may finish, which
     * is why the caller passes the tracks around the playhead in [keep].
     */
    fun forgetWhere(keep: Set<String>, drop: (SourceStream) -> Boolean) {
        chosen.entries.removeIf { (videoId, choice) -> videoId !in keep && drop(choice.stream) }
    }

    /**
     * Releases every choice whose format is not bit-exact lossless, for tracks
     * that are not currently playing in [keep]. Called when the audio quality ceiling
     * is raised to Lossless so upcoming tracks can resolve to FLAC.
     */
    fun forgetNonLossless(keep: Set<String>) {
        chosen.entries.removeIf { (videoId, choice) ->
            videoId !in keep && choice.stream.format.isLossless != true
        }
    }

    /**
     * Tracks whose substituted stream refused to serve its bytes, and when.
     *
     * [forget] alone is not enough to recover from one. The search behind a
     * substitution is deterministic — the same module, asked the same query for
     * the same tier, answers with the same URL — and it is also *fast*, because
     * by the second attempt its index and its module are cached. So a retry
     * that is free to substitute again wins the race against YouTube by the
     * same margin it won it the first time, and resolves straight back to the
     * URL that just failed. Three attempts of that is a track that never plays
     * at all, while a working YouTube URL sits in
     * [StreamResolver][com.cosbeats.music.data.innertube.StreamResolver]'s cache
     * unused.
     *
     * ### Why this expires
     *
     * The first version of this held a refusal for the life of the process, on
     * the reasoning that a deterministic search deserves a permanent answer.
     * Nothing measured supports going that far. What still reaches here is a URL
     * that was well formed and would not serve anyway, and the ordinary causes
     * of that — a signature that expired between minting and use, a backend
     * having a bad minute — clear up by themselves. Held forever, one of those
     * would cost the lossless copy of every track it touched for the rest of the
     * session: a real loss traded against an unproven gain. So the refusal is a
     * cooling-off period, not a verdict — long enough to get the track playing
     * and keep it playing, short enough to ask again in the same sitting.
     *
     * Most of what used to arrive here doesn't any more: [StreamUrls.malformed]
     * rejects a URL carrying its own origin twice before anything tries to play
     * it. This is the net under that, for the failures only playback can find.
     */
    private val refusedSubstitutes = ConcurrentHashMap<String, Long>()

    /**
     * Stops [videoId] being substituted for [REFUSAL_MS], and sends it to
     * YouTube instead. Called from the recovery path; see
     * [PlaybackService.recoverFrom].
     */
    fun refuseSubstitutes(videoId: String) {
        if (refusedSubstitutes.size >= MAX_REMEMBERED) refusedSubstitutes.clear()
        refusedSubstitutes[videoId] = elapsedMsProvider()
    }

    /** Whether a substitution has broken [videoId] recently enough to still count. */
    fun substitutesRefused(videoId: String): Boolean {
        val at = refusedSubstitutes[videoId] ?: return false
        if (elapsedMsProvider() - at <= REFUSAL_MS) return true
        refusedSubstitutes.remove(videoId)
        return false
    }

    internal fun resetForTest() {
        chosen.clear()
        refusedSubstitutes.clear()
        liveMediaIds = emptySet()
        elapsedMsProvider = SystemClock::elapsedRealtime
        nowMsProvider = System::currentTimeMillis
    }

    /** Long enough to outlast any one play, far short of any signed URL's life. */
    private const val TTL_MS = 15 * 60 * 1000L

    /**
     * How long before a source's stated expiry a choice stops being reused.
     *
     * The resolver reads this immediately before opening the URL, and the
     * request then has to reach the server; thirty seconds covers that without
     * needlessly discarding a URL that is still comfortably alive.
     */
    private const val EXPIRY_MARGIN_MS = 30_000L

    /**
     * How long a track stays off substitution after one broke it.
     *
     * Comfortably longer than the recovery it exists to protect — the retry
     * happens within seconds — and longer than a play of the track, so nothing
     * swaps back mid-song. Short enough that a module which was briefly
     * returning bad URLs gets another chance inside the same listening session.
     */
    private const val REFUSAL_MS = 10 * 60 * 1000L

    private const val MAX_REMEMBERED = 32
}
