package com.cosbeats.music.data.lyrics

/**
 * The lyric providers this build can talk to.
 *
 * Declaration order is the default priority — [com.cosbeats.music.data.settings.AppSettings.lyricsSourceOrder]
 * and [com.cosbeats.music.data.settings.AppSettings.lyricsSources] both fall
 * back to [entries] verbatim, so this list *is* the out-of-the-box experience.
 * Stored by name rather than position, so this can be rearranged without
 * disturbing an order somebody has already chosen for themselves.
 *
 * Only providers that answer without an account, an API key or a retired
 * catalogue are kept: SimpMusic and Unison match on the recording, LRCLIB is
 * line-synced and dependable, and YouTube's own captions cover the rest.
 */
enum class LyricsSource(
    val label: String,
    val detail: String,
    /** Whether it can return per-word timings, or only whole lines. */
    val wordSynced: Boolean,
) {
    SIMP_MUSIC(
        label = "SimpMusic",
        detail = "Matched on the video, so never the wrong edit",
        wordSynced = true,
    ),
    UNISON(
        label = "Unison",
        detail = "Contributed by listeners, so it has what nobody licensed",
        wordSynced = true,
    ),
    YOUTUBE_TRANSCRIPT(
        label = "Synchronized captions",
        detail = "Timed captions matched to the playing track",
        wordSynced = false,
    ),
    YOUTUBE_MUSIC(
        label = "Standard lyrics",
        detail = "Plain text lyrics matched to the playing track",
        wordSynced = false,
    ),
    LRCLIB(
        label = "LRCLIB",
        detail = "Whole lines only, and always up",
        wordSynced = false,
    ),
    ;

    companion object {
        /** Every source a listener can see and choose, in default priority. */
        val offered: List<LyricsSource> = entries

        /**
         * A saved order brought up to date with this build: any source added
         * since it was saved is slotted in right after the one it is declared
         * behind — at the very top if nothing is declared ahead of it. So a new
         * source lands where a fresh install puts it relative to its neighbours,
         * rather than under every line-only fallback where it would never get
         * to answer.
         */
        fun ordered(saved: List<LyricsSource>): List<LyricsSource> {
            val result = saved.filter { it in offered }.distinct().toMutableList()
            offered.forEachIndexed { index, source ->
                if (source in result) return@forEachIndexed
                val before = offered.subList(0, index).lastOrNull { it in result }
                result.add(before?.let { result.indexOf(it) + 1 } ?: 0, source)
            }
            return result
        }
    }
}
