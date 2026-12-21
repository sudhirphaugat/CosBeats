package com.cosbeats.music.data.jiosaavn

import com.cosbeats.music.data.Http
import com.cosbeats.music.data.TrackLog
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import java.net.URLEncoder
import java.util.Base64
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

private const val TAG = "JioSaavn"

/**
 * The public JioSaavn catalogue API, used only for matching and stream
 * resolution. No Jio row ever becomes a queue identity or a library entry.
 *
 * The search/detail shapes and the DES key are the ones the server resolver
 * used. `ctx=wap6dot0` is deliberate: `song.getDetails` returns
 * `{ "songs": [...] }` there, while `ctx=android` returns a map keyed by id.
 */
object JioSaavnClient {

    private const val API = "https://www.jiosaavn.com/api.php"
    private const val CONTEXT = "wap6dot0"
    private const val DES_KEY = "38346591"
    private const val SEARCH_CACHE_MS = 5 * 60 * 1000L
    private const val URL_CACHE_MS = 15 * 60 * 1000L
    private const val NEGATIVE_CACHE_MS = 5 * 60 * 1000L

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val searchCache = ConcurrentHashMap<String, CachedSearch>()
    private val urlCache = ConcurrentHashMap<String, CachedUrl>()
    private val negativeCache = ConcurrentHashMap<String, Long>()

    private val userAgent =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"

    private data class CachedSearch(val tracks: List<JioTrack>, val at: Long)
    private data class CachedUrl(val choice: JioStreamChoice, val at: Long)

    suspend fun search(query: String): List<JioTrack> {
        val key = query.trim().lowercase(Locale.ROOT)
        if (key.isEmpty()) return emptyList()
        searchCache[key]?.let { if (System.currentTimeMillis() - it.at < SEARCH_CACHE_MS) return it.tracks }
        if ((negativeCache["s:$key"] ?: 0L) > System.currentTimeMillis()) return emptyList()

        val url = "$API?__call=search.getResults&q=${URLEncoder.encode(query, "UTF-8")}" +
            "&_format=json&api_version=4&ctx=$CONTEXT"
        val body = get(url) ?: return emptyList()
        val tracks = runCatching {
            val root = json.parseToJsonElement(body).jsonObject
            root["results"]?.jsonArray.orEmpty()
                .mapNotNull { element -> element as? JsonObject }
                .filter { it["type"]?.jsonPrimitive?.contentOrNull == "song" }
                .mapNotNull(::parseTrack)
        }.getOrElse {
            TrackLog.w(TAG, "search parse failed: ${it.message}")
            emptyList()
        }
        if (tracks.isEmpty()) {
            negativeCache["s:$key"] = System.currentTimeMillis() + NEGATIVE_CACHE_MS
        } else {
            searchCache[key] = CachedSearch(tracks, System.currentTimeMillis())
        }
        return tracks
    }

    suspend fun details(trackId: String): JioTrack? {
        if (trackId.isBlank()) return null
        val url = "$API?__call=song.getDetails&pids=${URLEncoder.encode(trackId, "UTF-8")}" +
            "&_format=json&api_version=4&ctx=$CONTEXT"
        val body = get(url) ?: return null
        return runCatching {
            val root = json.parseToJsonElement(body).jsonObject
            val songs = root["songs"] as? JsonArray
            val element = songs?.firstOrNull() as? JsonObject ?: return@runCatching null
            parseTrack(element)
        }.getOrElse {
            TrackLog.w(TAG, "details parse failed for $trackId: ${it.message}")
            null
        }
    }

    /**
     * The best playable rendition for [track], or null when the stream would be
     * below what the catalogue already serves.
     *
     * A 320 URL is selected when the catalogue says one exists. When it does
     * not, one HEAD request checks whether the CDN nevertheless has it; if not,
     * the offered rendition is used when it is at least 160 kbps. Anything at
     * 96 kbps or below is rejected so the player falls back to the standard
     * catalogue stream rather than downgrading.
     */
    suspend fun bestStream(track: JioTrack): JioStreamChoice? {
        urlCache[track.id]?.let { if (System.currentTimeMillis() - it.at < URL_CACHE_MS) return it.choice }
        if ((negativeCache["u:${track.id}"] ?: 0L) > System.currentTimeMillis()) return null

        val encrypted = track.encryptedMediaUrl?.takeIf { it.isNotBlank() } ?: return null
        val decrypted = decrypt(encrypted) ?: return null
        var choice = selectBestStream(decrypted, track.supports320)

        if (choice == null) {
            negativeCache["u:${track.id}"] = System.currentTimeMillis() + NEGATIVE_CACHE_MS
            return null
        }

        if (choice.kbps == 320 && !track.supports320) {
            val probe = probe320(choice.url)
            choice = if (probe != null) {
                JioStreamChoice(probe, 320)
            } else {
                val offered = offeredKbps(decrypted)
                if (offered != null && offered >= 160) JioStreamChoice(decrypted, offered) else null
            }
        }

        if (choice == null || (choice.kbps ?: 0) <= 96) {
            negativeCache["u:${track.id}"] = System.currentTimeMillis() + NEGATIVE_CACHE_MS
            return null
        }
        urlCache[track.id] = CachedUrl(choice, System.currentTimeMillis())
        return choice
    }

