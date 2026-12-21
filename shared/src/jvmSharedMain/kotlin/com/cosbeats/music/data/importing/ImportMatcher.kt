/*
 * Copyright (C) 2026 CosBeats Project
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.cosbeats.music.data.importing

import com.cosbeats.music.data.YtMusicRepository
import com.cosbeats.music.data.model.SearchFilter
import com.cosbeats.music.data.model.SearchResult
import com.cosbeats.music.data.model.Song
import com.cosbeats.music.data.sources.TrackMatcher

/**
 * Resolves source tracks to playable YouTube Music rows.
 *
 * Automatic acceptance is deliberately conservative: [TrackMatcher] already
 * refuses covers, versions and wildly different runtimes, and this layer only
 * auto-accepts a high-scoring winner that is clearly ahead of the runner-up.
 * Everything else stays in the review list instead of silently choosing a
 * plausible-looking wrong song.
 */
class ImportMatcher(
    private val search: suspend (String) -> Result<List<Song>> = { query ->
        YtMusicRepository.search(query, SearchFilter.SONGS).map { rows ->
            rows.mapNotNull { row ->
                when (row) {
                    is SearchResult.Track -> row.song
                    is SearchResult.TopTrack -> row.song
                    is SearchResult.Browse -> null
                }
            }
        }
    },
    private val cache: ImportMatchCache? = null,
) {

    suspend fun match(track: ImportTrack): ImportTrackResult {
        // A YouTube id is already the playable identity; no search can improve it.
        val videoId = track.videoId?.takeIf { it.isNotBlank() }
        if (videoId != null) {
            if (track.title.isBlank()) {
                return ImportTrackResult(
                    track = track,
                    state = ImportMatchState.NOT_FOUND,
                    included = false,
                    note = "Couldn't load details for this YouTube video.",
                )
            }
            val candidate = ImportCandidate(
                videoId = videoId,
                title = track.title,
                artist = track.artist,
                thumbnailUrl = track.artworkUrl ?: "https://i.ytimg.com/vi/$videoId/mqdefault.jpg",
                durationText = track.durationSec?.let(::formatDuration),
                albumName = track.album,
                isVideo = track.isVideo,
                isVideoOrigin = track.isVideo,
            )
            return ImportTrackResult(
                track = track,
                candidates = listOf(candidate),
                state = ImportMatchState.MATCHED,
                included = true,
            )
        }
        if (track.title.isBlank()) {
            return ImportTrackResult(
                track = track,
                state = ImportMatchState.NOT_FOUND,
                included = false,
                note = "This row has no track title.",
            )
        }

        val target = TrackMatcher.Target(
            title = track.title,
            artist = track.artist,
            durationSec = track.durationSec,
            album = track.album,
            isExplicit = track.explicit,
            isVideo = false,
        )
        val key = importRecordingKey(track)
        val cached = cache?.get(key)
        var searchFailure: String? = null
        val candidates: List<ImportCandidate> = if (cached != null) {
            cached
        } else {
            val found = LinkedHashMap<String, Song>()
            for (query in TrackMatcher.queries(target)) {
                val result = search(query)
                result.onFailure { error ->
                    searchFailure = error.message ?: "Search failed"
                }
                val songs = result.getOrNull().orEmpty()
                if (songs.isEmpty()) continue
                val ranked = TrackMatcher.ranked(songs, target)
                if (ranked.isNotEmpty()) {
                    ranked.forEach { found.putIfAbsent(it.videoId, it) }
                    break
                }
            }
            val out = found.values.take(5).map(ImportCandidate::of)
            if (out.isNotEmpty()) cache?.put(key, out)
            out
        }

        if (candidates.isEmpty()) {
            return ImportTrackResult(
                track = track,
                state = ImportMatchState.NOT_FOUND,
                included = false,
                note = searchFailure?.let { "YouTube Music search failed: $it" },
            )
        }

        val songs = candidates.map { it.toSong() }
        val top = candidates.first()
        val topSong = songs.first()
        val topScore = TrackMatcher.score(topSong, target) ?: 0
        val secondScore = songs.getOrNull(1)?.let { TrackMatcher.score(it, target) }
        val clearWinner = secondScore == null || topScore - secondScore >= AUTO_MARGIN
        val state = if (topScore >= AUTO_SCORE && clearWinner) {
            ImportMatchState.MATCHED
        } else {
            ImportMatchState.REVIEW
        }
        return ImportTrackResult(
            track = track,
            candidates = candidates,
            state = state,
            included = true,
            note = if (state == ImportMatchState.REVIEW) {
                "Best guess — check this match or pick another result."
            } else {
                null
            },
        )
    }

    /** Resolves every track in a collection, preserving source order. */
    suspend fun matchCollection(
        collection: ImportCollection,
        onTrack: (suspend (ImportTrackResult) -> Unit)? = null,
    ): ImportCollectionResult {
        val results = collection.tracks.map { track ->
            match(track).also { result -> onTrack?.invoke(result) }
        }
        return ImportCollectionResult(collection = collection, tracks = results)
    }

    private fun formatDuration(seconds: Int): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    private companion object {
        /** Below this a candidate always goes to review, even when it is the only hit. */
        const val AUTO_SCORE = 165

        /** The winner must beat the runner-up by this much to be accepted without review. */
        const val AUTO_MARGIN = 20
    }
}
