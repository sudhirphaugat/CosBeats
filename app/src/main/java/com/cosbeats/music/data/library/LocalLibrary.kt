package com.cosbeats.music.data.library

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.cosbeats.music.data.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

enum class LibraryCollectionKind { PLAYLIST, ALBUM }

data class LocalPlaylist(
    val id: String,
    val title: String,
    val songs: List<Song>,
    /** Imported albums file under Albums; everything else is a playlist. */
    val kind: LibraryCollectionKind = LibraryCollectionKind.PLAYLIST,
    /** Non-null on an imported collection: `"spotify"` or `"youtube"`. */
    val provider: String? = null,
    /** Stable identity of the source collection, used to offer an in-place update. */
    val sourceKey: String? = null,
    val sourceUrl: String? = null,
    val importedAt: Long? = null,
) {
    val browseId: String get() = LocalLibrary.PREFIX + id
}

/** One collection ready to be committed by [LocalLibrary.saveImported]. */
data class ImportedCollectionInput(
    val title: String,
    val kind: LibraryCollectionKind,
    val songs: List<Song>,
    val provider: String? = null,
    val sourceKey: String? = null,
    val sourceUrl: String? = null,
)

/**
 * An album saved to the device library.
 *
 * Only the few things a Library card draws are kept. The tracks stay on
 * YouTube and are fetched again when the card is opened — the same path an
 * album card from search or an artist page already takes.
 */
data class SavedAlbum(
    val browseId: String,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String? = null,
)

object LocalLibrary {

    const val PREFIX = "local:library:"

    private const val PREF_NAME = "cosbeats_library"
    private const val LEGACY_PREF_NAME = "cosbeats_guest_library"
    private const val KEY_LIBRARY = "library_json"

    private lateinit var prefs: SharedPreferences
    private val lock = Any()

    private val _likedSongs = MutableStateFlow<List<Song>>(emptyList())
    val likedSongs: StateFlow<List<Song>> = _likedSongs.asStateFlow()

    private val _likedKeys = MutableStateFlow<Set<String>>(emptySet())
    val likedKeys: StateFlow<Set<String>> = _likedKeys.asStateFlow()

    private val _playlists = MutableStateFlow<List<LocalPlaylist>>(emptyList())
    val playlists: StateFlow<List<LocalPlaylist>> = _playlists.asStateFlow()

    private val _savedArtists = MutableStateFlow<List<String>>(emptyList())
    val savedArtists: StateFlow<List<String>> = _savedArtists.asStateFlow()

    private val _savedAlbums = MutableStateFlow<List<SavedAlbum>>(emptyList())
    val savedAlbums: StateFlow<List<SavedAlbum>> = _savedAlbums.asStateFlow()

