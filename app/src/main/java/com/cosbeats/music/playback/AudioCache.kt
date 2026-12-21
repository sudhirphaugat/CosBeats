package com.cosbeats.music.playback

import android.content.Context
import android.media.MediaDataSource
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.SystemClock
import androidx.core.content.edit
import androidx.core.net.toUri
import com.cosbeats.music.R
import com.cosbeats.music.data.Http
import com.cosbeats.music.data.NerdStats
import com.cosbeats.music.data.TrackLog
import com.cosbeats.music.playback.smart.AnalysisSource
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheKeyFactory
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.ContentMetadataMutations
import androidx.media3.datasource.cache.SimpleCache
import java.io.IOException
import java.net.URI
import java.net.URLDecoder
import com.cosbeats.music.data.innertube.StreamResolver
import com.cosbeats.music.data.model.Song
import com.cosbeats.music.data.settings.AppSettings
import com.cosbeats.music.data.settings.AudioQuality
import com.cosbeats.music.data.sources.SourceKind
import com.cosbeats.music.data.sources.SourceRegistry
import com.cosbeats.music.data.sources.SourceResolver
import com.cosbeats.music.data.sources.SourceStream
import com.cosbeats.music.data.sources.StreamLengthProbe
import com.cosbeats.music.data.sources.StreamRequest
import com.cosbeats.music.data.sources.TrackMatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.coroutineContext

/**
 * On-disk cache of the audio itself, and the read-ahead that fills it.
 *
 * Two problems, one cache:
 *
 *  - **Seeking.** Everything played is written to disk on the way through, so
 *    seeking back is always a file read. Seeking *forward* past what the
 *    player has buffered is the gap, and it closes once a track is on disk in
 *    full — which is why read-ahead fetches whole tracks rather than openings.
 *  - **Track changes.** The next track needs a stream URL resolved (an
 *    Innertube round trip, plus running YouTube's player JavaScript to
 *    de-obfuscate the `n` parameter) before its first byte can even be asked
 *    for. Fetching its opening ahead of time moves all of that off the gap
 *    between songs.
 *
 * The cache is keyed by videoId, not by URL: googlevideo URLs are single-use,
 * expire within hours, and differ between resolves of the same track, so
 * keying on them would cache every track afresh on every play. Because
 * [CacheDataSource] sits *outside* the resolving data source it sees the
 * original `cosbeats://watch?v=<id>` request, and a cache hit never resolves a
 * URL at all.
 */
@UnstableApi
object AudioCache {

    private const val TAG = "CosBeats"

    /**
     * A resolver open tried to put a different stream into the entry the player
     * is currently reading. The guard must not remove a live entry from the
     * loader thread; playback stops, releases the reader, removes the stale
     * entry (or marks bypass) and reopens onto the newly pinned stream.
     */
    data class CacheInvalidation(
        val mediaId: String,
        val key: String,
        val position: Long,
        val previous: String?,
        val incoming: String,
        val complete: Boolean,
    )

    /** Typed error thrown when a cache open detects incompatible stream identities. */
    class StreamMismatchException(
        val key: String,
        val mediaId: String,
        val previous: String?,
        val incoming: String,
        val position: Long,
        val complete: Boolean,
        message: String,
    ) : IOException(message)

    /** Typed error thrown when a [CacheReadMode.CACHE_ONLY] entry loses cached spans (e.g. LRU eviction). */
    class CacheOnlyMissException(
        val key: String?,
        val uri: Uri?,
        val position: Long,
        message: String,
    ) : IOException(message)

    internal enum class CacheReadMode { CACHE_ONLY, READ_WRITE, BYPASS }

    internal data class CacheEntrySnapshot(
        val hasBytes: Boolean,
        val isComplete: Boolean,
        val allSpansIntact: Boolean,
        val hasSafeMeta: Boolean,
        val storedStreamId: String?,
    )

    internal data class CacheReadDecision(
        val mode: CacheReadMode,
        val discardBeforeOpen: Boolean = false,
        val reason: String,
    )

    internal enum class PullResult { WROTE, ALREADY_CACHED, CONTENDED, UPSTREAM_FAILED }

    internal data class LiveKeys(
        val activeCurrent: String? = null,
        val activeNext: String? = null,
        val standbyCurrent: String? = null,
        val standbyNext: String? = null,
    ) {
        fun isCurrent(key: String): Boolean = key == activeCurrent || key == standbyCurrent
        fun isStandby(key: String): Boolean = key == standbyCurrent || key == standbyNext
        fun isProtected(key: String): Boolean =
            key == activeCurrent || key == activeNext || key == standbyCurrent || key == standbyNext
        fun allKeys(): Set<String> = setOfNotNull(activeCurrent, activeNext, standbyCurrent, standbyNext)
    }

    /** Set by [PlaybackService]; invoked from the resolver's loader thread. */
    @Volatile
    var onCacheInvalidation: ((CacheInvalidation) -> Unit)? = null

    @Volatile
    private var liveKeys = LiveKeys()

    private val activeReaders = ConcurrentHashMap<String, AtomicInteger>()
    private val activeReadAhead = ConcurrentHashMap<String, AtomicInteger>()
    private val readModes = ConcurrentHashMap<String, CacheReadMode>()
    private val bypassKeys: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val policyLock = Any()

    /**
     * Keys whose bytes are a user-visible download (or a download being
     * written right now). They are exempt from LRU eviction, cache clearing
     * and the playback recovery discard paths; only removing the download
     * takes them off disk. See [Downloads].
     */
    private val pinnedDownloadKeys: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val activeDownloadKeys: MutableSet<String> = ConcurrentHashMap.newKeySet()

    internal fun isPinnedDownloadKey(key: String): Boolean =
        key in pinnedDownloadKeys || key in activeDownloadKeys

    internal fun isActiveDownloadKey(key: String): Boolean = key in activeDownloadKeys

    internal fun syncDownloadPins(keys: Set<String>) {
        pinnedDownloadKeys.clear()
        pinnedDownloadKeys += keys
        if (::cache.isInitialized) evictor.applyNow(cache)
    }

    internal fun beginDownloadKey(key: String) {
        activeDownloadKeys += key
    }

    internal fun endDownloadKey(key: String) {
        activeDownloadKeys -= key
    }

    internal fun pinDownloadKey(key: String) {
        activeDownloadKeys -= key
        pinnedDownloadKeys += key
    }

    internal fun notifyContentsChanged() {
        _contentsChanged.value++
    }

    /**
     * Records all live/preloading cache keys across both the active and standby
     * players so background read-ahead and cache mutations never disturb them,
     * while preserving already-decided read modes for preloaded next tracks.
     */
    fun noteLiveKeys(
        activeCurrent: String?,
        activeNext: String?,
        standbyCurrent: String?,
        standbyNext: String?,
    ) {
        val updated = LiveKeys(activeCurrent, activeNext, standbyCurrent, standbyNext)
        liveKeys = updated
        val keep = updated.allKeys()
        readModes.keys.removeIf { it !in keep }
        bypassKeys.removeIf { it !in keep }
    }

    fun notePlaybackKey(key: String?) {
        noteLiveKeys(activeCurrent = key, activeNext = null, standbyCurrent = null, standbyNext = null)
    }

    internal fun isPlaybackKey(key: String): Boolean = liveKeys.isCurrent(key)

    internal fun isProtectedKey(key: String): Boolean =
        liveKeys.isProtected(key) || (activeReaders[key]?.get() ?: 0) > 0

    internal fun hasAnyOpenHandle(key: String): Boolean =
        (activeReaders[key]?.get() ?: 0) > 0 || (activeReadAhead[key]?.get() ?: 0) > 0

    internal fun markBypass(key: String) {
        bypassKeys += key
        readModes[key] = CacheReadMode.BYPASS
    }

    internal fun clearReadMode(key: String) {
        readModes.remove(key)
        bypassKeys.remove(key)
    }

    internal fun attachCacheForTest(testCache: Cache) {
        cache = testCache
        resetForTest()
    }

    internal fun resetForTest() {
        liveKeys = LiveKeys()
        activeReaders.clear()
        activeReadAhead.clear()
        readModes.clear()
        bypassKeys.clear()
        pinnedDownloadKeys.clear()
        activeDownloadKeys.clear()
        onCacheInvalidation = null
        upstreamFactory = null
        pendingQueue = emptyList()
        job?.cancel()
        job = null
        notedSongs.clear()
        playedIds.clear()
    }

    private fun enterReader(key: String) {
        activeReaders.computeIfAbsent(key) { AtomicInteger(0) }.incrementAndGet()
    }

    private fun exitReader(key: String) {
        activeReaders[key]?.updateAndGet { (it - 1).coerceAtLeast(0) }
    }

    private fun enterReadAhead(key: String) {
        activeReadAhead.computeIfAbsent(key) { AtomicInteger(0) }.incrementAndGet()
    }

    private fun exitReadAhead(key: String) {
        activeReadAhead[key]?.updateAndGet { (it - 1).coerceAtLeast(0) }
    }

    private fun safeRemoveResource(
        key: String,
        allowLive: Boolean = false,
        allowPinned: Boolean = false,
    ): Boolean {
        if (!::cache.isInitialized) return false
        if (!allowPinned && isPinnedDownloadKey(key)) return false
        if (!allowLive && liveKeys.isProtected(key)) return false
        if (hasAnyOpenHandle(key)) return false
        val removed = runCatching { cache.removeResource(key) }.isSuccess
        if (removed) {
            readModes.remove(key)
            bypassKeys.remove(key)
        }
        return removed
    }

    /** Removes [key] after playback has released it; see [CacheInvalidation]. */
    internal fun removeKey(key: String): Boolean =
        safeRemoveResource(key, allowLive = true)

    /**
     * The disk budget, straight from [AppSettings] — 512MB by default, roughly
     * 150 tracks at the highest bitrate offered, adjustable up to 10GB — or
     * unlimited — from Settings. Least-recently-used entries are dropped past it, so it's a
     * ceiling rather than something the listener has to manage day to day.
     */
    private val evictor = DynamicLruCacheEvictor(AppSettings.DEFAULT_CACHE_LIMIT_BYTES)

    /**
     * How much of the next track to fetch. About 50 seconds at 160kbps — long
     * enough that playback starts instantly and keeps going while the rest
     * streams, without spending the listener's data on a track they may well
     * skip past.
     */
    private const val PRELOAD_BYTES = 1L * 1024 * 1024

    /**
     * Size of each range the whole-track fetch asks for.
     *
     * Ranges, not one long read, because googlevideo paces a continuous
     * response down to roughly playback speed after the first megabyte or so —
     * a track fetched that way finishes caching around the time it finishes
     * playing, which is far too late to be worth anything to a seek. Bounded
     * ranges are served at line rate: two megabytes lands in about a third of a
     * second on this connection, against seventy seconds streamed.
     */
    private const val CHUNK_BYTES = 2L * 1024 * 1024

    /**
     * What [cacheWholeOnce] risks before committing to a whole [CHUNK_BYTES].
     *
     * Sized to answer one question — did this write land at all — as cheaply
     * as that question can be asked, not to be worth anything on its own.
     */
    private const val LOCK_PROBE_BYTES = 64L * 1024

    /**
     * How far into a rendition [cachedPrefixBytes] looks when its real length
     * isn't known yet. Only an upper bound on the answer, so it costs nothing
     * to set well past the half-minute of audio any caller actually wants —
     * eight megabytes covers that even for lossless.
     */
    private const val HEAD_PROBE_BYTES = 8L * 1024 * 1024

    /**
     * What [requestAnalysisHead] asks for when the track's real size can't be
     * had.
     *
     * Twelve seconds of audio is what the head pass needs and four megabytes
     * clears that for anything short of lossless. Only reached when
     * [StreamResolver] cannot say how long the file is, which is rare — it has
     * just resolved the stream — and a blind request is the one case where
     * spending more would be the listener's data spent on a guess.
     */
    private const val MAX_ANALYSIS_HEAD_BYTES = 4L * 1024 * 1024

    /**
     * The most [requestAnalysisHead] will pull for one track when its size *is*
     * known.
     *
     * A bound rather than "the whole file, always": a substituted lossless
     * rendition runs to thirty or forty megabytes, and the analyzer only ever
     * reads the head and the tail. Sixteen covers every YouTube Opus stream in
     * full — a ten-minute track at 160 kbps is twelve — which is the case this
     * exists for.
     *
     * Taking the whole file in one request is also what keeps the entry
     * single-sourced; see [analysisHeadSize].
     */
    private const val MAX_ANALYSIS_TRACK_BYTES = 16L * 1024 * 1024

    /**
     * How long [renditionKeysFor]'s answer is reused. Short enough that a
     * rendition which just started downloading is picked up well inside the
     * several seconds an analysis takes anyway.
     */
    private const val RENDITION_KEYS_TTL_MS = 5_000L

    /**
     * Grace period before reading ahead. The seconds just after a track starts
     * are when the player is filling its own buffer and the listener is waiting
     * on sound; read-ahead competing for bandwidth there would trade the gap
     * between songs for a gap at the start of one. It also collapses a burst of
     * skips into a single fetch of wherever the listener lands, and leaves the
     * player's opening burst holding the cache entry alone — see [fetchWhole].
     */
    private const val PREFETCH_DELAY_MS = 8_000L

    /** How long to leave the player alone with an entry before trying again. */
    private const val RETRY_DELAY_MS = 5_000L

    /** Spacing between retries of a download chunk and while waiting on playback. */
    private const val DOWNLOAD_RETRY_DELAY_MS = 500L
    private const val DOWNLOAD_MAX_RETRIES = 4
    private const val DOWNLOAD_RESOLVE_TIMEOUT_MS = 60_000L

    /** Enough to cover a hand-over, not enough to keep chasing a lost race. */
    private const val MAX_ATTEMPTS = 4

    /**
     * How many tracks past the immediate next one get their stream URL warmed
     * ahead of time. Only the very next track is worth spending bytes on — see
     * [prefetchQueue] — but resolving a URL costs a handful of small round
     * trips, not a stream's worth of data, so paying that cost several tracks
     * early is worth it purely to keep a fast run of skips from ever landing
     * on a track that has to resolve cold.
     *
     * One, not three, and the difference is not the round trips. While every
     * player client is being refused, *every* warm-up falls through to NewPipe
     * extraction — the one step in this app that does not share out when it is
     * run concurrently, but collapses: 1.8s alone against 30.3s with three in
     * flight. Warming three tracks ahead therefore did not cost three cheap
     * resolves in the background, it cost the track the listener was waiting on
     * a thirty-second start. See
     * [StreamResolver][com.cosbeats.music.data.innertube.StreamResolver]'s
     * extraction gate, which serialises what is left of that.
     */
    private const val QUEUE_LOOKAHEAD = 1

    /** Spacing between queued resolves, so warming the queue never competes with the track actually playing. */
    private const val QUEUE_RESOLVE_STAGGER_MS = 500L

    /** How many upcoming tracks are worth gathering for [prefetchQueue] — the caller doesn't need to know why. */
    const val QUEUE_DEPTH = QUEUE_LOOKAHEAD + 1

    private lateinit var cache: Cache

    private lateinit var appContext: Context

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    /**
     * Kept in the app's no-backup files directory, not its cache directory.
     *
     * It used to live in `cacheDir`, on the reasoning that it is disposable.
     * It is not disposable to the listener any more: the Cached songs folder
     * lists it, offline playback reads from it, and Settings lets it grow
     * without a ceiling. Android treats `cacheDir` as its own to reclaim — it
     * empties whole cache directories, largest-over-quota first, during idle
     * maintenance whenever storage runs low — and a multi-gigabyte song cache
     * is exactly the app it picks first. That is the "everything vanished
     * overnight, all at once" report: the evictor never touched it, the system
     * did. Here only [DynamicLruCacheEvictor], [clear] and the folder's own
     * remove actions take anything out. No-backup rather than plain
     * `filesDir` so gigabytes of audio are never offered to Auto Backup.
     *
     * [SimpleCache] still copes with files disappearing underneath it by
     * dropping the spans that named them.
     */
    fun init(context: Context) {
        appContext = context.applicationContext
        evictor.maxBytes = AppSettings.audioCacheLimitBytes.value
        evictor.isPinnedKey = { key -> isPinnedDownloadKey(key) }
        // Saved downloads are known before the folder is opened so a cache
        // format cleanup cannot take them away.
        pinnedDownloadKeys += Downloads.savedIdsFromPrefs(context)
        val dir = File(context.noBackupFilesDir, CACHE_DIR_NAME)
        val databaseProvider = StandaloneDatabaseProvider(context)
        migrateFromCacheDir(File(context.cacheDir, LEGACY_CACHE_DIR_NAME), dir, databaseProvider)
        cache = SimpleCache(dir, evictor, databaseProvider)
        // Builds before album/explicit/video-aware and credit-aware matching
        // may have cached a completely different recording under a YouTube
        // track's `#alt` key.
        // Those bytes otherwise outlive the matcher fix: playback serves them
        // without resolving, then refuses the correct 320kbps replacement as
        // no quality gain. Drop only the substitution-capable entries once;
        // ordinary YouTube cache entries remain warm.
        val state = context.getSharedPreferences(CACHE_STATE_PREFS, Context.MODE_PRIVATE)
        // Replaces wiping the whole cache on every app update, which emptied
        // the Cached songs folder each time a new build was installed. Only a
        // build that actually changes what a key means, or how its bytes are
        // laid out, bumps [CACHE_FORMAT]. An install that has never recorded a
        // format is taken to be current rather than wiped.
        val format = state.getInt(KEY_CACHE_FORMAT, -1)
        if (format in 0 until CACHE_FORMAT) {
            cache.keys.toList().forEach { key ->
                if (!isPinnedDownloadKey(key)) safeRemoveResource(key, allowLive = true)
            }
            TrackLog.d(TAG, "cleared the song cache for cache format $CACHE_FORMAT")
        }
        if (format != CACHE_FORMAT) state.edit { putInt(KEY_CACHE_FORMAT, CACHE_FORMAT) }
        if (state.getInt(KEY_MATCHING_SCHEMA, 0) < MATCHING_SCHEMA) {
            val stale = cache.keys.filter { it.endsWith(ALT_SUFFIX) }
            stale.forEach { safeRemoveResource(it, allowLive = true) }
            state.edit { putInt(KEY_MATCHING_SCHEMA, MATCHING_SCHEMA) }
            TrackLog.d(TAG, "invalidated ${stale.size} source cache entries after matcher upgrade")
        }
        // Nothing is playing yet, so a partial addon file has nobody to finish
        // it — see [dropForeignEntries]. Whole ones stay.
        dropForeignEntries(keep = emptySet())
        // A SimpleCache can only be opened once per process, so the ceiling
        // moves by mutating this evictor rather than reopening the cache —
        // see [DynamicLruCacheEvictor].
        scope.launch {
            AppSettings.audioCacheLimitBytes.collect { maxBytes ->
                evictor.maxBytes = maxBytes
                evictor.applyNow(cache)
            }
        }
    }

