package com.cosbeats.music.ui.replay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cosbeats.music.R
import com.cosbeats.music.data.stats.ActivityCell
import com.cosbeats.music.data.stats.PeriodActivityGrid
import com.cosbeats.music.data.stats.ReplayPeriod
import com.cosbeats.music.data.stats.ReplaySummary
import com.cosbeats.music.ui.components.PAGE_GUTTER
import com.cosbeats.music.ui.theme.AccentRed
import java.util.Locale
import com.cosbeats.music.ui.icons.CosBeatsIcons

@Composable
fun MiniAdvancedInsightsRow(
    summary: ReplaySummary,
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    InsightsBentoGrid(summary = summary, dark = dark, modifier = modifier)
}

/**
 * Modern, executive 2x2 Bento Grid with an adaptive Activity Heatmap.
 * Designed with Apple Music / watchOS frosted glass minimalism:
 * deep dark translucent tiles, 1px hairline borders, high-contrast typography,
 * refined vector iconography, and zero childish emojis.
 */
@Composable
fun InsightsBentoGrid(
    summary: ReplaySummary,
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    val cardBg = if (dark) Color.White.copy(alpha = 0.05f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val cardBorder = if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
    val primaryText = if (dark) Color.White else Color.Black
    val secondaryText = if (dark) Color(0xFF8E8E93) else Color(0xFF6E6E73)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PAGE_GUTTER, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Top: Period-Aware Dynamic GitHub-Style Activity Heatmap
        summary.activityGrid?.let { grid ->
            DynamicActivityHeatmapCard(
                grid = grid,
                dark = dark,
                cardBg = cardBg,
                cardBorder = cardBorder,
                primaryText = primaryText,
                secondaryText = secondaryText,
            )
        }

        // Below: 2x2 Bento Grid Tiles
        BentoTilesGrid(
            summary = summary,
            dark = dark,
            cardBg = cardBg,
            cardBorder = cardBorder,
            primaryText = primaryText,
            secondaryText = secondaryText,
        )
    }
}

/**
 * The three executive Bento tiles (Prime Time, Taste Breadth, Heavy Rotation).
 */
@Composable
fun BentoTilesGrid(
    summary: ReplaySummary,
    dark: Boolean,
    modifier: Modifier = Modifier,
    cardBg: Color = if (dark) Color.White.copy(alpha = 0.05f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    cardBorder: Color = if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f),
    primaryText: Color = if (dark) Color.White else Color.Black,
    secondaryText: Color = if (dark) Color(0xFF8E8E93) else Color(0xFF6E6E73),
) {
    val context = LocalContext.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Row 1: 2x2 Top Row (Prime Time & Taste Breadth)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Bento Tile 1: Prime Time
            val primeHour = summary.primeTimeHourText ?: summary.peakHour?.let { formatHour(context, it) } ?: "—"
            val primeCat = summary.primeTimeCategory ?: stringResource(R.string.when_you_listen_most)
            ClassyBentoTile(
                modifier = Modifier.weight(1f),
                title = stringResource(R.string.prime_time).uppercase(Locale.ROOT),
                icon = CosBeatsIcons.Clock,
                value = primeHour,
                subtitle = primeCat,
                bg = cardBg,
                border = cardBorder,
                primaryText = primaryText,
                secondaryText = secondaryText,
            )

            // Bento Tile 2: Taste Breadth
            val breadthValue = when {
                summary.distinctArtists > 0 -> "${summary.distinctArtists} Artists"
                summary.distinctSongs > 0 -> "${summary.distinctSongs} Songs"
                else -> "—"
            }
            val breadthSub = when {
                summary.distinctSongs > 0 -> stringResource(R.string.unique_tracks_count, summary.distinctSongs)
                summary.totalPlays > 0 -> stringResource(R.string.unique_rotation, (summary.diversityScore * 100).toInt())
                else -> "Exploration"
            }
            ClassyBentoTile(
                modifier = Modifier.weight(1f),
                title = stringResource(R.string.taste_breadth).uppercase(Locale.ROOT),
                icon = CosBeatsIcons.Explore,
                value = breadthValue,
                subtitle = breadthSub,
                bg = cardBg,
                border = cardBorder,
                primaryText = primaryText,
                secondaryText = secondaryText,
            )
        }

        // Row 2: Heavy Rotation
        val rotationPlays = when {
            summary.heavyRotationPlays > 1 -> "${summary.heavyRotationPlays} Plays"
            summary.heavyRotationPlays == 1 -> "1 Play"
            summary.totalPlays > 0 -> "${summary.totalPlays} Plays"
            else -> "—"
        }
        val rotationSub = listOfNotNull(summary.heavyRotationTitle, summary.heavyRotationArtist)
            .joinToString(" · ")
            .ifBlank { "Top on repeat" }

        ClassyBentoTile(
            modifier = Modifier.fillMaxWidth(),
            title = stringResource(R.string.heavy_rotation).uppercase(Locale.ROOT),
            icon = CosBeatsIcons.Repeat,
            value = rotationPlays,
            subtitle = rotationSub,
            bg = cardBg,
            border = cardBorder,
            primaryText = primaryText,
            secondaryText = secondaryText,
        )
    }
}