    fun init(context: Context) {
        if (this::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        migrateLegacyLibrary(context)
        load()
        migrateLegacyPlaylists(context)
    }

    /**
     * Moves the library written by builds that still called it the "guest"
     * library into its local name. The JSON is copied whole, so likes,
     * playlists, saved artists and saved albums all survive the rename; the
     * old key is only dropped after the copy commits.
     */
    private fun migrateLegacyLibrary(context: Context) {
        if (prefs.contains(KEY_LIBRARY)) return
        val legacy = context.applicationContext.getSharedPreferences(
            LEGACY_PREF_NAME,
            Context.MODE_PRIVATE,
        )
        val raw = legacy.getString(KEY_LIBRARY, null) ?: return
        val copied = prefs.edit().putString(KEY_LIBRARY, raw).commit()
        if (copied) legacy.edit { remove(KEY_LIBRARY) }
    }

    fun identityKey(song: Song): String = song.videoId

    fun isLiked(song: Song): Boolean = identityKey(song) in _likedKeys.value

    fun toggleLike(song: Song): Boolean {
        val key = identityKey(song)
        var nowLiked = false
        synchronized(lock) {
            val current = _likedSongs.value
            val alreadyLiked = current.any { identityKey(it) == key }
            nowLiked = !alreadyLiked
            val next = if (nowLiked) {
                listOf(song.stored()) + current.filterNot { identityKey(it) == key }
            } else {
                current.filterNot { identityKey(it) == key }
            }
            publishLiked(next)
        }
        persist()
        return nowLiked
    }

    fun isAlbumSaved(browseId: String): Boolean =
        _savedAlbums.value.any { it.browseId == browseId }

    /**
     * Saves [album] to the device library, or takes it back out, and returns
     * whether it is saved afterwards.
     *
     * The browse id is the identity: the same release opened from search, an
     * artist page or the Library is one entry, not three. New saves go to the
     * front, which is how every other local collection here orders itself.
     */
    fun toggleAlbum(album: SavedAlbum): Boolean {
        var saved = false
        synchronized(lock) {
            val current = _savedAlbums.value
            saved = current.none { it.browseId == album.browseId }
            _savedAlbums.value = if (saved) {
                listOf(album) + current.filterNot { it.browseId == album.browseId }
            } else {
                current.filterNot { it.browseId == album.browseId }
            }
            persistLocked()
        }
        return saved
    }

    fun playlist(browseId: String): LocalPlaylist? = synchronized(lock) {
        _playlists.value.firstOrNull { it.id == browseId || it.browseId == browseId }
    }

    /**
     * Imports playlists created by the old Spotify-import fallback store, then
     * removes that store. They become ordinary local playlists.
     */
    private fun migrateLegacyPlaylists(context: Context) {
        val old = context.applicationContext.getSharedPreferences(
            "cosbeats_local_playlists",
            Context.MODE_PRIVATE,
        )
        val raw = old.getString("playlists_json", null) ?: return
        runCatching {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val title = obj.optString("title").trim()
                if (title.isEmpty()) continue
                if (_playlists.value.any { it.title.equals(title, ignoreCase = true) }) continue
                val songsArray = obj.optJSONArray("songs") ?: continue
                val songs = buildList {
                    for (j in 0 until songsArray.length()) {
                        val s = songsArray.getJSONObject(j)
                        val videoId = s.optString("videoId", "")
                        val songTitle = s.optString("title", "")
                        if (videoId.isBlank() || songTitle.isBlank()) continue
                        add(
                            Song(
                                videoId = videoId,
                                title = songTitle,
                                artist = s.optString("artist", ""),
                                thumbnailUrl = s.optString("thumbnailUrl", null)
                                    .takeIf { !it.isNullOrBlank() && it != "null" },
                                durationText = s.optString("durationText", null)
                                    .takeIf { !it.isNullOrBlank() && it != "null" },
                                artistId = s.optString("artistId", null)
                                    .takeIf { !it.isNullOrBlank() && it != "null" },
                                albumId = s.optString("albumId", null)
                                    .takeIf { !it.isNullOrBlank() && it != "null" },
                                albumName = s.optString("albumName", null)
                                    .takeIf { !it.isNullOrBlank() && it != "null" },
                                isVideo = s.optBoolean("isVideo", false),
                            ),
                        )
                    }
                }
                if (songs.isNotEmpty()) create(title, songs)
            }
        }
        old.edit { remove("playlists_json") }
    }

    fun create(title: String, songs: List<Song> = emptyList()): LocalPlaylist {
        synchronized(lock) {
            val playlist = LocalPlaylist(
                id = nextPlaylistId(_playlists.value),
                title = title.trim(),
                songs = songs.distinctBy { identityKey(it) }.map { it.stored() },
            )
            _playlists.value = _playlists.value + playlist
            persistLocked()
            return playlist
        }
    }

    /**
     * Commits a reviewed import in one library write.
     *
     * With [updateExisting], an existing collection with the same [sourceKey]
     * has its track snapshot replaced while its local id and renamed title are
     * kept. Without it, the import is always a new copy with no source key, so a
     * later update cannot overwrite it.
     */
    fun saveImported(
        inputs: List<ImportedCollectionInput>,
        updateExisting: Boolean,
    ): List<LocalPlaylist> {
        val importedAt = System.currentTimeMillis()
        synchronized(lock) {
            var list = _playlists.value
            val saved = mutableListOf<LocalPlaylist>()
            val claimedKeys = HashSet<String>()
            for (input in inputs) {
                if (input.songs.isEmpty()) continue
                val songs = input.songs.distinctBy { identityKey(it) }.map { it.stored() }
                val key = input.sourceKey
                val existing = if (updateExisting && key != null && key !in claimedKeys) {
                    list.firstOrNull { it.sourceKey == key }
                } else {
                    null
                }
                if (existing != null) {
                    claimedKeys += key!!
                    val updated = existing.copy(
                        songs = songs,
                        kind = input.kind,
                        provider = input.provider,
                        sourceKey = key,
                        sourceUrl = input.sourceUrl,
                        importedAt = importedAt,
                    )
                    list = list.map { if (it.id == existing.id) updated else it }
                    saved += updated
                } else {
                    val keepSource = updateExisting && key != null && key !in claimedKeys
                    if (keepSource) claimedKeys += key!!
                    val playlist = LocalPlaylist(
                        id = nextPlaylistId(list),
                        title = input.title.trim().ifBlank { "Imported playlist" },
                        songs = songs,
                        kind = input.kind,
                        provider = input.provider,
                        sourceKey = key.takeIf { keepSource },
                        sourceUrl = input.sourceUrl,
                        importedAt = importedAt,
                    )
                    list = list + playlist
                    saved += playlist
                }
            }
            if (saved.isNotEmpty()) {
                _playlists.value = list
                persistLocked()
            }
            return saved
        }
    }

