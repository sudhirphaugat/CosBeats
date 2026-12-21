package com.cosbeats.music.ui.replay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.cosbeats.music.R
import com.cosbeats.music.data.model.artworkAt
import com.cosbeats.music.data.remote.artist.ArtistInfoCache
import com.cosbeats.music.data.stats.ReplayPeriod
import com.cosbeats.music.data.stats.ReplaySummary
import com.cosbeats.music.data.stats.TrendBar
import com.cosbeats.music.ui.replay.localizedChip
import com.cosbeats.music.ui.components.PAGE_GUTTER
import com.cosbeats.music.ui.player.rememberArtworkColors
import java.util.Locale
import com.cosbeats.music.ui.icons.CosBeatsIcons
import com.cosbeats.music.ui.theme.cardArtist
import com.cosbeats.music.ui.theme.microText
import com.cosbeats.music.ui.theme.overline
import com.cosbeats.music.ui.theme.rowTitle

private val CAPSULE_HEIGHT = 190.dp

/** What rememberArtworkColors() returns until a sleeve has been sampled. */
private val ArtworkFallback = listOf(
    Color(0xFF3A1C71),
    Color(0xFFD76D77),
    Color(0xFF2B5876),
    Color(0xFFFFAF7B),
)


private val PolishedInk = Brush.verticalGradient(
    listOf(Color(0xFFFFFFFF), Color(0xFFF3F4F8), Color(0xFFD4D7E2)),
)

private val EmbossShadow = Shadow(
    color = Color(0xB3000000),
    offset = Offset(0f, 2f),
    blurRadius = 3.5f,
)

