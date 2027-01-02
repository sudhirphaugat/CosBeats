package com.cosbeats.music.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackSkipPolicyTest {

    @Test
    fun `verdict always skips and does not spend the consecutive allowance`() {
        val policy = PlaybackSkipPolicy(maxConsecutive = 1)

        assertEquals(
            SkipDecision.Skip("This track is age-restricted."),
            policy.decide(
                verdict = "This track is age-restricted.",
                failure = "ERROR_CODE_IO_UNSPECIFIED",
                neverStarted = false,
                attempts = 3,
            ),
        )
        // The allowance is untouched, so still one ordinary skip is available.
        assertEquals(
            SkipDecision.Skip("failed to start after 3 attempts (playback stalled)"),
            policy.decide(
                verdict = null,
                failure = "playback stalled",
                neverStarted = true,
                attempts = 3,
            ),
        )
    }

    @Test
    fun `a track that already made a sound is never skipped and spends nothing`() {
        val policy = PlaybackSkipPolicy(maxConsecutive = 1)

        assertEquals(
            SkipDecision.LeaveAlone,
            policy.decide(null, "playback stalled", neverStarted = false, attempts = 3),
        )
        assertEquals(
            SkipDecision.LeaveAlone,
            policy.decide(null, "ERROR_CODE_IO_NETWORK_CONNECTION_FAILED", neverStarted = false, attempts = 3),
        )
        // Still the full allowance for a track that never started.
        assertEquals(
            SkipDecision.Skip("failed to start after 3 attempts (ERROR_CODE_IO_BAD_HTTP_STATUS)"),
            policy.decide(null, "ERROR_CODE_IO_BAD_HTTP_STATUS", neverStarted = true, attempts = 3),
        )
    }

    @Test
    fun `ordinary failures stop being skipped after the consecutive cap and resume on audible`() {
        val policy = PlaybackSkipPolicy(maxConsecutive = 4)

        repeat(4) { index ->
            assertEquals(
                SkipDecision.Skip("failed to start after 3 attempts (playback stalled)"),
                policy.decide(null, "playback stalled", neverStarted = true, attempts = 3),
            )
        }
        assertEquals(
            SkipDecision.ConsecutiveCapReached,
            policy.decide(null, "playback stalled", neverStarted = true, attempts = 3),
        )

        policy.onAudible()
        assertEquals(
            SkipDecision.Skip("failed to start after 3 attempts (playback stalled)"),
            policy.decide(null, "playback stalled", neverStarted = true, attempts = 3),
        )
    }
}
