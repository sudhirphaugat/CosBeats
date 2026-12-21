package com.cosbeats.music.data.jiosaavn

/**
 * A track as JioSaavn's public catalogue API describes it.
 *
 * These are resolver candidates only: they are never queued, liked or shown as
 * source rows. The queue identity remains the catalogue's own video id.
 */
data class JioTrack(
    val id: String,
    val title: String,
    val album: String?,
    val durationMs: Long?,
    val imageUrl: String?,
    val explicit: Boolean,
    val supports320: Boolean,
    val encryptedMediaUrl: String?,
    val primaryArtists: List<String>,
    val featuredArtists: List<String>,
    val creditArtists: List<String>,
)

/** What to look for, derived from the catalogue queue row. */
data class JioQuery(
    val artist: String,
    val title: String,
    val album: String? = null,
    val durationMs: Long? = null,
)

/** A resolved, playable stream and what is known about it. */
data class JioResolvedStream(
    val url: String,
    val bitrateKbps: Int,
    val durationMs: Long?,
    val trackId: String,
    val confidence: Double,
)

/** The pure, testable part of CDN URL selection. */
data class JioStreamChoice(val url: String, val kbps: Int?)

/** How a candidate fared against the server resolver's gates. */
data class JioCandidateEvaluation(
    val track: JioTrack,
    val score: Double,
    val artistPass: Boolean,
    val artistMode: String,
    val artistMatchedName: String?,
    val durationMs: Long?,
    val durationDeltaMs: Long?,
    val durationPass: Boolean,
    val versionPass: Boolean,
    val versionReason: String?,
    val albumMatch: Boolean,
    val valid: Boolean,
)
