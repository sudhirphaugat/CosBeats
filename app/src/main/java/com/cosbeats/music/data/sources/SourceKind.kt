package com.cosbeats.music.data.sources

/**
 * The kinds of source this build knows how to talk to.
 *
 * YouTube Music is the only streaming source now. The enum and the source
 * registry stay in place so playback continues to go through one resolving
 * layer; adding a source later means adding a [MusicSource] implementation
 * and an entry here.
 */
enum class SourceKind(
    val label: String,
    val detail: String,
    /** Whether this kind can serve bit-exact audio when asked. */
    val canServeLossless: Boolean,
    /**
     * Whether this kind answers quickly enough to be worth asking *before* a
     * track is played, so its copy can be pinned and cached ahead of time.
     */
    val worthPrefetching: Boolean = false,
    /** Where this kind sits in the walk, low first. */
    val rank: Int,
) {
    /** The streaming engine: full catalogue, radio stations, and discovery. */
    YOUTUBE(
        label = "Standard",
        detail = "The full catalogue, radio stations, and discovery.",
        canServeLossless = false,
        rank = 1,
    ),
}
