package com.cosbeats.music.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cosbeats.music.ui.player.rememberArtworkColors
import com.cosbeats.music.ui.player.rememberFullArtworkBlurImage

/**
 * Whether the app is currently laid out sideways (phone or tablet in landscape).
 *
 * Provided at the app root from the measured window, not the device's
 * orientation, so split-screen windows answer for the space they actually
 * have. Defaults to false so previews and any host that does not provide it
 * keep the portrait layout unchanged.
 */
val LocalIsLandscapeLayout = compositionLocalOf { false }

/** Centered content column for a focal landscape card, including its gutters. */
val LANDSCAPE_CARD_STAGE_WIDTH = 472.dp

/** Centered content column for the square Listen Now hero, including gutters. */
val LANDSCAPE_HERO_STAGE_WIDTH = 432.dp

/** rememberArtworkColors()'s stock palette before a cover has been sampled. */
private val BleedFallbackColors = listOf(
    Color(0xFF3A1C71),
    Color(0xFFD76D77),
    Color(0xFF2B5876),
    Color(0xFFFFAF7B),
)

/**
 * A full-width landscape stage that keeps its content at a phone-like width,
 * centred over an ambient field bled from its own artwork.
 *
 * In portrait this is a complete no-op: [content] is emitted directly, with
 * no extra layout node, so the existing phone layout is untouched.
 */
@Composable
fun LandscapeCardStage(
    artworkUrl: String?,
    modifier: Modifier = Modifier,
    maxWidth: Dp = LANDSCAPE_CARD_STAGE_WIDTH,
    accentColor: Color? = null,
    bleed: Boolean = true,
    verticalPadding: Dp = 6.dp,
    content: @Composable () -> Unit,
) {
    if (!LocalIsLandscapeLayout.current) {
        content()
        return
    }
    Box(modifier = modifier.fillMaxWidth()) {
        if (bleed) {
            ArtworkBleedField(
                artworkUrl = artworkUrl,
                accentColor = accentColor,
                modifier = Modifier.matchParentSize(),
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = maxWidth)
                .fillMaxWidth()
                .padding(vertical = verticalPadding),
        ) {
            content()
        }
    }
}

/**
 * A wide, quiet field behind a landscape card, built from the same pre-blurred
 * artwork as the landscape player's backdrop. The blur is cached by URL and
 * shared with the player, so no extra full-size decode or screen blur runs.
 *
 * The colour is feathered into the page on all four sides rather than stopping
 * at a hard edge, so the field reads as ambient light behind the card instead
 * of another surface competing with it.
 */
@Composable
fun ArtworkBleedField(
    artworkUrl: String?,
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
) {
    val background = MaterialTheme.colorScheme.background
    val url = artworkUrl?.takeIf { it.isNotBlank() }
    val palette = rememberArtworkColors(url)
    val blurred = rememberFullArtworkBlurImage(url, prepare = url != null)

    Box(modifier = modifier.clipToBounds()) {
        if (url != null && palette.colors != BleedFallbackColors) {
            val raw = palette.colors.take(3)
            val swatch = if (raw.size == 1) listOf(raw[0], raw[0]) else raw
            if (swatch.isNotEmpty()) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                swatch.map { it.copy(alpha = 0.42f) },
                            ),
                        ),
                )
            }
        } else if (accentColor != null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                accentColor.copy(alpha = 0.18f),
                                accentColor.copy(alpha = 0.06f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
        }

        blurred?.let { bitmap ->
            val painter = remember(bitmap) { BitmapPainter(bitmap) }
            Image(
                painter = painter,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = 0.58f
                        scaleX = 1.07f
                        scaleY = 1.07f
                    },
            )
        }

        // A touch of the page colour over the middle keeps busy covers from
        // fighting the card's own artwork and copy.
        Box(
            Modifier
                .fillMaxSize()
                .background(background.copy(alpha = 0.12f)),
        )

        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to background,
                        0.20f to Color.Transparent,
                        0.80f to Color.Transparent,
                        1f to background,
                    ),
                ),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to background,
                        0.22f to Color.Transparent,
                        0.86f to Color.Transparent,
                        1f to background,
                    ),
                ),
        )
    }
}