    /**
     * Moves a cache left in `cacheDir` by an older build to [dir], keeping
     * every track in it. A rename within app storage, so instant and free; the
     * index survives with it, because [SimpleCache] keys its database tables on
     * the uid file inside the directory. Should the rename fail, the old copy
     * is deleted rather than left for the system to find.
     */
    private fun migrateFromCacheDir(legacy: File, dir: File, databaseProvider: StandaloneDatabaseProvider) {
        if (!legacy.isDirectory) return
        if (!dir.exists()) {
            dir.parentFile?.mkdirs()
            if (legacy.renameTo(dir)) {
                TrackLog.d(TAG, "moved the song cache out of the system-clearable cache directory")
                return
            }
        }
        runCatching { SimpleCache.delete(legacy, databaseProvider) }
            .onFailure { legacy.deleteRecursively() }
    }

    /** Drops everything on disk. The listener asked; no grace period. */
    fun clear(onComplete: () -> Unit = {}) {
        cancel()
        // The bookkeeping describes bytes that are about to stop existing: a
        // one-round-per-track claim over an entry that just got deleted starts
        // nothing on the next switch until the wait's settle pass evicts it,
        // a remembered `want` is a size for a file that is gone, and the key
        // memo lists keys with nothing behind them. Cleared with the disk so
        // the first switch after a wipe asks for its head from a clean slate —
        // [discardBadRendition] clears one track's claim for the same reason.
        analysisHeads.clear()
        analysisHeadsInFlight.clear()
        analysisHeadWant.clear()
        renditionKeys.clear()
        scope.launch {
            // Downloads are the listener's saved copies and stay; the ordinary
            // cache is freed as asked.
            cache.keys.toList().forEach { key ->
                if (!isPinnedDownloadKey(key)) runCatching { cache.removeResource(key) }
            }
            readModes.clear()
            bypassKeys.clear()
            _contentsChanged.value++
            withContext(Dispatchers.Main) { onComplete() }
        }
    }

    /**
     * Throws away everything held for the track [uri] plays, so the next open
     * fetches it again from the top.
     *
     * For when what is on disk is the problem rather than the network: a
     * half-written entry, or one filled from two different files and now
     * unreadable at the seam. Nothing here can tell which of those it is
     * looking at, so every rendition of the track goes — the `#alt` and
     * `#hifi` siblings as well as the entry named — and the cost is a
     * re-download rather than a track that cannot be played at all.
     *
     * A key still locked by a live reader can't be removed; that throw is
     * caught rather than prevented, because the alternative is holding a lock
     * of our own across the player's teardown.
     *
     * Runs on the caller's thread rather than off in [scope], so that a caller
     * about to re-open the track can be sure the old bytes are gone first.
     * Call it off the main thread.
     *
     * @param keepComplete spare every entry that is on disk in full. For a
     *   failure that was the network's rather than the file's — a dropped
     *   connection, an expired URL, no connection at all. A complete entry is
     *   never written to again, so it cannot be the half-filled seam this
     *   exists to clear, and throwing it away for a network error is how
     *   playing offline used to delete the very songs it was playing.
     */
    fun discard(uri: Uri, keepComplete: Boolean = false) {
        val exact = keyFactory.buildCacheKey(DataSpec(uri))
        val about = mediaIdIn(uri)
        val family = uri.getQueryParameter("v")?.let { videoId ->
            cache.keys.filter { it == videoId || it.startsWith("$videoId#") }
        } ?: emptyList()
        (family + exact).distinct().forEach { key ->
            if (keepComplete && isComplete(key)) {
                TrackLog.d(TAG, "kept complete cache entry $key through a network failure", about = about)
                return@forEach
            }
            if (liveKeys.isStandby(key) || hasAnyOpenHandle(key)) {
                TrackLog.d(TAG, "cache entry $key still in use; skipping discard", about = about)
                return@forEach
            }
            if (safeRemoveResource(key, allowLive = true)) {
                TrackLog.d(TAG, "discarded cache entry $key", about = about)
            } else {
                TrackLog.d(TAG, "cache entry $key still in use", about = about)
            }
        }
    }

    /**
     * Throws away only the rendition [uri] names, leaving the track's other
     * entries where they are.
     *
     * [discard]'s scorched-earth pass is right when what is on disk cannot be
     * trusted and there is no telling which entry is at fault. This is for the
     * case where there is: an upgrade that was fetched and then not used — an
     * audition that failed to prove itself, a swap the player put back — has
     * written a prefix of one file under the `#hifi` key and stopped. Left
     * there, the *next* upgrade of the same track keys to that same `#hifi`
     * entry, is served the abandoned prefix, and streams a different file into
     * the middle of it. Taking the whole family instead would throw away the
     * bytes of the stream still playing, which is the one thing that is
     * definitely fine.
     *
     * Runs on the caller's thread; call it off the main one.
     */
    fun discardRendition(uri: Uri) {
        val key = keyFactory.buildCacheKey(DataSpec(uri))
        if (safeRemoveResource(key)) {
            TrackLog.d(TAG, "discarded unused rendition $key", about = mediaIdIn(uri))
        } else {
            TrackLog.d(TAG, "rendition $key still in use", about = mediaIdIn(uri))
        }
    }

    /**
     * Throws away one named rendition of [uri] because its bytes cannot be
     * decoded, so the next attempt starts from a clean copy.
     *
     * The analyzer can tell a corrupt file from a merely incomplete one — a
     * container that reports two and a half minutes and decodes fourteen seconds
     * is not still downloading — but until this existed, knowing that led
     * nowhere. It recorded the rendition as bad and moved on, the bytes stayed on
     * disk looking complete, and every later attempt (including after a restart,
     * which clears that memory) re-read the same file and reached the same
     * answer. Two tracks were observed stuck that way permanently.
     *
     * Refuses to touch the rendition the player is currently reading from, whose
     * bytes are by definition fine — the decode that failed was of a *sibling*
     * copy. [Cache.removeResource] would also throw on the live entry's lock, but
     * relying on that would mean asking for playback's bytes to be deleted and
     * being saved by a race.
     *
     * Runs on the caller's thread; call it off the main one.
     *
     * @return true when the bytes are actually gone, which the caller must treat
     *   as "stop holding this key against the track" — a copy that no longer
     *   exists cannot be the reason to refuse the one replacing it.
     */
    fun discardBadRendition(uri: Uri, key: String): Boolean {
        if (!::cache.isInitialized) return false
        val about = mediaIdIn(uri)
        if (key == keyFactory.buildCacheKey(DataSpec(uri)) || isProtectedKey(key)) {
            TrackLog.d(TAG, "keeping undecodable rendition $key: it is in use", about = about)
            return false
        }
        return if (safeRemoveResource(key)) {
            TrackLog.d(TAG, "discarded undecodable rendition $key", about = about)
            // Deleting the bytes is only half of it. The head fetch runs once
            // per track per session, so without this the entry it just made
            // room for is never refilled and the discard buys nothing.
            uri.getQueryParameter("v")?.let(analysisHeads::remove)
            true
        } else {
            TrackLog.d(TAG, "undecodable rendition $key still in use", about = about)
            false
        }
    }

    /**
     * The videoId behind a request. Playback asks through the custom scheme;
     * read-ahead builds the same URI, so both land on one cache entry.
     */
    private val keyFactory = CacheKeyFactory { spec -> phoneKey(spec) }

    private fun phoneKey(spec: androidx.media3.datasource.DataSpec): String =
        spec.uri.getQueryParameter("v")
            // A YouTube id can name several different recordings on disk: the
            // Opus rendition YouTube serves, whatever a source ranked above it
            // hands over instead — see [SourceResolver.substituteForYouTube] —
            // and the better copy that replaces *that* mid-track when one
            // turns up, see [QualityUpgrade]. Sharing one entry between them
            // survives neither a reorder nor a half-cached track: the next
            // play would serve a FLAC prefix and then stream Opus into the
            // middle of it. Each gets its own entry, and the duplication costs
            // a re-download rather than a corrupt file.
            //
            // Written as a `when` rather than a chain of `?.let`: the previous
            // form ended `cacheTag(...)?.let { return@let "$videoId#$it" }`,
            // where `return@let` binds to the *inner* lambda, not the outer
            // one it was meant for. The upgraded key was built, discarded as
            // an unused expression, and every upgraded track fell through to
            // the `#alt` entry belonging to the stream it had just replaced —
            // so a 320kbps AAC was written into the middle of a half-cached
            // WebM, which is the exact corruption the paragraph above exists
            // to prevent. It cost `IllegalStateException: No valid varint
            // length mask found` at the seam, and eight-second stalls before
            // that, when the swap blocked on a cache lock the outgoing reader
            // still held.
            ?.let { videoId ->
                // A played download is pinned to its plain videoId entry, whatever
                // the quality ceiling currently prefers. See [adaptForDownloadedPlayback].
                if (spec.uri.scheme == "cosbeats" && spec.uri.authority == "download") {
                    return@let videoId
                }
                val rendition = QualityUpgrade.cacheTag(spec.uri)
                when {
                    rendition != null -> "$videoId#$rendition"
                    SourceResolver.canSubstituteForYouTube() ->
                        "$videoId#alt".let { completeSibling(videoId, it) ?: it }
                    else -> completeSibling(videoId, videoId) ?: videoId
                }
            }
            // A source-backed track keys on the source and its track id alone.
            // The full URI would work but carries the title and artist used
            // for cross-source matching, and the same track queued from a row
            // that spelled either of them differently would then occupy a
            // second copy of itself on disk.
            ?: spec.uri.takeIf { it.authority == "source" }?.let { uri ->
                val source = uri.getQueryParameter("s")
                val track = uri.getQueryParameter("t")
                if (source != null && track != null) {
                    val base = "$source|$track"
                    QualityUpgrade.cacheTag(uri)?.let { "$base#$it" } ?: base
                } else {
                    null
                }
            }
            ?: spec.key
            ?: spec.uri.toString()

    /**
     * The complete copy of [videoId] the cache holds under a sibling key, when
     * [preferred] — the key the current settings name — holds nothing at all.
     *
     * Which key a track lands under depends on settings that can change after
     * it was cached: substitution on resolves and writes `videoId#alt`, and
     * turning it off moves the next play back to the plain `videoId`. Offline
     * that made a track the Cached songs folder lists — fully on disk — fail
     * to play at all, because the player asked for an empty entry and the
     * network to fill it was not there.
     *
     * Only for a copy that is complete: a complete entry is never written to
     * again, so reading it cannot start the mixed-file seam [phoneKey] keeps
     * renditions apart to prevent.
     *
     * Online it depends on the direction. With substitution on the preferred
     * `#alt` key keeps its own rendition — falling back to the plain entry
     * would hand back a YouTube Opus copy in place of the better one a source
     * would resolve. With substitution off the plain key would only ever
     * resolve the same YouTube stream, so a kept YouTube or JioSaavn copy
     * under `#alt` is taken online too. Measured: East Side Flow cached under
     * `#alt` while substitution was on, substitution then turned off — every
     * online play re-resolved through InnerTubeX and wrote a second,
     * byte-identical 3.8 MB itag 251 file under the plain key, while offline
     * plays came straight off disk.
     */
    private fun completeSibling(videoId: String, preferred: String): String? {
        if (!::cache.isInitialized) return null
        // Ahead of the connectivity check, which is a binder call: nearly every
        // open is of an entry that already holds something.
        if (cache.getCachedSpans(preferred).isNotEmpty()) return null
        val siblings = listOf(videoId, "$videoId$ALT_SUFFIX")
            .filter { it != preferred }
        if (isOffline()) return siblings.firstOrNull(::isComplete)
        if (preferred != videoId) return null
        return siblings.firstOrNull { key -> isComplete(key) && isKeptOrigin(key) }
    }

    /**
     * Whether [key]'s bytes came from YouTube or JioSaavn — see [Origin].
     * Anything else under `#alt` is left alone.
     */
    private fun isKeptOrigin(key: String): Boolean = runCatching {
        val origin = cache.getContentMetadata(key).get(META_ORIGIN, null as String?)
        origin == Origin.YOUTUBE.name || origin == Origin.JIOSAAVN.name
    }.getOrDefault(false)

    /**
     * Who filled the entry the player reads [uri] from, as [recordServed]
     * tagged it — null when nothing is cached for it, or the tag is missing.
     *
     * The one record of a track's provenance that outlives the process.
     * [StreamChoice] answers the same question only for a track resolved in
     * this one, and a track replayed from disk after a restart is never
     * resolved at all.
     */
    fun originOf(uri: Uri): Origin? {
        if (!::cache.isInitialized || uri.scheme != "cosbeats") return null
        val key = keyFactory.buildCacheKey(DataSpec(uri))
        return runCatching { cache.getContentMetadata(key).get(META_ORIGIN, null as String?) }
            .getOrNull()
            ?.let { name -> Origin.values().firstOrNull { it.name == name } }
    }

    /**
     * Whether [key] already holds bytes of YouTube's own stream.
     *
     * Such an entry may only be finished by YouTube. [CacheDataSource] serves
     * what is on disk without a resolve and calls the resolver only where the
     * bytes run out, so any other source answering that call is a different
     * file streamed into the middle of a WebM — the corruption [StreamChoice]
     * exists to prevent, reachable whenever [StreamChoice] has nothing to say:
     * after a restart, or once its choice has expired.
     */
    fun heldByYouTube(key: String?): Boolean {
        if (key == null || !::cache.isInitialized) return false
        return runCatching {
            cache.getCachedSpans(key).isNotEmpty() &&
                cache.getContentMetadata(key).get(META_ORIGIN, null as String?) == Origin.YOUTUBE.name
        }.getOrDefault(false)
    }

    /** Whether every byte of the entry [key] is on disk. */
    internal fun isComplete(key: String): Boolean = runCatching {
        val length = ContentMetadata.getContentLength(cache.getContentMetadata(key))
        length > 0 && cache.isCached(key, 0, length)
    }.getOrDefault(false)

