package com.cosbeats.music.data.sources

import com.cosbeats.music.data.jiosaavn.JioQuery
import com.cosbeats.music.data.jiosaavn.JioSaavnClient
import com.cosbeats.music.data.jiosaavn.JioSaavnResolver
import com.cosbeats.music.data.model.Song

/**
 * The internal high-quality resolver.
 *
 * It is deliberately not a browsable catalogue: its rows never enter a queue
 * or the library. [search]/[stream] exist for the source interface and tests;
 * playback goes through [JioSaavnResolver] so the server matcher's artist,
 * duration and version gates are preserved.
 */
class JioSaavnSource(
    override val config: SourceConfig,
) : MusicSource, SourceRegistry.ConfigBacked {

    override val configId: String get() = config.id
    override val kind: SourceKind get() = SourceKind.JIOSAAVN
    override val displayName: String get() = SourceKind.JIOSAAVN.label

    override suspend fun health(): SourceHealth = SourceHealth.Ok()

    override suspend fun search(
        query: String,
        limit: Int,
        waitForAll: Boolean,
        request: StreamRequest?,
    ): List<Song> =
        JioSaavnClient.search(query)
            .take(limit)
            .map { track ->
                Song(
                    videoId = track.id,
                    title = track.title,
                    artist = track.primaryArtists.joinToString(", ").ifBlank { "Unknown Artist" },
                    thumbnailUrl = track.imageUrl,
                    durationText = track.durationMs
                        ?.takeIf { it > 0 }
                        ?.let(::formatDuration),
                    albumName = track.album,
                    sourceQuality = "HIGH",
                    isExplicit = track.explicit,
                )
            }

    override suspend fun stream(trackId: String, request: StreamRequest): SourceStream? {
        val track = JioSaavnClient.details(trackId) ?: return null
        val stream = JioSaavnClient.bestStream(track) ?: return null
        return SourceStream(
            url = stream.url,
            format = StreamFormat(
                codec = "aac",
                kbps = stream.kbps,
                sampleRateHz = 44_100,
                bitDepth = 16,
            ),
            durationSec = track.durationMs?.let { (it / 1000).toInt() },
        )
    }

    /** The exact resolver path used by playback, prefetch and upgrades. */
    suspend fun resolve(
        title: String,
        artist: String,
        album: String?,
        durationSec: Int?,
    ): SourceStream? {
        val durationMs = durationSec?.takeIf { it > 0 }?.toLong()?.times(1000)
        val resolved = JioSaavnResolver.resolve(
            JioQuery(
                title = title,
                artist = artist,
                album = album,
                durationMs = durationMs,
            ),
        ) ?: return null
        return SourceStream(
            url = resolved.url,
            format = StreamFormat(
                codec = "aac",
                kbps = resolved.bitrateKbps,
                sampleRateHz = 44_100,
                bitDepth = 16,
            ),
            durationSec = resolved.durationMs?.let { (it / 1000).toInt() }
                ?: durationSec,
        )
    }

    private fun formatDuration(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000).coerceAtLeast(0)
        return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
    }
}
