package com.cosbeats.music.data.discovery

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.cosbeats.music.data.model.Song
import com.cosbeats.music.data.remote.artist.ArtistInfoCache
import com.cosbeats.music.data.remote.artist.ArtistTopSongsCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.random.Random

/**
 * One hidden song behind the Library's Surprise Me card.
 *
 * The card deliberately does not show its title or artist — only the artwork
 * colours that hint at where it might take you.
 */
data class SurpriseMeState(
    val song: Song? = null,
    val pickedAtMillis: Long = 0L,
    val loading: Boolean = false,
    /** False when the listener has no chosen Top Artists to draw from. */
    val enabled: Boolean = true,
)

/**
 * The small, persistent brain behind the Library's Surprise Me card.
 *
 * A pick is prepared in advance. Tapping plays that pick and immediately
 * prepares the next one, so repeated taps never replay the same song. A pick
 * that is never played is rotated after [ROTATION_MS], which keeps the colour
 * on the card from becoming stale.
 *
 * The chosen artists are the same `topArtists` list used by Home's Top Artists
 * row. Their top songs are already cached by [ArtistTopSongsCache], so most
 * picks are immediate; a missing artist is fetched only when the cache has
 * nothing usable.
 */
object SurpriseMeStore {

    const val ROTATION_MS: Long = 2L * 60 * 60 * 1000

    private const val PREFS_NAME = "cosbeats_surprise_me"
    private const val KEY_PICKED_AT = "picked_at"
    private const val KEY_SONG = "song"
    private const val KEY_RECENT = "recent"
    private const val MAX_RECENT = 20

    private lateinit var prefs: SharedPreferences
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(SurpriseMeState(loading = true))
    val state: StateFlow<SurpriseMeState> = _state.asStateFlow()

    private val recentIds = ArrayDeque<String>()
    private val recentLock = Any()
    private var job: Job? = null
    private var generation = 0

    fun init(context: Context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        recentIds.clear()
        prefs.getString(KEY_RECENT, null)
            ?.split(',')
            ?.map(String::trim)
            ?.filter(String::isNotEmpty)
            ?.takeLast(MAX_RECENT)
            ?.forEach(recentIds::addLast)

        val pickedAt = prefs.getLong(KEY_PICKED_AT, 0L)
        val song = prefs.getString(KEY_SONG, null)?.let(::songFromJson)
        _state.value = SurpriseMeState(
            song = song,
            pickedAtMillis = pickedAt,
            loading = song == null,
            enabled = true,
        )
    }

    /**
     * Called when the Library is shown. A fresh pick is left alone; a missing
     * or two-hour-old pick is replaced.
     */
    fun ensureFresh(
        artists: List<String>,
        excludeVideoId: String? = null,
    ) {
        if (artists.isEmpty()) {
            _state.value = _state.value.copy(song = null, loading = false, enabled = false)
            return
        }

        val now = System.currentTimeMillis()
        val current = _state.value
        val fresh = current.song != null &&
            current.song.videoId != excludeVideoId &&
            now - current.pickedAtMillis < ROTATION_MS
        if (fresh) {
            _state.value = current.copy(enabled = true)
            return
        }
        pick(artists, excludeVideoId)
    }

    /**
     * Plays have just started. Remember it, then get the next hidden pick ready
     * before the listener can tap again.
     */
    fun markPlayedAndAdvance(
        artists: List<String>,
        playedVideoId: String?,
    ) {
        playedVideoId?.let(::rememberRecent)
        if (artists.isEmpty()) {
            _state.value = SurpriseMeState(enabled = false)
            return
        }
        pick(artists, excludeVideoId = playedVideoId)
    }

    fun refresh(
        artists: List<String>,
        excludeVideoId: String? = null,
    ) {
        if (artists.isEmpty()) {
            _state.value = _state.value.copy(song = null, loading = false, enabled = false)
            return
        }
        pick(artists, excludeVideoId)
    }

