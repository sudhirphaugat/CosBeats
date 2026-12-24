package com.cosbeats.music.data.history

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.cosbeats.music.data.canvas.stripTrailingAlbumSuffix
import com.cosbeats.music.data.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Stores and manages recently played songs locally on device.
 * Guarantees that recently played songs are available immediately,
 * offline, and without requiring any Google account sign-in.
 */
object RecentHistoryStore {

    private const val PREFS_NAME = "cosbeats_recent_history"
    private const val KEY_RECENT = "recent_songs"
    private const val MAX_ENTRIES = 35

    private lateinit var prefs: SharedPreferences
    private val _recentSongs = MutableStateFlow<List<Song>>(emptyList())
    val recentSongs: StateFlow<List<Song>> = _recentSongs.asStateFlow()

    fun init(context: Context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        load()
    }

    private fun load() {
        if (!this::prefs.isInitialized) return
        val raw = prefs.getString(KEY_RECENT, null) ?: return
        try {
            val arr = JSONArray(raw)
            val list = mutableListOf<Song>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val song = jsonToSong(obj)
                if (song != null) list.add(song)
            }
            _recentSongs.value = list
        } catch (_: Exception) {
        }
    }

    fun record(song: Song) {
        if (song.videoId.isBlank()) return
        val current = _recentSongs.value
        val deduped = current.filterNot { it.videoId == song.videoId }
        val updated = (listOf(song) + deduped).take(MAX_ENTRIES)
        _recentSongs.value = updated
        save(updated)
    }

    fun recordAll(songs: List<Song>) {
        if (songs.isEmpty()) return
        val current = _recentSongs.value
        val validSongs = songs.filter { it.videoId.isNotBlank() }
        val seen = mutableSetOf<String>()
        val combined = mutableListOf<Song>()
        for (s in validSongs) {
            if (seen.add(s.videoId)) combined.add(s)
        }
        for (s in current) {
            if (seen.add(s.videoId)) combined.add(s)
        }
        val updated = combined.take(MAX_ENTRIES)
        _recentSongs.value = updated
        save(updated)
    }

    fun clear() {
        _recentSongs.value = emptyList()
        save(emptyList())
    }

    /**
     * Entries that can still be resolved to audio without a persisted [Song.localUri].
     * Local files keep their `content://` or `file://` URI as `videoId`, whereas
     * SMB and WebDAV entries need `localUri`, which this store does not persist.
     */
    internal fun isDirectlyResolvable(song: Song): Boolean =
        song.localUri != null || (!song.videoId.startsWith("smb:") && !song.videoId.startsWith("webdav:"))

    fun resumableSongs(): List<Song> = _recentSongs.value.filter(::isDirectlyResolvable)

    private fun save(songs: List<Song>) {
        if (!this::prefs.isInitialized) return
        try {
            val arr = JSONArray()
            for (s in songs) {
                arr.put(songToJson(s))
            }
            prefs.edit { putString(KEY_RECENT, arr.toString()) }
        } catch (_: Exception) {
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
        val thumb = obj.optString("thumbnailUrl").takeIf { it.isNotBlank() && it != "null" }
        val dur = obj.optString("durationText").takeIf { it.isNotBlank() && it != "null" }
        val artistId = obj.optString("artistId").takeIf { it.isNotBlank() && it != "null" }
        val albumId = obj.optString("albumId").takeIf { it.isNotBlank() && it != "null" }
        val albumName = obj.optString("albumName").takeIf { it.isNotBlank() && it != "null" }
        val artist = stripTrailingAlbumSuffix(obj.optString("artist"), albumName)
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