@Composable
private fun ClassyBentoTile(
    modifier: Modifier = Modifier,
    title: String,
    icon: ImageVector,
    value: String,
    subtitle: String,
    bg: Color,
    border: Color,
    primaryText: Color,
    secondaryText: Color,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = secondaryText,
                    letterSpacing = 1.2.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = secondaryText,
                    modifier = Modifier.size(13.dp),
                )
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = value,
                style = MaterialTheme.typography.displaySmall,
                color = primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(2.dp))

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Dynamic, period-aware activity heatmap.
 * - Today: 24 hours (AM row 00..11, PM row 12..23).
 * - Week: 7 days (Day initials + date numbers).
 * - Month: full calendar matrix (28-31 days aligned by weekday Mon..Sun).
 * - Year: 12 months (Jan..Dec).
 * - All Time: multi-year timeline (e.g. 5-8 years).
 * Includes tap-to-inspect interactive details.
 */
@Composable
fun DynamicActivityHeatmapCard(
    grid: PeriodActivityGrid,
    dark: Boolean,
    modifier: Modifier = Modifier,
    cardBg: Color = if (dark) Color.White.copy(alpha = 0.05f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    cardBorder: Color = if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f),
    primaryText: Color = if (dark) Color.White else Color.Black,
    secondaryText: Color = if (dark) Color(0xFF8E8E93) else Color(0xFF6E6E73),
) {
    val context = LocalContext.current
    var selectedCell by remember(grid) { mutableStateOf<ActivityCell?>(null) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(cardBg)
            .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = grid.title,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = secondaryText,
                    letterSpacing = 1.2.sp,
                )
                Text(
                    text = grid.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryText,
                )
            }

            Spacer(Modifier.height(12.dp))

            // Dynamic Heat Matrix
            when (grid.period) {
                ReplayPeriod.TODAY -> {
                    TodayHeatmapGrid(
                        cells = grid.cells,
                        selectedCell = selectedCell,
                        dark = dark,
                        secondaryText = secondaryText,
                        onSelect = { selectedCell = if (selectedCell?.id == it.id) null else it },
                    )
                }
                ReplayPeriod.THIS_WEEK -> {
                    WeekHeatmapStrip(
                        cells = grid.cells,
                        selectedCell = selectedCell,
                        dark = dark,
                        secondaryText = secondaryText,
                        onSelect = { selectedCell = if (selectedCell?.id == it.id) null else it },
                    )
                }
                ReplayPeriod.THIS_MONTH -> {
                    MonthCalendarHeatmap(
                        cells = grid.cells,
                        selectedCell = selectedCell,
                        dark = dark,
                        secondaryText = secondaryText,
                        onSelect = { selectedCell = if (selectedCell?.id == it.id) null else it },
                    )
                }
                ReplayPeriod.THIS_YEAR -> {
                    YearHeatmapGrid(
                        cells = grid.cells,
                        selectedCell = selectedCell,
                        dark = dark,
                        secondaryText = secondaryText,
                        onSelect = { selectedCell = if (selectedCell?.id == it.id) null else it },
                    )
                }
                ReplayPeriod.ALL_TIME -> {
                    AllTimeHeatmapStrip(
                        cells = grid.cells,
                        selectedCell = selectedCell,
                        dark = dark,
                        secondaryText = secondaryText,
                        onSelect = { selectedCell = if (selectedCell?.id == it.id) null else it },
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Interactive Inspection Readout
            val activeCell = selectedCell ?: grid.cells.filter { !it.isFiller && it.ms > 0 }.maxByOrNull { it.ms }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (activeCell != null && activeCell.ms > 0) AccentRed else secondaryText.copy(alpha = 0.5f)),
                )
                Spacer(Modifier.width(6.dp))
                val inspectionText = if (activeCell != null) {
                    "${activeCell.sublabel} · ${formatListening(context, activeCell.ms)}"
                } else {
                    stringResource(R.string.tap_to_inspect)
                }
                Text(
                    text = inspectionText,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = if (selectedCell != null) primaryText else secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// ── Today: 6 sections of 4 hours each ────────────────────────────────────────

@Composable
private fun TodayHeatmapGrid(
    cells: List<ActivityCell>,
    selectedCell: ActivityCell?,
    dark: Boolean,
    secondaryText: Color,
    onSelect: (ActivityCell) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        cells.forEach { cell ->
            val isSelected = selectedCell?.id == cell.id
            val color = cellColor(cell.intensity, dark)
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = cell.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = if (cell.isCurrent) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (cell.isCurrent) MaterialTheme.colorScheme.primary else secondaryText,
                    maxLines = 1,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(color)
                        .then(
                            if (isSelected) {
                                Modifier.border(1.5.dp, AccentRed, RoundedCornerShape(6.dp))
                            } else if (cell.isCurrent) {
                                Modifier.border(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                            } else {
                                Modifier.border(0.8.dp, (if (dark) Color.White else Color.Black).copy(alpha = 0.08f), RoundedCornerShape(6.dp))
                            },
                        )
                        .clickable { onSelect(cell) },
                )
            }
        }
    }
}

