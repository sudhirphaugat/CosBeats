package com.cosbeats.music.playback

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.OptIn
import androidx.core.content.edit
import androidx.media3.common.util.UnstableApi
import com.cosbeats.music.data.TrackLog
import com.cosbeats.music.data.model.Song
import com.cosbeats.music.data.sources.SourceRegistry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.coroutineContext

/** Browse id of the in-app Downloads folder in Library. */
const val DOWNLOADS_FOLDER_BROWSE_ID = "local:downloads"

/**
 * User-visible single-song downloads, stored as pinned complete entries in
 * [AudioCache] (app-private, no shared storage, no export).
 *
 * Only finished downloads are remembered on disk. An in-progress download
 * lives in memory and in [AudioCache]'s `bc_downloading` marker; cancelling,
 * failing or closing the app deletes its partial entry, and the next startup
 * reconciles any leftovers. Downloads are always YouTube-only and independent
 * of the playback quality setting — [AudioCache.downloadTrack] resolves the
 * standard YouTube copy directly.
 */
@OptIn(UnstableApi::class)
object Downloads {

    /** State of one track's download for the song menu. */
    sealed interface State {
        data object None : State
        data class Downloading(val progress: Int) : State
        data class Failed(val message: String? = null) : State
        data object Downloaded : State
    }

    private const val TAG = "CosBeats"
    private const val PREFS_NAME = "cosbeats_downloads"
    private const val KEY_IDS = "downloaded_ids"

    private lateinit var prefs: SharedPreferences
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private val activeJobs = ConcurrentHashMap<String, Job>()

    /**
     * One lock per track so a re-download started immediately after a cancel
     * waits for the old attempt's cleanup instead of racing with it.
     */
    private val keyLocks = ConcurrentHashMap<String, Mutex>()

    @Volatile
    private var savedSet: Set<String> = emptySet()

    private val _downloadedIds = MutableStateFlow<List<String>>(emptyList())

    /** Completed downloads, newest first. */
    val downloadedIds: StateFlow<List<String>> = _downloadedIds.asStateFlow()

    private val _states = MutableStateFlow<Map<String, State>>(emptyMap())

    /**
     * Non-default states by media id. Tracks not in the map and not in
     * [downloadedIds] are [State.None]; completed downloads are present as
     * [State.Downloaded].
     */
    val states: StateFlow<Map<String, State>> = _states.asStateFlow()

