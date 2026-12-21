package com.cosbeats.music.ui.onboarding

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.cosbeats.music.data.model.artworkAt
import com.cosbeats.music.data.settings.AppSettings

/**
 * Tilted perspective collage wall of random album artworks across the top of the screen,
 * melting seamlessly via vertical + radial dark scrim into CosBeats's deep obsidian/crimson canvas.
 */
@Composable
fun ArtworkMosaicBackground(
    artworks: List<String>,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false,
    collapsedForIme: Boolean = false,
) {
    val reduceMotion by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    // Freeze the wall once it is first drawn. Home keeps filling in behind
    // onboarding; letting that replace the pool re-shuffled and re-downloaded
    // every tile mid-flow, which is what made the wall feel slow and jumpy.
    val pool = remember {
        val merged = (artworks + OnboardingCatalog.mosaicSeedArtworks)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            // 24 tiles look complete with 16 distinct sleeves; the repeats are
            // hidden by the tilt and the scrim. Fewer requests leave bandwidth
            // for the first Home/curated load happening at the same time.
            .take(16)
        buildList(24) {
            while (size < 24 && merged.isNotEmpty()) {
                addAll(merged)
            }
        }.take(24)
    }

    val targetWallAlpha = when {
        collapsedForIme -> 0.14f
        dimmed -> 0.24f
        else -> 0.88f
    }
    val wallAlpha = animateFloatAsState(
        targetValue = targetWallAlpha,
        animationSpec = tween(durationMillis = 480),
        label = "mosaicWallAlpha",
    )

    // Keep the State, not its value: it is read inside graphicsLayer below, so
    // the drift only invalidates the draw layer instead of recomposing all 24
    // tiles on every frame.
    val driftState: State<Float>? = if (!reduceMotion) {
        val infinite = rememberInfiniteTransition(label = "mosaicDrift")
        infinite.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 34_000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "mosaicDriftOffset",
        )
    } else {
        null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF070709)),
    ) {
        // Subtle ambient crimson & plum glow beneath the lower dark gradient
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF5A1123).copy(alpha = 0.55f),
                            Color(0xFF230B1A).copy(alpha = 0.35f),
                            Color.Transparent,
                        ),
                        center = Offset(480f, 380f),
                        radius = 1200f,
                    ),
                ),
        )

        // Tilted artwork grid anchored in the upper half of the screen
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(470.dp)
                .graphicsLayer {
                    alpha = wallAlpha.value
                    rotationZ = -10f
                    scaleX = 1.24f
                    scaleY = 1.24f
                    translationY = -36f
                },
        ) {
            val tileSize = (maxWidth / 4.2f).coerceIn(82.dp, 124.dp)
            val context = LocalContext.current
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                for (rowIdx in 0 until 4) {
                    val direction = if (rowIdx % 2 == 0) 1f else -1f
                    val baseOffsetDp = if (rowIdx % 2 == 0) 0f else -24f
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.graphicsLayer {
                            translationX = baseOffsetDp.dp.toPx() +
                                (driftState?.value ?: 0f) * 18.dp.toPx() * direction
                        },
                    ) {
                        for (colIdx in 0 until 6) {
                            val index = (rowIdx * 6 + colIdx) % pool.size.coerceAtLeast(1)
                            val artUrl = pool.getOrNull(index)
                            val tileTint = TileFallbackPalettes[(rowIdx * 6 + colIdx) % TileFallbackPalettes.size]
                            Box(
                                modifier = Modifier
                                    .size(tileSize)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(tileTint)
                                    .border(
                                        width = 0.75.dp,
                                        color = Color.White.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(14.dp),
                                    ),
                            ) {
                                if (artUrl != null) {
                                    // Matching the tile keeps decode cost down
                                    // and lets Coil reuse the smaller cache
                                    // entry when the same sleeve later shows
                                    // up in onboarding artist bubbles.
                                    val model = remember(artUrl, context) {
                                        ImageRequest.Builder(context)
                                            .data(artUrl.artworkAt(480))
                                            .crossfade(160)
                                            .build()
                                    }
                                    AsyncImage(
                                        model = model,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        alignment = Alignment.Center,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Smooth top and bottom vignette fade so title, fields, and buttons read cleanly
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.00f to Color(0xFF070709).copy(alpha = 0.25f),
                        0.26f to Color(0xFF070709).copy(alpha = 0.36f),
                        0.46f to Color(0xFF09090D).copy(alpha = 0.88f),
                        0.60f to Color(0xFF09090D).copy(alpha = 0.98f),
                        1.00f to Color(0xFF08080A),
                    ),
                ),
        )
    }
}

private val TileFallbackPalettes = listOf(
    Color(0xFF2D1924),
    Color(0xFF1A2233),
    Color(0xFF281D38),
    Color(0xFF2C2318),
    Color(0xFF182A29),
    Color(0xFF331B1F),
)