// ── This Week: 7 Days (M, T, W, T, F, S, S) ──────────────────────────────────

@Composable
private fun WeekHeatmapStrip(
    cells: List<ActivityCell>,
    selectedCell: ActivityCell?,
    dark: Boolean,
    secondaryText: Color,
    onSelect: (ActivityCell) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        cells.forEach { cell ->
            val isSelected = selectedCell?.id == cell.id
            val color = cellColor(cell.intensity, dark)
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = cell.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = if (cell.isCurrent) (if (dark) Color.White else Color.Black) else secondaryText,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.1f)
                        .clip(RoundedCornerShape(5.dp))
                        .background(color)
                        .then(
                            if (isSelected) {
                                Modifier.border(1.5.dp, AccentRed, RoundedCornerShape(5.dp))
                            } else if (cell.isCurrent) {
                                Modifier.border(1.dp, (if (dark) Color.White else Color.Black).copy(alpha = 0.4f), RoundedCornerShape(5.dp))
                            } else {
                                Modifier
                            },
                        )
                        .clickable { onSelect(cell) },
                )
            }
        }
    }
}

// ── This Month: Calendar Month (7 columns Mon..Sun) ──────────────────────────

@Composable
private fun MonthCalendarHeatmap(
    cells: List<ActivityCell>,
    selectedCell: ActivityCell?,
    dark: Boolean,
    secondaryText: Color,
    onSelect: (ActivityCell) -> Unit,
) {
    val dayHeaders = listOf("M", "T", "W", "T", "F", "S", "S")

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Day of week headers
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            dayHeaders.forEach { header ->
                Text(
                    text = header,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                    color = secondaryText.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Calendar rows
        cells.chunked(7).forEach { weekRow ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                weekRow.forEach { cell ->
                    if (cell.isFiller) {
                        Spacer(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1.35f),
                        )
                    } else {
                        val isSelected = selectedCell?.id == cell.id
                        val color = cellColor(cell.intensity, dark)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1.35f)
                                .clip(RoundedCornerShape(3.dp))
                                .background(color)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(1.5.dp, AccentRed, RoundedCornerShape(3.dp))
                                    } else if (cell.isCurrent) {
                                        Modifier.border(1.dp, (if (dark) Color.White else Color.Black).copy(alpha = 0.45f), RoundedCornerShape(3.dp))
                                    } else {
                                        Modifier
                                    },
                                )
                                .clickable { onSelect(cell) },
                        )
                    }
                }
            }
        }
    }
}

