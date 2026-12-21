package com.cosbeats.music.data.discovery

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.cosbeats.music.data.YtMusicRepository
import com.cosbeats.music.data.model.SearchFilter
import com.cosbeats.music.data.model.SearchResult
import com.cosbeats.music.data.model.Song
import com.cosbeats.music.ui.onboarding.OnboardingCatalog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Dynamically fetches and caches language-tailored preview tracks for Home's
 * Mood Stations, eliminating static hardcoded Western artists ("The Weeknd", etc.)
 * from taking over fresh installs.
 */
object MoodStationsStore {

    private const val PREFS_NAME = "cosbeats_mood_stations"
    private const val KEY_DATA = "mood_songs_json"
    private const val KEY_LANG_SIG = "mood_lang_sig"
    private const val KEY_UPDATED_AT = "mood_updated_at"
    private const val TTL_MS = 12L * 60 * 60 * 1000L

    /** Four fit the station card's list without making it a full tracklist. */
    private const val PREVIEW_SONG_COUNT = 4

    private val moodQueries = listOf(
        "Energize" to "upbeat dance hits",
        "Chill" to "chill lo-fi acoustic",
        "Focus" to "instrumental study focus",
        "Workout" to "workout gym energy",
        "Feel Good" to "feel good happy songs",
        "Night Vibes" to "late night vibes",
        "Romance" to "romantic love songs",
        "Commute" to "road trip drive songs",
    )

    private lateinit var prefs: SharedPreferences
    private val stateLock = Any()
    private val refreshGeneration = AtomicLong(0L)
    private var activeJob: Job? = null
    private var activeLangSig: String = ""
    private var activeStartedAtMs: Long = 0L

    private val _stationsByMood = MutableStateFlow<Map<String, List<Song>>>(emptyMap())
    val stationsByMood: StateFlow<Map<String, List<Song>>> = _stationsByMood.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    fun init(context: Context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        load()
    }

    private fun load() {
        if (!this::prefs.isInitialized) return
        val raw = prefs.getString(KEY_DATA, null) ?: return
        runCatching {
            val root = JSONObject(raw)
            val parsed = LinkedHashMap<String, List<Song>>()
            for ((title, _) in moodQueries) {
                val arr = root.optJSONArray(title) ?: continue
                val songs = mutableListOf<Song>()
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let(::jsonToSong)?.let { songs.add(it) }
                }
                if (songs.isNotEmpty()) parsed[title] = songs
            }
            if (parsed.isNotEmpty()) {
                _stationsByMood.value = parsed
            }
        }
    }

    suspend fun refresh(musicLanguages: List<String>, force: Boolean = false) = withContext(Dispatchers.IO) {
        val langSig = musicLanguages.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.sorted().joinToString(",")
        val cachedPreviewsComplete = _stationsByMood.value.let { cached ->
            cached.isNotEmpty() && moodQueries.all { (title, _) ->
                (cached[title]?.size ?: 0) >= PREVIEW_SONG_COUNT
            }
        }
        val withinTtl = this@MoodStationsStore::prefs.isInitialized &&
            prefs.getString(KEY_LANG_SIG, null) == langSig &&
            cachedPreviewsComplete &&
            (System.currentTimeMillis() - prefs.getLong(KEY_UPDATED_AT, 0L)) < TTL_MS

        val callerJob = currentCoroutineContext()[Job]
        var shouldProceed = true
        var joinJob: Job? = null
        var myGen = 0L
        var prevJob: Job? = null
        val nowMs = System.currentTimeMillis()
        synchronized(stateLock) {
            val sameSigRunning = activeJob?.isActive == true && activeLangSig == langSig
            if (sameSigRunning && (!force || (nowMs - activeStartedAtMs) < 2000L)) {
                shouldProceed = false
                joinJob = activeJob
            } else if (!force && _stationsByMood.value.isNotEmpty() && withinTtl) {
                shouldProceed = false
            } else {
                myGen = refreshGeneration.incrementAndGet()
                prevJob = activeJob
                activeJob = callerJob
                activeLangSig = langSig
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
            val langHint = OnboardingCatalog.languageHintForMood(musicLanguages)
            val resultMap = ConcurrentHashMap<String, List<Song>>()
            val usedVideoIds = ConcurrentHashMap.newKeySet<String>()
            val limiter = Semaphore(4)

            coroutineScope {
                moodQueries.forEach { (moodTitle, baseQuery) ->
                    launch {
                        limiter.withPermit {
                            val fullQuery = if (langHint != null && moodTitle != "Focus") {
                                "$langHint $baseQuery"
                            } else {
                                baseQuery
                            }
                            val hits = YtMusicRepository.search(fullQuery, SearchFilter.SONGS)
                                .getOrNull()
                                .orEmpty()
                            val songs = hits.mapNotNull { hit ->
                                when (hit) {
                                    is SearchResult.TopTrack -> hit.song
                                    is SearchResult.Track -> hit.song
                                    else -> null
                                }
                            }.filter { song ->
                                song.videoId.isNotBlank() && usedVideoIds.add(song.videoId)
                            }.take(PREVIEW_SONG_COUNT)
                            if (songs.isNotEmpty() && refreshGeneration.get() == myGen) {
                                resultMap[moodTitle] = songs
                                val orderedSnapshot = LinkedHashMap<String, List<Song>>()
                                for ((title, _) in moodQueries) {
                                    resultMap[title]?.let { orderedSnapshot[title] = it }
                                }
                                if (refreshGeneration.get() == myGen && orderedSnapshot.isNotEmpty()) {
                                    _stationsByMood.value = orderedSnapshot
                                }
                            }
                        }
                    }
                }
            }

            if (refreshGeneration.get() == myGen && resultMap.isNotEmpty()) {
                val ordered = LinkedHashMap<String, List<Song>>()
                for ((title, _) in moodQueries) {
                    resultMap[title]?.let { ordered[title] = it }
                }
                _stationsByMood.value = ordered
                save(ordered, langSig)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Keep existing cached tracks on network failure
        } finally {
            synchronized(stateLock) {
                if (refreshGeneration.get() == myGen) {
                    activeJob = null
                    _isLoading.value = false
                }
            }
        }
    }

    private fun save(map: Map<String, List<Song>>, langSig: String) {
        if (!this::prefs.isInitialized) return
        runCatching {
            val root = JSONObject()
            map.forEach { (title, songs) ->
                val arr = JSONArray()
                songs.forEach { arr.put(songToJson(it)) }
                root.put(title, arr)
            }
            prefs.edit { putString(KEY_DATA, root.toString())
                .putString(KEY_LANG_SIG, langSig)
                .putLong(KEY_UPDATED_AT, System.currentTimeMillis()) }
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
        return Song(
            videoId = vid,
            title = title,
            artist = obj.optString("artist"),
            thumbnailUrl = obj.optString("thumbnailUrl").takeIf { it.isNotBlank() && it != "null" },
            durationText = obj.optString("durationText").takeIf { it.isNotBlank() && it != "null" },
            artistId = obj.optString("artistId").takeIf { it.isNotBlank() && it != "null" },
            albumId = obj.optString("albumId").takeIf { it.isNotBlank() && it != "null" },
            albumName = obj.optString("albumName").takeIf { it.isNotBlank() && it != "null" },
            isVideo = obj.optBoolean("isVideo", false),
        )
    }
}
