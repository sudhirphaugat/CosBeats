package com.cosbeats.music.playback

/** What the skip policy decided for a track whose recovery attempts are spent. */
internal sealed interface SkipDecision {
    /** Move to the next track, with [reason] for the log. */
    data class Skip(val reason: String) : SkipDecision

    /** Leave the queue where it is: a track that already made a sound is never skipped. */
    data object LeaveAlone : SkipDecision

    /** Leave the queue where it is: too many starts have failed in a row to blame the track. */
    data object ConsecutiveCapReached : SkipDecision
}

/**
 * Whether an exhausted track should be left behind — shared by
 * [PlaybackService]'s error recovery and its stall recovery so both apply the
 * same rules:
 *
 *  - a resolver verdict always moves on, and does not count against the run;
 *  - otherwise only a track that never made a sound may be skipped;
 *  - at most [maxConsecutive] such skips in a row, until something actually
 *    plays.
 */
internal class PlaybackSkipPolicy(private val maxConsecutive: Int) {

    private var consecutiveSkips = 0

    fun decide(
        verdict: String?,
        failure: String,
        neverStarted: Boolean,
        attempts: Int,
    ): SkipDecision {
        if (verdict != null) return SkipDecision.Skip(verdict)
        if (!neverStarted) return SkipDecision.LeaveAlone
        if (consecutiveSkips >= maxConsecutive) return SkipDecision.ConsecutiveCapReached
        consecutiveSkips++
        return SkipDecision.Skip("failed to start after $attempts attempts ($failure)")
    }

    /** Something played, so the queue or the connection is not the common fault. */
    fun onAudible() {
        consecutiveSkips = 0
    }
}
