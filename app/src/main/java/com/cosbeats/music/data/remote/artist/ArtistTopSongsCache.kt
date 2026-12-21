package com.cosbeats.music.data.remote.artist

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import com.cosbeats.music.data.YtMusicRepository
import com.cosbeats.music.data.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

data class CachedTopSongs(
    val artistName: String,
    val songs: List<Song>,
    val timestamp: Long,
)

/**
 * Caches 20–30 top songs per artist locally on device with a 7-day TTL.
 *
 * Provides:
 * 1. 0ms instantaneous UI display from in-memory and disk cache (eliminates swiping lag).
 * 2. 7-day staleness threshold with background stale-while-revalidate.
 * 3. Pre-warming for top artists.
 */
object ArtistTopSongsCache {

    private const val TAG = "ArtistTopSongsCache"
    private const val PREFS_NAME = "cosbeats_artist_top_songs"
    const val CACHE_TTL_MS = 7L * 24 * 60 * 60 * 1000L // 7 days
    const val MAX_SONGS_PER_ARTIST = 30

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var prefs: SharedPreferences
    private val memoryCache = ConcurrentHashMap<String, CachedTopSongs>()
    private val inFlightFetches = ConcurrentHashMap<String, Deferred<List<Song>>>()
    private val sessionDisplayMap = ConcurrentHashMap<String, List<Song>>()

    fun init(context: Context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        loadFromPrefs()
    }

    /**
     * Returns 4 stable display songs for an artist for the active session.
     * Guaranteed to return the exact same 4 songs across LazyColumn scrolls/recompositions.
     */
    fun getDisplaySongs(artistName: String): List<Song> {
        val key = normalizeKey(artistName)
        val existing = sessionDisplayMap[key]
        if (!existing.isNullOrEmpty()) return existing

        val cached = memoryCache[key]
        if (cached != null && cached.songs.isNotEmpty()) {
            val sampled = if (cached.songs.size <= 4) {
                cached.songs
            } else {
                cached.songs.shuffled().take(4)
            }
            sessionDisplayMap[key] = sampled
            return sampled
        }
        return emptyList()
    }

    /**
     * Clears the session display cache so fresh random 4 songs can be selected
     * (e.g. on pull-to-refresh or explicit user refresh).
     */
    fun invalidateSessionDisplay(artistName: String? = null) {
        if (artistName != null) {
            sessionDisplayMap.remove(normalizeKey(artistName))
        } else {
            sessionDisplayMap.clear()
        }
    }

    private fun normalizeKey(artistName: String): String = artistName.trim().lowercase()

    internal fun clearForTest() {
        inFlightFetches.values.forEach { it.cancel() }
        inFlightFetches.clear()
        memoryCache.clear()
        sessionDisplayMap.clear()
    }

