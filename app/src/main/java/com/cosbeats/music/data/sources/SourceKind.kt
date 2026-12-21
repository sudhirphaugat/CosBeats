package com.cosbeats.music.data.sources

/**
 * The kinds of source this build knows how to talk to.
 *
 * Fixed and small on purpose. **[rank] is the order sources are tried** — see
 * `SourceRegistry.active()`, which sorts on it — so JioSaavn is asked before
 * YouTube Music. Adding a source means adding a [MusicSource] implementation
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
    /**
     * The standalone 320 kbps resolver. Seeded enabled by default; it is the
     * high-quality path, with YouTube as the full-catalogue fallback.
     */
    JIOSAAVN(
        label = "High Quality",
        detail = "A high-quality 320 kbps stream where the catalogue has one.",
        canServeLossless = false,
        worthPrefetching = true,
        rank = 1,
    ),

    /**
     * The default streaming engine, listed here so it always has a fixed
     * place: last, behind the sources the user added. It cannot be removed,
     * and nothing else in the app can supply a home feed, a radio station or a
     * related-tracks queue.
     */
    YOUTUBE(
        label = "Standard",
        detail = "The full catalogue, radio stations, and discovery.",
        canServeLossless = false,
        rank = 2,
    ),
}