    /** Reads saved ids without touching the cache — used early in app startup by [AudioCache.init]. */
    internal fun savedIdsFromPrefs(context: Context): List<String> =
        readIds(context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))

    private fun readIds(p: SharedPreferences): List<String> =
        p.getString(KEY_IDS, null)
            ?.split('\n')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.distinct()
            ?: emptyList()

    /** Opens saved state after [AudioCache.init] and drops anything unfinished or missing. */
    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val stored = readIds(prefs)
        val valid = AudioCache.reconcileDownloads(stored)
        if (valid != stored) {
            prefs.edit { putString(KEY_IDS, valid.joinToString("\n")) }
        }
        synchronized(lock) {
            savedSet = valid.toSet()
            _downloadedIds.value = valid
            _states.value = valid.associateWith { State.Downloaded }
        }
        TrackLog.d(TAG, "downloads ready: ${valid.size} saved")
    }

    /** Only ordinary YouTube catalogue tracks can be downloaded in this version. */
    fun canDownload(song: Song): Boolean =
        song.localUri == null &&
            song.videoId.isNotBlank() &&
            SourceRegistry.parseTrackKey(song.videoId) == null &&
            !song.videoId.startsWith("content://") &&
            !song.videoId.startsWith("file://")

    fun isSaved(videoId: String): Boolean = videoId in savedSet

    fun stateOf(videoId: String): State =
        _states.value[videoId] ?: State.None

    /**
     * Starts a single-song download. Ignored when the track is ineligible,
     * already saved, or already downloading. A failed track retries cleanly.
     */
    fun enqueue(song: Song) {
        if (!canDownload(song)) return
        val id = song.videoId
        val job: Job
        synchronized(lock) {
            if (id in savedSet || activeJobs.containsKey(id)) return
            updateStateLocked(id, State.Downloading(0))
            job = scope.launch(start = CoroutineStart.LAZY) { runDownload(song) }
            activeJobs[id] = job
        }
        job.start()
    }

    /** Cancels an active download and abandons its partial copy. */
    fun cancel(videoId: String) {
        val job = synchronized(lock) {
            val running = activeJobs.remove(videoId) ?: return
            if (_states.value[videoId] is State.Downloading) {
                updateStateLocked(videoId, State.None)
            }
            running
        }
        job.cancel()
    }

    /**
     * Removes a saved download (or an active/failed attempt) from the app.
     * Call from a coroutine; IO cleanup runs off the caller's thread.
     */
    suspend fun remove(videoId: String) {
        val job = synchronized(lock) { activeJobs.remove(videoId) }
        job?.cancelAndJoin()
        val changed = synchronized(lock) {
            var hadSaved = false
            if (videoId in savedSet) {
                val ids = _downloadedIds.value.filterNot { it == videoId }
                savedSet = ids.toSet()
                _downloadedIds.value = ids
                if (::prefs.isInitialized) {
                    prefs.edit { putString(KEY_IDS, ids.joinToString("\n")) }
                }
                hadSaved = true
            }
            updateStateLocked(videoId, State.None)
            hadSaved
        }
        withContext(NonCancellable + Dispatchers.IO) {
            AudioCache.removeDownloadEntry(videoId)
        }
        if (changed) AudioCache.notifyContentsChanged()
    }

    /** Deletes every saved download and any active/failed attempt. */
    suspend fun removeAll() {
        val (running, previousIds) = synchronized(lock) {
            val jobs = activeJobs.values.toList()
            activeJobs.clear()
            val ids = (_downloadedIds.value + runningIdsLocked()).distinct()
            savedSet = emptySet()
            _downloadedIds.value = emptyList()
            _states.value = emptyMap()
            if (::prefs.isInitialized) {
                prefs.edit { putString(KEY_IDS, "") }
            }
            jobs to ids
        }
        running.forEach { it.cancel() }
        running.forEach { it.join() }
        withContext(NonCancellable + Dispatchers.IO) {
            previousIds.forEach { id -> runCatching { AudioCache.removeDownloadEntry(id) } }
        }
        AudioCache.notifyContentsChanged()
    }

    private fun runningIdsLocked(): List<String> =
        _states.value.filterValues { it is State.Downloading }.keys.toList()

    /**
     * Stops every in-progress download and abandons its partial copy. Called
     * when the app is swiped away / fully closed; completed downloads stay.
     */
    fun abandonActive() {
        val jobs = synchronized(lock) {
            val snapshot = activeJobs.toMap()
            activeJobs.clear()
            snapshot.keys.forEach { id ->
                if (_states.value[id] is State.Downloading) {
                    updateStateLocked(id, State.None)
                }
            }
            snapshot.values
        }
        jobs.forEach { it.cancel() }
    }

    /** Completed downloads in saved order, for the Downloads folder. */
    suspend fun downloadedSongs(): List<Song> =
        AudioCache.downloadedSongs(_downloadedIds.value)

    private suspend fun runDownload(song: Song) {
        val id = song.videoId
        val myJob = coroutineContext.job
        try {
            keyLocks.computeIfAbsent(id) { Mutex() }.withLock {
                AudioCache.downloadTrack(song) { done, total ->
                    val percent = if (total > 0L) {
                        ((done * 100L) / total).toInt().coerceIn(0, 100)
                    } else {
                        0
                    }
                    setActiveState(id, myJob, State.Downloading(percent))
                }
            }
            completeSaved(id, myJob)
        } catch (e: CancellationException) {
            // cancel/abandon asked for this; AudioCache has already deleted the partial entry.
            throw e
        } catch (t: Throwable) {
            TrackLog.w(TAG, "download failed for $id: ${t.message}", about = id)
            withContext(NonCancellable + Dispatchers.IO) {
                runCatching { AudioCache.removeDownloadEntry(id) }
            }
            synchronized(lock) {
                if (activeJobs[id] === myJob) {
                    activeJobs.remove(id)
                    if (id !in savedSet) updateStateLocked(id, State.Failed(t.message))
                }
            }
        } finally {
            synchronized(lock) {
                if (activeJobs[id] === myJob) {
                    activeJobs.remove(id)
                    if (_states.value[id] is State.Downloading) {
                        updateStateLocked(id, State.None)
                    }
                }
            }
        }
    }

    private fun setActiveState(id: String, job: Job, state: State) {
        synchronized(lock) {
            if (activeJobs[id] === job) updateStateLocked(id, state)
        }
    }

    private fun completeSaved(id: String, job: Job) {
        synchronized(lock) {
            val nextIds = listOf(id) + _downloadedIds.value.filterNot { it == id }
            savedSet = nextIds.toSet()
            _downloadedIds.value = nextIds
            if (::prefs.isInitialized) {
                prefs.edit { putString(KEY_IDS, nextIds.joinToString("\n")) }
            }
            if (activeJobs[id] === job) activeJobs.remove(id)
            updateStateLocked(id, State.Downloaded)
        }
        AudioCache.notifyContentsChanged()
    }

    private fun updateStateLocked(id: String, state: State) {
        val next = _states.value.toMutableMap()
        if (state == State.None) next.remove(id) else next[id] = state
        _states.value = next
    }
}
