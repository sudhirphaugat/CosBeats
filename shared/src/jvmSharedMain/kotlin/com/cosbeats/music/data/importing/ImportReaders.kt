/*
 * Copyright (C) 2026 CosBeats Project
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.cosbeats.music.data.importing

import com.cosbeats.music.data.Http
import com.cosbeats.music.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.Locale
import java.util.zip.ZipInputStream

/**
 * Reads a public Spotify playlist or album from the embed page.
 *
 * This is best-effort and deliberately does not call Spotify's private API with
 * an anonymous token. The embed's server-rendered `__NEXT_DATA__` already holds
 * the visible track list; if Spotify changes that shape, the error tells the
 * user to use an export file instead.
 */
object SpotifyEmbedReader {

    private const val MAX_BODY_CHARS = 4_000_000
    private val NEXT_DATA = Regex(
        """<script[^>]*id=["']__NEXT_DATA__["'][^>]*>(.*?)</script>""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
    )

    suspend fun read(link: ImportLink.Spotify): ImportCollection {
        val path = if (link.kind == ImportCollectionKind.ALBUM) "album" else "playlist"
        val url = "https://open.spotify.com/embed/$path/${link.id}"
        val html = fetch(url)
        return parseHtml(html, link)
            ?: error("Spotify didn't return a readable track list for this link. Try importing an export file instead.")
    }

    internal fun parseHtml(html: String, link: ImportLink.Spotify): ImportCollection? {
        val match = NEXT_DATA.find(html) ?: return null
        val root = runCatching { Json.parseToJsonElement(match.groupValues[1]) }.getOrNull() ?: return null
        val data = root.asObj()?.obj("props")?.obj("pageProps")?.obj("state")?.obj("data") ?: return null
        val entity = data.obj("entity")
            ?: data.obj("entities")?.arr("items")?.firstOrNull()?.asObj()
            ?: return null
        val list = entity.arr("trackList") ?: return null
        val tracks = list.mapNotNull { element ->
            val row = element.asObj() ?: return@mapNotNull null
            val type = row.str("entityType")
            if (type != null && !type.equals("track", ignoreCase = true)) return@mapNotNull null
            val title = row.str("title") ?: row.str("name") ?: return@mapNotNull null
            if (title.isBlank()) return@mapNotNull null
            val uri = row.str("uri")
            val explicit = row.bool("isExplicit")
                ?: row.obj("contentRatings")?.arr("labels")
                    ?.any { it.asStr()?.equals("EXPLICIT", true) == true }
            ImportTrack(
                title = title,
                artist = row.str("subtitle") ?: row.str("artist") ?: "",
                durationSec = row.long("duration")?.let { (it / 1000).toInt().takeIf { s -> s > 0 } },
                explicit = explicit,
                providerTrackId = uri,
            )
        }.distinctBy { it.providerTrackId ?: "${it.title}\n${it.artist}" }
        if (tracks.isEmpty()) return null
        val title = entity.str("name") ?: entity.str("title") ?: when (link.kind) {
            ImportCollectionKind.ALBUM -> "Spotify album"
            ImportCollectionKind.PLAYLIST -> "Spotify playlist"
        }
        val cover = entity.obj("coverArt")?.arr("sources")?.firstOrNull()?.asObj()?.str("url")
        return ImportCollection(
            sourceKey = "spotify:${pathOf(link.kind)}:${link.id}",
            title = title,
            kind = link.kind,
            provider = ImportProvider.SPOTIFY,
            sourceUrl = link.sourceUrl,
            artworkUrl = cover,
            tracks = tracks,
            // Spotify's embed shows a bounded slice of very long collections;
            // 100 is the cap seen on public lists. Warn rather than presenting
            // that slice as the complete playlist.
            partialReason = if (tracks.size >= 100) {
                "Spotify's public link view may stop at ${tracks.size} tracks. Use an export file for the complete list."
            } else {
                null
            },
        )
    }

    private suspend fun fetch(url: String): String = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124 Mobile Safari/537.36")
            .header("Accept-Language", "en")
            .build()
        Http.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Spotify returned HTTP ${response.code}")
            val body = response.body?.string().orEmpty()
            require(body.length <= MAX_BODY_CHARS) { "Spotify response was unexpectedly large" }
            body
        }
    }

    private fun pathOf(kind: ImportCollectionKind) = if (kind == ImportCollectionKind.ALBUM) "album" else "playlist"
}

/** Resolves a YouTube video id that arrived without a title, via YouTube's public oEmbed endpoint. */
object YouTubeVideoMetadata {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetch(videoId: String): ImportTrack? = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://www.youtube.com/oembed?url=https://www.youtube.com/watch?v=$videoId&format=json"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0")
                .build()
            Http.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching null
                val root = json.parseToJsonElement(response.body?.string().orEmpty()).jsonObject
                val title = root["title"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                    ?: return@runCatching null
                val artist = root["author_name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val artwork = root["thumbnail_url"]?.jsonPrimitive?.contentOrNull
                ImportTrack(title = title, artist = artist, videoId = videoId, artworkUrl = artwork)
            }
        }.getOrNull()
    }
}

/**
 * Reads a local export: an Exportify CSV or ZIP, a Spotify account data export,
 * or a Google Takeout archive.
 *
 * ZIP entries are streamed and only the small set of relevant JSON/CSV files
 * are decoded; streaming-history and media entries are skipped without being
 * buffered in full.
 */
object ImportFileParser {

    private const val MAX_ENTRY_BYTES = 64 * 1024 * 1024

    suspend fun read(fileName: String, input: InputStream): List<ImportCollection> =
        withContext(Dispatchers.IO) {
            val buffered = BufferedInputStream(input)
            buffered.mark(4)
            val magic = ByteArray(4)
            val read = buffered.read(magic)
            buffered.reset()
            val isZip = read >= 4 && magic[0] == 'P'.code.toByte() && magic[1] == 'K'.code.toByte() &&
                (magic[2] == 3.toByte() || magic[2] == 5.toByte() || magic[2] == 7.toByte())
            val collections = if (isZip) readZip(buffered) else {
                val text = readLimited(buffered, MAX_ENTRY_BYTES).decodeToString()
                readText(fileName, text)
            }
            if (collections.isEmpty()) {
                error("No Spotify or YouTube Music playlists, albums, or liked songs were found in that file.")
            }
            collections
        }

    internal fun readBytes(fileName: String, bytes: ByteArray): List<ImportCollection> {
        val input = ByteArrayInputStream(bytes)
        val buffered = BufferedInputStream(input)
        buffered.mark(4)
        val magic = ByteArray(4)
        val read = buffered.read(magic)
        buffered.reset()
        val isZip = read >= 4 && magic[0] == 'P'.code.toByte() && magic[1] == 'K'.code.toByte() &&
            (magic[2] == 3.toByte() || magic[2] == 5.toByte() || magic[2] == 7.toByte())
        return if (isZip) readZip(buffered) else readText(fileName, bytes.decodeToString())
    }

    private fun readZip(stream: InputStream): List<ImportCollection> {
        val out = mutableListOf<ImportCollection>()
        ZipInputStream(stream).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory) continue
                val name = entry.name.replace('\\', '/')
                val lower = name.lowercase(Locale.ROOT)
                val relevant = lower.endsWith(".json") || lower.endsWith(".csv")
                if (!relevant) {
                    zip.closeEntry()
                    continue
                }
                // A Spotify export also contains streaming-history JSON and a
                // Takeout archive contains media and watch history. Oversized
                // or unrelated entries are skipped without failing the import.
                val bytes = try {
                    readLimited(zip, MAX_ENTRY_BYTES)
                } catch (_: Throwable) {
                    zip.closeEntry()
                    continue
                }
                zip.closeEntry()
                if (bytes.isEmpty()) continue
                runCatching { readText(name, bytes.decodeToString()) }
                    .onSuccess { out += it }
            }
        }
        return out
    }

    private fun readLimited(stream: InputStream, limit: Int): ByteArray {
        val buffer = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val n = stream.read(chunk)
            if (n < 0) break
            total += n
            if (total > limit) error("That file contains an entry that is too large to import")
            buffer.write(chunk, 0, n)
        }
        return buffer.toByteArray()
    }

    /** Classifies and parses one JSON/CSV entry. */
    internal fun readText(pathOrName: String, text: String): List<ImportCollection> {
        val base = pathOrName.substringAfterLast('/').substringAfterLast('\\')
        val lowerBase = base.lowercase(Locale.ROOT)
        val lowerPath = pathOrName.lowercase(Locale.ROOT)
        if (lowerBase.endsWith(".json")) {
            val root = runCatching { Json.parseToJsonElement(text.removePrefix("\uFEFF")) }.getOrNull()
                ?: return emptyList()
            return when {
                lowerBase == "yourlibrary.json" || root.asObj()?.containsKey("tracks") == true && root.asObj()?.containsKey("playlists") != true ->
                    parseSpotifyLibrary(root)
                lowerBase.startsWith("playlist") || root.asObj()?.containsKey("playlists") == true ->
                    parseSpotifyPlaylists(root)
                else -> emptyList()
            }
        }
        if (!lowerBase.endsWith(".csv")) return emptyList()
        val rows = ImportCsv.rows(text)
        if (rows.isEmpty()) return emptyList()
        val headers = rows.first().keys
        return when {
            "video id" in headers || "videoid" in headers -> listOf(parseYouTubeCsv(base, lowerPath, rows))
            "track name" in headers || "trackname" in headers || "track uri" in headers ->
                listOf(parseSpotifyCsv(base, rows))
            else -> emptyList()
        }
    }

    // ---- Spotify -----------------------------------------------------------

    private fun parseSpotifyLibrary(root: JsonElement): List<ImportCollection> {
        val tracks = root.asObj()?.arr("tracks")?.mapNotNull { element ->
            val row = element.asObj() ?: return@mapNotNull null
            val title = row.str("track") ?: row.str("trackName") ?: row.str("title") ?: return@mapNotNull null
            val uri = row.str("uri") ?: row.str("trackUri")
            if (title.isBlank() || uri?.startsWith("spotify:local", true) == true) return@mapNotNull null
            ImportTrack(
                title = title,
                artist = row.str("artist") ?: row.str("artistName") ?: "",
                album = row.str("album") ?: row.str("albumName"),
                providerTrackId = uri,
            )
        }.orEmpty().distinctBy { it.providerTrackId ?: "${it.title}\n${it.artist}" }
        if (tracks.isEmpty()) return emptyList()
        return listOf(
            ImportCollection(
                sourceKey = "spotify:liked",
                title = "Spotify Liked Songs",
                kind = ImportCollectionKind.PLAYLIST,
                provider = ImportProvider.SPOTIFY,
                tracks = tracks,
            ),
        )
    }

    private fun parseSpotifyPlaylists(root: JsonElement): List<ImportCollection> {
        val playlists = root.asObj()?.arr("playlists") ?: return emptyList()
        return playlists.mapNotNull { element ->
            val playlist = element.asObj() ?: return@mapNotNull null
            val name = playlist.str("name")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val items = playlist.arr("items") ?: return@mapNotNull null
            val tracks = items.mapNotNull { item ->
                val itemObj = item.asObj() ?: return@mapNotNull null
                val track = itemObj.obj("track") ?: if (itemObj.containsKey("trackName")) itemObj else return@mapNotNull null
                val uri = track.str("trackUri") ?: track.str("uri")
                if (uri?.startsWith("spotify:local", true) == true) return@mapNotNull null
                if (uri?.startsWith("spotify:episode", true) == true) return@mapNotNull null
                val title = track.str("trackName") ?: track.str("name") ?: track.str("title")
                    ?: return@mapNotNull null
                if (title.isBlank()) return@mapNotNull null
                val artist = track.str("artistName") ?: track.str("artist") ?: ""
                ImportTrack(
                    title = title,
                    artist = artist,
                    album = track.str("albumName") ?: track.str("album"),
                    providerTrackId = uri,
                )
            }.distinctBy { it.providerTrackId ?: "${it.title}\n${it.artist}" }
            if (tracks.isEmpty()) return@mapNotNull null
            ImportCollection(
                sourceKey = "spotify:export:playlist:${name.lowercase(Locale.ROOT)}",
                title = name,
                kind = ImportCollectionKind.PLAYLIST,
                provider = ImportProvider.SPOTIFY,
                tracks = tracks,
            )
        }
    }

    private fun parseSpotifyCsv(baseName: String, rows: List<Map<String, String>>): ImportCollection {
        val titleFromFile = readableName(baseName)
        val liked = titleFromFile.equals("liked songs", true) || titleFromFile.equals("liked music", true) ||
            titleFromFile.equals("your library", true)
        val title = if (liked) "Spotify Liked Songs" else titleFromFile
        val tracks = rows.mapNotNull { row ->
            val uri = row.value("track uri") ?: row.value("uri")
            if (uri?.startsWith("spotify:local", true) == true) return@mapNotNull null
            if (uri?.startsWith("spotify:episode", true) == true) return@mapNotNull null
            val trackTitle = row.value("track name") ?: row.value("title") ?: row.value("name")
                ?: return@mapNotNull null
            if (trackTitle.isBlank()) return@mapNotNull null
            val artists = row.value("artist name(s)") ?: row.value("artist name") ?: row.value("artists")
                ?: row.value("artist") ?: ""
            val durationMs = row.value("duration (ms)") ?: row.value("duration ms") ?: row.value("duration_ms")
            val explicit = row.value("explicit")?.let {
                when (it.lowercase(Locale.ROOT)) {
                    "true", "yes", "1" -> true
                    "false", "no", "0" -> false
                    else -> null
                }
            }
            ImportTrack(
                title = trackTitle,
                artist = artists,
                album = row.value("album name") ?: row.value("album"),
                durationSec = durationMs?.toDoubleOrNull()?.let { (it / 1000).toInt().takeIf { s -> s > 0 } },
                explicit = explicit,
                providerTrackId = uri,
            )
        }.distinctBy { it.providerTrackId ?: "${it.title}\n${it.artist}" }
        return ImportCollection(
            sourceKey = if (liked) "spotify:liked" else "spotify:csv:${title.lowercase(Locale.ROOT)}",
            title = title,
            kind = ImportCollectionKind.PLAYLIST,
            provider = ImportProvider.SPOTIFY,
            tracks = tracks,
        )
    }

    // ---- YouTube Takeout / CSV --------------------------------------------

    private fun parseYouTubeCsv(baseName: String, lowerPath: String, rows: List<Map<String, String>>): ImportCollection {
        val lowerName = baseName.lowercase(Locale.ROOT)
        val musicLibrary = lowerName.contains("music library songs") || lowerName.contains("music-library-songs")
        val likedVideos = lowerName == "liked videos.csv" || lowerName == "liked videos"
        val collectionTitle = when {
            musicLibrary -> "YouTube Music Liked Songs"
            likedVideos -> "YouTube Liked Videos"
            else -> readableName(baseName)
        }
        val sourceKey = when {
            musicLibrary -> "youtube:music-library"
            likedVideos -> "youtube:liked-videos"
            else -> "youtube:takeout:playlist:${collectionTitle.lowercase(Locale.ROOT)}"
        }
        val commonVideo = musicLibrary || likedVideos || lowerPath.contains("/playlists/") || lowerPath.startsWith("playlists/")
        val tracks = rows.mapNotNull { row ->
            val videoId = (row.value("video id") ?: row.value("videoid") ?: row.value("video_id"))?.trim()
                ?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val title = row.value("song title") ?: row.value("video title") ?: row.value("title") ?: ""
            val artist = row.value("artist name") ?: row.value("artist") ?: row.value("channel") ?: ""
            val album = row.value("album title") ?: row.value("album")
            val durationText = row.value("duration")
            ImportTrack(
                title = title,
                artist = artist,
                album = album,
                durationSec = parseDurationSeconds(durationText),
                providerTrackId = videoId,
                videoId = videoId,
                artworkUrl = "https://i.ytimg.com/vi/$videoId/mqdefault.jpg",
                isVideo = !musicLibrary,
            )
        }.distinctBy { it.videoId ?: "${it.title}\n${it.artist}" }
        return ImportCollection(
            sourceKey = sourceKey,
            title = collectionTitle,
            kind = ImportCollectionKind.PLAYLIST,
            provider = ImportProvider.YOUTUBE,
            tracks = tracks,
        )
    }

    private fun parseDurationSeconds(text: String?): Int? {
        val value = text?.trim()?.removeSuffix("s") ?: return null
        return when {
            value.contains(':') -> TrackDuration.secondsOf(value)
            else -> value.toDoubleOrNull()?.toInt()?.takeIf { it > 0 }
        }
    }

    private fun readableName(fileName: String): String {
        val base = fileName.substringAfterLast('/').substringAfterLast('\\').substringBeforeLast('.')
        val cleaned = base.replace('_', ' ').replace('-', ' ').replace(Regex("\\s+"), " ").trim()
        return cleaned.ifBlank { "Imported playlist" }
    }

    private fun Map<String, String>.value(key: String): String? =
        this[key]?.takeIf { it.isNotBlank() && !it.equals("null", true) }
}

private fun JsonElement.asObj(): JsonObject? = this as? JsonObject
private fun JsonElement.asStr(): String? = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }?.contentOrNull
private fun JsonObject.obj(key: String): JsonObject? = this[key]?.asObj()
private fun JsonObject.arr(key: String): JsonArray? = this[key] as? JsonArray
private fun JsonObject.str(key: String): String? = this[key]?.asStr()?.takeIf { it.isNotBlank() }
private fun JsonObject.bool(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull
private fun JsonObject.long(key: String): Long? = this[key]?.asStr()?.toLongOrNull()

/** Tiny wrapper so importer code does not depend on Android's duration formatting. */
internal object TrackDuration {
    fun secondsOf(text: String): Int? {
        val parts = text.trim().split(':')
        if (parts.size !in 2..3) return null
        val nums = parts.map { it.trim().toIntOrNull() ?: return null }
        return when (nums.size) {
            2 -> nums[0] * 60 + nums[1]
            else -> nums[0] * 3600 + nums[1] * 60 + nums[2]
        }
    }
}
