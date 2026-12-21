package com.cosbeats.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.cosbeats.music.ui.player.MeshGradientBackground
import com.cosbeats.music.ui.player.MeshPalette

/**
 * A local album/folder cover that always has something to draw.
 *
 * Real artwork wins. Without it, the cover is a stable tonal sleeve seeded by
 * the album or folder name: the same item always gets the same colours, but
 * they are a restrained family around one hue rather than an arbitrary mix.
 * The glyph keeps the fallback readable as a folder or a release.
 */
@Composable
fun LocalSleeve(
    seed: String,
    icon: ImageVector,
    artworkUrl: String?,
    modifier: Modifier = Modifier,
    fullBleed: Boolean = false,
) {
    val palette = remember(seed) { localPalette(seed) }
    Box(modifier) {
        if (fullBleed) {
            MeshGradientBackground(
                palette = palette,
                trackKey = seed,
                continuous = false,
                blurRadius = 32.dp,
                animated = false,
                modifier = Modifier.matchParentSize(),
            )
        } else {
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                palette.colors[0],
                                palette.colors.getOrElse(1) { palette.colors[0] },
                                palette.colors.last(),
                            ),
                        ),
                    ),
            )
        }

        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = if (fullBleed) .11f else .22f),
            modifier = Modifier
                .fillMaxSize(if (fullBleed) .38f else .40f)
                .align(Alignment.Center),
        )

        artworkUrl?.let { artwork ->
            AsyncImage(
                model = artwork,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private fun localPalette(seed: String): MeshPalette {
    val hue = ((seed.hashCode() and Int.MAX_VALUE) % 360).toFloat()
    val deep = Color.hsv(hue, .42f, .20f)
    val middle = Color.hsv((hue + 14f) % 360f, .34f, .38f)
    val lift = Color.hsv((hue + 28f) % 360f, .28f, .56f)
    val accent = Color.hsv((hue + 46f) % 360f, .38f, .46f)
    return MeshPalette(listOf(deep, middle, lift, accent))
}