    private fun nextPlaylistId(list: List<LocalPlaylist>): String {
        val base = "g" + System.currentTimeMillis().toString(36)
        val ids = list.mapTo(HashSet()) { it.id }
        if (base !in ids) return base
        var n = 1
        while ("$base-$n" in ids) n++
        return "$base-$n"
    }

    class AddResult(val added: Int, val alreadyThere: Int)

    fun add(ids: Collection<String>, songs: List<Song>): AddResult {
        val incoming = songs.distinctBy { identityKey(it) }
        var added = 0
        var alreadyThere = 0
        synchronized(lock) {
            _playlists.value = _playlists.value.map { playlist ->
                if (playlist.id !in ids) return@map playlist
                val known = playlist.songs.mapTo(HashSet()) { identityKey(it) }
                val fresh = incoming.filter { known.add(identityKey(it)) }.map { it.stored() }
                if (fresh.isEmpty()) {
                    alreadyThere++
                    return@map playlist
                }
                added++
                playlist.copy(songs = playlist.songs + fresh)
            }
            persistLocked()
        }
        return AddResult(added, alreadyThere)
    }

    fun remove(playlistId: String, song: Song) {
        val key = identityKey(song)
        synchronized(lock) {
            _playlists.value = _playlists.value.map { playlist ->
                if (playlist.id != playlistId) {
                    playlist
                } else {
                    playlist.copy(songs = playlist.songs.filterNot { identityKey(it) == key })
                }
            }
            persistLocked()
        }
    }

    fun rename(playlistId: String, title: String) {
        if (title.isBlank()) return
        synchronized(lock) {
            _playlists.value = _playlists.value.map { playlist ->
                if (playlist.id == playlistId) playlist.copy(title = title.trim()) else playlist
            }
            persistLocked()
        }
    }

    fun delete(playlistId: String) {
        synchronized(lock) {
            _playlists.value = _playlists.value.filterNot { it.id == playlistId }
            persistLocked()
        }
    }

    fun isArtistSaved(name: String): Boolean {
        val target = name.trim()
        if (target.isEmpty()) return false
        return _savedArtists.value.any { it.equals(target, ignoreCase = true) }
    }

    /**
     * Seeds saved library artists once (e.g. strictly the user's onboarding picks)
     * without ever overwriting existing saved/pinned artists or adding played-song artists.
     */
    fun seedArtistsIfEmpty(names: List<String>) {
        val cleaned = names.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
        if (cleaned.isEmpty()) return
        synchronized(lock) {
            if (_savedArtists.value.isNotEmpty()) return
            _savedArtists.value = cleaned
            persistLocked()
        }
    }

    fun toggleArtist(name: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return false
        var saved = false
        synchronized(lock) {
            val current = _savedArtists.value
            val exists = current.any { it.equals(trimmed, ignoreCase = true) }
            if (exists) {
                _savedArtists.value = current.filterNot { it.equals(trimmed, ignoreCase = true) }
                saved = false
            } else {
                _savedArtists.value = current + trimmed
                saved = true
            }
            persistLocked()
        }
        return saved
    }

    internal fun clearForTest() {
        synchronized(lock) {
            publishLiked(emptyList())
            _playlists.value = emptyList()
            _savedArtists.value = emptyList()
            _savedAlbums.value = emptyList()
        }
    }

    private fun publishLiked(songs: List<Song>) {
        _likedSongs.value = songs
        _likedKeys.value = songs.mapTo(HashSet()) { identityKey(it) }
    }

    private fun persist() {
        synchronized(lock) { persistLocked() }
    }

    private fun persistLocked() {
        if (!this::prefs.isInitialized) return
        runCatching {
            val root = JSONObject()
                .put("liked", JSONArray().apply {
                    _likedSongs.value.forEach { put(it.toJson()) }
                })
                .put("playlists", JSONArray().apply {
                    _playlists.value.forEach { playlist ->
                        put(
                            JSONObject()
                                .put("id", playlist.id)
                                .put("title", playlist.title)
                                .put("kind", playlist.kind.name)
                                .putOpt("provider", playlist.provider)
                                .putOpt("sourceKey", playlist.sourceKey)
                                .putOpt("sourceUrl", playlist.sourceUrl)
                                .putOpt("importedAt", playlist.importedAt)
                                .put("songs", JSONArray().apply {
                                    playlist.songs.forEach { put(it.toJson()) }
                                }),
                        )
                    }
                })
                .put("artists", JSONArray().apply {
                    _savedArtists.value.forEach { put(it) }
                })
                .put("albums", JSONArray().apply {
                    _savedAlbums.value.forEach { put(it.toJson()) }
                })
            prefs.edit { putString(KEY_LIBRARY, root.toString()) }
        }
    }

