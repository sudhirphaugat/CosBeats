package com.cosbeats.music.playback

import com.cosbeats.music.data.YtMusicRepository
import com.cosbeats.music.data.canvas.stripTrailingAlbumSuffix
import com.cosbeats.music.data.model.SearchFilter
import com.cosbeats.music.data.model.SearchResult
import com.cosbeats.music.data.model.QueueTier
import com.cosbeats.music.data.model.Song
import com.cosbeats.music.data.sources.SourceRegistry
import com.cosbeats.music.data.sources.TrackMatcher
import com.cosbeats.music.playback.QueueCoordinator.asQueueEntry
import kotlinx.coroutines.CancellationException

/** Most AutoPlay-suggested tracks kept queued ahead of the current one at once. */
const val MAX_QUEUED_AUTOPLAY = 25

/**
 * Whether AutoPlay should forget its last seed and try the current track again.
 *
 * A completed load normally leaves its seed behind to de-duplicate the several
 * player callbacks caused by one queue edit. If that edit leaves the current
 * track with nothing after it, however, the seed is no longer useful: keeping
 * it would make an enabled AutoPlay queue stay empty forever.
 */
fun autoplayQueueNeedsRefresh(
    enabled: Boolean,
    repeatAll: Boolean,
    currentIndex: Int,
    itemCount: Int,
    loadInProgress: Boolean,
): Boolean = enabled &&
    !repeatAll &&
    !loadInProgress &&
    currentIndex >= 0 &&
    currentIndex == itemCount - 1

/**
 * Finds the YouTube id that should seed AutoPlay for a song. Source-backed
 * tracks do not carry YouTube ids, so they are matched on YouTube before the
 * radio request.
 */
suspend fun youtubeSeedFor(song: Song): String? {
    if (SourceRegistry.parseTrackKey(song.videoId) == null) return song.videoId
    val target = TrackMatcher.targetOf(song)
    val query = TrackMatcher.queries(target).firstOrNull() ?: return null
    return YtMusicRepository.search(query, SearchFilter.SONGS)
        .getOrNull()
        ?.filterIsInstance<SearchResult.Track>()
        ?.map { it.song }
        ?.let { TrackMatcher.best(it, target) }
        ?.videoId
}

/**
 * Loads, de-duplicates and resolves one AutoPlay batch. The playback service is
 * the only caller for the AutoPlay toggle; the player UI's explicit radio start
 * uses this same helper for its initial station batch.
 */
suspend fun loadAutoplayTracks(
    existing: List<Song>,
    seedSong: Song,
    limit: Int = MAX_QUEUED_AUTOPLAY,
): Result<List<Song>> = loadAutoplayTracksWith(
    existing = existing,
    seedSong = seedSong,
    limit = limit,
    seedResolver = ::youtubeSeedFor,
    radioFetcher = YtMusicRepository::radio,
    searchFallback = {
        val query = if (seedSong.artist.isNotBlank()) "${seedSong.artist} mix" else seedSong.title
        YtMusicRepository.search(query, SearchFilter.SONGS).getOrNull()
            ?.filterIsInstance<SearchResult.Track>()
            ?.map { it.song }
            .orEmpty()
    },
)

internal suspend fun loadAutoplayTracksWith(
    existing: List<Song>,
    seedSong: Song,
    limit: Int,
    seedResolver: suspend (Song) -> String?,
    radioFetcher: suspend (String, Boolean) -> Result<List<Song>>,
    searchFallback: suspend () -> List<Song>,
): Result<List<Song>> {
    val seed = seedResolver(seedSong) ?: return Result.success(emptyList())
    // A music video plays on with music videos, as YouTube Music does — unless
    // they would only be converted again, when the station's songs are the answer.
    val videos = seedSong.isVideo && seed == seedSong.videoId && !MusicOnlyPlayback.isActive()

    // Direct YTM watch metadata keeps artist and album separated so Playing Next,
    // and audio matching all receive uncorrupted fields.
    val radioResult = radioFetcher(seed, videos)
    val radioTracks = radioResult.getOrNull().orEmpty()
    if (radioTracks.isNotEmpty()) {
        return toAutoplayEntries(radioTracks, existing, seedSong, limit)
    }

    val searched = searchFallback()
    if (searched.isNotEmpty()) {
        return toAutoplayEntries(searched, existing, seedSong, limit)
    }
    return radioResult.exceptionOrNull()?.let { Result.failure(it) } ?: Result.success(emptyList())
}

private fun toAutoplayEntries(
    related: List<Song>,
    existing: List<Song>,
    seedSong: Song,
    limit: Int,
): Result<List<Song>> {
    val existingIds = existing.map { it.videoId }.toSet()
    val extra = related.filterNot { it.videoId in existingIds }
        .shuffled()
        .take(limit)
    if (extra.isEmpty()) return Result.success(emptyList())

    return Result.success(extra.map {
        it.copy(
            radioName = seedSong.radioName,
            playbackSource = seedSong.playbackSource,
            playbackSourceType = seedSong.playbackSourceType,
            playbackSourceId = seedSong.playbackSourceId,
        ).asQueueEntry(QueueTier.AUTOPLAY)
    })
}

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000).coerceAtLeast(0)
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
