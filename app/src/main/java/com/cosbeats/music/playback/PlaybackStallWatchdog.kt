package com.cosbeats.music.playback

/**
 * Decides when the active player has been sitting in buffering with no
 * progress for long enough to call it a stall.
 *
 * Pure by construction: every observation arrives as arguments to [tick] and
 * the class holds no clock, so the whole decision can be exercised on the JVM.
 * That matters more than usual here because a false positive would interrupt
 * healthy playback: buffering is also what pausing, audio-focus suppression,
 * casting, crossfading, a music-only hold, a seek and an ordinary recovery look
 * like from the player's state. Those are passed in as explicit states rather
 * than guessed at here, so each one can be tested on its own.
 */
internal class PlaybackStallWatchdog(private val thresholdMs: Long) {

    private var playerToken: Any? = null
    private var mediaId: String? = null
    private var mediaIndex: Int? = null
    private var positionMs: Long = 0L
    private var bufferedMs: Long = 0L
    private var windowStartMs: Long? = null

    /**
     * One observation of the active player. Returns the media id that has been
     * stalled for [thresholdMs], or null while there is nothing to report.
     *
     * The window resets on any sign of life — the target changing, the position
     * or buffered position moving, the player being replaced — and whenever the
     * player is not actively waiting for sound. A returned id also opens a
     * fresh window, so one stall is reported once per threshold, not every tick.
     */
    fun tick(
        nowMs: Long,
        playerToken: Any?,
        mediaId: String?,
        mediaIndex: Int?,
        buffering: Boolean,
        playWhenReady: Boolean,
        suppressed: Boolean,
        excluded: Boolean,
        positionMs: Long,
        bufferedMs: Long,
    ): String? {
        val sameTarget = playerToken === this.playerToken &&
            mediaId == this.mediaId &&
            mediaIndex == this.mediaIndex
        val progressed = sameTarget &&
            (positionMs != this.positionMs || bufferedMs != this.bufferedMs)

        this.playerToken = playerToken
        this.mediaId = mediaId
        this.mediaIndex = mediaIndex
        this.positionMs = positionMs
        this.bufferedMs = bufferedMs

        val eligible = mediaId != null &&
            buffering &&
            playWhenReady &&
            !suppressed &&
            !excluded
        if (!eligible) {
            windowStartMs = null
            return null
        }
        if (!sameTarget || progressed) {
            windowStartMs = nowMs
            return null
        }
        val startedAt = windowStartMs ?: nowMs.also { windowStartMs = it }
        if (nowMs - startedAt < thresholdMs) return null
        windowStartMs = nowMs
        return mediaId
    }

    /**
     * Starts the window over even if the next tick's position looks unchanged —
     * for a seek that lands on the same spot, or any jump the callbacks see
     * before the sampler does.
     */
    fun reset() {
        windowStartMs = null
    }
}