    /**
     * Pure URL selection, exposed for tests. The rewrite is applied only when
     * the catalogue says a 320 rendition exists; the caller may probe `_320`
     * separately when it does not.
     */
    fun selectBestStream(decryptedUrl: String, supports320: Boolean): JioStreamChoice? {
        if (decryptedUrl.isBlank()) return null
        val rendition = RENDITION.find(decryptedUrl)
            ?: return JioStreamChoice(decryptedUrl, null)
        val offered = rendition.groupValues[1].toInt()
        if (!supports320) return JioStreamChoice(decryptedUrl, offered)
        val extension = rendition.groupValues[2]
        return JioStreamChoice(
            decryptedUrl.replaceRange(rendition.range, "_320.$extension"),
            320,
        )
    }

    fun offeredKbps(decryptedUrl: String): Int? =
        RENDITION.find(decryptedUrl)?.groupValues?.get(1)?.toIntOrNull()

    fun decrypt(encrypted: String): String? = runCatching {
        val cipher = Cipher.getInstance("DES/ECB/PKCS5Padding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(DES_KEY.toByteArray(Charsets.UTF_8), "DES"),
        )
        val decoded = Base64.getDecoder().decode(encrypted)
        cipher.doFinal(decoded).toString(Charsets.UTF_8)
            .trimEnd { it.code < 0x20 || it.code == 0x7F }
            .replace(Regex("^http://", RegexOption.IGNORE_CASE), "https://")
    }.getOrNull()

    private fun probe320(url: String): String? {
        val candidate = RENDITION.replace(url) { match ->
            "_320.${match.groupValues[2]}"
        }
        if (candidate == url) return null
        return runCatching {
            val request = Request.Builder()
                .url(candidate)
                .head()
                .header("User-Agent", "Mozilla/5.0")
                .build()
            Http.client.newCall(request).execute().use { response ->
                if (response.isSuccessful) candidate else null
            }
        }.getOrNull()
    }

    private fun parseTrack(object0: JsonObject): JioTrack? {
        val id = object0["id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
        val more = object0["more_info"] as? JsonObject
        val artistMap = more?.get("artistMap") as? JsonObject
        val durationSec = more?.get("duration")?.jsonPrimitive?.contentOrNull?.toLongOrNull()
            ?: object0["duration"]?.jsonPrimitive?.contentOrNull?.toLongOrNull()
        val has320 = more?.get("320kbps")?.jsonPrimitive?.contentOrNull
            ?.equals("true", ignoreCase = true) == true
        val explicit = object0["explicit_content"]?.jsonPrimitive?.contentOrNull
            ?.let { it == "1" || it.equals("true", ignoreCase = true) } == true
        return JioTrack(
            id = id,
            title = JioSaavnMatcher.decodeHtmlEntities(
                object0["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            ),
            album = JioSaavnMatcher.decodeHtmlEntities(
                more?.get("album")?.jsonPrimitive?.contentOrNull,
            ).takeIf { it.isNotBlank() },
            durationMs = durationSec?.takeIf { it > 0 }?.let { it * 1000L },
            imageUrl = object0["image"]?.jsonPrimitive?.contentOrNull
                ?.replace("150x150", "500x500")
                ?.replace("50x50", "500x500"),
            explicit = explicit,
            supports320 = has320,
            encryptedMediaUrl = more?.get("encrypted_media_url")?.jsonPrimitive?.contentOrNull,
            primaryArtists = names(artistMap, "primary_artists"),
            featuredArtists = names(artistMap, "featured_artists"),
            creditArtists = names(artistMap, "artists"),
        )
    }

    private fun names(artistMap: JsonObject?, key: String): List<String> =
        (artistMap?.get(key) as? JsonArray).orEmpty()
            .mapNotNull { element ->
                when (element) {
                    is JsonObject -> element["name"]?.jsonPrimitive?.contentOrNull
                    else -> element.jsonPrimitive.contentOrNull
                }
            }
            .map { JioSaavnMatcher.decodeHtmlEntities(it) }
            .filter { it.isNotBlank() }

    private fun get(url: String): String? = runCatching {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("Accept-Language", "en-IN,en;q=0.9")
            .header("Cookie", "explicit_content=1")
            .header("User-Agent", userAgent)
            .build()
        Http.client.newCall(request).execute().use { response ->
            if (response.isSuccessful) response.body?.string() else null
        }
    }.getOrElse {
        TrackLog.w(TAG, "request failed: ${it.message}")
        null
    }

    private val RENDITION = Regex(
        "_(48|96|160|320)\\.(mp4|aac|mp3)(?=[?#]|\$)",
        RegexOption.IGNORE_CASE,
    )
}
