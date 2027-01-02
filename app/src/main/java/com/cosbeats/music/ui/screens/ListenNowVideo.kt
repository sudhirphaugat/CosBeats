package com.cosbeats.music.ui.screens

/** Aspect bounds for the Listen Now video card, the same as the full player's video box. */
internal const val LISTEN_NOW_VIDEO_MIN_ASPECT = 1f
internal const val LISTEN_NOW_VIDEO_MAX_ASPECT = 2.4f

private const val DEFAULT_VIDEO_ASPECT = 16f / 9f

/**
 * Whether the Listen Now card should present the playing music video as video.
 *
 * Only the current track, only when it is a video, and only while its picture is
 * allowed on screen — the same rule the full player, mini player and nav
 * accessory use. A fallback preview or a music-only conversion stays a still cover.
 */
internal fun listenNowVideoVisible(
    isCurrent: Boolean,
    songIsVideo: Boolean,
    showsPicture: Boolean,
): Boolean = isCurrent && songIsVideo && showsPicture

/**
 * The card's width over height: square for audio, the picture's own shape for a
 * video, held to the same bounds as the full player's video box. A square-video
 * listener keeps the square card.
 */
internal fun listenNowCardAspect(
    videoVisible: Boolean,
    squareVideo: Boolean,
    videoAspect: Float,
): Float {
    if (!videoVisible || squareVideo) return 1f
    val aspect = if (videoAspect.isFinite() && videoAspect > 0f) videoAspect else DEFAULT_VIDEO_ASPECT
    return aspect.coerceIn(LISTEN_NOW_VIDEO_MIN_ASPECT, LISTEN_NOW_VIDEO_MAX_ASPECT)
}