    private fun pick(
        artists: List<String>,
        excludeVideoId: String?,
    ) {
        val request = ++generation
        job?.cancel()
        _state.value = _state.value.copy(loading = true, enabled = true)
        job = scope.launch {
            val song = chooseSong(artists, excludeVideoId)
            if (request != generation) return@launch
            if (song == null) {
                _state.value = _state.value.copy(song = null, loading = false)
                return@launch
            }
            val pickedAt = System.currentTimeMillis()
            _state.value = SurpriseMeState(
                song = song,
                pickedAtMillis = pickedAt,
                loading = false,
                enabled = true,
            )
            persist(song, pickedAt)
        }
    }

    private suspend fun chooseSong(
        artists: List<String>,
        excludeVideoId: String?,
    ): Song? {
        val names = artists.map(String::trim).filter(String::isNotEmpty).distinct()
        if (names.isEmpty()) return null

        // Cached top songs first — nearly always instant.
        val cached = names.flatMap { name -> ArtistTopSongsCache.get(name)?.songs.orEmpty() }
        val recent = synchronized(recentLock) { recentIds.toSet() }
        val cachedCandidates = cached
            .filter { it.videoId != excludeVideoId }
            .filterNot { it.videoId in recent }
            .distinctBy(Song::videoId)
        if (cachedCandidates.isNotEmpty()) return cachedCandidates.random()

        // The cache was empty or entirely recent. Drop the recent filter before
        // spending a network request on a song that is already here.
        val cachedFallback = cached
            .filter { it.videoId != excludeVideoId }
            .distinctBy(Song::videoId)
        if (cachedFallback.isNotEmpty()) return cachedFallback.random()

        // One artist fetch at a time, shuffled, until one has something.
        for (name in names.shuffled()) {
            val browseId = ArtistInfoCache.get(name)?.browseId
            val songs = ArtistTopSongsCache.getOrFetch(name, browseId)
                .filter { it.videoId != excludeVideoId }
                .distinctBy(Song::videoId)
            if (songs.isNotEmpty()) return songs.random()
        }
        return null
    }

    private fun rememberRecent(videoId: String) {
        if (videoId.isBlank()) return
        synchronized(recentLock) {
            while (videoId in recentIds) recentIds.remove(videoId)
            recentIds.addLast(videoId)
            while (recentIds.size > MAX_RECENT) recentIds.removeFirst()
        }
    }

    private fun persist(song: Song, pickedAt: Long) {
        if (!this::prefs.isInitialized) return
        val payload = songToJson(song)
        val recent = synchronized(recentLock) { recentIds.joinToString(",") }
        prefs.edit {
            putLong(KEY_PICKED_AT, pickedAt)
            putString(KEY_SONG, payload)
            putString(KEY_RECENT, recent)
        }
    }

    private fun songToJson(song: Song): String = JSONObject().apply {
        put("videoId", song.videoId)
        put("title", song.title)
        put("artist", song.artist)
        put("thumbnailUrl", song.thumbnailUrl)
        put("durationText", song.durationText)
        put("artistId", song.artistId)
        put("albumId", song.albumId)
        put("albumName", song.albumName)
    }.toString()

    private fun songFromJson(raw: String): Song? = runCatching {
        val json = JSONObject(raw)
        val videoId = json.optString("videoId")
        val title = json.optString("title")
        val artist = json.optString("artist")
        if (videoId.isBlank() || title.isBlank()) return@runCatching null
        Song(
            videoId = videoId,
            title = title,
            artist = artist,
            thumbnailUrl = json.optString("thumbnailUrl").takeIf(String::isNotBlank),
            durationText = json.optString("durationText").takeIf(String::isNotBlank),
            artistId = json.optString("artistId").takeIf(String::isNotBlank),
            albumId = json.optString("albumId").takeIf(String::isNotBlank),
            albumName = json.optString("albumName").takeIf(String::isNotBlank),
        )
    }.getOrNull()

    /** Only for tests; production code never has to reset a live store. */
    internal fun clearForTest() {
        job?.cancel()
        synchronized(recentLock) { recentIds.clear() }
        _state.value = SurpriseMeState()
    }
}