    /**
     * Whether the device has no usable connection right now. Asked by the
     * places that must behave differently offline — choosing a cache entry,
     * and deciding whether a failed read means the bytes on disk are bad.
     */
    fun isOffline(): Boolean {
        if (!::appContext.isInitialized) return false
        val connectivity = appContext.getSystemService(ConnectivityManager::class.java) ?: return false
        val capabilities = runCatching { connectivity.getNetworkCapabilities(connectivity.activeNetwork) }
            .getOrNull()
        return capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) != true
    }

    /**
     * Which kind of server a cache entry's bytes came from, as recorded by
     * [recordServed].
     *
     * [YOUTUBE] and [JIOSAAVN] are always kept on disk once a track stops
     * playing — they are what the player reaches first, before any addon
     * has answered, so they are the copies worth having instantly next time.
     * Everything else — an addon's or a module's stream, a lossless upgrade
     * from one of them — is [OTHER]: kept when it is a whole audio file that
     * the track's own entry will read again, dropped by [dropForeignEntries]
     * otherwise. See [keepsAddonCopy]. None of it is read ahead whole the way
     * YouTube's and JioSaavn's are ([fetchWhole]): an addon's file is filled by
     * being played, past the head read-ahead takes so the next track can start
     * on time.
     *
     * The origin alone is not what the Cached songs folder shows. An entry is
     * listed only once the player has actually played the track from it
     * ([META_PLAYED]) — not for Automix's own YouTube Opus copy
     * ([META_ANALYSIS]), which is a separate download made for analysis even
     * while the track plays from JioSaavn or an addon, and not for read-ahead
     * of a track the queue never reached.
     */
    enum class Origin { YOUTUBE, JIOSAAVN, OTHER }

    /** One track in the Cached songs folder. */
    data class CachedSong(
        val song: Song,
        val origin: Origin,
        /** Bytes on disk across every kept rendition of the track. */
        val bytes: Long,
        /** When any of those bytes were last read or written, epoch millis. */
        val lastUsedMs: Long,
        /**
         * Whether one of those renditions is on disk from first byte to last —
         * what playing it with no connection, and saving it to Downloads
         * straight from the cache, both need. See [completeCopyOf].
         */
        val complete: Boolean,
    )

    private val _contentsChanged = MutableStateFlow(0)

    /** Bumped whenever the cache is emptied, so an open Cached songs folder can re-read itself. */
    val contentsChanged: StateFlow<Int> = _contentsChanged.asStateFlow()

    /**
     * What the queue said about the tracks the cache is about to hold.
     *
     * The resolver seam [recordServed] runs at only has a DataSpec in hand —
     * a read-ahead URI is nothing but a video id — so the title and artwork
     * the folder shows are noted here by the player as tracks are queued
     * up and become current. Bounded: only tracks near the playhead are ever
     * being written.
     */
    private val notedSongs = ConcurrentHashMap<String, Song>()

    /**
     * Tracks that have become current this session — the ones playback has
     * really played. Read by [recordServed] for entries whose first bytes
     * arrive after the track became current.
     */
    private val playedIds = ConcurrentHashMap.newKeySet<String>()

    /**
     * Remembers [songs]' metadata for the cache entries they are about to
     * fill, and backfills it into any entry already tagged without it.
     */
    fun noteSongs(songs: List<Song>) {
        val playable = songs.filter { it.localUri == null && it.videoId.isNotBlank() }
        if (playable.isEmpty()) return
        if (notedSongs.size > MAX_NOTED_SONGS) notedSongs.clear()
        playable.forEach { notedSongs[it.videoId] = it }
        if (!::cache.isInitialized) return
        scope.launch {
            val keys = cache.keys
            playable.forEach { song ->
                val base = cacheKeyBaseOf(song.videoId)
                keys.filter { it == base || it.startsWith("$base#") }.forEach { key ->
                    runCatching {
                        val meta = cache.getContentMetadata(key)
                        if (meta.get(META_ORIGIN, null as String?) == null) return@runCatching
                        if (meta.get(META_TITLE, null as String?) != null &&
                            meta.get(META_ART, null as String?) != null
                        ) {
                            return@runCatching
                        }
                        cache.applyContentMetadataMutations(
                            key,
                            ContentMetadataMutations().also { describe(it, song, null) },
                        )
                    }
                }
            }
        }
    }

    /**
     * The track [song] just became current, playing from [uri]: marks the
     * entry the player reads it from as played — see [Origin].
     *
     * The key comes from the same [keyFactory] the player's [CacheDataSource]
     * uses, so it names exactly the rendition playback is reading, never a
     * sibling copy something else wrote. A track replayed entirely from disk
     * never reaches [recordServed], so this is also what keeps such a replay
     * counted. If the entry doesn't exist yet, [recordServed] marks it as its
     * first bytes arrive.
     */
    fun notePlayed(song: Song, uri: Uri?) {
        if (song.localUri != null || song.videoId.isBlank()) return
        if (playedIds.size > MAX_NOTED_SONGS) playedIds.clear()
        playedIds += song.videoId
        noteSongs(listOf(song))
        if (!::cache.isInitialized || uri?.scheme != "cosbeats") return
        scope.launch {
            val key = keyFactory.buildCacheKey(DataSpec(uri))
            runCatching {
                val meta = cache.getContentMetadata(key)
                if (meta.get(META_ORIGIN, null as String?) == null) return@runCatching
                if (meta.get(META_PLAYED, null as String?) != null) return@runCatching
                cache.applyContentMetadataMutations(
                    key,
                    ContentMetadataMutations().set(META_PLAYED, "1"),
                )
            }
        }
    }

    /**
     * Tags the cache entry [spec] is filling with who is serving it.
     *
     * Called from the player's resolving data source, the one place where the
     * `cosbeats://` request and the real stream URL it resolved to are both in
     * hand — see PlaybackService. [CacheDataSource] has already put the cache
     * key it is writing under into [DataSpec.key], so the tag lands on exactly
     * the entry being filled, whichever rendition that is.
     *
     * Stored in the entry's own content metadata rather than a side table:
     * it is evicted, discarded and cleared together with the bytes it
     * describes, and there is nothing to keep in step.
     */
    fun recordServed(spec: DataSpec, servedUrl: String) {
        if (!::cache.isInitialized) return
        if (spec.uri.scheme != "cosbeats") return
        val mediaId = mediaIdIn(spec.uri) ?: return
        val key = spec.key ?: keyFactory.buildCacheKey(spec)
        val origin = originOf(spec.uri, mediaId, servedUrl)
        val streamId = streamIdentity(servedUrl)
        val analysis = AnalysisSource.requestsYouTubeOpus(
            spec.uri.getQueryParameter(AnalysisSource.OPUS_QUERY_PARAMETER),
        )
        recordServedForKey(
            key = key,
            mediaId = mediaId,
            origin = origin,
            streamId = streamId,
            position = spec.position,
            analysis = analysis,
            song = notedSongs[mediaId],
            uriForDescribe = spec.uri,
        )
    }

    internal fun recordServedForKey(
        key: String,
        mediaId: String,
        origin: Origin,
        streamId: String,
        position: Long,
        analysis: Boolean,
        song: Song? = notedSongs[mediaId],
        uriForDescribe: Uri? = null,
    ) {
        if (!::cache.isInitialized) return
        val existing = runCatching { cache.getContentMetadata(key) }.getOrNull()
        if (existing != null) {
            val previous = existing.get(META_STREAM_ID, null as String?)
            val hasSafeMeta = existing.get(META_CACHE_SAFE, null as String?) == "1"
            val cachedSpans = runCatching { cache.getCachedSpans(key) }.getOrNull().orEmpty()
            val hasBytes = cachedSpans.any { span -> span.isCached && span.length > 0 }
            val mismatched = hasBytes && (previous == null || !hasSafeMeta || previous != streamId)
            if (mismatched) {
                val length = runCatching {
                    ContentMetadata.getContentLength(existing)
                }.getOrDefault(C.LENGTH_UNSET.toLong())
                val complete = length > 0 &&
                    runCatching { cache.isCached(key, 0, length) }.getOrDefault(false)
                if (complete) {
                    TrackLog.w(
                        TAG,
                        "cache entry $key is complete and belongs to ${previous ?: "untagged"}; " +
                            "keeping it and refusing $streamId",
                        about = mediaId,
                    )
                    throw StreamMismatchException(
                        key = key,
                        mediaId = mediaId,
                        previous = previous,
                        incoming = streamId,
                        position = position,
                        complete = true,
                        message = "complete cache entry $key belongs to another stream",
                    )
                }
                TrackLog.w(
                    TAG,
                    "cache entry $key belongs to ${previous ?: "untagged"} (safe=$hasSafeMeta); " +
                        "refusing to append $streamId",
                    about = mediaId,
                )
                if (isPlaybackKey(key) || isProtectedKey(key)) {
                    onCacheInvalidation?.invoke(
                        CacheInvalidation(
                            mediaId = mediaId,
                            key = key,
                            position = position,
                            previous = previous,
                            incoming = streamId,
                            complete = false,
                        ),
                    )
                }
                // Never delete from inside resolving/open while CacheDataSource may hold a lock;
                // throw typed mismatch so playback stops/bypasses cleanly first.
                throw StreamMismatchException(
                    key = key,
                    mediaId = mediaId,
                    previous = previous,
                    incoming = streamId,
                    position = position,
                    complete = false,
                    message = "cache entry $key changed under open (${previous ?: "untagged"} -> $streamId)",
                )
            }
        }
        runCatching {
            val meta = cache.getContentMetadata(key)
            fun has(name: String) = meta.get(name, null as String?) != null
            val usedByPlayback = has(META_PLAYBACK) || !analysis
            val played = has(META_PLAYED) || (!analysis && mediaId in playedIds)
            val tagged = meta.get(META_ORIGIN, null as String?) == origin.name &&
                meta.get(META_MEDIA_ID, null as String?) == mediaId &&
                meta.get(META_STREAM_ID, null as String?) == streamId &&
                meta.get(META_CACHE_SAFE, null as String?) == "1" &&
                has(META_PLAYBACK) == usedByPlayback &&
                (usedByPlayback || has(META_ANALYSIS)) &&
                has(META_PLAYED) == played
            // Every re-open — a seek, a continuation fetch — passes through
            // here. Only write when something would actually change.
            if (tagged && (song == null || has(META_TITLE))) return
            cache.applyContentMetadataMutations(
                key,
                ContentMetadataMutations().also { mutations ->
                    mutations.set(META_ORIGIN, origin.name)
                    mutations.set(META_MEDIA_ID, mediaId)
                    mutations.set(META_STREAM_ID, streamId)
                    mutations.set(META_CACHE_SAFE, "1")
                    if (usedByPlayback) mutations.set(META_PLAYBACK, "1") else mutations.set(META_ANALYSIS, "1")
                    if (played) mutations.set(META_PLAYED, "1")
                    describe(mutations, song, uriForDescribe)
                },
            )
        }.onFailure {
            TrackLog.d(TAG, "could not tag cache entry $key: ${it.message}", about = mediaId)
        }
    }

    /**
     * A stable identity for the file behind [servedUrl], with the parts that
     * change on every resolve removed.
     *
     * YouTube and JioSaavn both sign URLs with expiring query parameters, so
     * the full URL is not an identity. The path identifies a catalogue file;
     * the retained query values identify a YouTube rendition (its `itag`,
     * MIME and length). CDN hosts are deliberately ignored because they
     * rotate for the same file. The result is stored beside the bytes and
     * compared before anything is appended.
     */
    internal fun streamIdentity(url: String): String {
        // java.net.URI rather than android.net.Uri: this is a pure identity
        // calculation, and keeping it free of Android stubs also makes it
        // directly testable on the JVM.
        val uri = runCatching { URI(url) }.getOrNull()
            ?: return url.substringBefore('?')
        val query = runCatching {
            uri.rawQuery.orEmpty()
                .split('&')
                .mapNotNull { part ->
                    val name = part.substringBefore('=', "").takeIf { it.isNotEmpty() }
                        ?: return@mapNotNull null
                    val raw = part.substringAfter('=', "")
                    val value = runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
                    name to value
                }
                .toMap()
        }.getOrDefault(emptyMap())
        // The host is deliberately not part of the identity: googlevideo
        // rotates rr1/rr2/... for the same file, and a CDN may do the same.
        // The path plus the values that describe the rendition identify it.
        // Signatures, tokens and expiry are ignored.
        val stable = listOf("itag", "mime", "clen", "dur", "lmt", "xtags")
        return buildString {
            append(uri.path.orEmpty())
            stable.forEach { name ->
                val value = query[name].orEmpty()
                if (value.isNotEmpty()) append('|').append(name).append('=').append(value)
            }
        }
    }

    /**
     * Whose file [servedUrl] is.
     *
     * The host settles it for the two kinds that are kept: YouTube only ever
     * hands out googlevideo URLs and JioSaavn its own CDN. The source that was
     * chosen is the fallback, for a JioSaavn URL on a host this doesn't know
     * — read in the same order the resolver answers in: an upgrade's stream,
     * then a source-backed track's own source, then the choice already
     * serving the track. Anything not positively one of the two is [Origin.OTHER].
     */
    private fun originOf(uri: Uri, mediaId: String, servedUrl: String): Origin {
        val host = runCatching { servedUrl.toUri().host }.getOrNull()?.lowercase(Locale.ROOT).orEmpty()
        if (host.endsWith("googlevideo.com") || host.endsWith("youtube.com")) return Origin.YOUTUBE
        if (host.endsWith("saavncdn.com") || host.endsWith("jiosaavn.com")) return Origin.JIOSAAVN
        return Origin.OTHER
    }

    /** Writes what the folder shows about a track into [mutations]. */
    private fun describe(mutations: ContentMetadataMutations, song: Song?, uri: Uri?) {
        val title = song?.title?.takeIf { it.isNotBlank() } ?: uri?.getQueryParameter("n")
        val artist = song?.artist?.takeIf { it.isNotBlank() } ?: uri?.getQueryParameter("a")
        val album = song?.albumName?.takeIf { it.isNotBlank() } ?: uri?.getQueryParameter("l")
        val duration = song?.durationText
            ?: uri?.getQueryParameter("d")?.toIntOrNull()?.let { "%d:%02d".format(Locale.ROOT, it / 60, it % 60) }
        title?.takeIf { it.isNotBlank() }?.let { mutations.set(META_TITLE, it) }
        artist?.takeIf { it.isNotBlank() }?.let { mutations.set(META_ARTIST, it) }
        album?.takeIf { it.isNotBlank() }?.let { mutations.set(META_ALBUM, it) }
        duration?.takeIf { it.isNotBlank() }?.let { mutations.set(META_DURATION, it) }
        song?.thumbnailUrl?.takeIf { it.isNotBlank() }?.let { mutations.set(META_ART, it) }
    }

    /**
     * Every track the player has played from YouTube or JioSaavn audio that is
     * still on disk, most recently used first — what the Cached songs folder
     * lists. Only the entries playback read from count; see [Origin].
     *
     * A track owns up to several entries (see [keyFactory]); they are folded
     * into one row. Spans are checked against the disk rather than trusted:
     * the system's "Clear cache" deletes the files underneath a running
     * [SimpleCache], which goes on believing in them until it next reads one.
     */
    suspend fun cachedSongs(): List<CachedSong> = withContext(Dispatchers.IO) {
        if (!::cache.isInitialized) return@withContext emptyList()
        class Entry(
            val origin: Origin,
            val meta: ContentMetadata,
            val bytes: Long,
            val touched: Long,
            val complete: Boolean,
        )
        val byTrack = LinkedHashMap<String, MutableList<Entry>>()
        for (key in cache.keys) {
            val meta = runCatching { cache.getContentMetadata(key) }.getOrNull() ?: continue
            val origin = meta.get(META_ORIGIN, null as String?)
                ?.let { runCatching { Origin.valueOf(it) }.getOrNull() }
                ?: continue
            if (meta.get(META_PLAYED, null as String?) == null) continue
            val mediaId = meta.get(META_MEDIA_ID, null as String?) ?: continue
            val spans = cache.getCachedSpans(key).filter { it.isCached && it.file?.exists() == true }
            val bytes = spans.sumOf { it.length }
            if (bytes <= 0L) continue
            val touched = spans.maxOf { it.lastTouchTimestamp }
            val length = ContentMetadata.getContentLength(meta)
            val complete = length > 0 && bytes >= length && cache.isCached(key, 0, length)
            byTrack.getOrPut(mediaId) { mutableListOf() } += Entry(origin, meta, bytes, touched, complete)
        }
        byTrack.map { (mediaId, entries) ->
            fun field(name: String): String? =
                entries.firstNotNullOfOrNull { it.meta.get(name, null as String?)?.takeIf(String::isNotBlank) }
            val bytes = entries.sumOf { it.bytes }
            val lastUsed = entries.maxOf { it.touched }
            val origin = entries.maxBy { it.bytes }.origin
            val complete = entries.any { it.complete }
            val noted = notedSongs[mediaId]
            val art = field(META_ART) ?: noted?.thumbnailUrl
                ?: mediaId.takeIf { SourceRegistry.parseTrackKey(it) == null }
                    ?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
            CachedSong(
                song = Song(
                    videoId = mediaId,
                    title = field(META_TITLE) ?: noted?.title?.takeIf(String::isNotBlank) ?: mediaId,
                    artist = field(META_ARTIST) ?: noted?.artist.orEmpty(),
                    thumbnailUrl = art,
                    durationText = field(META_DURATION) ?: noted?.durationText,
                    albumName = field(META_ALBUM) ?: noted?.albumName,
                    // The row's second line: where the copy came from, what
                    // it costs on disk, and — when only part of it is there —
                    // that it will need a connection to play to the end.
                    downloadFormat = listOfNotNull(
                        origin.label,
                        formatBytes(bytes),
                        appContext.getString(R.string.cached_song_partial).takeUnless { complete },
                    ).joinToString(" · "),
                    localDateAddedSeconds = lastUsed / 1000,
                ),
                origin = origin,
                bytes = bytes,
                lastUsedMs = lastUsed,
                complete = complete,
            )
        }.sortedByDescending { it.lastUsedMs }
    }

    /** Every cache key holding a rendition of [mediaId]; see [keyFactory]. */
    private fun keysOf(mediaId: String): List<String> {
        val base = cacheKeyBaseOf(mediaId)
        return cache.keys.filter { key ->
            key == base || key.startsWith("$base#") ||
                runCatching { cache.getContentMetadata(key).get(META_MEDIA_ID, null as String?) }
                    .getOrNull() == mediaId
        }
    }

    /**
     * Whether the cache holds any bytes of [mediaId] — what decides whether a
     * song's menu offers to remove it from the cache. Reads the index, so call
     * it off the main thread.
     */
    fun holds(mediaId: String): Boolean {
        if (!::cache.isInitialized || mediaId.isBlank()) return false
        return keysOf(mediaId).any { key -> cache.getCachedSpans(key).any { it.isCached } }
    }

    /**
     * Takes every rendition of [mediaId] off disk, and with it the track's row
     * in the Cached songs folder. The listener asked, from a song's menu or
     * the folder itself.
     *
     * A track that is playing right now keeps playing: the reader already has
     * its file open, and whatever it fetches after this is written back. It is
     * forgotten as played, though, so those bytes come back as ordinary cache
     * the folder does not list rather than undoing the removal in front of the
     * listener.
     *
     * @return how many entries went.
     */
    suspend fun remove(mediaId: String): Int = withContext(Dispatchers.IO) {
        if (!::cache.isInitialized || mediaId.isBlank()) return@withContext 0
        playedIds.remove(mediaId)
        analysisHeads.remove(mediaId)
        analysisHeadsInFlight.remove(mediaId)
        analysisHeadWant.remove(mediaId)
        renditionKeys.remove(mediaId)
        var removed = 0
        keysOf(mediaId).forEach { key ->
            if (isPinnedDownloadKey(key)) {
                TrackLog.d(TAG, "kept downloaded copy $key out of cache removal", about = mediaId)
                return@forEach
            }
            runCatching { cache.removeResource(key) }
                .onSuccess {
                    removed++
                    clearReadMode(key)
                }
                .onFailure { TrackLog.d(TAG, "cache entry $key still in use: ${it.message}", about = mediaId) }
        }
        TrackLog.d(TAG, "removed $removed cache entries at the listener's request", about = mediaId)
        _contentsChanged.value++
        removed
    }

    /** Whether [videoId]'s plain-key entry is a complete, readable audio file on disk. */
    internal fun isDownloadEntryIntact(videoId: String): Boolean =
        ::cache.isInitialized && isComplete(videoId) && containerOf(videoId) != null

    /**
     * Reconciles the persisted download list with the cache at startup and
     * deletes anything that is not a finished saved download — including the
     * partial entries a killed process left behind.
     *
     * @return the ids in [savedIds] that really hold a complete download.
     */
    internal fun reconcileDownloads(savedIds: List<String>): List<String> {
        if (!::cache.isInitialized) return emptyList()
        val wanted = savedIds.distinct()
        val valid = wanted.filter { id -> isDownloadEntryIntact(id) && metaDownloaded(id) }
        val validSet = valid.toSet()
        val keys = runCatching { cache.keys.toList() }.getOrDefault(emptyList())
        for (key in keys) {
            val meta = runCatching { cache.getContentMetadata(key) }.getOrNull() ?: continue
            val downloading = meta.get(META_DOWNLOADING, null as String?) == "1"
            val downloaded = meta.get(META_DOWNLOADED, null as String?) == "1"
            if (key in validSet) {
                if (downloading) {
                    runCatching {
                        cache.applyContentMetadataMutations(
                            key,
                            ContentMetadataMutations().remove(META_DOWNLOADING),
                        )
                    }
                }
                continue
            }
            if (downloading || downloaded) {
                runCatching { cache.removeResource(key) }
                TrackLog.d(TAG, "cleaned unfinished download entry $key", about = key)
            }
        }
        wanted.filterNot { it in validSet }.forEach { id ->
            val hasSpans = runCatching { cache.getCachedSpans(id).isNotEmpty() }.getOrDefault(false)
            if (hasSpans) runCatching { cache.removeResource(id) }
        }
        syncDownloadPins(validSet)
        return valid
    }

    private fun metaDownloaded(key: String): Boolean = runCatching {
        cache.getContentMetadata(key).get(META_DOWNLOADED, null as String?) == "1"
    }.getOrDefault(false)

    /**
     * Removes the saved YouTube copy of [videoId] after [Downloads] has
     * already dropped it from the saved list. Other renditions of the track
     * stay until their own cache lifecycle takes them.
     */
    internal fun removeDownloadEntry(videoId: String): Boolean {
        if (!::cache.isInitialized) return false
        pinnedDownloadKeys.remove(videoId)
        activeDownloadKeys.remove(videoId)
        val removed = runCatching { cache.removeResource(videoId) }.isSuccess
        readModes.remove(videoId)
        bypassKeys.remove(videoId)
        if (removed) _contentsChanged.value++
        return removed
    }

    /** Restores the rows of the Downloads folder, newest saved first. */
    internal suspend fun downloadedSongs(ids: List<String>): List<Song> = withContext(Dispatchers.IO) {
        if (!::cache.isInitialized) return@withContext emptyList()
        ids.mapNotNull { id ->
            if (!isDownloadEntryIntact(id)) return@mapNotNull null
            val meta = runCatching { cache.getContentMetadata(id) }.getOrNull()
            fun field(name: String): String? =
                meta?.get(name, null as String?)?.takeIf(String::isNotBlank)
            val art = field(META_ART) ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg"
            val addedMs = field(META_DOWNLOADED_AT)?.toLongOrNull()
            Song(
                videoId = id,
                title = field(META_TITLE) ?: id,
                artist = field(META_ARTIST).orEmpty(),
                thumbnailUrl = art,
                durationText = field(META_DURATION),
                albumName = field(META_ALBUM),
                localDateAddedSeconds = addedMs?.let { it / 1000L },
            )
        }
    }

    private fun markDownloadMetadataComplete(key: String, song: Song) {
        val existing = runCatching { cache.getContentMetadata(key) }.getOrNull()
        runCatching {
            cache.applyContentMetadataMutations(
                key,
                ContentMetadataMutations().also { m ->
                    if (existing?.get(META_ORIGIN, null as String?) == null) {
                        m.set(META_ORIGIN, Origin.YOUTUBE.name)
                    }
                    if (existing?.get(META_MEDIA_ID, null as String?) == null) {
                        m.set(META_MEDIA_ID, key)
                    }
                    m.set(META_CACHE_SAFE, "1")
                    m.set(META_PLAYBACK, "1")
                    m.set(META_DOWNLOADED, "1")
                    m.remove(META_DOWNLOADING)
                    m.set(META_DOWNLOADED_AT, System.currentTimeMillis().toString())
                    describe(m, song, null)
                },
            )
        }.onFailure {
            TrackLog.w(TAG, "could not finalize download metadata for $key: ${it.message}", about = key)
        }
    }

    /**
     * Downloads one YouTube track at standard quality into the app-private
     * cache under its plain videoId key, completely and with no network
     * shortcut around the save.
     *
     * This bypasses source substitution entirely: [StreamResolver.resolveForDownload]
     * picks a YouTube rendition independent of the playback quality setting,
     * and the bytes go through a dedicated OkHttp source rather than the
     * player's resolving upstream. Cancellation or any failure removes every
     * byte written for the entry, so a half copy never lingers. Progress is
     * reported as bytes fetched out of [total] (0..total).
     */
    internal suspend fun downloadTrack(
        song: Song,
        onProgress: (done: Long, total: Long) -> Unit,
    ) = withContext(Dispatchers.IO + TrackLog.about(song.videoId)) {
        val videoId = song.videoId
        if (videoId.isBlank() || SourceRegistry.parseTrackKey(videoId) != null ||
            videoId.startsWith("content://") || videoId.startsWith("file://") ||
            song.localUri != null
        ) {
            throw IOException("This track can't be downloaded")
        }
        if (!::cache.isInitialized) throw IOException("Song cache is not ready")
        val key = videoId
        beginDownloadKey(key)
        try {
            // A complete YouTube copy already on disk is adopted rather than
            // fetched again.
            if (isDownloadEntryIntact(key)) {
                markDownloadMetadataComplete(key, song)
                pinDownloadKey(key)
                onProgress(1L, 1L)
                return@withContext
            }
            // Let a live playback reader/writer release the entry first.
            while (hasAnyOpenHandle(key) || isProtectedKey(key)) {
                ensureActive()
                delay(DOWNLOAD_RETRY_DELAY_MS)
                if (isDownloadEntryIntact(key)) {
                    markDownloadMetadataComplete(key, song)
                    pinDownloadKey(key)
                    onProgress(1L, 1L)
                    return@withContext
                }
            }
            // Never resume an old partial: it may belong to another rendition.
            if (runCatching { cache.getCachedSpans(key).isNotEmpty() }.getOrDefault(false)) {
                runCatching { cache.removeResource(key) }
            }
            val stream = withTimeoutOrNull(DOWNLOAD_RESOLVE_TIMEOUT_MS) {
                resolveDownloadStream(videoId)
            } ?: throw IOException("Timed out finding a downloadable stream")
            val url = stream.url
            val headers = StreamResolver.mediaHeadersFor(url)
            val total = url.toUri().getQueryParameter("clen")?.toLongOrNull()?.takeIf { it > 0 }
                ?: StreamLengthProbe.bytesOf(SourceStream(url, headers = headers))
                ?: throw IOException("Could not determine download size")
            // Tag the entry before its first byte so a killed process can be
            // recognised and cleaned up on the next launch.
            runCatching {
                cache.applyContentMetadataMutations(
                    key,
                    ContentMetadataMutations().also { m ->
                        ContentMetadataMutations.setContentLength(m, total)
                        m.set(META_ORIGIN, Origin.YOUTUBE.name)
                        m.set(META_MEDIA_ID, key)
                        m.set(META_STREAM_ID, streamIdentity(url))
                        m.set(META_CACHE_SAFE, "1")
                        m.set(META_PLAYBACK, "1")
                        m.set(META_DOWNLOADING, "1")
                        m.remove(META_DOWNLOADED)
                    },
                )
            }.getOrElse { throw IOException("Could not prepare the download: ${it.message}", it) }
            val upstream = ChunkedDataSource.Factory(
                OkHttpDataSource.Factory(Http.client).setDefaultRequestProperties(headers),
                CHUNK_BYTES,
            )
            var position = 0L
            var retries = 0
            onProgress(0L, total)
            while (position < total) {
                ensureActive()
                while (hasAnyOpenHandle(key)) {
                    ensureActive()
                    delay(DOWNLOAD_RETRY_DELAY_MS)
                }
                val length = minOf(CHUNK_BYTES, total - position)
                if (cache.getCachedLength(key, position, length) >= length) {
                    position += length
                    onProgress(position, total)
                    continue
                }
                when (pullForDownload(upstream, key, url.toUri(), position, length, videoId)) {
                    AudioCache.PullResult.WROTE, AudioCache.PullResult.ALREADY_CACHED -> {
                        retries = 0
                        position += length
                        onProgress(position, total)
                    }
                    AudioCache.PullResult.CONTENDED, AudioCache.PullResult.UPSTREAM_FAILED -> {
                        if (++retries > DOWNLOAD_MAX_RETRIES) {
                            throw IOException("Download failed")
                        }
                        delay(DOWNLOAD_RETRY_DELAY_MS)
                    }
                }
            }
            if (!isDownloadEntryIntact(key)) throw IOException("The downloaded copy is incomplete")
            markDownloadMetadataComplete(key, song)
            pinDownloadKey(key)
            onProgress(total, total)
        } catch (t: Throwable) {
            // No half copies: abandon everything written for this download.
            withContext(NonCancellable) {
                endDownloadKey(key)
                if (key !in pinnedDownloadKeys) {
                    runCatching { cache.removeResource(key) }
                }
                readModes.remove(key)
                bypassKeys.remove(key)
            }
            throw t
        }
    }

    /**
     * YouTube's standard-quality download stream: Opus-in-WebM when offered,
     * otherwise AAC-in-MP4. Independent of the connection's playback ceiling.
     */
    private suspend fun resolveDownloadStream(videoId: String): StreamResolver.Stream {
        try {
            return StreamResolver.resolveForDownload(videoId, maxKbps = Int.MAX_VALUE)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // Fall through to AAC; some tracks have no WebM audio stream.
        }
        return StreamResolver.resolveForDownload(videoId, maxKbps = Int.MAX_VALUE, requireM4a = true)
    }

    /** Pulls one download chunk straight from the already-resolved YouTube URL. */
    private suspend fun pullForDownload(
        upstream: DataSource.Factory,
        cacheKey: String,
        uri: Uri,
        position: Long,
        length: Long,
        about: String,
    ): PullResult {
        if (cache.getCachedLength(cacheKey, position, length) >= length) return PullResult.ALREADY_CACHED
        val source = readAheadCacheFactory(upstream)
            .setCacheKeyFactory { cacheKey }
            .createDataSource()
        val spec = DataSpec.Builder()
            .setUri(uri)
            .setPosition(position)
            .setLength(length)
            .build()
        val writer = CacheWriter(source, spec, /* temporaryBuffer = */ null, /* listener = */ null)
        enterReadAhead(cacheKey)
        val outcome = try {
            runCatching {
                withContext(Dispatchers.IO) {
                    val handle = coroutineContext.job.invokeOnCompletion { writer.cancel() }
                    try {
                        writer.cache()
                    } finally {
                        handle.dispose()
                    }
                }
            }
        } finally {
            exitReadAhead(cacheKey)
        }
        return outcome.fold(
            onFailure = { error ->
                if (error is CancellationException) throw error
                TrackLog.d(
                    TAG,
                    "download chunk stopped for $cacheKey [$position, ${position + length}): ${error.message}",
                    about = about,
                )
                PullResult.UPSTREAM_FAILED
            },
            onSuccess = {
                val written = cache.getCachedLength(cacheKey, position, length)
                if (written < length) PullResult.CONTENDED else PullResult.WROTE
            },
        )
    }

    /**
     * One rendition of a track that is on disk in full, ready to be copied out
     * by [copyOut] — see [completeCopyOf].
     */
    class CompleteCopy(
        internal val key: String,
        val length: Long,
        /** The file extension its container is saved under: `webm`, `m4a` or `flac`. */
        val extension: String,
        val mimeType: String,
    )

    /**
     * The best complete copy of [mediaId] the cache holds, or null when none
     * is whole or its container is not one a download can be filed as.
     *
     * This is what lets the Cached songs folder save a track to Downloads
     * without the network — the bytes are already here, and fetching them
     * again would spend the listener's data on a file they have. The largest
     * complete rendition is taken, which across one track's renditions is the
     * highest quality. Legacy `#watch` entries from builds that had the watch
     * as a speaker are never offered: they were capped below what the phone
     * would keep.
     *
     * The container is read off the file's own first bytes rather than
     * inferred from where it came from: a substituted rendition can be any of
     * several, and a manifest cached by mistake must not become a `.flac`.
     */
    fun completeCopyOf(mediaId: String): CompleteCopy? {
        if (!::cache.isInitialized || mediaId.isBlank()) return null
        return keysOf(mediaId)
            .filterNot { it.endsWith("#watch") }
            // Never an addon's own file. Those are kept to be *played* — see
            // [keepsAddonCopy] — and an addon whose manifest says
            // `allowDownloads: 0` plays but does not download. Copying its file
            // out of the cache would be a download it was never asked about,
            // so the network route decides instead, where that rule is applied.
            .filterNot { key ->
                runCatching { cache.getContentMetadata(key).get(META_ORIGIN, null as String?) }
                    .getOrNull() == Origin.OTHER.name
            }
            .mapNotNull { key ->
                val length = runCatching { ContentMetadata.getContentLength(cache.getContentMetadata(key)) }
                    .getOrDefault(C.LENGTH_UNSET.toLong())
                if (length <= 0 || !cache.isCached(key, 0, length)) return@mapNotNull null
                val (extension, mime) = containerOf(key) ?: return@mapNotNull null
                CompleteCopy(key, length, extension, mime)
            }
            .maxByOrNull { it.length }
    }

    /** The container of the entry [key], from the magic at its very start. */
    private fun containerOf(key: String): Pair<String, String>? {
        val head = cache.getCachedSpans(key)
            .firstOrNull { it.position == 0L && it.isCached }
            ?.file
            ?.takeIf { it.exists() }
            ?: return null
        val magic = ByteArray(CONTAINER_MAGIC_BYTES)
        val read = runCatching { head.inputStream().use { it.read(magic) } }.getOrDefault(-1)
        if (read < magic.size) return null
        return cachedContainerOf(magic)
    }

    /**
     * Writes [copy] to [sink] from disk alone, never the network.
     *
     * Read through a [CacheDataSource] with no upstream at all, so a span that
     * has gone missing since [completeCopyOf] looked fails the copy instead of
     * being quietly filled from a stream that may be a different file.
     */
    suspend fun copyOut(
        copy: CompleteCopy,
        sink: java.io.OutputStream,
        onProgress: (written: Long, total: Long) -> Unit,
    ) = withContext(Dispatchers.IO) {
        // No upstream factory, so anything not on disk fails rather than streams.
        val source = CacheDataSource.Factory().setCache(cache).createDataSource()
        val spec = DataSpec.Builder()
            .setUri("cosbeats://cache".toUri())
            .setKey(copy.key)
            .setPosition(0)
            .setLength(copy.length)
            .build()
        enterReader(copy.key)
        try {
            source.open(spec)
            val buffer = ByteArray(COPY_BUFFER_BYTES)
            var written = 0L
            while (written < copy.length) {
                ensureActive()
                val read = source.read(buffer, 0, buffer.size)
                if (read == C.RESULT_END_OF_INPUT) break
                sink.write(buffer, 0, read)
                written += read
                onProgress(written, copy.length)
            }
            if (written < copy.length) {
                throw IOException("cached copy ended at $written of ${copy.length} bytes")
            }
        } finally {
            runCatching { source.close() }
            exitReader(copy.key)
        }
    }

    /**
     * Drops every entry an addon or module filled ([Origin.OTHER]) that cannot
     * be kept — see [keepsAddonCopy] — and every copy Automix downloaded for
     * analysis alone that playback never read, except the ones belonging to
     * [keep]: the tracks around the playhead, whose bytes are still being
     * read, seeked through and analysed.
     *
     * A complete addon copy stays, and plays straight off disk next time —
     * after a restart, or with no connection at all. What goes is what cannot
     * be finished safely: a partial addon file has nobody left to finish it
     * once its signed URL and its [StreamChoice] are gone, and the next
     * resolve may land on a different file and stream it into the middle.
     * Analysis results are kept in their own store, so the analysis-only
     * audio has done its job by then.
     *
     * @param keepAnalysis leaves the analysis-only copies alone, for a caller
     *   that is only after the addon entries — a lowered quality ceiling, which
     *   says nothing about Automix's YouTube Opus heads for the tracks ahead.
     */
    fun dropForeignEntries(keep: Set<String>, keepAnalysis: Boolean = false) {
        if (!::cache.isInitialized) return
        scope.launch {
            var dropped = 0
            cache.keys.toList().forEach { key ->
                val meta = runCatching { cache.getContentMetadata(key) }.getOrNull() ?: return@forEach
                val foreign = meta.get(META_ORIGIN, null as String?) == Origin.OTHER.name &&
                    !keepsAddonCopy(key)
                val analysisOnly = !keepAnalysis &&
                    meta.get(META_ANALYSIS, null as String?) != null &&
                    meta.get(META_PLAYBACK, null as String?) == null &&
                    meta.get(META_PLAYED, null as String?) == null
                if (!foreign && !analysisOnly) return@forEach
                val mediaId = meta.get(META_MEDIA_ID, null as String?)
                if (mediaId != null && mediaId in keep) return@forEach
                if (safeRemoveResource(key)) {
                    dropped++
                    mediaId?.let { id ->
                        analysisHeads.remove(id)
                        analysisHeadWant.remove(id)
                        renditionKeys.remove(id)
                    }
                } else {
                    TrackLog.d(TAG, "unkept cache entry $key still in use")
                }
            }
            if (dropped > 0) TrackLog.d(TAG, "dropped $dropped addon / analysis-only cache entries")
        }
    }

    /**
     * Whether the addon or module file under [key] is worth keeping once the
     * queue has moved past it. Three things, each ruling out a copy that would
     * do harm if it were read again:
     *
     *  - **Complete.** A whole entry is never written to again, so it can't
     *    become the mixed-file seam a partial one is.
     *  - **Not an upgrade's rendition.** A `#hifi` entry is reached only
     *    through the marked item that swapped it in, which no restored or
     *    newly queued item carries — kept, it would sit on disk unread.
     *  - **Audio, by its first bytes.** Tidal answers with a DASH manifest, and
     *    the XML lands under the track's own key; kept, the next play would
     *    read a manifest of expired segment URLs off disk as if it were the
     *    song. WebM, MP4 and FLAC pass, as [cachedContainerOf] reads them.
     */
    private fun keepsAddonCopy(key: String): Boolean =
        !key.contains("#hifi") && isComplete(key) && containerOf(key) != null

    /** The part of a cache key that names the track, before any `#rendition`; see [keyFactory]. */
    private fun cacheKeyBaseOf(mediaId: String): String =
        SourceRegistry.parseTrackKey(mediaId)?.let { (source, track) -> "$source|$track" } ?: mediaId

    private val Origin.label: String
        get() = when (this) {
            Origin.YOUTUBE -> "Standard"
            Origin.JIOSAAVN -> "High Quality"
            Origin.OTHER -> "Other"
        }

    private fun formatBytes(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1024) "%.1f GB".format(Locale.ROOT, mb / 1024) else "%.1f MB".format(Locale.ROOT, mb)
    }

    private const val META_ORIGIN = "bc_origin"
    private const val META_MEDIA_ID = "bc_media_id"
    /** Stable identity of the stream that wrote this entry — see [streamIdentity]. */
    private const val META_STREAM_ID = "bc_stream_id"
    /** Explicit v2 provenance marker written alongside [META_STREAM_ID] to quarantine legacy partials. */
    private const val META_CACHE_SAFE = "bc_cache_safe"
    private const val META_TITLE = "bc_title"
    private const val META_ARTIST = "bc_artist"
    private const val META_ALBUM = "bc_album"
    private const val META_DURATION = "bc_duration"
    private const val META_ART = "bc_art"

    /** Set once a non-analysis request — the player or its read-ahead — has read this entry. */
    private const val META_PLAYBACK = "bc_playback"

    /** Set on an entry Automix's analysis-only YouTube Opus fetch filled. */
    private const val META_ANALYSIS = "bc_analysis"

    /** Set once the player has played the track from this entry. */
    private const val META_PLAYED = "bc_played"

    /** Set on a finished in-app download (the plain videoId entry only). */
    private const val META_DOWNLOADED = "bc_downloaded"

    /**
     * Set before a download's first byte, so a process killed mid-write can
     * identify and delete the partial entry on the next launch.
     */
    private const val META_DOWNLOADING = "bc_downloading"
    private const val META_DOWNLOADED_AT = "bc_downloaded_at"
    private const val MAX_NOTED_SONGS = 256
    private const val COPY_BUFFER_BYTES = 64 * 1024

    private const val CACHE_DIR_NAME = "audio_cache"
    private const val LEGACY_CACHE_DIR_NAME = "audio"
    private const val CACHE_STATE_PREFS = "audio_cache_state"
    private const val KEY_CACHE_FORMAT = "cache_format"

    /**
     * Bumped only by a build whose keys or bytes the previous one's cache
     * cannot be read under. Bumping it empties the Cached songs folder for
     * everyone who updates, so it is not for ordinary releases.
     */
    private const val CACHE_FORMAT = 4
    private const val KEY_MATCHING_SCHEMA = "matching_schema"
    private const val MATCHING_SCHEMA = 2
    private const val ALT_SUFFIX = "#alt"

    /**
     * Wraps [upstream] so everything played is cached safely on the way through:
     * complete intact entries are served strictly via [CacheReadMode.CACHE_ONLY]
     * with zero network resolution, valid partial entries continue via
     * [CacheReadMode.READ_WRITE], and untrusted/locked conflicting partials
     * are discarded or bypassed before any lock is taken.
     * Local file and content URIs bypass disk caching to prevent redundant writes.
     */
    fun playbackFactory(upstream: DataSource.Factory): DataSource.Factory = DataSource.Factory {
        val cacheDs = cacheFactory(upstream).createDataSource()
        val cacheOnlyDs = cacheFactory(CacheOnlyUpstream).createDataSource()
        val upstreamDs = upstream.createDataSource()
        object : DataSource {
            private var activeDs: DataSource = cacheDs
            private var trackedReaderKey: String? = null

            override fun addTransferListener(transferListener: androidx.media3.datasource.TransferListener) {
                cacheDs.addTransferListener(transferListener)
                cacheOnlyDs.addTransferListener(transferListener)
                upstreamDs.addTransferListener(transferListener)
            }

            override fun open(dataSpec: DataSpec): Long {
                releaseTrackedReader()
                val playbackSpec = adaptForDownloadedPlayback(dataSpec)
                val scheme = playbackSpec.uri.scheme
                val isLocal = scheme == "file" || scheme == "content"
                val key = if (isLocal || !::cache.isInitialized) {
                    null
                } else {
                    playbackSpec.key ?: keyFactory.buildCacheKey(playbackSpec)
                }
                var mode = if (isLocal || key == null) {
                    CacheReadMode.BYPASS
                } else {
                    selectPlaybackMode(playbackSpec, key)
                }
                // A download still writing this entry must not be disturbed by
                // the player opening the same key; stream instead and let the
                // download finish (the next play uses the saved copy).
                if (mode != CacheReadMode.BYPASS && key != null &&
                    isActiveDownloadKey(key) && !isComplete(key)
                ) {
                    mode = CacheReadMode.BYPASS
                }
                activeDs = when (mode) {
                    CacheReadMode.CACHE_ONLY -> cacheOnlyDs
                    CacheReadMode.READ_WRITE -> cacheDs
                    CacheReadMode.BYPASS -> upstreamDs
                }
                if (key != null && mode != CacheReadMode.BYPASS) {
                    enterReader(key)
                    trackedReaderKey = key
                }
                return try {
                    activeDs.open(playbackSpec)
                } catch (t: Throwable) {
                    releaseTrackedReader()
                    throw t
                }
            }

            override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
                activeDs.read(buffer, offset, length)

            override fun getUri(): Uri? = activeDs.uri

            override fun getResponseHeaders(): Map<String, List<String>> = activeDs.responseHeaders

            override fun close() {
                try {
                    activeDs.close()
                } finally {
                    releaseTrackedReader()
                }
            }

            private fun releaseTrackedReader() {
                trackedReaderKey?.let {
                    exitReader(it)
                    trackedReaderKey = null
                }
            }
        }
    }

    private fun selectPlaybackMode(dataSpec: DataSpec, key: String): CacheReadMode {
        val about = mediaIdIn(dataSpec.uri)
        val pinnedStreamId = about?.let { StreamChoice.pinnedStreamId(it) }
        val isLocal = dataSpec.uri.scheme == "file" || dataSpec.uri.scheme == "content"
        return selectPlaybackModeForKey(
            key = key,
            about = about,
            position = dataSpec.position,
            pinnedStreamId = pinnedStreamId,
            isLocal = isLocal,
        )
    }

    /**
     * Which copy of a downloaded track a playback open should serve.
     *
     * Pure so the quality rule is unit-testable: Medium/Low, offline, an
     * explicit YouTube revert, or no high-quality source all go straight to
     * the saved copy. High Quality online keeps the JioSaavn-first path, and
     * only falls back to the saved copy when that source misses.
     */
    internal enum class DownloadPlaybackRoute { JIO_PINNED, DOWNLOAD_DIRECT, TRY_JIO_FIRST }

    internal fun chooseDownloadPlaybackRoute(
        quality: AudioQuality,
        offline: Boolean,
        jioEligible: Boolean,
        hasPinnedJio: Boolean,
        jioAlreadyAnswered: Boolean,
        directOriginal: Boolean,
    ): DownloadPlaybackRoute {
        if (offline || quality == AudioQuality.LOW || quality == AudioQuality.MEDIUM ||
            directOriginal || !jioEligible
        ) {
            return DownloadPlaybackRoute.DOWNLOAD_DIRECT
        }
        if (hasPinnedJio) return DownloadPlaybackRoute.JIO_PINNED
        if (jioAlreadyAnswered) return DownloadPlaybackRoute.DOWNLOAD_DIRECT
        return DownloadPlaybackRoute.TRY_JIO_FIRST
    }

    /**
     * Routes a downloaded track's open to the saved YouTube copy where the
     * quality rule allows it. Non-downloaded tracks pass through untouched.
     *
     * High Quality online still gives JioSaavn the same 2.5-second first
     * look playback's own resolver uses; a hit plays JioSaavn (pinned into
     * [StreamChoice]), a miss settles the track on its downloaded copy.
     */
    private fun adaptForDownloadedPlayback(dataSpec: DataSpec): DataSpec {
        if (!::cache.isInitialized) return dataSpec
        val uri = dataSpec.uri
        if (uri.scheme != "cosbeats" || uri.authority != "watch") return dataSpec
        val videoId = uri.getQueryParameter("v") ?: return dataSpec
        if (!Downloads.isSaved(videoId) || !isDownloadEntryIntact(videoId)) return dataSpec
        val directOriginal = uri.getQueryParameter(DIRECT_YOUTUBE_PARAMETER) == "1"
        val route = chooseDownloadPlaybackRoute(
            quality = AppSettings.effectiveAudioQuality,
            offline = isOffline(),
            jioEligible = SourceResolver.jioFirstEligible(),
            hasPinnedJio = StreamChoice.isSubstitute(videoId) && StreamChoice.of(videoId) != null,
            jioAlreadyAnswered = QualityUpgrade.hasAnsweredFor(videoId),
            directOriginal = directOriginal,
        )
        if (directOriginal) {
            // Same reset the resolver's direct-YouTube branch performs, since
            // this open deliberately bypasses that resolver.
            QualityUpgrade.forget(videoId)
            StreamChoice.forget(videoId)
            NerdStats.clearDeclared(videoId)
            NerdStats.recordSource(videoId, "Standard")
        }
        return when (route) {
            DownloadPlaybackRoute.JIO_PINNED -> dataSpec
            DownloadPlaybackRoute.DOWNLOAD_DIRECT -> downloadPlaybackSpec(dataSpec, videoId)
            DownloadPlaybackRoute.TRY_JIO_FIRST -> {
                val target = SourceResolver.targetIn(uri)
                val first = try {
                    runBlocking(TrackLog.about(videoId)) {
                        withTimeoutOrNull(SourceResolver.JIO_FIRST_TIMEOUT_MS) {
                            SourceResolver.jioFirst(target)
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    null
                }
                val wrongLength = first != null &&
                    SourceResolver.knownWrongLength(target.durationSec, first.durationSec)
                if (first != null && !wrongLength) {
                    NerdStats.onSourceStream(videoId, first.format, "High Quality")
                    NerdStats.recordSource(videoId, "High Quality")
                    StreamChoice.remember(videoId, first, substituted = true)
                    QualityUpgrade.markSettled(videoId)
                    TrackLog.d(TAG, "high-quality first: downloaded $videoId plays JioSaavn", about = videoId)
                    dataSpec
                } else {
                    QualityUpgrade.markSettled(videoId)
                    NerdStats.recordSource(videoId, "Standard")
                    TrackLog.d(
                        TAG,
                        "high-quality first missed for downloaded $videoId; playing the saved copy" +
                            if (wrongLength) " (JioSaavn copy had the wrong length)" else "",
                        about = videoId,
                    )
                    downloadPlaybackSpec(dataSpec, videoId)
                }
            }
        }
    }

    private fun downloadPlaybackSpec(dataSpec: DataSpec, videoId: String): DataSpec =
        dataSpec.buildUpon()
            .setUri("cosbeats://download?v=$videoId".toUri())
            .build()

    internal fun selectPlaybackModeForKey(
        key: String,
        about: String?,
        position: Long,
        pinnedStreamId: String?,
        isLocal: Boolean,
    ): CacheReadMode {
        if (key in bypassKeys) return CacheReadMode.BYPASS
        val existing = readModes[key]
        if (position > 0L && existing != null) {
            return existing
        }
        synchronized(policyLock) {
            if (key in bypassKeys) return CacheReadMode.BYPASS
            val snapshot = snapshotEntry(key)
            val openHandles = hasAnyOpenHandle(key)
            val decision = decideCacheRead(
                snapshot = snapshot,
                pinnedStreamId = pinnedStreamId,
                isBusy = openHandles,
                explicitBypass = false,
                isLocal = isLocal,
            )
            var chosenMode = decision.mode
            if (decision.discardBeforeOpen) {
                val removed = safeRemoveResource(key, allowLive = true)
                val stillPresent = runCatching { cache.getCachedSpans(key).isNotEmpty() }.getOrDefault(true)
                if (!removed || stillPresent) {
                    TrackLog.w(
                        TAG,
                        "cache policy key=$key discard failed (${decision.reason}); switching to BYPASS",
                        about = about,
                    )
                    bypassKeys += key
                    chosenMode = CacheReadMode.BYPASS
                } else {
                    TrackLog.d(
                        TAG,
                        "cache policy key=$key cleared stale entry (${decision.reason}); opening READ_WRITE",
                        about = about,
                    )
                }
            } else if (chosenMode == CacheReadMode.BYPASS && !isLocal) {
                bypassKeys += key
            }
            if (existing != chosenMode) {
                TrackLog.d(
                    TAG,
                    "cache policy key=$key mode=$chosenMode reason=${decision.reason} " +
                        "safe=${snapshot.hasSafeMeta} complete=${snapshot.isComplete}",
                    about = about,
                )
            }
            readModes[key] = chosenMode
            return chosenMode
        }
    }

    private fun snapshotEntry(key: String): CacheEntrySnapshot {
        val spans = runCatching { cache.getCachedSpans(key) }.getOrNull().orEmpty()
        val cachedSpans = spans.filter { it.isCached && it.length > 0L }
        val hasBytes = cachedSpans.isNotEmpty()
        val allSpansIntact = cachedSpans.all { span ->
            spanIntact(span.length, span.file?.takeIf { it.exists() }?.length())
        }
        val meta = runCatching { cache.getContentMetadata(key) }.getOrNull()
        val length = meta?.let {
            runCatching { ContentMetadata.getContentLength(it) }.getOrDefault(C.LENGTH_UNSET.toLong())
        } ?: C.LENGTH_UNSET.toLong()
        val complete = hasBytes && allSpansIntact && length > 0L &&
            runCatching { cache.isCached(key, 0L, length) }.getOrDefault(false)
        val hasSafeMeta = meta?.get(META_CACHE_SAFE, null as String?) == "1"
        val storedStreamId = meta?.get(META_STREAM_ID, null as String?)
        return CacheEntrySnapshot(
            hasBytes = hasBytes,
            isComplete = complete,
            allSpansIntact = allSpansIntact,
            hasSafeMeta = hasSafeMeta,
            storedStreamId = storedStreamId,
        )
    }

    /**
     * Pure decision function selecting the cache read policy for one open request.
     * Kept free of [SimpleCache] state so it can be unit tested exhaustively.
     */
    internal fun decideCacheRead(
        snapshot: CacheEntrySnapshot,
        pinnedStreamId: String?,
        isBusy: Boolean,
        explicitBypass: Boolean,
        isLocal: Boolean,
    ): CacheReadDecision {
        if (isLocal || explicitBypass) {
            return CacheReadDecision(
                mode = CacheReadMode.BYPASS,
                reason = if (explicitBypass) "explicit_bypass" else "local_uri",
            )
        }
        if (snapshot.isComplete && snapshot.allSpansIntact) {
            return CacheReadDecision(
                mode = CacheReadMode.CACHE_ONLY,
                reason = "complete_intact",
            )
        }
        if (!snapshot.hasBytes) {
            return CacheReadDecision(
                mode = CacheReadMode.READ_WRITE,
                reason = "empty_entry",
            )
        }
        if (!snapshot.allSpansIntact) {
            return if (!isBusy) {
                CacheReadDecision(
                    mode = CacheReadMode.READ_WRITE,
                    discardBeforeOpen = true,
                    reason = "truncated_span_discard",
                )
            } else {
                CacheReadDecision(
                    mode = CacheReadMode.BYPASS,
                    reason = "truncated_span_locked_bypass",
                )
            }
        }
        if (!snapshot.hasSafeMeta || snapshot.storedStreamId.isNullOrEmpty()) {
            return if (!isBusy) {
                CacheReadDecision(
                    mode = CacheReadMode.READ_WRITE,
                    discardBeforeOpen = true,
                    reason = "legacy_partial_discard",
                )
            } else {
                CacheReadDecision(
                    mode = CacheReadMode.BYPASS,
                    reason = "legacy_partial_locked_bypass",
                )
            }
        }
        if (pinnedStreamId != null && pinnedStreamId != snapshot.storedStreamId) {
            return if (!isBusy) {
                CacheReadDecision(
                    mode = CacheReadMode.READ_WRITE,
                    discardBeforeOpen = true,
                    reason = "pinned_mismatch_discard",
                )
            } else {
                CacheReadDecision(
                    mode = CacheReadMode.BYPASS,
                    reason = "pinned_mismatch_locked_bypass",
                )
            }
        }
        return CacheReadDecision(
            mode = CacheReadMode.READ_WRITE,
            reason = if (pinnedStreamId != null) "safe_partial_pin_match" else "safe_partial_unpinned",
        )
    }

    /**
     * Upstream used for [CacheReadMode.CACHE_ONLY] opens. Complete entries
     * must be satisfied purely from disk; hitting upstream (e.g., mid-play LRU
     * eviction) throws [CacheOnlyMissException] rather than opening network.
     */
    internal object CacheOnlyUpstream : DataSource.Factory {
        override fun createDataSource(): DataSource = object : DataSource {
            override fun addTransferListener(transferListener: androidx.media3.datasource.TransferListener) {}
            override fun open(dataSpec: DataSpec): Long {
                val key = dataSpec.key ?: runCatching {
                    if (::cache.isInitialized) keyFactory.buildCacheKey(dataSpec) else null
                }.getOrNull()
                throw CacheOnlyMissException(
                    key = key,
                    uri = dataSpec.uri,
                    position = dataSpec.position,
                    message = "cache-only entry missing range for ${key ?: dataSpec.uri} at ${dataSpec.position}",
                )
            }

            override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
                throw CacheOnlyMissException(
                    key = null,
                    uri = Uri.EMPTY,
                    position = 0L,
                    message = "cache-only entry lost span while reading",
                )

            override fun getUri(): Uri? = null
            override fun close() {}
        }
    }

    private fun cacheFactory(upstream: DataSource.Factory) = CacheDataSource.Factory()
        .setCache(cache)
        .setUpstreamDataSourceFactory(upstream)
        .setCacheKeyFactory(keyFactory)
        // A cache write that fails (full disk, evicted mid-write) should drop
        // to streaming, not surface as a playback error.
        .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

    /**
     * As [cacheFactory], minus [CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR] —
     * for [fetch] alone, never for playback.
     *
     * That flag exists so a playback read whose *write* fails still serves
     * the listener their audio; a read-ahead fetch has no listener to serve,
     * so hiding the same failure just spends their data reading bytes onto
     * the floor. Measured: read-ahead for a track the player had already
     * reached — its cache entry locked by the real reader, exactly the "lost
     * race" [fetchWhole] is meant to give up on cheaply — instead read a
     * full [CHUNK_BYTES] from the network on every one of [MAX_ATTEMPTS]
     * retries, because the flag turned the lock exception into a silent,
     * uncached pass-through rather than the failure [fetch]'s own
     * `runCatching` is written to catch. Nine megabytes on one ordinary,
     * unskipped track change, for a fetch that cached nothing and was always
     * going to. Without the flag, losing the race throws before a byte is
     * read, and every attempt past the first costs nothing.
     */
    private fun readAheadCacheFactory(upstream: DataSource.Factory) = CacheDataSource.Factory()
        .setCache(cache)
        .setUpstreamDataSourceFactory(upstream)
        .setCacheKeyFactory(keyFactory)

    /** Set once the player exists; read-ahead resolves streams the same way. */
    private var upstreamFactory: DataSource.Factory? = null

    fun setUpstream(factory: DataSource.Factory) {
        upstreamFactory = factory
    }

    private var job: Job? = null
    private var pendingQueue: List<String> = emptyList()

    /**
     * Gets the queue ahead of the one playing warmed up, in play order.
     *
     * The first id gets the full treatment: its opening onto disk first, so
     * it can start the moment it's reached, then the rest of it, so that
     * seeking around it is a disk read from the first second it plays. Only
     * that one track — never the one playing, and never bytes for anything
     * further out. Media3 locks a cache entry to a single writer and the
     * player holds that lock for as long as it is streaming the track — a
     * fetch aimed at the same entry is quietly served from the network and
     * written nowhere, spending the listener's data to cache precisely
     * nothing. Caching a track before it is reached gets the same result
     * without the contention. And full-track bytes for tracks that may never
     * be reached would spend real mobile data on nothing.
     *
     * The next [QUEUE_LOOKAHEAD] ids past that one get a lighter treatment:
     * just their stream URL resolved and held in [StreamResolver]'s own
     * cache, not their bytes. That's the gap a fast run of skips actually
     * falls into — the queue moving faster than a single-track read-ahead can
     * follow it — and a resolve is cheap enough that warming several at once
     * costs nothing worth guarding.
     *
     * Called freely; a call naming the same queue as the one already running
     * is left alone, and a different one replaces it outright, since on a run
     * of skips only wherever the listener actually lands is worth chasing.
     */
    fun prefetchQueue(upcoming: List<Upcoming>) {
        val mediaIds = upcoming.map { it.mediaId }
        if (mediaIds == pendingQueue) return
        android.util.Log.d("BCFetchDebug", "prefetchQueue: head ${pendingQueue.firstOrNull()} -> ${mediaIds.firstOrNull()}")
        pendingQueue = mediaIds
        job?.cancel()
        // Both halves of the read-ahead below go through [StreamResolver],
        // which speaks YouTube ids and nothing else. A source-backed track
        // handed to it resolves to a failure, so filtering here saves a dead
        // round trip per queued track rather than changing any outcome —
        // read-ahead for those is a separate job, and their servers are
        // typically a good deal closer than googlevideo anyway.
        //
        val videoIds = mediaIds.filter { SourceRegistry.parseTrackKey(it) == null }
        // With substitution possible, only the *bytes* half drops out. Read-
        // ahead builds its own spec below from an id alone and carries none of
        // the title and artist a substitution is matched on — so it resolves
        // to YouTube and would write Opus bytes into the very entry playback
        // is about to fill from a higher-ranked source, under the same key, at
        // whatever offset each of them happened to reach. Reading ahead for a
        // track and then corrupting it is worse than not reading ahead at all.
        //
        // The URL half is a different matter and was thrown out with it, at
        // real cost. Warming [StreamResolver]'s own cache writes nothing to
        // disk and cannot corrupt anything, and it is the difference between
        // the fallback starting instantly and starting with a full client walk
        // — measured at 7.9s. Since the fallback now races the module lookup
        // rather than waiting behind it, that walk is what a track waits on
        // whenever the modules are slow, and warming it here is what makes the
        // race worth running at all.
        val substitutable = SourceResolver.canSubstituteForYouTube()
        job = videoIds.firstOrNull()?.let { next ->
            val target = upcoming.firstOrNull { it.mediaId == next }?.target
            // A track the listener reverted plays from its own `#original`
            // rendition — see [OriginalVersion] — while read-ahead builds its
            // spec from an id alone and so writes under the plain key. Every
            // byte of that would land in an entry playback is never going to
            // read, and pinning a substitute for it would pin a source it is
            // never going to use. The URL half below is still worth having: a
            // reverted track resolves through YouTube, which is what it warms.
            val pinnedToYouTube = OriginalVersion.isPinned(next)
            scope.launch {
                // With substitution on, the *bytes* half above used to be
                // switched off outright, and the paragraph explaining why is
                // still correct as far as it goes: read-ahead resolving to
                // YouTube on its own would write Opus into the entry a
                // higher-ranked source is about to fill.
                //
                // What it treated as impossible was knowing the answer in
                // advance. A quick source can be asked *here* — see
                // [SourceResolver.prefetchSubstitute] — and once its stream is
                // recorded in [StreamChoice], the question stops being open:
                // every later resolve for this track, read-ahead's own included,
                // is held to that one stream. Both writers then agree on the
                // file and on the `#alt` key it lands under, which is exactly
                // the condition the byte half was missing.
                //
                // A source that is disabled, doesn't have the track, or fails
                // leaves nothing pinned, and this falls through to the same
                // URL-only warm-up it did before — YouTube resolves the track at
                // playback time as usual.
                // Not over an entry YouTube's own bytes already fill, from an
                // earlier play: the player reads that head straight off disk,
                // and the pin would then stream the substitute after it. That
                // track's way up is the second look — see [heldByYouTube].
                val nextWatch = "cosbeats://watch?v=$next".toUri()
                val initialKey = cacheKeyOf(nextWatch)
                val existingChoice = StreamChoice.of(next)
                val youTubeFilled = heldByYouTube(initialKey)
                val warmed = when {
                    existingChoice != null && StreamChoice.isSubstitute(next) -> {
                        TrackLog.d(
                            TAG,
                            "read-ahead reusing active pin for $next (${existingChoice.format.summary})",
                            about = next,
                        )
                        existingChoice
                    }
                    existingChoice != null -> null
                    !substitutable || target == null || pinnedToYouTube || youTubeFilled -> null
                    StreamChoice.substitutesRefused(next) -> null
                    isProtectedKey(initialKey) -> {
                        TrackLog.d(
                            TAG,
                            "read-ahead skipped substitute resolve for $next: key=$initialKey is live/locked",
                            about = next,
                        )
                        null
                    }
                    else -> {
                        val resolved = runCatching { SourceResolver.prefetchSubstitute(target) }
                            .onFailure { TrackLog.d(TAG, "warm-up substitute failed for $next: ${it.message}", about = next) }
                            .getOrNull()
                        resolved?.let { candidate ->
                            val (winner, stored) = StreamChoice.rememberIfAbsent(next, candidate, substituted = true)
                            if (!stored) {
                                TrackLog.d(TAG, "read-ahead adopting concurrent pin for $next", about = next)
                            }
                            winner
                        }
                    }
                }
                val cacheBytes = (
                    (substitutable && warmed != null) ||
                        (!substitutable && (existingChoice == null || !StreamChoice.isSubstitute(next)))
                    ) && !pinnedToYouTube
                if (cacheBytes) {
                    launch(TrackLog.about(next)) {
                        delay(PREFETCH_DELAY_MS)
                        // A manifest is not the audio file and has no total
                        // worth filling; caching it under the track's key is
                        // just a different way to hand the player the wrong
                        // bytes.
                        if (warmed != null && StreamContainer.isManifest(warmed.url)) {
                            TrackLog.d(
                                TAG,
                                "read-ahead for $next skipped: pinned stream is a manifest",
                                about = next,
                            )
                            return@launch
                        }
                        // Resolved once, then used for both the check and the
                        // write. With substitution on this is the `#alt` key,
                        // not the bare video id — see [ReadAhead].
                        val watch = "cosbeats://watch?v=$next".toUri()
                        val cacheKey = cacheKeyOf(watch)
                        if (isProtectedKey(cacheKey)) {
                            TrackLog.d(
                                TAG,
                                "read-ahead skipped for $next: key=$cacheKey is already live/locked",
                                about = next,
                            )
                            return@launch
                        }
                        // The pinned stream's own size, not YouTube's: a
                        // substituted JioSaavn file is a different file and can
                        // be a different length. [StreamLengthProbe] asks the
                        // server once for the total and never reads the body.
                        val total = if (warmed != null) {
                            runCatching { StreamLengthProbe.bytesOf(warmed) }.getOrNull()
                        } else {
                            runCatching { StreamResolver.contentLength(next) }.getOrNull()
                        }
                        TrackLog.d(
                            TAG,
                            "read-ahead plan for $next: key=$cacheKey total=${total ?: "?"}",
                            about = next,
                        )
                        val snapshot = snapshotEntry(cacheKey)
                        if (snapshot.isComplete && snapshot.allSpansIntact) {
                            return@launch
                        }
                        val held = heldSpanContentLength(cacheKey)
                        val untrustedPartial = snapshot.hasBytes && (!snapshot.hasSafeMeta || !snapshot.allSpansIntact)
                        val lengthMismatch = total != null && total > 0 && held > 0 && held != total
                        if (untrustedPartial || lengthMismatch) {
                            val storedIdentity = snapshot.storedStreamId
                            val pinnedIdentity = warmed?.url?.let(::streamIdentity)
                            TrackLog.w(
                                TAG,
                                "read-ahead for $next found stale/mismatched entry $cacheKey: " +
                                    "held=$held total=${total ?: "?"} safe=${snapshot.hasSafeMeta} " +
                                    "intact=${snapshot.allSpansIntact} entry=${storedIdentity ?: "untagged"} " +
                                    "pinned=${pinnedIdentity ?: "unknown"}",
                                about = next,
                            )
                            if (isProtectedKey(cacheKey) || hasAnyOpenHandle(cacheKey)) {
                                TrackLog.w(
                                    TAG,
                                    "read-ahead skipping discard of $cacheKey: held by live reader",
                                    about = next,
                                )
                                return@launch
                            }
                            if (!safeRemoveResource(cacheKey)) {
                                TrackLog.d(
                                    TAG,
                                    "read-ahead could not remove stale $cacheKey; skipping",
                                    about = next,
                                )
                                return@launch
                            }
                        }
                        // The probe above can take seconds. If the signed URL
                        // died or the choice was replaced in that time, stop:
                        // the next chunk would otherwise come from a different
                        // stream and be pinned into this entry.
                        if (!readAheadStillPinned(next, warmed?.url)) return@launch
                        if (isProtectedKey(cacheKey)) return@launch
                        val headResult = fetch(cacheKey, watch, 0, PRELOAD_BYTES)
                        if (headResult == PullResult.CONTENDED) {
                            TrackLog.d(
                                TAG,
                                "read-ahead deferred for $next: live player took lock on $cacheKey",
                                about = next,
                            )
                            return@launch
                        }
                        fetchWhole(ReadAhead(next, cacheKey, watch, total, warmed?.url))
                    }
                }
                launch {
                    delay(PREFETCH_DELAY_MS)
                    for (id in videoIds.take(QUEUE_LOOKAHEAD + 1).let { if (cacheBytes) it.drop(1) else it }) {
                        // A track already pinned to another source has no use
                        // for a YouTube URL: nothing will ask for one, and
                        // minting it spends a client walk to fill a cache entry
                        // that is never read.
                        if (id == next && warmed != null) continue
                        runCatching { StreamResolver.resolve(id) }
                            .onFailure { TrackLog.d(TAG, "queue warm-up skipped $id: ${it.message}", about = id) }
                        delay(QUEUE_RESOLVE_STAGGER_MS)
                    }
                }
            }
        }
    }

    /**
     * A queued track as read-ahead needs it.
     *
     * [target] is what a cross-source match is made on, and read-ahead cannot
     * reach it any other way: it runs for tracks that are not the current item,
     * so the session's metadata is the wrong track's, and the plain
     * `cosbeats://watch?v=…` URI it builds for itself carries an id and nothing
     * else. It rides along from the queue instead — see
     * [PlaybackService.prefetchAround][com.cosbeats.music.playback.PlaybackService].
     */
    data class Upcoming(val mediaId: String, val target: TrackMatcher.Target)

    /**
     * A read-ahead with the two facts that used to be guessed at differently
     * by its check and its write: the exact cache key the player will read,
     * and how many bytes the file behind it actually has.
     *
     * The version this replaces passed only a video id to [fetch] and
     * [fetchWhole]. With substitution on, [phoneKey] writes a pinned source's
     * bytes under `videoId#alt` while those methods checked
     * `cache.getCachedBytes(videoId, …)` — so every probe saw an empty entry,
     * the real ranges were never pulled, and the track went to the player with
     * only its opening on disk. That is the log that started this: five
     * `[0, 65536)` fetches in 0ms and then "stopped short of caching in full".
     */
    private data class ReadAhead(
        val mediaId: String,
        val cacheKey: String,
        val uri: Uri,
        /** Total bytes of the stream named by [uri], when it could be measured. */
        val totalBytes: Long?,
        /**
         * The pinned URL the bytes are supposed to come from, when one was
         * pinned. Every chunk is checked against it: if the choice expired or
         * was replaced, the resolver would happily hand back YouTube's Opus
         * for the next chunk, and [pull] would write it into the pinned
         * `#alt` entry. That is the mixed-file seam in a new costume.
         */
        val sourceUrl: String? = null,
    )

    /**
     * Nothing to read ahead for once playback stops. The queue is cleared with
     * the job, so resuming starts the fetch again rather than being mistaken
     * for one already in hand.
     */
    fun cancel() {
        pendingQueue = emptyList()
        job?.cancel()
        job = null
    }

    /**
     * Gets the whole of [target] onto disk, a range at a time.
     *
     * Progress is measured rather than assumed: a pass that caches nothing
     * means the entry is held by another writer — the listener has skipped
     * ahead and the player now owns this track — so there is no point hammering
     * it. A few spaced retries cover the hand-over, and then it is left alone.
     */
    /**
     * Whether the URL [sourceUrl] names is still the one [mediaId] is pinned
     * to. A null [sourceUrl] means the read-ahead is for YouTube's own stream,
     * which needs no pin. See [ReadAhead.sourceUrl].
     */
    private fun readAheadStillPinned(mediaId: String, sourceUrl: String?): Boolean {
        if (sourceUrl == null) return true
        val current = StreamChoice.of(mediaId)?.url
        if (current == sourceUrl) return true
        TrackLog.d(
            TAG,
            "read-ahead for $mediaId stopped: its pinned source is gone or has changed",
            about = mediaId,
        )
        return false
    }

    private suspend fun fetchWhole(target: ReadAhead) {
        if (!readAheadStillPinned(target.mediaId, target.sourceUrl)) return
        // The pinned stream's size is the one that matters. Asking
        // [StreamResolver] here was the second half of the original bug: it
        // only knows googlevideo's `clen`, so a pinned JioSaavn file was
        // measured as a YouTube one. If the source did not say, the head fetch
        // may have recorded the real length against the entry instead.
        val total = target.totalBytes ?: contentLengthOfKey(target.cacheKey)
        if (total <= 0) {
            TrackLog.d(
                TAG,
                "read-ahead for ${target.mediaId} could not be sized; leaving the head only",
                about = target.mediaId,
            )
            return
        }
        var contendedAttempts = 0
        repeat(MAX_ATTEMPTS) {
            if (!readAheadStillPinned(target.mediaId, target.sourceUrl)) return
            if (pendingQueue.firstOrNull() != target.mediaId) {
                TrackLog.d(
                    TAG,
                    "${target.mediaId} is no longer the read-ahead target; stopping",
                    about = target.mediaId,
                )
                return
            }
            if (isProtectedKey(target.cacheKey)) {
                if (contendedAttempts++ == 0) {
                    delay(RETRY_DELAY_MS)
                    return@repeat
                }
                TrackLog.d(
                    TAG,
                    "read-ahead deferred for ${target.mediaId}: live player owns ${target.cacheKey}",
                    about = target.mediaId,
                )
                return
            }
            when (cacheWholeOnce(target, total)) {
                PullResult.WROTE, PullResult.ALREADY_CACHED -> return
                PullResult.CONTENDED -> {
                    if (contendedAttempts++ == 0) {
                        delay(RETRY_DELAY_MS)
                        return@repeat
                    }
                    TrackLog.d(
                        TAG,
                        "read-ahead deferred for ${target.mediaId}: ${target.cacheKey} locked by reader",
                        about = target.mediaId,
                    )
                    return
                }
                PullResult.UPSTREAM_FAILED -> {
                    if (!readAheadStillPinned(target.mediaId, target.sourceUrl)) return
                    delay(RETRY_DELAY_MS)
                }
            }
        }
        TrackLog.d(
            TAG,
            "stopped short of caching ${target.mediaId} in full " +
                "(key=${target.cacheKey}, total=$total, held=${cache.getCachedLength(target.cacheKey, 0, total)})",
            about = target.mediaId,
        )
    }

    /** Performs one pass over missing spans of [target]. */
    private suspend fun cacheWholeOnce(target: ReadAhead, total: Long): PullResult {
        var position = 0L
        while (position < total) {
            if (pendingQueue.firstOrNull() != target.mediaId) return PullResult.UPSTREAM_FAILED
            if (!readAheadStillPinned(target.mediaId, target.sourceUrl)) return PullResult.UPSTREAM_FAILED
            if (isProtectedKey(target.cacheKey)) return PullResult.CONTENDED
            val length = minOf(CHUNK_BYTES, total - position)
            if (cache.getCachedLength(target.cacheKey, position, length) < length) {
                when (val result = fetch(target.cacheKey, target.uri, position, length)) {
                    PullResult.CONTENDED, PullResult.UPSTREAM_FAILED -> return result
                    PullResult.WROTE, PullResult.ALREADY_CACHED -> Unit
                }
            }
            position += length
        }
        return PullResult.WROTE
    }

    /**
     * Pulls [length] bytes of whatever [uri] names into the cache, under [uri]'s
     * own key rather than the plain videoId.
     *
     * For the opening of a rendition that is about to be swapped in — see
     * [PlaybackService][com.cosbeats.music.playback.PlaybackService]'s audition.
     * A player preparing a progressive source has to parse the container from
     * byte zero before it can seek anywhere, and for a FLAC that is not a few
     * bytes: STREAMINFO, the seek table, the tags and an embedded cover can run
     * to hundreds of kilobytes. Measured here, the audition itself cached only
     * `[0, 8192)` before seeking away to the playing position, so the real
     * player's very first read after the swap — the one nothing can start
     * without — was a cache miss and a round trip to the CDN, in silence.
     *
     * Call it *before* the audition rather than alongside: Media3 locks a cache
     * entry to one writer, and two writers on the same rendition means one of
     * them spends the listener's data caching nothing.
     */
    /**
     * What is actually on disk for [uri]'s rendition, as a log line.
     *
     * Here because "the audition cached it" is an assumption that has already
     * been wrong once, and the only place it can be checked is against the
     * cache itself: a swap that lands on bytes the audition was supposed to
     * have fetched looks, from the player's side, exactly like one that lands
     * on bytes it never reached.
     */
    fun cachedSummary(uri: Uri): String {
        val key = keyFactory.buildCacheKey(DataSpec(uri))
        val spans = cache.getCachedSpans(key).filter { it.isCached }
        if (spans.isEmpty()) return "$key holds nothing"
        val total = spans.sumOf { it.length }
        val ranges = spans.sortedBy { it.position }
            .joinToString(" ") { span ->
                val disk = span.file?.takeIf { it.exists() }?.length()
                val suffix = if (spanIntact(span.length, disk)) "" else " short: disk=${disk ?: 0}"
                "[${span.position},${span.position + span.length})$suffix"
            }
        return "$key holds ${total / 1024}kB in ${spans.size} spans: $ranges"
    }

    suspend fun warmRange(uri: Uri, position: Long, length: Long) {
        val key = keyFactory.buildCacheKey(DataSpec(uri))
        fetch(key, uri, position, length)
    }

    /**
     * Video ids whose analysis copy has already been asked for this session.
     *
     * A set, not a size: the fetch is sized once from the track's real length
     * rather than grown into over several rounds — see [analysisHeadSize].
     * Cleared for a track whose copy turns out to be undecodable, so discarding
     * it leads to a fresh pull rather than to nothing.
     */
    private val analysisHeads = ConcurrentHashMap<String, Boolean>()

    /** Video ids with a head fetch in the air, so a tick cannot stack another on top. */
    private val analysisHeadsInFlight = ConcurrentHashMap.newKeySet<String>()

    /**
     * How many bytes each track's last round asked for — the only way for
     * [awaitAnalysisHead] to tell a finished head from one the round left
     * part-written. See [alignmentHeadComplete].
     */
    private val analysisHeadWant = ConcurrentHashMap<String, Long>()

    /**
     * Pulls [uri]'s recording onto disk under the plain YouTube key, so Smart
     * Fade has something to measure; sized by [analysisHeadSize].
     *
     * ## Why the analyzer has to ask for this
     *
     * Nothing else fetches a track's opening early enough. The analyzer can only
     * read bytes some other part of the app happened to write, at the offsets it
     * happened to need, and neither of the two writers produces a head in time:
     *
     *  - Read-ahead's *byte* half is switched off outright whenever source
     *    substitution is on — see [prefetchQueue] — so a track that has never
     *    been played holds nothing at all until it starts playing. Measured, the
     *    next track's analysis then lands eleven to forty seconds late, which is
     *    after the transition it was meant to inform and sometimes after the
     *    track has started.
     *  - A quality upgrade fetches its rendition from the swap point onward, so
     *    the upgraded copy's first seconds are a region nothing downloads on its
     *    own, and the copy it replaced is discarded. A track that plays lossless
     *    from the start is therefore permanently unmeasurable however long it
     *    sits in the cache.
     *
     * ## Why this one is safe when [prefetchQueue]'s bytes are not
     *
     * The hazard read-ahead was disabled over is a key that disagrees with its
     * contents. [keyFactory] decides between `videoId` and `videoId#alt` from
     * the *global* substitution setting rather than from what a request actually
     * resolved to, so a fetch built from an id alone — which always resolves to
     * YouTube, carrying none of the title and artist a substitution is matched
     * on — wrote Opus bytes into the entry playback was filling from another
     * source. That is what produced `No valid varint length mask found` at the
     * seam.
     *
     * Here the key is pinned to the plain videoId rather than derived, so the
     * bytes and the entry they land in are both unambiguously YouTube's, and the
     * `#alt` and `#<rendition>` entries are untouched. The analyzer reaches this
     * copy through [renditionsOf] and cross-checks its container duration before
     * borrowing a beat grid across renditions, so a substituted source that
     * turns out to be a different cut is caught there.
     *
     * ## Why it fetches once, at full size
     *
     * An earlier version started at a megabyte and grew the request on each
     * later call, so that a track whose first attempt did not decode was not
     * stuck forever. That cured the dead end and caused a worse fault: every
     * round resolves the stream again, and the second round skips what is
     * already cached and writes the *remainder of a different rendition* into the
     * same entry. See [analysisHeadSize].
     *
     * The dead end it was solving is now answered from the other side. A copy
     * that cannot be decoded is deleted rather than remembered — see
     * [discardBadRendition] — which both frees the entry and re-arms this, so the
     * retry is a clean pull instead of a larger read of the same bad bytes.
     *
     * A no-op for anything that isn't a YouTube-backed track.
     */
    /**
     * Enough of a YouTube Opus head to decode the opening window
     * [com.cosbeats.music.playback.smart.VersionAudioAligner] measures.
     */
    const val MIN_ALIGNMENT_PREFIX_BYTES = 800L * 1024

    /**
     * How many passes [awaitAnalysisHead] may start at a head. One is the
     * normal case; the rest exist for a round that ends part-written, which is
     * the failure worth spending a fetch on again.
     */
    private const val MAX_ALIGNMENT_HEAD_ROUNDS = 3

    /**
     * Gap kept before a retry claims the track again. Claiming and registering
     * the claim are two statements in [requestAnalysisHead]; without a gap, a
     * wait that looked between them could take the claim away and set off a
     * second fetch alongside the one it was trying to join.
     */
    private const val HEAD_ROUND_SETTLE_MS = 500L

    /**
     * Pulls the analysis head for [uri] if needed and waits until enough of
     * the opening is on disk to align two versions of a track.
     *
     * "Enough" is the whole opening a round asked for, or
     * [MIN_ALIGNMENT_PREFIX_BYTES] for a head that was grown elsewhere. What it
     * deliberately does *not* accept is part of a round that gave up halfway —
     * a head that decodes for a handful of seconds caps how far the two cuts
     * may be slid against each other, so a thirty-second difference comes back
     * as an eight-second search reporting whatever noise it found. Handing
     * that over as a measurement is how a swap ends up landing near the wrong
     * second while looking like it worked, so the wait pulls again instead.
     *
     * @return whether the opening is fully on disk, `false` once no further
     *   round can improve on it — the deadline passed, or
     *   [MAX_ALIGNMENT_HEAD_ROUNDS] rounds all came up short.
     */
    suspend fun awaitAnalysisHead(uri: Uri, timeoutMs: Long = 20_000L): Boolean {
        if (!::cache.isInitialized) return false
        val videoId = uri.getQueryParameter("v") ?: return false
        if (alignmentHeadComplete(videoId)) return true
        val opus = AnalysisSource.opusUri(videoId).toUri()
        // A previous round that wrote nothing would otherwise block retries
        // for the rest of the session.
        if (videoId !in analysisHeadsInFlight) {
            analysisHeads.remove(videoId)
        }
        requestAnalysisHead(opus)
        var rounds = 1
        var askedAt = SystemClock.elapsedRealtime()
        val deadline = askedAt + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            if (alignmentHeadComplete(videoId)) return true
            if (videoId !in analysisHeadsInFlight) {
                if (rounds >= MAX_ALIGNMENT_HEAD_ROUNDS) return alignmentHeadComplete(videoId)
                val now = SystemClock.elapsedRealtime()
                if (now - askedAt >= HEAD_ROUND_SETTLE_MS) {
                    // A round that got as far as its lock probe — the few
                    // dozen kilobytes written before the stream underneath
                    // them was refused — used to count as bytes on disk and
                    // block every later attempt, so the wait sat out the
                    // whole deadline against a head that was never going to
                    // grow and the switch went ahead unaligned. Below
                    // [MIN_ALIGNMENT_PREFIX_BYTES] there is nothing here a
                    // measurement can act on, so the round may try again, and
                    // each retry runs [clearPartialHead] first — which is what
                    // keeps a part-written entry from splicing two encodings.
                    // [MAX_ALIGNMENT_HEAD_ROUNDS] still bounds how often.
                    if (alignmentPrefixBytes(videoId) < MIN_ALIGNMENT_PREFIX_BYTES) {
                        analysisHeads.remove(videoId)
                        requestAnalysisHead(opus)
                        rounds++
                    }
                    askedAt = now
                }
            }
            delay(40)
        }
        return alignmentHeadComplete(videoId)
    }

    /**
     * Whether [videoId]'s opening is as complete as it is ever going to be:
     * past [MIN_ALIGNMENT_PREFIX_BYTES], or as much as the round asked for once
     * that round has stopped writing.
     *
     * [analysisHeadWant] is what was actually asked for, recorded when it was
     * asked, because the wait cannot otherwise tell "finished" from "stopped
     * early" — both look like bytes on disk.
     */
    private fun alignmentHeadComplete(videoId: String): Boolean {
        val held = alignmentPrefixBytes(videoId)
        if (held >= MIN_ALIGNMENT_PREFIX_BYTES) return true
        val want = analysisHeadWant[videoId] ?: return false
        if (videoId in analysisHeadsInFlight) return false
        return held >= want
    }

    /**
     * The figure [VersionAudioAligner] opens by: the largest same-source
     * (non-`#alt`) copy when it is big enough to measure, and the largest copy
     * of any kind otherwise. A substitute can be a different cut of the same
     * song, so it is only worth waiting on when nothing else is on disk — and
     * asking the same question here as there is what makes "ready" mean
     * "openable with exactly these bytes".
     */
    private fun alignmentPrefixBytes(videoId: String): Long {
        val watch = "cosbeats://watch?v=$videoId".toUri()
        val opus = AnalysisSource.opusUri(videoId).toUri()
        val renditions = renditionsOf(watch)
        val sameSource = renditions
            .filter { !it.key.endsWith("#alt") }
            .maxOfOrNull { it.cachedPrefix } ?: 0L
        if (sameSource >= MIN_ALIGNMENT_PREFIX_BYTES) return sameSource
        return maxOf(
            cachedPrefixBytes(opus),
            cachedPrefixBytes(watch),
            renditions.maxOfOrNull { it.cachedPrefix } ?: 0L,
        )
    }

    fun requestAnalysisHead(uri: Uri) {
        // Each of these gates used to stop a head dead with nothing in the
        // log to show for it: an unwired cache or upstream looked from the
        // outside exactly like a network that refuses everything.
        if (!::cache.isInitialized) {
            TrackLog.w(TAG, "analysis head for $uri not started: cache is not initialised")
            return
        }
        if (upstreamFactory == null) {
            TrackLog.w(TAG, "analysis head for $uri not started: no upstream yet")
            return
        }
        val videoId = uri.getQueryParameter("v") ?: return
        // One round per track per session, and it is sized correctly up front
        // rather than grown into. See [analysisHeadSize] for why growing it was
        // the wrong shape.
        if (analysisHeads.putIfAbsent(videoId, true) != null) return
        // Checked before the round is claimed, so the playback thread pays a set
        // lookup per tick rather than queueing coroutines four times a second on
        // top of a fetch that is still running.
        if (!analysisHeadsInFlight.add(videoId)) return
        scope.launch {
            try {
                val total = runCatching { StreamResolver.contentLength(videoId) }
                    .onFailure {
                        TrackLog.w(TAG, "contentLength failed for $videoId: ${it.message}", videoId)
                    }
                    .getOrNull() ?: 0L
                val want = analysisHeadSize(total)
                analysisHeadWant[videoId] = want
                TrackLog.w(
                    TAG,
                    "analysis head round for $videoId: total=$total want=$want " +
                        "held=${alignmentPrefixBytes(videoId)}",
                    videoId,
                )
                if (!clearPartialHead(videoId, want)) {
                    TrackLog.w(TAG, "analysis head round for $videoId skipped: partial is held elsewhere", videoId)
                    return@launch
                }
                fetch(
                    cacheKey = videoId,
                    // Do not inherit a JioSaavn/lossless StreamChoice from
                    // playback. The base key is reserved for the lightweight
                    // YouTube Opus copy used by Automix analysis.
                    uri = AnalysisSource.opusUri(videoId).toUri(),
                    position = 0,
                    length = want,
                )
                if (alignmentPrefixBytes(videoId) < MIN_ALIGNMENT_PREFIX_BYTES) {
                    // The plain Opus copy would not come: on the networks where
                    // its googlevideo resolve fails it never does, while
                    // playback of the very same track is unbothered because it
                    // reads whichever source the substitution chose — which is
                    // also exactly what the direction that *works* measures
                    // against. So when the pinned copy comes up short, pull
                    // that copy instead: alignment opens the fullest copy on
                    // disk anyway, and a failed head here otherwise costs the
                    // whole switch its smart align while the swap goes ahead
                    // regardless.
                    // The playback rendition's own key, which is `#alt…` when
                    // substitution is on — the same key [phoneKey] hands the
                    // player. Writing it under `videoId` would leave the copy
                    // playback actually reads unfilled.
                    val watch = "cosbeats://watch?v=$videoId".toUri()
                    pull(cacheKeyOf(watch), watch, 0, want)
                }
                if (total > 0) recordContentLength(videoId, total)
                val held = alignmentPrefixBytes(videoId)
                if (held < MIN_ALIGNMENT_PREFIX_BYTES) {
                    // The one line that says *this* fetch failed, as opposed to
                    // the read-ahead chatter around it: every cause below
                    // already logs its own message at debug, but nothing said
                    // where a round ended or what it had to work with.
                    TrackLog.w(
                        TAG,
                        "analysis head for $videoId came up short: " +
                            "held=$held want=$want total=$total " +
                            "(cause in the read-ahead lines around this one)",
                        videoId,
                    )
                }
            } finally {
                analysisHeadsInFlight.remove(videoId)
            }
        }
    }

    /**
     * How much of a track to pull for the analyzer, decided once from its real
     * size.
     *
     * This used to start at a megabyte and grow by [HEAD_ESCALATION] on each
     * later call, which was the wrong shape for a reason this file documents
     * elsewhere — see [discardRendition]. Each round resolves the stream again,
     * and YouTube does not promise the same rendition twice. Round one wrote a
     * megabyte of one encoding; round two skipped what was already cached and
     * wrote the *remainder of a different one* into the same entry. The result is
     * a contiguous, correctly sized, complete-looking file that decodes for a few
     * seconds and then stops at the seam — which is exactly what two tracks were
     * observed doing, one decoding 14.4s of a 153s container and another 35.5s of
     * 211.5s, both while the cache called them complete.
     *
     * One resolve, one range, one encoding. [StreamResolver] has the length
     * already, from resolving the stream, so asking first costs nothing.
     */
    private fun analysisHeadSize(total: Long): Long =
        if (total > 0) minOf(total, MAX_ANALYSIS_TRACK_BYTES) else MAX_ANALYSIS_HEAD_BYTES

    /**
     * Makes sure [videoId]'s entry is either empty or already covers [want]
     * before anything writes to it.
     *
     * A part-filled entry is the seam hazard in [analysisHeadSize] waiting to
     * happen: whatever is there came from an earlier resolve — a fetch this
     * session cancelled, or a round from a build that still escalated — and
     * filling the gap would splice a second encoding onto it. Cheaper to throw
     * the prefix away and pull one clean copy.
     *
     * @return false when the caller should not fetch: either the entry is
     *   already complete enough, or it is held by a live reader and cannot be
     *   cleared, in which case writing would create the very seam this avoids.
     */
    private fun clearPartialHead(videoId: String, want: Long): Boolean {
        val held = cache.getCachedBytes(videoId, 0, want)
        if (held <= 0L) return true
        if (held >= want) return false
        if (isProtectedKey(videoId) || hasAnyOpenHandle(videoId)) {
            TrackLog.d(TAG, "partial head for $videoId is in use; skipping clear", about = videoId)
            return false
        }
        return if (safeRemoveResource(videoId)) {
            TrackLog.d(TAG, "cleared partial analysis head for $videoId ($held of $want)", about = videoId)
            true
        } else {
            TrackLog.d(TAG, "partial head for $videoId is in use", about = videoId)
            false
        }
    }

    /**
     * Writes [videoId]'s real size into its cache metadata, which a bounded
     * fetch does not.
     *
     * Media3 records a resource's length from a response that describes the
     * whole resource. [requestAnalysisHead] asks for a megabyte, so the response
     * describes a megabyte, and the entry is left with no length at all — which
     * is not a cosmetic gap. Everything downstream divides by it: the analyzer
     * ranks renditions by how much *audio* each holds, so a length of zero makes
     * a freshly fetched head score zero seconds and lose to any sibling holding
     * a sliver of an unusable one. That is how a track whose opening had just
     * been downloaded went on reading as having nothing.
     *
     * Cheap because [StreamResolver] has the number already: it was read to
     * resolve the stream this fetch just pulled from.
     */
    private fun recordContentLength(videoId: String, total: Long) {
        if (ContentMetadata.getContentLength(cache.getContentMetadata(videoId)) > 0) return
        if (total <= 0) return
        runCatching {
            cache.applyContentMetadataMutations(
                videoId,
                ContentMetadataMutations().apply { ContentMetadataMutations.setContentLength(this, total) },
            )
        }.onFailure { TrackLog.d(TAG, "could not record length for $videoId: ${it.message}", about = videoId) }
    }

    /**
     * True once every byte of [uri]'s rendition is on disk.
     *
     * Automix's analyzer needs this before it can safely decode a track: a
     * partially fetched file may not even have a parsable container, and
     * analysing the head of a track whose tail hasn't arrived would produce a
     * grid for audio the listener will never reach through that transition.
     *
     * Reads the content length Media3 already recorded against this cache key
     * (from the upstream response, the first time anything read this rendition)
     * rather than re-deriving it per source type — unlike [cacheWholeOnce],
     * which only knows how to ask [StreamResolver] for a YouTube videoId's
     * length, this works for anything that has ever been opened through
     * [cacheFactory], YouTube or not.
     */
    fun isFullyCached(uri: Uri): Boolean {
        val contentLength = contentLengthOf(uri)
        if (contentLength <= 0) return false
        // [Cache.getCachedLength], not [Cache.getCachedBytes]. The latter counts
        // every cached byte in the span *however it is scattered*, so a
        // rendition with holes in it — which is the normal result of seeking
        // around a track while read-ahead fills the rest in behind you — reports
        // the same total as a complete one. The decoder does not skip holes: it
        // stops at the first, and the analyzer then reads the entire missing
        // remainder as trailing silence and places the mix-out anchor there.
        // That is how a four-minute track came to be analysed as ending at
        // 61 seconds and transitioned out of at 56. Contiguous-from-zero is what
        // "fully cached" was always meant to mean.
        return cachedPrefixBytes(uri) >= contentLength
    }

    /**
     * The full size of [uri]'s rendition in bytes, or 0 when it isn't known yet.
     *
     * Read from the content metadata Media3 recorded from the upstream response
     * the first time anything opened this rendition, so it is available well
     * before the bytes are.
     */
    fun contentLengthOf(uri: Uri): Long {
        if (!::cache.isInitialized) return 0L
        return contentLengthOfKey(keyFactory.buildCacheKey(DataSpec(uri)))
    }

    /** [contentLengthOf] for a cache key already resolved — see [phoneKey]. */
    private fun contentLengthOfKey(key: String): Long {
        if (!::cache.isInitialized) return 0L
        return ContentMetadata.getContentLength(cache.getContentMetadata(key)).coerceAtLeast(0L)
    }

    /**
     * Content length for [key] only when actual cached spans exist on disk, so
     * metadata-only index rows (`exo_len` with 0 spans) do not trigger false
     * length-mismatch discards in read-ahead.
     */
    internal fun heldSpanContentLength(key: String): Long {
        if (!::cache.isInitialized) return 0L
        val spans = runCatching { cache.getCachedSpans(key) }.getOrNull().orEmpty()
        val hasSpans = spans.any { it.isCached && it.length > 0L }
        return resolveEffectiveContentLength(contentLengthOfKey(key), hasSpans)
    }

    /**
     * How many bytes of [uri]'s rendition are on disk *contiguously from the
     * start*, which is the only measure a head-only decode can act on: a
     * rendition holding its last megabyte and nothing else has plenty of cached
     * bytes and no parsable beginning.
     *
     * Zero when the rendition's length isn't known yet, when nothing is cached,
     * or when the cached region doesn't start at byte 0.
     */
    fun cachedPrefixBytes(uri: Uri): Long {
        if (!::cache.isInitialized) return 0L
        val key = keyFactory.buildCacheKey(DataSpec(uri))
        // Probed over a fixed span rather than the content length. The length is
        // only recorded once something has *opened* the rendition, and the whole
        // point of this measurement is a track nothing has opened yet — read-
        // ahead has written its opening bytes and nothing else has touched it.
        // Requiring the length here made this return zero for exactly the
        // tracks it exists to describe.
        val probe = contentLengthOf(uri).takeIf { it > 0 } ?: HEAD_PROBE_BYTES
        // Negative means "this many bytes of hole", i.e. position 0 isn't cached at all.
        return cache.getCachedLength(key, 0, probe).coerceAtLeast(0L)
    }

    /**
     * One rendition of a recording, as Automix's analyzer sees it.
     *
     * [key] is a cache key, not a URI: the point of this type is to name a
     * rendition the *player* is not using, which no URI in hand refers to.
     */
    data class Rendition(val key: String, val contentLength: Long, val cachedPrefix: Long) {
        val isComplete: Boolean get() = contentLength > 0 && cachedPrefix >= contentLength
    }

    /**
     * Every rendition of [uri]'s recording that is on disk, cheapest first.
     *
     * One videoId owns up to three cache entries — the Opus stream YouTube
     * serves, a substituted source's copy (`#alt`), and a quality upgrade
     * (`#<rendition>`); see [keyFactory]. They hold the same *music*, so an
     * analysis of any of them describes all of them, and analysing the smallest
     * one costs a fraction of what the largest does. This is what lets a track
     * be analysed off a 3 MB Opus stream that finished downloading a minute ago
     * instead of waiting on the 40 MB FLAC that replaced it.
     *
     * Ordered by size because decode time tracks bytes, and because the
     * lightest complete rendition is the one that was available earliest.
     *
     * Callers must still check the durations agree before treating two
     * renditions as interchangeable — see [TrackAnalyzer]. A `#alt` entry comes
     * from a different source and can be a different cut of the same song,
     * where a shared beat grid would put every anchor seconds off.
     */
    fun renditionsOf(uri: Uri): List<Rendition> {
        if (!::cache.isInitialized) return emptyList()
        val videoId = uri.getQueryParameter("v")
            ?: return listOfNotNull(renditionFor(keyFactory.buildCacheKey(DataSpec(uri))))
        return renditionKeysFor(videoId)
            .mapNotNull(::renditionFor)
            .sortedBy { it.contentLength }
    }

    /**
     * Which cache keys belong to [videoId], memoized.
     *
     * [SimpleCache.getKeys] copies the entire key set on every call, and this
     * runs on the main thread twice per crossfade tick — four times a second,
     * against a cache holding every track ever played. Which *renditions* exist
     * changes only when a new one starts downloading, so it is safe to hold for
     * a few seconds; how much of each is on disk is not memoized and is still
     * read fresh every time.
     */
    private fun renditionKeysFor(videoId: String): List<String> {
        val now = SystemClock.elapsedRealtime()
        renditionKeys[videoId]?.let { (at, keys) ->
            if (now - at < RENDITION_KEYS_TTL_MS) return keys
        }
        val keys = cache.keys.filter { it == videoId || it.startsWith("$videoId#") }
        // An empty answer is never remembered. The head round asks this
        // question a moment before it starts writing — to log `held=` — and
        // a five-second "no keys" memo taken then hides the very bytes it is
        // about to write from [renditionsOf], while [alignmentPrefixBytes]'s
        // direct reads see them the moment they land and open the gate. The
        // aligner, which goes only through this list, would then measure an
        // empty disk for the rest of the memo's life: the switch fails, the
        // retap five seconds later succeeds, and the wait in between is this
        // entry. Cold is the one state where the list is guaranteed to change
        // next, so cold is the one state that cannot be cached.
        if (keys.isNotEmpty()) {
            renditionKeys[videoId] = now to keys
        } else {
            renditionKeys.remove(videoId)
        }
        return keys
    }

    private val renditionKeys = ConcurrentHashMap<String, Pair<Long, List<String>>>()

    /** The cache key [uri] itself resolves to right now — the rendition the player is using. */
    fun cacheKeyOf(uri: Uri): String = keyFactory.buildCacheKey(DataSpec(uri))

    private fun renditionFor(key: String): Rendition? {
        val contentLength =
            ContentMetadata.getContentLength(cache.getContentMetadata(key)).coerceAtLeast(0L)
        val probe = contentLength.takeIf { it > 0 } ?: HEAD_PROBE_BYTES
        val prefix = cache.getCachedLength(key, 0, probe).coerceAtLeast(0L)
        return if (prefix <= 0L) null else Rendition(key, contentLength, prefix)
    }

    /**
     * A reader over one named [Rendition], whatever the player is currently
     * using.
     *
     * The key is pinned rather than derived, because [keyFactory] resolves a
     * YouTube URI to whichever rendition is live *now* — which is precisely the
     * heavy one this exists to avoid reading. The URI is still passed along for
     * [CacheDataSource] to open against; only the key decides which bytes come
     * back.
     */
    fun renditionDataSource(uri: Uri, rendition: Rendition): MediaDataSource =
        CacheMediaDataSource(
            CacheDataSource.Factory()
                .setCache(cache)
                .setUpstreamDataSourceFactory(NoUpstream)
                .setCacheKeyFactory { rendition.key }
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
                .createDataSource(),
            uri,
            readerKey = rendition.key,
        )

    /**
     * A random-access reader over [uri]'s cached bytes, for the analyzer to hand
     * to [android.media.MediaExtractor]. Null when the rendition isn't fully
     * cached yet — analysis always treats that as "not ready" rather than
     * reading a partial file.
     *
     * The returned source only ever reads from disk: its upstream throws if
     * touched at all, which should never happen once [isFullyCached] is true.
     * Callers must [MediaDataSource.close] it.
     */
    fun mediaDataSource(uri: Uri): MediaDataSource? {
        if (!isFullyCached(uri)) return null
        val key = keyFactory.buildCacheKey(DataSpec(uri))
        return CacheMediaDataSource(cacheFactory(NoUpstream).createDataSource(), uri, readerKey = key)
    }

    /**
     * The same reader over a rendition that is still downloading, for Smart
     * Fade's head-only pass.
     *
     * Nothing here truncates explicitly: a read into a region that hasn't
     * arrived reaches [NoUpstream], which throws, and [CacheMediaDataSource]
     * turns that into an end-of-stream. So a partially cached rendition presents
     * itself to [android.media.MediaExtractor] as a short file that stops where
     * the cache does, which is exactly what a head-only decode wants. Its
     * declared size is still the real one, so a container whose header describes
     * the whole track parses normally.
     *
     * Callers must check [cachedPrefixBytes] first — this only refuses the case
     * where the rendition has no beginning on disk at all. Callers must
     * [MediaDataSource.close] it.
     */
    fun headMediaDataSource(uri: Uri): MediaDataSource? {
        if (cachedPrefixBytes(uri) <= 0L) return null
        val key = keyFactory.buildCacheKey(DataSpec(uri))
        return CacheMediaDataSource(cacheFactory(NoUpstream).createDataSource(), uri, readerKey = key)
    }

    /**
     * Never fetches. For a fully cached rendition nothing should reach this; for
     * a partially cached one, throwing is how a read past the cached prefix
     * becomes an end-of-stream instead of a download.
     */
    private object NoUpstream : DataSource.Factory {
        override fun createDataSource(): DataSource = object : DataSource {
            override fun addTransferListener(transferListener: TransferListener) {}
            override fun open(dataSpec: DataSpec): Long =
                throw IOException("Automix analysis reads only cached bytes; no upstream is wired up")
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
                throw IOException("Automix analysis reads only cached bytes; no upstream is wired up")
            override fun getUri(): Uri? = null
            override fun close() {}
        }
    }

    /**
     * Adapts a Media3 [DataSource] (reading only from [cache]) to the
     * [MediaDataSource] interface [android.media.MediaExtractor] wants.
     *
     * Keeps the underlying source open across consecutive sequential reads —
     * the pattern MediaExtractor actually uses — and only reopens at a new
     * position when the read pattern jumps, e.g. a seek.
     */
    private class CacheMediaDataSource(
        private val dataSource: DataSource,
        private val uri: Uri,
        private val readerKey: String? = null,
    ) : MediaDataSource() {
        private var isOpen = false
        private var openPosition = -1L

        override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
            if (size == 0) return 0
            if (!isOpen || position != openPosition) {
                closeUpstream()
                readerKey?.let(::enterReader)
                val available = try {
                    dataSource.open(DataSpec.Builder().setUri(uri).setPosition(position).build())
                } catch (error: IOException) {
                    readerKey?.let(::exitReader)
                    return -1
                }
                isOpen = true
                openPosition = position
                if (available == 0L) return -1
            }
            val count = try {
                dataSource.read(buffer, offset, size)
            } catch (error: IOException) {
                closeUpstream()
                return -1
            }
            if (count == C.RESULT_END_OF_INPUT) {
                closeUpstream()
                return -1
            }
            openPosition += count
            return count
        }

        override fun getSize(): Long {
            closeUpstream()
            readerKey?.let(::enterReader)
            return try {
                dataSource.open(DataSpec(uri))
            } catch (error: IOException) {
                -1L
            } finally {
                runCatching { dataSource.close() }
                readerKey?.let(::exitReader)
            }
        }

        override fun close() {
            closeUpstream()
        }

        private fun closeUpstream() {
            if (isOpen) {
                runCatching { dataSource.close() }
                readerKey?.let(::exitReader)
                isOpen = false
            }
        }
    }

    /**
     * Pulls [length] bytes of whatever [uri] resolves to into [cacheKey].
     * [CacheWriter] fetches only the gaps, so a range already partly on disk —
     * from a track played earlier, or skipped back to — costs only the rest.
     *
     * [cacheKey] is the whole contract. It is both the key the "is this
     * already here" check reads and the key [pull] pins the writer to, so the
     * question "did it land?" is asked of the same entry that was written.
     * The version this replaces checked one key and let [keyFactory] choose
     * another at write time; with substitution on that meant checking
     * `videoId` while writing `videoId#alt`, which is why read-ahead
     * could report success in 0ms and still cache nothing.
     */
    private suspend fun fetch(
        cacheKey: String,
        uri: Uri,
        position: Long,
        length: Long,
    ): PullResult {
        if (upstreamFactory == null) return PullResult.UPSTREAM_FAILED
        if (isProtectedKey(cacheKey)) return PullResult.CONTENDED
        if (cache.getCachedLength(cacheKey, position, length) >= length) return PullResult.ALREADY_CACHED

        if (length > LOCK_PROBE_BYTES) {
            when (val probe = pull(cacheKey, uri, position, LOCK_PROBE_BYTES)) {
                PullResult.CONTENDED -> {
                    val claimed = cache.getCachedLength(cacheKey, position, LOCK_PROBE_BYTES)
                    TrackLog.d(
                        TAG,
                        "read-ahead could not claim $cacheKey [$position, ${position + LOCK_PROBE_BYTES}) " +
                            "(held=$claimed); leaving it to its other writer",
                        about = mediaIdIn(uri),
                    )
                    return PullResult.CONTENDED
                }
                PullResult.UPSTREAM_FAILED -> return PullResult.UPSTREAM_FAILED
                PullResult.WROTE, PullResult.ALREADY_CACHED -> Unit
            }
        }
        return pull(cacheKey, uri, position, length)
    }

    /** The actual network pull behind [fetch], guarded against live-player contention. */
    private suspend fun pull(cacheKey: String, uri: Uri, position: Long, length: Long): PullResult {
        val upstream = upstreamFactory ?: return PullResult.UPSTREAM_FAILED
        if (isProtectedKey(cacheKey)) return PullResult.CONTENDED
        if (cache.getCachedLength(cacheKey, position, length) >= length) return PullResult.ALREADY_CACHED

        val about = mediaIdIn(uri)
        val fetchStart = SystemClock.elapsedRealtime()
        TrackLog.d(TAG, "read-ahead fetching $cacheKey [$position, ${position + length})", about = about)

        val source = readAheadCacheFactory(upstream)
            .setCacheKeyFactory { cacheKey }
            .createDataSource()
        val spec = DataSpec.Builder()
            .setUri(uri)
            .setPosition(position)
            .setLength(length)
            .build()
        val writer = CacheWriter(source, spec, /* temporaryBuffer = */ null, /* listener = */ null)

        enterReadAhead(cacheKey)
        val outcome = try {
            runCatching {
                withContext(Dispatchers.IO) {
                    val handle = coroutineContext.job.invokeOnCompletion { writer.cancel() }
                    try {
                        writer.cache()
                    } finally {
                        handle.dispose()
                    }
                }
            }
        } finally {
            exitReadAhead(cacheKey)
        }
        return outcome.fold(
            onFailure = {
                TrackLog.d(TAG, "read-ahead stopped for $cacheKey: ${it.message}", about = about)
                PullResult.UPSTREAM_FAILED
            },
            onSuccess = {
                val written = cache.getCachedLength(cacheKey, position, length)
                if (written < length) {
                    PullResult.CONTENDED
                } else {
                    TrackLog.d(
                        TAG,
                        "read-ahead fetched $cacheKey [$position, ${position + length}) in " +
                            "${SystemClock.elapsedRealtime() - fetchStart}ms",
                        about = about,
                    )
                    PullResult.WROTE
                }
            },
        )
    }
}