    private fun load() {
        val raw = prefs.getString(KEY_LIBRARY, null) ?: return
        runCatching {
            val root = JSONObject(raw)
            val liked = root.optJSONArray("liked") ?: JSONArray()
            publishLiked((0 until liked.length()).mapNotNull { songFrom(liked.optJSONObject(it)) })
            val playlists = root.optJSONArray("playlists") ?: JSONArray()
            _playlists.value = (0 until playlists.length()).mapNotNull { index ->
                val obj = playlists.optJSONObject(index) ?: return@mapNotNull null
                val songs = obj.optJSONArray("songs") ?: JSONArray()
                LocalPlaylist(
                    id = obj.optString("id"),
                    title = obj.optString("title"),
                    songs = (0 until songs.length()).mapNotNull { songFrom(songs.optJSONObject(it)) },
                    kind = runCatching {
                        LibraryCollectionKind.valueOf(obj.optString("kind", "PLAYLIST"))
                    }.getOrDefault(LibraryCollectionKind.PLAYLIST),
                    provider = obj.textOrNull("provider"),
                    sourceKey = obj.textOrNull("sourceKey"),
                    sourceUrl = obj.textOrNull("sourceUrl"),
                    importedAt = if (obj.has("importedAt") && !obj.isNull("importedAt")) obj.optLong("importedAt") else null,
                )
            }
            val artistsArr = root.optJSONArray("artists") ?: JSONArray()
            val artistList = mutableListOf<String>()
            val seenArtists = HashSet<String>()
            for (i in 0 until artistsArr.length()) {
                val a = artistsArr.optString(i).trim()
                if (a.isNotEmpty() && seenArtists.add(a.lowercase())) {
                    artistList += a
                }
            }
            _savedArtists.value = artistList
            val albumsArr = root.optJSONArray("albums") ?: JSONArray()
            _savedAlbums.value = (0 until albumsArr.length())
                .mapNotNull { albumFrom(albumsArr.optJSONObject(it)) }
                .distinctBy { it.browseId }
        }
    }

    private fun Song.stored(): Song = Song(
        videoId = videoId,
        title = title,
        artist = artist,
        thumbnailUrl = thumbnailUrl,
        durationText = durationText,
        artistId = artistId,
        albumId = albumId,
        albumName = albumName,
        isVideo = isVideo,
        isVideoOrigin = isVideoOrigin,
        localUri = localUri,
        localPath = localPath,
    )

    private fun Song.toJson(): JSONObject = JSONObject().apply {
        put("videoId", videoId)
        put("title", title)
        put("artist", artist)
        putOpt("thumbnailUrl", thumbnailUrl)
        putOpt("durationText", durationText)
        putOpt("artistId", artistId)
        putOpt("albumId", albumId)
        putOpt("albumName", albumName)
        put("isVideo", isVideo)
        put("isVideoOrigin", isVideoOrigin)
        putOpt("localUri", localUri)
        putOpt("localPath", localPath)
    }

    private fun songFrom(obj: JSONObject?): Song? {
        if (obj == null) return null
        val videoId = obj.optString("videoId").takeIf { it.isNotBlank() } ?: return null
        fun text(key: String): String? = obj.optString(key).takeIf { it.isNotBlank() && it != "null" }
        return Song(
            videoId = videoId,
            title = obj.optString("title"),
            artist = obj.optString("artist"),
            thumbnailUrl = text("thumbnailUrl"),
            durationText = text("durationText"),
            artistId = text("artistId"),
            albumId = text("albumId"),
            albumName = text("albumName"),
            isVideo = obj.optBoolean("isVideo", false),
            isVideoOrigin = obj.optBoolean("isVideoOrigin", obj.optBoolean("isVideo", false)),
            localUri = text("localUri"),
            localPath = text("localPath"),
        )
    }

    private fun SavedAlbum.toJson(): JSONObject = JSONObject().apply {
        put("browseId", browseId)
        put("title", title)
        put("subtitle", subtitle)
        putOpt("thumbnailUrl", thumbnailUrl)
    }

    private fun albumFrom(obj: JSONObject?): SavedAlbum? {
        if (obj == null) return null
        val browseId = obj.optString("browseId").takeIf { it.isNotBlank() } ?: return null
        return SavedAlbum(
            browseId = browseId,
            title = obj.optString("title"),
            subtitle = obj.optString("subtitle"),
            thumbnailUrl = obj.optString("thumbnailUrl")
                .takeIf { it.isNotBlank() && it != "null" },
        )
    }
}

private fun JSONObject.textOrNull(key: String): String? =
    if (!has(key) || isNull(key)) null else optString(key).takeIf { it.isNotBlank() && it != "null" }
