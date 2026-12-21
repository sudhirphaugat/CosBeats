package com.cosbeats.music.playback

import android.os.SystemClock

/**
 * Debug-only snapshot of the audio path, written by the sink and DSP chain and
 * read by the service's periodic log.
 *
 * There is deliberately no recovery here and no behaviour change: this exists
 * to answer "was audio accepted by the sink, and what did the DSP do with it"
 * when a track reports playing but the listener hears nothing. Every field is
 * volatile because the audio thread writes it and the service reads it.
 */
object AudioDebugState {

    @Volatile
    var lastAcceptedAt = 0L
        private set

    @Volatile
    var lastAudibleAt = 0L
        private set

    @Volatile
    var acceptedBuffers = 0L
        private set

    @Volatile
    var audibleBuffers = 0L
        private set

    @Volatile
    var rejectedBuffers = 0L
        private set

    @Volatile
    var format = "none"
        private set

    @Volatile
    var precisionActive = false
        private set

    @Volatile
    var targetEncoding = "none"
        private set

    @Volatile
    var loudnessGain = 1f
        private set

    @Volatile
    var loudnessTrim = 1f
        private set

    @Volatile
    var loudnessReduction = 1f
        private set

    @Volatile
    var loudnessMediaId: String? = null
        private set

    @Volatile
    var equalizer = false
        private set

    @Volatile
    var spatial = false
        private set

    @Volatile
    var transition = false
        private set

    /** Called from the sink for every buffer it is offered, accepted or not. */
    fun onBuffer(accepted: Boolean, audible: Boolean, now: Long = SystemClock.elapsedRealtime()) {
        if (accepted) {
            acceptedBuffers++
            lastAcceptedAt = now
            if (audible) {
                audibleBuffers++
                lastAudibleAt = now
            }
        } else {
            rejectedBuffers++
        }
    }

    fun onConfigure(format: String, precision: Boolean, target: String) {
        this.format = format
        precisionActive = precision
        targetEncoding = target
    }

    fun onDsp(
        gain: Float,
        trim: Float,
        reduction: Float,
        mediaId: String?,
        equalizer: Boolean,
        spatial: Boolean,
        transition: Boolean,
    ) {
        loudnessGain = gain
        loudnessTrim = trim
        loudnessReduction = reduction
        loudnessMediaId = mediaId
        this.equalizer = equalizer
        this.spatial = spatial
        this.transition = transition
    }

    /** A new track/seek on the audible sink; the next snapshot starts clean. */
    fun onReset() {
        lastAcceptedAt = 0L
        lastAudibleAt = 0L
        acceptedBuffers = 0L
        audibleBuffers = 0L
        rejectedBuffers = 0L
        format = "none"
        precisionActive = false
        targetEncoding = "none"
    }

    fun millisSinceAny(now: Long = SystemClock.elapsedRealtime()): Long =
        if (lastAcceptedAt == 0L) 0L else now - lastAcceptedAt

    fun millisSinceAudible(now: Long = SystemClock.elapsedRealtime()): Long =
        if (lastAudibleAt == 0L) 0L else now - lastAudibleAt
}
