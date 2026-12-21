/*
 * Copyright (C) 2026 CosBeats Project
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.cosbeats.music.data.importing

import com.cosbeats.music.data.model.Song
import kotlinx.serialization.Serializable

/** Where an imported collection came from. */
@Serializable
enum class ImportProvider { SPOTIFY, YOUTUBE }

/** Imported albums go to the Albums shelf; imported playlists and liked songs go to Playlists. */
@Serializable
enum class ImportCollectionKind { PLAYLIST, ALBUM }

/** How confidently a source track was resolved to something CosBeats can play. */
@Serializable
enum class ImportMatchState {
    /** A strong automatic match, or a track that already carries a YouTube id. */
    MATCHED,

    /** A possible match that deserves a look before the collection is saved. */
    REVIEW,

    /** Nothing playable was found. The row stays visible in the review report. */
    NOT_FOUND,
}

/**
 * One track as the source service describes it.
 *
 * Spotify rows have no video id and are matched against YouTube Music. YouTube
 * rows already carry [videoId] and bypass matching.
 */
@Serializable
data class ImportTrack(
    val title: String,
    val artist: String = "",
    val album: String? = null,
    val durationSec: Int? = null,
    val explicit: Boolean? = null,
    val providerTrackId: String? = null,
    val videoId: String? = null,
    val artworkUrl: String? = null,
    val isVideo: Boolean = false,
)

/** A collection read from a link or file, before any matches are chosen. */
@Serializable
data class ImportCollection(
    val sourceKey: String,
    val title: String,
    val kind: ImportCollectionKind,
    val provider: ImportProvider,
    val sourceUrl: String? = null,
    val artworkUrl: String? = null,
    val tracks: List<ImportTrack>,
    /** Set when the reader knowingly received only part of the collection. */
    val partialReason: String? = null,
)

/** The small part of a YouTube Music search result the importer needs to keep. */
@Serializable
data class ImportCandidate(
    val videoId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String? = null,
    val durationText: String? = null,
    val albumName: String? = null,
    val isVideo: Boolean = false,
    val isVideoOrigin: Boolean = false,
) {
    fun toSong(): Song = Song(
        videoId = videoId,
        title = title,
        artist = artist,
        thumbnailUrl = thumbnailUrl,
        durationText = durationText,
        albumName = albumName,
        isVideo = isVideo,
        isVideoOrigin = isVideoOrigin,
    )

    companion object {
        fun of(song: Song): ImportCandidate = ImportCandidate(
            videoId = song.videoId,
            title = song.title,
            artist = song.artist,
            thumbnailUrl = song.thumbnailUrl,
            durationText = song.durationText,
            albumName = song.albumName,
            isVideo = song.isVideo,
            isVideoOrigin = song.isVideoOrigin,
        )
    }
}

@Serializable
data class ImportTrackResult(
    val track: ImportTrack,
    val candidates: List<ImportCandidate> = emptyList(),
    val state: ImportMatchState = ImportMatchState.NOT_FOUND,
    val included: Boolean = true,
    val note: String? = null,
) {
    val selected: ImportCandidate? get() = candidates.firstOrNull()
}

@Serializable
data class ImportCollectionResult(
    val collection: ImportCollection,
    val tracks: List<ImportTrackResult>,
    /** Cleared from the review screen to leave this whole collection out of the save. */
    val included: Boolean = true,
) {
    val selectedCount: Int get() = tracks.count { it.included && it.selected != null }
    val matchedCount: Int get() = tracks.count { it.state == ImportMatchState.MATCHED }
    val reviewCount: Int get() = tracks.count { it.state == ImportMatchState.REVIEW }
    val notFoundCount: Int get() = tracks.count { it.state == ImportMatchState.NOT_FOUND }

    fun withTrack(index: Int, result: ImportTrackResult): ImportCollectionResult =
        copy(tracks = tracks.toMutableList().also { it[index] = result })
}

/** Shared cache for catalogue searches, so overlapping imports only search once. */
interface ImportMatchCache {
    fun get(key: String): List<ImportCandidate>?
    fun put(key: String, candidates: List<ImportCandidate>)
}

fun importRecordingKey(track: ImportTrack): String = listOf(
    track.title.trim().lowercase(),
    track.artist.trim().lowercase(),
    track.durationSec?.toString().orEmpty(),
    track.album?.trim()?.lowercase().orEmpty(),
    track.explicit?.toString().orEmpty(),
).joinToString("|")
