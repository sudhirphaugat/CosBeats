package com.cosbeats.music.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

/**
 * A horizontal fade for the artwork cards, with the dark end always on the
 * side the text sits.
 *
 * The stops describe a left-to-right fade: [start] at 0, [middle] at
 * [middleStop], and transparent at [endStop]. Cards whose sleeve alternates
 * sides pass [mirrored], and RTL flips the gradient again — so the two
 * directions compose instead of canceling each other out.
 */
@Composable
internal fun horizontalFade(
    start: Color,
    middle: Color,
    middleStop: Float,
    endStop: Float,
    mirrored: Boolean = false,
): Brush {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    return if (rtl != mirrored) {
        Brush.horizontalGradient(
            (1f - endStop) to Color.Transparent,
            (1f - middleStop) to middle,
            1f to start,
        )
    } else {
        Brush.horizontalGradient(
            0f to start,
            middleStop to middle,
            endStop to Color.Transparent,
        )
    }
}
