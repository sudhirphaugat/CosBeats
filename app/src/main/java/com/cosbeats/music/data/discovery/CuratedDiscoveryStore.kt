package com.cosbeats.music.data.discovery

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.cosbeats.music.data.YtMusicRepository
import com.cosbeats.music.data.model.PlaybackSourceType
import com.cosbeats.music.data.model.QueueTier
import com.cosbeats.music.data.model.Song
import com.cosbeats.music.data.remote.artist.ArtistInfo
import com.cosbeats.music.data.remote.artist.ArtistInfoCache
import com.cosbeats.music.data.remote.artist.ArtistTopSongsCache
import com.cosbeats.music.data.settings.AppSettings
import com.cosbeats.music.playback.MAX_QUEUED_AUTOPLAY
import com.cosbeats.music.playback.QueueCoordinator.asQueueEntry
import com.cosbeats.music.playback.loadAutoplayTracks
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicLong

/**
 * Represents an artist-centered cluster of curated discoveries.
 */
data class CuratedArtistCluster(
    val artistName: String,
    val artistAvatarUrl: String? = null,
    val artistBrowseId: String? = null,
    val songs: List<Song>,
)

/**
 * Stores and manages "Curated for You" discovery tracks and artist clusters on device.
 *
 * Algorithm & Architecture:
 * 1. Takes top artists (prioritized by recent user listening habits) and resolves their channels.
 * 2. Fetches their latest releases and deep cuts via [YtMusicRepository.artistPage].
 * 3. Smart Deduplication: Filters out songs appearing in [recentSongs] and [likedSongs].
 * 4. Groups discoveries into [CuratedArtistCluster]s (2-3 tracks per artist).
 * 5. Persists to SharedPreferences so the shelf is instantly available offline or on cold start.
 */
object CuratedDiscoveryStore {

    private const val PREFS_NAME = "cosbeats_curated_discovery"
    private const val KEY_CURATED = "curated_songs"
    private const val KEY_CLUSTERS = "curated_clusters"
    private const val KEY_STAGE_SEED = "stage_seed_song"
    private const val KEY_STAGE_UP_NEXT = "stage_up_next"
    private const val KEY_STAGE_UP_NEXT_VERSION = "stage_up_next_version"
    private const val STAGE_UP_NEXT_VERSION = 2
    private const val KEY_LAST_ARTISTS = "last_artists_rotation"
    private const val KEY_LAST_REFRESH_TIME = "last_curated_refresh_time"
    private const val COOLDOWN_MS = 6L * 60 * 60 * 1000L // 6 hours
    private const val MAX_CURATED = 20
    private const val MAX_ARTIST_SAMPLE = 6
    private const val TRACKS_PER_CLUSTER = 4

    private lateinit var prefs: SharedPreferences
    private val stateLock = Any()
    private val refreshGeneration = AtomicLong(0L)
    private var activeJob: Job? = null
    private var activeArtistSig: String = ""
    private var activeStartedAtMs: Long = 0L
    private var lastArtistSig: String = ""

    private val _curatedSongs = MutableStateFlow<List<Song>>(emptyList())
    val curatedSongs: StateFlow<List<Song>> = _curatedSongs.asStateFlow()

    private val _curatedClusters = MutableStateFlow<List<CuratedArtistCluster>>(emptyList())
    val curatedClusters: StateFlow<List<CuratedArtistCluster>> = _curatedClusters.asStateFlow()

    private val _stageSeedSong = MutableStateFlow<Song?>(null)
    val stageSeedSong: StateFlow<Song?> = _stageSeedSong.asStateFlow()

    private val _stageUpNext = MutableStateFlow<List<Song>>(emptyList())
    val stageUpNext: StateFlow<List<Song>> = _stageUpNext.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    fun init(context: Context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        load()
    }

