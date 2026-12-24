package com.cosbeats.music.data.settings

/**
 * Stream bitrate ceiling on the YouTube path. [HIGH] and [MEDIUM] both mean
 * "whatever the best available format is", capped at [maxKbps] for the lower
 * rungs; [MEDIUM] and [LOSSLESS] are retired values kept only so preferences
 * written by older builds still decode.
 *
 * [hourly] is what the ceiling costs in data over an hour of listening, which
 * is the only part of this a user actually cares about on a metered plan.
 */
enum class AudioQuality(
    val maxKbps: Int,
    val label: String,
    val detail: String,
    val hourly: String,
) {
    LOW(64, "Data Saver", "Data-saving stream", "29 MB/hr"),
    MEDIUM(Int.MAX_VALUE, "Standard", "Standard high-quality stream", "77 MB/hr"),
    HIGH(Int.MAX_VALUE, "High Quality", "Best available audio quality", "144 MB/hr"),
    LOSSLESS(Int.MAX_VALUE, "Lossless", "Retired", "0 MB/hr"),
    ;
}

/** What the phone's main player stands on, below the artwork. */
enum class PlayerTheme {
    /** Ambient: the artwork's own colours as a mesh, softened by a blurred wash. */
    DEFAULT,

    /** Classic: v1.5's four quantised blobs, drifting behind the whole screen. */
    LEGACY,

    /** Blur: a soft, artwork-tinted blur of the cover behind the whole player. */
    SIMPLE,
}

/** The surface that was last open inside the expanded player. */
enum class LastPlayerScreen {
    MAIN,
    LYRICS,
    QUEUE,
}