internal fun resolveEffectiveContentLength(metadataLength: Long, hasSpans: Boolean): Long =
    if (hasSpans && metadataLength > 0L) metadataLength else 0L

/**
 * Whether a cached span is backed by at least the bytes its index claims.
 *
 * A span with an unknown/zero length is not evidence of corruption and is left
 * alone. A missing file, or one shorter than the span, is exactly the
 * half-written entry a process kill can leave behind — the index survived, the
 * tail of the file did not. Kept top-level so it can be tested without
 * standing up the disk cache.
 */
internal fun spanIntact(spanLength: Long, fileLength: Long?): Boolean =
    spanLength <= 0L || (fileLength != null && fileLength >= spanLength)

/** How many leading bytes [cachedContainerOf] needs to tell the containers apart. */
internal const val CONTAINER_MAGIC_BYTES = 12

/**
 * The file extension and MIME type a download of a cached file is filed under,
 * from the file's first [CONTAINER_MAGIC_BYTES] — or null for anything that is
 * not WebM, MP4 or FLAC, which a download made from the cache refuses rather
 * than misnames. See [AudioCache.completeCopyOf].
 */
internal fun cachedContainerOf(magic: ByteArray): Pair<String, String>? {
    if (magic.size < CONTAINER_MAGIC_BYTES) return null
    fun ascii(from: Int, to: Int) = String(magic, from, to - from, Charsets.US_ASCII)
    return when {
        magic[0] == 0x1A.toByte() && magic[1] == 0x45.toByte() &&
            magic[2] == 0xDF.toByte() && magic[3] == 0xA3.toByte() -> "webm" to "audio/webm"
        ascii(4, 8) == "ftyp" -> "m4a" to "audio/mp4"
        ascii(0, 4) == "fLaC" -> "flac" to "audio/flac"
        else -> null
    }
}