    private fun loadFromPrefs() {
        if (!this::prefs.isInitialized) return
        try {
            val all = prefs.all
            for ((key, value) in all) {
                val raw = value as? String ?: continue
                try {
                    val json = JSONObject(raw)
                    val name = json.optString("artistName", key)
                    val timestamp = json.optLong("timestamp", 0L)
                    val songsArr = json.optJSONArray("songs") ?: continue
                    val songs = mutableListOf<Song>()
                    for (i in 0 until songsArr.length()) {
                        val obj = songsArr.optJSONObject(i) ?: continue
                        jsonToSong(obj)?.let { songs.add(it) }
                    }
                    if (songs.isNotEmpty()) {
                        memoryCache[key] = CachedTopSongs(
                            artistName = name,
                            songs = songs,
                            timestamp = timestamp,
                        )
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Failed parsing cached songs for $key", e)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed loading prefs", e)
        }
    }

    fun get(artistName: String): CachedTopSongs? {
        val key = normalizeKey(artistName)
        return memoryCache[key]
    }

    fun isStale(cached: CachedTopSongs): Boolean {
        return (System.currentTimeMillis() - cached.timestamp) > CACHE_TTL_MS
    }

    /**
     * Retrieves songs from cache immediately if present.
     * If stale (>7 days), triggers background revalidation.
     * If missing, deduplicates concurrent fetches for the same artist and updates cache.
     */
    suspend fun getOrFetch(artistName: String, browseId: String?): List<Song> = withContext(Dispatchers.IO) {
        val key = normalizeKey(artistName)
        val cached = memoryCache[key]

        if (cached != null && cached.songs.isNotEmpty()) {
            if (isStale(cached) && browseId != null) {
                // Stale-while-revalidate: return immediately, refresh in background
                scope.launch {
                    fetchAndCache(artistName, browseId)
                }
            }
            return@withContext cached.songs
        }

        val deferred = inFlightFetches[key]?.takeIf { it.isActive } ?: synchronized(inFlightFetches) {
            inFlightFetches[key]?.takeIf { it.isActive } ?: scope.async {
                try {
                    val targetBrowseId = browseId ?: ArtistInfoCache.resolve(artistName).browseId
                    if (targetBrowseId != null) {
                        fetchAndCache(artistName, targetBrowseId)
                    } else {
                        emptyList()
                    }
                } finally {
                    inFlightFetches.remove(key)
                }
            }.also { inFlightFetches[key] = it }
        }
        deferred.await()
    }

    /**
     * Returns true when [artistName] has at least [minSongs] playable tracks so
     * Home's 4-row Top Artists cards stay visually aligned.
     */
    suspend fun hasAtLeastFourSongs(
        artistName: String,
        browseId: String? = null,
        minSongs: Int = 4,
    ): Boolean = withContext(Dispatchers.IO) {
        val key = normalizeKey(artistName)
        val cached = memoryCache[key]
        if (cached != null && cached.songs.size >= minSongs) {
            return@withContext true
        }
        val songs = getOrFetch(artistName, browseId)
        if (songs.size >= minSongs) {
            return@withContext true
        }
        val targetBrowseId = browseId ?: ArtistInfoCache.resolve(artistName).browseId
        if (targetBrowseId != null && songs.isNotEmpty()) {
            val fullSongs = runCatching {
                YtMusicRepository.artistPage(targetBrowseId).getOrNull()?.songs.orEmpty()
            }.getOrDefault(emptyList()).take(MAX_SONGS_PER_ARTIST)
            if (fullSongs.size > songs.size) {
                save(
                    key,
                    CachedTopSongs(
                        artistName = artistName.trim(),
                        songs = fullSongs,
                        timestamp = System.currentTimeMillis(),
                    ),
                )
                return@withContext fullSongs.size >= minSongs
            }
        }
        false
    }

    private suspend fun fetchAndCache(artistName: String, browseId: String): List<Song> {
        val key = normalizeKey(artistName)
        return try {
            val landing = YtMusicRepository.artistLanding(browseId).getOrNull()
            val songs = landing?.songs.orEmpty().ifEmpty {
                YtMusicRepository.artistPage(browseId).getOrNull()?.songs.orEmpty()
            }.take(MAX_SONGS_PER_ARTIST)
            if (songs.isNotEmpty()) {
                val entry = CachedTopSongs(
                    artistName = artistName.trim(),
                    songs = songs,
                    timestamp = System.currentTimeMillis(),
                )
                save(key, entry)
                songs
            } else {
                memoryCache[key]?.songs.orEmpty()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed fetching top songs for $artistName ($browseId)", e)
            memoryCache[key]?.songs.orEmpty()
        }
    }

    fun save(key: String, entry: CachedTopSongs) {
        memoryCache[key] = entry
        if (sessionDisplayMap[key].isNullOrEmpty() && entry.songs.isNotEmpty()) {
            sessionDisplayMap[key] = if (entry.songs.size <= 4) entry.songs else entry.songs.shuffled().take(4)
        }
        if (this::prefs.isInitialized) {
            scope.launch {
                try {
                    val json = JSONObject().apply {
                        put("artistName", entry.artistName)
                        put("timestamp", entry.timestamp)
                        val arr = JSONArray()
                        for (s in entry.songs) {
                            arr.put(songToJson(s))
                        }
                        put("songs", arr)
                    }
                    prefs.edit { putString(key, json.toString()) }
                } catch (e: Exception) {
                    Log.w(TAG, "Failed writing cached songs for $key", e)
                }
            }
        }
    }

    /**
     * Pre-warms the top songs cache concurrently in the background for a list of artists.
     */
    fun warmUp(artistNames: List<String>) {
        if (artistNames.isEmpty()) return
        scope.launch {
            val limiter = Semaphore(4)
            coroutineScope {
                for (name in artistNames) {
                    val key = normalizeKey(name)
                    val cached = memoryCache[key]
                    if (cached == null || isStale(cached)) {
                        launch {
                            limiter.withPermit {
                                val info = ArtistInfoCache.resolve(name)
                                if (info.browseId != null) {
                                    getOrFetch(name, info.browseId)
                                }
                            }
                        }
                    }
                }
            }
        }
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
        val artist = obj.optString("artist")
        val thumb = obj.optString("thumbnailUrl").takeIf { it.isNotBlank() && it != "null" }
        val dur = obj.optString("durationText").takeIf { it.isNotBlank() && it != "null" }
        val artistId = obj.optString("artistId").takeIf { it.isNotBlank() && it != "null" }
        val albumId = obj.optString("albumId").takeIf { it.isNotBlank() && it != "null" }
        val albumName = obj.optString("albumName").takeIf { it.isNotBlank() && it != "null" }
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
