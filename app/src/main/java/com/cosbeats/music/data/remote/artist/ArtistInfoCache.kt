package com.cosbeats.music.data.remote.artist

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.cosbeats.music.data.YtMusicRepository
import com.cosbeats.music.data.model.BrowseType
import com.cosbeats.music.data.model.SearchFilter
import com.cosbeats.music.data.model.SearchResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

data class ArtistInfo(
    val name: String,
    val browseId: String?,
    val thumbnailUrl: String?,
)

object ArtistInfoCache {

    private const val PREFS_NAME = "cosbeats_artist_cache"
    private lateinit var prefs: SharedPreferences
    private val cacheScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val memoryCache = ConcurrentHashMap<String, ArtistInfo>()
    private val inFlightResolves = ConcurrentHashMap<String, Deferred<ArtistInfo>>()
    private val _artistMap = MutableStateFlow<Map<String, ArtistInfo>>(emptyMap())
    val artistMap: StateFlow<Map<String, ArtistInfo>> = _artistMap.asStateFlow()

    fun init(context: Context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        loadFromPrefs()
    }

    private fun loadFromPrefs() {
        if (!this::prefs.isInitialized) return
        val all = prefs.all
        for ((key, value) in all) {
            val raw = value as? String ?: continue
            try {
                val json = JSONObject(raw)
                val info = ArtistInfo(
                    name = json.optString("name", key),
                    browseId = json.optString("browseId").takeIf { it.isNotBlank() },
                    thumbnailUrl = json.optString("thumbnailUrl").takeIf { it.isNotBlank() },
                )
                memoryCache[key.lowercase()] = info
            } catch (_: Exception) {}
        }
        _artistMap.value = HashMap(memoryCache)
    }

    fun get(name: String): ArtistInfo? = memoryCache[name.trim().lowercase()]

    fun put(name: String, thumbnailUrl: String?, browseId: String? = null) {
        val trimmed = name.trim()
        val key = trimmed.lowercase()
        val existing = memoryCache[key]
        val updated = ArtistInfo(
            name = existing?.name ?: trimmed,
            browseId = browseId ?: existing?.browseId,
            thumbnailUrl = thumbnailUrl ?: existing?.thumbnailUrl,
        )
        save(key, updated)
    }

    suspend fun resolve(name: String): ArtistInfo = withContext(Dispatchers.IO) {
        val trimmed = name.trim()
        val key = trimmed.lowercase()
        get(key)?.let { existing ->
            if (!existing.thumbnailUrl.isNullOrBlank() && !existing.browseId.isNullOrBlank()) {
                return@withContext existing
            }
        }

        val deferred = inFlightResolves[key]?.takeIf { it.isActive } ?: synchronized(inFlightResolves) {
            inFlightResolves[key]?.takeIf { it.isActive } ?: cacheScope.async {
                try {
                    fetchArtistInfo(trimmed, key)
                } finally {
                    inFlightResolves.remove(key)
                }
            }.also { inFlightResolves[key] = it }
        }
        deferred.await()
    }

    private suspend fun fetchArtistInfo(trimmed: String, key: String): ArtistInfo {
        val searchRes = YtMusicRepository.search(trimmed, SearchFilter.ARTISTS).getOrNull()
        val browseHit = searchRes?.filterIsInstance<SearchResult.Browse>()
            ?.firstOrNull { it.item.type == BrowseType.ARTIST }?.item
            ?: searchRes?.filterIsInstance<SearchResult.Browse>()?.firstOrNull()?.item

        var thumb = browseHit?.thumbnailUrl
        var bId = browseHit?.browseId

        if (thumb.isNullOrBlank() || bId.isNullOrBlank()) {
            val targetBrowseId = bId ?: YtMusicRepository.findArtistPageId(trimmed).getOrNull()
            if (targetBrowseId != null) {
                bId = targetBrowseId
                if (thumb.isNullOrBlank()) {
                    val page = YtMusicRepository.artistPage(targetBrowseId).getOrNull()
                    thumb = page?.thumbnailUrl
                }
            }
        }

        val existing = get(key)
        val info = ArtistInfo(
            name = browseHit?.title ?: existing?.name ?: trimmed,
            browseId = bId ?: existing?.browseId,
            thumbnailUrl = thumb ?: existing?.thumbnailUrl,
        )
        save(key, info)
        return info
    }

    private fun save(key: String, info: ArtistInfo) {
        memoryCache[key] = info
        _artistMap.value = HashMap(memoryCache)
        if (this::prefs.isInitialized) {
            try {
                val json = JSONObject().apply {
                    put("name", info.name)
                    if (info.browseId != null) put("browseId", info.browseId)
                    if (info.thumbnailUrl != null) put("thumbnailUrl", info.thumbnailUrl)
                }
                prefs.edit { putString(key, json.toString()) }
            } catch (_: Exception) {}
        }
    }
}
