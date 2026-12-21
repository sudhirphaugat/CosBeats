/*
 * Copyright (C) 2026 CosBeats Project
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.cosbeats.music.data.importing

import java.net.URI

/** A link that names a collection the importer understands. */
sealed interface ImportLink {
    val sourceUrl: String
    val kind: ImportCollectionKind

    data class Spotify(
        override val kind: ImportCollectionKind,
        val id: String,
        override val sourceUrl: String,
    ) : ImportLink

    data class YouTube(
        override val kind: ImportCollectionKind,
        /** The browse id a YouTube Music page opens under: `VL…` or `MPREb…`. */
        val browseId: String,
        override val sourceUrl: String,
    ) : ImportLink
}

/**
 * Pulls a supported Spotify or YouTube collection link out of pasted or shared text.
 *
 * Deliberately independent of Android's Uri so the same rules run in JVM tests
 * and on the phone. Only playlist and album links are importable; track, artist
 * and search links return null.
 */
object ImportLinkParser {

    private val URL = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)
    private val SPOTIFY_URI = Regex("""spotify:(playlist|album):([A-Za-z0-9]+)""", RegexOption.IGNORE_CASE)

    fun parse(input: String): ImportLink? {
        val text = input.trim()
        if (text.isEmpty()) return null
        SPOTIFY_URI.find(text)?.let { match ->
            val kind = if (match.groupValues[1].equals("album", true)) {
                ImportCollectionKind.ALBUM
            } else {
                ImportCollectionKind.PLAYLIST
            }
            val id = match.groupValues[2]
            return ImportLink.Spotify(kind, id, "https://open.spotify.com/${kind.path()}/$id")
        }
        val raw = URL.find(text)?.value?.trimEnd('.', ',', ')', ']', ';') ?: return null
        val uri = runCatching { URI(raw) }.getOrNull() ?: return null
        val host = uri.host?.lowercase()?.removePrefix("www.") ?: return null
        return when (host) {
            "open.spotify.com", "play.spotify.com" -> spotify(uri)
            "youtube.com", "m.youtube.com", "music.youtube.com" -> youtube(uri)
            else -> null
        }
    }

    private fun ImportCollectionKind.path(): String = if (this == ImportCollectionKind.ALBUM) "album" else "playlist"

    private fun spotify(uri: URI): ImportLink? {
        val segments = uri.path.orEmpty().split('/').filter { it.isNotBlank() }
        // Spotify localises links with an /intl-xx segment before the type.
        val start = segments.indexOfFirst { it.equals("playlist", true) || it.equals("album", true) }
        if (start < 0) return null
        val kind = if (segments[start].equals("album", true)) {
            ImportCollectionKind.ALBUM
        } else {
            ImportCollectionKind.PLAYLIST
        }
        val id = segments.getOrNull(start + 1)?.substringBefore('?')?.takeIf { it.isNotBlank() } ?: return null
        return ImportLink.Spotify(kind, id, "https://open.spotify.com/${kind.path()}/$id")
    }

    private fun youtube(uri: URI): ImportLink? {
        val segments = uri.path.orEmpty().split('/').filter { it.isNotBlank() }
        val first = segments.firstOrNull()?.lowercase()
        if (first == "browse") {
            val id = segments.getOrNull(1)?.takeIf { it.isNotBlank() } ?: return null
            val bare = id.removePrefix("VL")
            val kind = if (bare.startsWith("OLAK") || id.startsWith("MPREb") || id.startsWith("FEmusic_album")) {
                ImportCollectionKind.ALBUM
            } else {
                ImportCollectionKind.PLAYLIST
            }
            val browseId = when {
                id.startsWith("VL") || id.startsWith("MPREb") || id.startsWith("FEmusic_album") -> id
                else -> "VL$id"
            }
            val url = if (kind == ImportCollectionKind.ALBUM) {
                "https://music.youtube.com/browse/$browseId"
            } else {
                "https://music.youtube.com/playlist?list=${browseId.removePrefix("VL")}"
            }
            return ImportLink.YouTube(kind, browseId, url)
        }
        val list = queryParam(uri.rawQuery, "list")?.trim().orEmpty().removePrefix("VL")
        if (list.isNotEmpty() && (first == "playlist" || first == "watch" || first == null || first == "browse")) {
            val kind = if (list.startsWith("OLAK")) ImportCollectionKind.ALBUM else ImportCollectionKind.PLAYLIST
            return ImportLink.YouTube(
                kind = kind,
                browseId = "VL$list",
                sourceUrl = "https://music.youtube.com/playlist?list=$list",
            )
        }
        return null
    }

    private fun queryParam(query: String?, name: String): String? {
        if (query.isNullOrBlank()) return null
        return query.split('&').firstNotNullOfOrNull { part ->
            val pieces = part.split('=', limit = 2)
            if (pieces[0].equals(name, true)) pieces.getOrNull(1) else null
        }
    }
}