// ── This Year: 12 Months (2 rows of 6) ───────────────────────────────────────

@Composable
private fun YearHeatmapGrid(
    cells: List<ActivityCell>,
    selectedCell: ActivityCell?,
    dark: Boolean,
    secondaryText: Color,
    onSelect: (ActivityCell) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        cells.chunked(6).forEach { rowMonths ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                rowMonths.forEach { cell ->
                    val isSelected = selectedCell?.id == cell.id
                    val color = cellColor(cell.intensity, dark)
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1.5f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(color)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(1.5.dp, AccentRed, RoundedCornerShape(4.dp))
                                    } else if (cell.isCurrent) {
                                        Modifier.border(1.dp, (if (dark) Color.White else Color.Black).copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                                    } else {
                                        Modifier
                                    },
                                )
                                .clickable { onSelect(cell) },
                        )
                        Text(
                            text = cell.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                            color = if (cell.isCurrent) (if (dark) Color.White else Color.Black) else secondaryText,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

// ── All Time: Multi-Year Strip (e.g. 5-8 years) ──────────────────────────────

@Composable
private fun AllTimeHeatmapStrip(
    cells: List<ActivityCell>,
    selectedCell: ActivityCell?,
    dark: Boolean,
    secondaryText: Color,
    onSelect: (ActivityCell) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        cells.forEach { cell ->
            val isSelected = selectedCell?.id == cell.id
            val color = cellColor(cell.intensity, dark)
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(color)
                        .then(
                            if (isSelected) {
                                Modifier.border(1.5.dp, AccentRed, RoundedCornerShape(6.dp))
                            } else if (cell.isCurrent) {
                                Modifier.border(1.dp, (if (dark) Color.White else Color.Black).copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                            } else {
                                Modifier
                            },
                        )
                        .clickable { onSelect(cell) },
                )
                Text(
                    text = cell.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                    color = if (cell.isCurrent) (if (dark) Color.White else Color.Black) else secondaryText,
                    maxLines = 1,
                )
            }
        }
    }
}

// ── Cell Intensity Tinting ──────────────────────────────────────────────────

private fun cellColor(intensity: Float, dark: Boolean): Color {
    val clamped = intensity.coerceIn(0f, 1f)
    return if (dark) {
        when {
            clamped > 0.75f -> AccentRed.copy(alpha = 0.90f)
            clamped > 0.45f -> Color.White.copy(alpha = 0.45f)
            clamped > 0.15f -> Color.White.copy(alpha = 0.22f)
            clamped > 0.001f -> Color.White.copy(alpha = 0.10f)
            else -> Color.White.copy(alpha = 0.04f)
        }
    } else {
        when {
            clamped > 0.75f -> AccentRed.copy(alpha = 0.90f)
            clamped > 0.45f -> Color.Black.copy(alpha = 0.40f)
            clamped > 0.15f -> Color.Black.copy(alpha = 0.18f)
            clamped > 0.001f -> Color.Black.copy(alpha = 0.08f)
            else -> Color.Black.copy(alpha = 0.04f)
        }
    }
}