@Composable
fun InsightsCapsuleCard(
    summary: ReplaySummary,
    period: ReplayPeriod,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // The selected period's top track is the most representative sleeve for
    // this summary; an artist portrait is the fallback.
    val leadArtwork = summary.songs.firstOrNull()?.song?.thumbnailUrl
        ?: summary.artists.firstOrNull()?.artworkUrl
    val palette = rememberArtworkColors(leadArtwork)
    val themeFallback = listOf(
        lerp(Color(0xFF1A1C24), MaterialTheme.colorScheme.primary, .28f),
        lerp(Color(0xFF161922), MaterialTheme.colorScheme.primary, .14f),
        Color(0xFF101218),
    )
    val colors = if (leadArtwork != null &&
        palette.colors.isNotEmpty() &&
        palette.colors != ArtworkFallback
    ) {
        palette.colors
    } else {
        themeFallback
    }
    val darkBase = Color(0xFF121419)
    val c1 = lerp(darkBase, colors[0], .58f)
    val c2 = lerp(darkBase, colors.getOrElse(1) { colors[0] }, .50f)
    val c3 = lerp(darkBase, colors.getOrElse(2) { colors.last() }, .48f)

    val baseGrad = remember(c1, c2, c3) {
        Brush.linearGradient(
            colors = listOf(
                c1.copy(alpha = 0.95f),
                c2.copy(alpha = 0.88f),
                c3.copy(alpha = 0.92f),
            ),
            start = Offset(0f, 0f),
            end = Offset(900f, 650f),
        )
    }

    val sheen = remember {
        Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.20f),
                Color.Transparent,
            ),
            center = Offset(250f, 80f),
            radius = 450f,
        )
    }

    val topArtists = remember(summary.artists) { summary.artists.take(6) }
    val leadArtistName = summary.artists.firstOrNull()?.title ?: summary.songs.firstOrNull()?.song?.artist ?: "Music"
    val hoursText = remember(summary.totalMs) {
        val hrs = summary.hours
        val mins = summary.minutes % 60
        if (hrs > 0) "${hrs}h ${mins}m" else "${mins}m"
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PAGE_GUTTER)
            .height(CAPSULE_HEIGHT)
            .shadow(
                elevation = 10.dp,
                shape = RoundedCornerShape(22.dp),
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = Color.Black.copy(alpha = 0.55f),
            )
            .clip(RoundedCornerShape(22.dp))
            .border(
                width = 0.8.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.35f),
                        Color.White.copy(alpha = 0.12f),
                        Color.White.copy(alpha = 0.06f),
                    ),
                ),
                shape = RoundedCornerShape(22.dp),
            ),
    ) {
        // Hardware gradient backdrop
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(baseGrad)
                .background(sheen),
        )

        // Dark Vignette
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.00f to Color.Black.copy(alpha = 0.15f),
                        0.40f to Color.Black.copy(alpha = 0.25f),
                        1.00f to Color.Black.copy(alpha = 0.55f),
                    ),
                ),
        )

        // Content Column
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. TOP HEADER ROW: badge on the left, monochrome brand on the right.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.18f))
                            .border(0.5.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(50))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = CosBeatsIcons.AutoAwesome,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(11.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.insights),
                            style = MaterialTheme.typography.overline,
                            color = Color.White,
                        )
                    }

                    Spacer(Modifier.width(8.dp))

                    Text(
                        text = period.localizedChip(context).uppercase(Locale.getDefault()),
                        style = MaterialTheme.typography.overline,
                        color = Color.White.copy(alpha = 0.70f),
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(R.drawable.ic_logo_mark),
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.62f),
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "CosBeats",
                        style = MaterialTheme.typography.microText,
                        color = Color.White.copy(alpha = 0.62f),
                    )
                }
            }

            // 2. MIDDLE BODY: Left (Avatars + Headline) & Right (Infographics Bar Chart + Vibe Badge)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Left Column: 5-6 Overlapping Avatars + Big Headline
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                ) {
                    // Overlapping 5-6 Artist Avatars
                    if (topArtists.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(38.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            topArtists.forEachIndexed { index, artist ->
                                val xOffset = (-11 * index).dp
                                val avatarUrl = artist.artworkUrl
                                    ?: ArtistInfoCache.get(artist.title)?.thumbnailUrl
                                Box(
                                    modifier = Modifier
                                        .offset(x = xOffset)
                                        .zIndex((topArtists.size - index).toFloat())
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color.DarkGray)
                                        .border(1.5.dp, Color.White, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (!avatarUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = avatarUrl.artworkAt(120),
                                            contentDescription = artist.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = CosBeatsIcons.Person,
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.8f),
                                            modifier = Modifier.size(17.dp),
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                    }

                    // Bold Headline
                    Text(
                        text = "$leadArtistName leads your mix",
                        style = MaterialTheme.typography.rowTitle.copy(
                            fontWeight = FontWeight.W800,
                            brush = PolishedInk,
                            shadow = EmbossShadow,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Spacer(Modifier.height(2.dp))

                    // Secondary Subline
                    Text(
                        text = "$hoursText listened · ${summary.distinctArtists} artists · ${summary.totalPlays} plays",
                        style = MaterialTheme.typography.cardArtist,
                        color = Color.White.copy(alpha = 0.80f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Right Column: Infographics (Mini Bar Chart & Prime Vibe Tile)
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.Center,
                ) {
                    // Sleek Mini Bar Chart
                    CapsuleInfographicBars(
                        trendBars = summary.trendBars,
                        hourOfDay = summary.hourOfDay,
                    )

                    Spacer(Modifier.height(6.dp))

                    // Prime Time / Vibe Pill
                    val vibeText = summary.primeTimeCategory
                        ?: (if (summary.longestStreakDays > 1) "${summary.longestStreakDays}d streak" else null)
                        ?: "${summary.distinctSongs} tracks"

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.35f))
                            .border(0.5.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = CosBeatsIcons.GraphicEq,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(11.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = vibeText,
                            style = MaterialTheme.typography.microText,
                            color = Color.White.copy(alpha = 0.90f),
                            maxLines = 1,
                        )
                    }
                }
            }

        }
    }
}

/**
 * Renders a sleek 7-bar infographic mini chart from TrendBars, or 7 simulated activity/audio
 * distribution bars from hours if trendBars are empty.
 */
@Composable
private fun CapsuleInfographicBars(
    trendBars: List<TrendBar>,
    hourOfDay: List<Long>,
    modifier: Modifier = Modifier,
) {
    val barValues: List<Triple<String, Float, Boolean>> = remember(trendBars, hourOfDay) {
        if (trendBars.isNotEmpty()) {
            val max = trendBars.maxOfOrNull { it.ms }?.coerceAtLeast(1L) ?: 1L
            trendBars.takeLast(7).map {
                Triple(it.label, (it.ms.toFloat() / max.toFloat()).coerceIn(0.12f, 1f), it.isCurrent)
            }
        } else {
            // Pick 7 key time samples (e.g. 3h intervals) or default distribution
            val sampleIndices = listOf(6, 9, 12, 15, 18, 21, 23)
            val values = sampleIndices.map { hourOfDay.getOrElse(it) { 0L } }
            val max = values.maxOrNull()?.coerceAtLeast(1L) ?: 1L
            val labels = listOf("6a", "9a", "12p", "3p", "6p", "9p", "12a")
            labels.zip(values).mapIndexed { index, (lbl, v) ->
                Triple(lbl, (v.toFloat() / max.toFloat()).coerceIn(0.12f, 1f), index == labels.lastIndex)
            }
        }
    }

    Row(
        modifier = modifier.height(36.dp),
        horizontalArrangement = Arrangement.spacedBy(4.5.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        barValues.forEach { (label, fraction, isCurrent) ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
            ) {
                val barHeight = (22.dp * fraction).coerceAtLeast(4.dp)
                val barColor = if (isCurrent) {
                    Color.White
                } else {
                    Color.White.copy(alpha = 0.35f + 0.50f * fraction)
                }

                Box(
                    modifier = Modifier
                        .size(width = 5.5.dp, height = barHeight)
                        .clip(RoundedCornerShape(3.dp))
                        .background(barColor),
                )

                Spacer(Modifier.height(2.dp))

                Text(
                    text = label,
                    style = MaterialTheme.typography.microText.copy(
                        fontSize = 8.sp,
                        lineHeight = 10.sp,
                        fontWeight = if (isCurrent) FontWeight.W800 else FontWeight.Medium,
                        color = if (isCurrent) Color.White else Color.White.copy(alpha = 0.60f),
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}