    private fun load() {
        if (!this::prefs.isInitialized) return
        if (prefs.getInt(KEY_STAGE_UP_NEXT_VERSION, 0) >= STAGE_UP_NEXT_VERSION) {
            prefs.getString(KEY_STAGE_SEED, null)?.takeIf { it.isNotBlank() }?.let { rawSeed ->
                runCatching { jsonToSong(JSONObject(rawSeed)) }.getOrNull()?.let { seed ->
                    _stageSeedSong.value = seed.copy(
                        playbackSource = "Listen Now",
                        playbackSourceType = PlaybackSourceType.HOME,
                    )
                }
            }
            prefs.getString(KEY_STAGE_UP_NEXT, null)?.takeIf { it.isNotBlank() }?.let { rawUpNext ->
                runCatching {
                    val arr = JSONArray(rawUpNext)
                    val list = mutableListOf<Song>()
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let(::jsonToSong)?.let { song ->
                            list += song.copy(
                                playbackSource = "Listen Now",
                                playbackSourceType = PlaybackSourceType.HOME,
                            ).asQueueEntry(QueueTier.AUTOPLAY)
                        }
                    }
                    if (list.isNotEmpty()) _stageUpNext.value = list
                }
            }
        }
        // 1. Try loading cached clusters
        val rawClusters = prefs.getString(KEY_CLUSTERS, null)
        if (!rawClusters.isNullOrBlank()) {
            try {
                val arr = JSONArray(rawClusters)
                val list = mutableListOf<CuratedArtistCluster>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val cluster = jsonToCluster(obj)
                    if (cluster != null && cluster.songs.isNotEmpty()) {
                        list.add(cluster)
                    }
                }
                if (list.isNotEmpty()) {
                    _curatedClusters.value = list
                    _curatedSongs.value = list.flatMap { it.songs }
                    return
                }
            } catch (_: Exception) {}
        }

        // 2. Fallback: load flat curated songs and group by artist
        val rawSongs = prefs.getString(KEY_CURATED, null) ?: return
        try {
            val arr = JSONArray(rawSongs)
            val list = mutableListOf<Song>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val song = jsonToSong(obj)
                if (song != null) list.add(song)
            }
            _curatedSongs.value = list

            val grouped = list.groupBy { it.artist.ifBlank { "Curated Artist" } }
            val synthesized = grouped.map { (artist, songs) ->
                CuratedArtistCluster(
                    artistName = artist,
                    songs = songs.take(3),
                )
            }
            _curatedClusters.value = synthesized
        } catch (_: Exception) {}
    }

    suspend fun refresh(
        topArtistNames: List<String>,
        recentSongs: List<Song>,
        likedSongs: List<Song> = emptyList(),
        force: Boolean = false,
        artistSongsFetcher: (suspend (String) -> Pair<ArtistInfo, List<Song>>)? = null,
        stageAutoplayFetcher: (suspend (Song) -> List<Song>)? = null,
    ) = withContext(Dispatchers.IO) {
        val validTopArtists = topArtistNames.map { it.trim() }.filter { it.isNotBlank() }
        if (validTopArtists.isEmpty()) return@withContext

        val sig = validTopArtists.map { it.lowercase() }.sorted().joinToString(",")
        val needsStageUpgrade = this@CuratedDiscoveryStore::prefs.isInitialized &&
            prefs.getInt(KEY_STAGE_UP_NEXT_VERSION, 0) < STAGE_UP_NEXT_VERSION
        val withinCooldown = !needsStageUpgrade &&
            this@CuratedDiscoveryStore::prefs.isInitialized &&
            (System.currentTimeMillis() - prefs.getLong(KEY_LAST_REFRESH_TIME, 0L)) < COOLDOWN_MS

        val callerJob = currentCoroutineContext()[Job]
        var shouldProceed = true
        var joinJob: Job? = null
        var myGen = 0L
        var prevJob: Job? = null
        val nowMs = System.currentTimeMillis()
        synchronized(stateLock) {
            val sameSigRunning = activeJob?.isActive == true && activeArtistSig == sig
            if (sameSigRunning && (!force || (nowMs - activeStartedAtMs) < 2000L)) {
                shouldProceed = false
                joinJob = activeJob
            } else if (!force && _curatedSongs.value.isNotEmpty() && lastArtistSig == sig && withinCooldown) {
                shouldProceed = false
            } else {
                myGen = refreshGeneration.incrementAndGet()
                prevJob = activeJob
                activeJob = callerJob
                activeArtistSig = sig
                activeStartedAtMs = nowMs
                _isLoading.value = true
            }
        }
        if (!shouldProceed) {
            joinJob?.join()
            return@withContext
        }
        prevJob?.cancel()

        try {
            val lastSampled = if (this@CuratedDiscoveryStore::prefs.isInitialized) {
                prefs.getStringSet(KEY_LAST_ARTISTS, emptySet()) ?: emptySet()
            } else {
                emptySet()
            }

            val unsampled = validTopArtists.filterNot { it in lastSampled }
            val artistsToSample = if (unsampled.size >= 3) {
                unsampled.shuffled().take(MAX_ARTIST_SAMPLE)
            } else {
                validTopArtists.shuffled().take(MAX_ARTIST_SAMPLE)
            }

            val allHeardIds = com.cosbeats.music.data.stats.ListeningStats.getAllPlayedVideoIds()
            val recentVideoIds = recentSongs.map { it.videoId }.toSet()
            val likedVideoIds = likedSongs.map { it.videoId }.toSet()
            val excludedVideoIds = (allHeardIds + recentVideoIds + likedVideoIds).filter { it.isNotBlank() }.toSet()

            val emitMutex = Mutex()
            val seenVideoIds = HashSet<String>(MAX_CURATED * 2)
            val clustersByArtistIndex = LinkedHashMap<Int, CuratedArtistCluster>()
            var lockedHeroSong: Song? = null
            var lockedStageSeed: Song? = if (!force && !needsStageUpgrade) _stageSeedSong.value else null
            if (needsStageUpgrade) {
                _stageSeedSong.value = null
                _stageUpNext.value = emptyList()
            } else if (force && recentSongs.isEmpty()) {
                _stageUpNext.value = emptyList()
            }
            var stageAutoplayJob: Job? = null
            val uncachedIndices = mutableListOf<Int>()
            val shouldBuildStageQueue = recentSongs.isEmpty() && likedSongs.isEmpty()

            fun CoroutineScope.maybeLaunchStageQueueLocked(cluster: CuratedArtistCluster) {
                if (!shouldBuildStageQueue || lockedStageSeed != null) return
                val picked = cluster.songs.shuffled().firstOrNull() ?: return
                val seedWithSource = picked.copy(
                    playbackSource = "Listen Now",
                    playbackSourceType = PlaybackSourceType.HOME,
                )
                lockedStageSeed = seedWithSource
                if (refreshGeneration.get() == myGen) {
                    _stageSeedSong.value = seedWithSource
                }
                if (!AppSettings.autoplay.value) return
                stageAutoplayJob = launch {
                    val fetcher = stageAutoplayFetcher ?: ::defaultStageAutoplayFetch
                    val upNext = runCatching { fetcher(seedWithSource) }.getOrDefault(emptyList())
                    if (refreshGeneration.get() == myGen) {
                        _stageUpNext.value = upNext
                    }
                }
            }

            fun publishCurrentLocked() {
                if (refreshGeneration.get() != myGen) return
                val orderedClusters = clustersByArtistIndex.entries
                    .sortedBy { it.key }
                    .map { it.value }
                if (orderedClusters.isEmpty()) return

                val interleaved = interleaveClusters(orderedClusters, lockedHeroSong, MAX_CURATED)
                if (lockedHeroSong == null && interleaved.isNotEmpty()) {
                    lockedHeroSong = interleaved.first()
                }
                _curatedClusters.value = orderedClusters
                _curatedSongs.value = interleaved
            }

            fun acceptSongsForArtist(index: Int, artistName: String, info: ArtistInfo?, rawSongs: List<Song>): CuratedArtistCluster? {
                val filtered = rawSongs.filter { song ->
                    song.videoId.isNotBlank() &&
                        song.videoId !in excludedVideoIds &&
                        seenVideoIds.add(song.videoId)
                }.take(TRACKS_PER_CLUSTER)

                if (filtered.isNotEmpty()) {
                    val cluster = CuratedArtistCluster(
                        artistName = artistName,
                        artistAvatarUrl = info?.thumbnailUrl,
                        artistBrowseId = info?.browseId,
                        songs = filtered,
                    )
                    clustersByArtistIndex[index] = cluster
                    return cluster
                }
                return null
            }

            coroutineScope {
                // Stage 1: Instant cache fast-path from pre-warmed or saved ArtistTopSongsCache
                var firstCachedCluster: CuratedArtistCluster? = null
                artistsToSample.forEachIndexed { idx, artistName ->
                    val cachedSongs = ArtistTopSongsCache.get(artistName)?.songs
                    if (!cachedSongs.isNullOrEmpty()) {
                        val added = acceptSongsForArtist(idx, artistName, ArtistInfoCache.get(artistName), cachedSongs)
                        if (firstCachedCluster == null && added != null) firstCachedCluster = added
                    } else {
                        uncachedIndices += idx
                    }
                }
                if (clustersByArtistIndex.isNotEmpty()) {
                    emitMutex.withLock {
                        firstCachedCluster?.let { maybeLaunchStageQueueLocked(it) }
                        publishCurrentLocked()
                    }
                }

                // Stage 2: Bounded parallel network fetch with progressive emission per completed artist
                if (uncachedIndices.isNotEmpty()) {
                    val limiter = Semaphore(4)
                    val fetcher = artistSongsFetcher ?: ::defaultFetchArtistSongs
                    for (idx in uncachedIndices) {
                        val artistName = artistsToSample[idx]
                        launch {
                            limiter.withPermit {
                                val (info, songs) = runCatching { fetcher(artistName) }.getOrNull()
                                    ?: return@withPermit
                                if (songs.isNotEmpty()) {
                                    emitMutex.withLock {
                                        if (refreshGeneration.get() != myGen) return@withLock
                                        val cluster = acceptSongsForArtist(idx, artistName, info, songs)
                                        if (cluster != null) {
                                            this@coroutineScope.maybeLaunchStageQueueLocked(cluster)
                                            publishCurrentLocked()
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            stageAutoplayJob?.join()

            if (refreshGeneration.get() == myGen && clustersByArtistIndex.isNotEmpty()) {
                val finalClusters = _curatedClusters.value
                val finalSongs = _curatedSongs.value
                lastArtistSig = sig
                save(finalClusters, finalSongs, _stageSeedSong.value, _stageUpNext.value)
                if (this@CuratedDiscoveryStore::prefs.isInitialized) {
                    prefs.edit { putStringSet(KEY_LAST_ARTISTS, artistsToSample.toSet())
                        .putLong(KEY_LAST_REFRESH_TIME, System.currentTimeMillis())
                        .putInt(KEY_STAGE_UP_NEXT_VERSION, STAGE_UP_NEXT_VERSION) }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Keep existing cached curated tracks on failure
        } finally {
            synchronized(stateLock) {
                if (refreshGeneration.get() == myGen) {
                    activeJob = null
                    _isLoading.value = false
                }
            }
        }
    }

    private suspend fun defaultFetchArtistSongs(artistName: String): Pair<ArtistInfo, List<Song>> {
        val info = ArtistInfoCache.resolve(artistName)
        val cachedOrFetched = ArtistTopSongsCache.getOrFetch(artistName, info.browseId)
        return info to cachedOrFetched
    }

    private suspend fun defaultStageAutoplayFetch(seed: Song): List<Song> {
        return loadAutoplayTracks(
            existing = listOf(seed),
            seedSong = seed,
            limit = MAX_QUEUED_AUTOPLAY,
        ).getOrDefault(emptyList())
    }

    internal fun interleaveClusters(
        clusters: List<CuratedArtistCluster>,
        lockedHeroSong: Song? = null,
        maxTotal: Int = MAX_CURATED,
    ): List<Song> {
        val result = ArrayList<Song>(maxTotal)
        val seen = HashSet<String>(maxTotal)
        if (lockedHeroSong != null && seen.add(lockedHeroSong.videoId)) {
            result += lockedHeroSong
        }
        val maxDepth = clusters.maxOfOrNull { it.songs.size } ?: 0
        for (depth in 0 until maxDepth) {
            for (cluster in clusters) {
                val song = cluster.songs.getOrNull(depth) ?: continue
                if (seen.add(song.videoId)) {
                    result += song
                    if (result.size >= maxTotal) return result
                }
            }
        }
        return result
    }

    internal fun resetForTest() {
        synchronized(stateLock) {
            refreshGeneration.incrementAndGet()
            activeJob?.cancel()
            activeJob = null
            activeArtistSig = ""
            lastArtistSig = ""
            _isLoading.value = false
        }
        _curatedClusters.value = emptyList()
        _curatedSongs.value = emptyList()
        _stageSeedSong.value = null
        _stageUpNext.value = emptyList()
    }

    private fun save(
        clusters: List<CuratedArtistCluster>,
        songs: List<Song>,
        stageSeed: Song? = null,
        stageUpNext: List<Song> = emptyList(),
    ) {
        if (!this::prefs.isInitialized) return
        try {
            val clusterArr = JSONArray()
            for (c in clusters) {
                clusterArr.put(clusterToJson(c))
            }
            val songArr = JSONArray()
            for (s in songs) {
                songArr.put(songToJson(s))
            }
            val upNextArr = JSONArray()
            for (s in stageUpNext) {
                upNextArr.put(songToJson(s))
            }
            prefs.edit {
                putString(KEY_CLUSTERS, clusterArr.toString())
                putString(KEY_CURATED, songArr.toString())
                if (stageSeed != null) {
                    putString(KEY_STAGE_SEED, songToJson(stageSeed).toString())
                } else {
                    remove(KEY_STAGE_SEED)
                }
                if (stageUpNext.isNotEmpty()) {
                    putString(KEY_STAGE_UP_NEXT, upNextArr.toString())
                } else {
                    remove(KEY_STAGE_UP_NEXT)
                }
            }
        } catch (_: Exception) {}
    }

    private fun clusterToJson(c: CuratedArtistCluster): JSONObject = JSONObject().apply {
        put("artistName", c.artistName)
        if (c.artistAvatarUrl != null) put("artistAvatarUrl", c.artistAvatarUrl)
        if (c.artistBrowseId != null) put("artistBrowseId", c.artistBrowseId)
        val songsArr = JSONArray()
        for (s in c.songs) {
            songsArr.put(songToJson(s))
        }
        put("songs", songsArr)
    }

    private fun jsonToCluster(obj: JSONObject): CuratedArtistCluster? {
        val artistName = obj.optString("artistName").takeIf { it.isNotBlank() } ?: return null
        val avatarUrl = obj.optString("artistAvatarUrl").takeIf { it.isNotBlank() && it != "null" }
        val browseId = obj.optString("artistBrowseId").takeIf { it.isNotBlank() && it != "null" }
        val songsArr = obj.optJSONArray("songs") ?: return null
        val songList = mutableListOf<Song>()
        for (i in 0 until songsArr.length()) {
            val sObj = songsArr.optJSONObject(i) ?: continue
            val song = jsonToSong(sObj)
            if (song != null) songList.add(song)
        }
        return CuratedArtistCluster(
            artistName = artistName,
            artistAvatarUrl = avatarUrl,
            artistBrowseId = browseId,
            songs = songList,
        )
    }

    private fun songToJson(s: Song): JSONObject = JSONObject().apply {
        put("videoId", s.videoId)
        put("title", s.title)
        put("artist", s.artist)
        if (s.thumbnailUrl != null) put("thumbnailUrl", s.thumbnailUrl)
        if (s.durationText != null) put("durationText", s.durationText)
        if (s.artistId != null) put("artistId", s.artistId)
        if (s.albumId != null) put("albumId", s.albumId)
        if (s.albumName != null) put("albumName", s.albumName)
        put("isVideo", s.isVideo)
    }

    private fun jsonToSong(obj: JSONObject): Song? {
        val vid = obj.optString("videoId").takeIf { it.isNotBlank() } ?: return null
        val title = obj.optString("title").takeIf { it.isNotBlank() } ?: return null
        val thumb = obj.optString("thumbnailUrl").takeIf { it.isNotBlank() && it != "null" }
        val dur = obj.optString("durationText").takeIf { it.isNotBlank() && it != "null" }
        val artistId = obj.optString("artistId").takeIf { it.isNotBlank() && it != "null" }
        val albumId = obj.optString("albumId").takeIf { it.isNotBlank() && it != "null" }
        val albumName = obj.optString("albumName").takeIf { it.isNotBlank() && it != "null" }
        val artist = com.cosbeats.music.data.canvas.stripTrailingAlbumSuffix(obj.optString("artist"), albumName)
        val isVideo = obj.optBoolean("isVideo", false)
        return Song(
            videoId = vid,
            title = title,
            artist = artist,
            thumbnailUrl = thumb,
            durationText = dur,
            artistId = artistId,
            albumId = albumId,
            albumName = albumName,
            isVideo = isVideo,
        )
    }
}
