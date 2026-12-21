package com.cosbeats.music.ui.replay

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cosbeats.music.data.stats.ReplayPeriod
import com.cosbeats.music.data.stats.ReplaySummary
import java.util.Locale
import com.cosbeats.music.ui.icons.CosBeatsIcons

@Composable
fun ColumnScope.Streak(summary: ReplaySummary, headline: List<HeadlineRun>) {
    Headline(headline)
    Spacer(Modifier.weight(1f))
    
    val infiniteTransition = rememberInfiniteTransition(label = "")
    val scale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ), label = "pulse"
    )
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ), label = "wave"
    )
    
    Box(Modifier.fillMaxWidth().weight(2f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(160.dp)) {
            drawCircle(Color.White.copy(alpha = alpha), radius = size.minDimension / 2 * scale)
            drawCircle(Color.White, radius = size.minDimension / 2)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = CosBeatsIcons.Repeat,
                contentDescription = null,
                tint = Color.Black,
                modifier = Modifier.size(34.dp).padding(bottom = 2.dp),
            )
            Text(
                text = "${summary.longestStreakDays}",
                style = MaterialTheme.typography.displayLarge,
                color = Color.Black
            )
            Text("DAYS", color = Color.Black.copy(alpha = 0.7f))
        }
    }
    
    Text(
        text = "Your obsession with ${summary.topStreakArtist ?: "them"} is legendary. You played them ${summary.longestStreakDays} days in a row.",
        color = Color.White.copy(alpha = 0.8f),
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(32.dp)
    )
}

@Composable
fun ColumnScope.Diversity(summary: ReplaySummary, headline: List<HeadlineRun>) {
    Headline(headline)
    Spacer(Modifier.weight(1f))
    
    var triggered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { triggered = true }
    
    val score = summary.diversityScore.coerceIn(0f, 1f)
    val animatedScore by animateFloatAsState(
        targetValue = if (triggered) score else 0f,
        animationSpec = tween(1500, easing = FastOutSlowInEasing),
        label = "gauge"
    )
    
    Box(Modifier.fillMaxWidth().aspectRatio(1.5f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(32.dp)) {
            val sweep = 180f
            val start = 180f
            drawArc(
                color = Color.White.copy(alpha = 0.2f),
                startAngle = start,
                sweepAngle = sweep,
                useCenter = false,
                style = Stroke(width = 40f, cap = StrokeCap.Round)
            )
            
            val gradient = Brush.sweepGradient(listOf(Color(0xFF3498db), Color(0xFFe74c3c)))
            drawArc(
                brush = gradient,
                startAngle = start,
                sweepAngle = sweep * animatedScore,
                useCenter = false,
                style = Stroke(width = 40f, cap = StrokeCap.Round)
            )
        }
        
        Column(Modifier.offset(y = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${(animatedScore * 100).toInt()}%", style = MaterialTheme.typography.displayLarge, color = Color.White)
            Text(if (score > 0.5f) "Explorer" else "Loyalist", style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.7f))
        }
    }
    
    Spacer(Modifier.weight(1f))
    Text(
        text = "Out of ${summary.totalPlays} plays, you listened to ${summary.distinctArtists} different artists.",
        color = Color.White.copy(alpha = 0.8f),
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(32.dp)
    )
}

@Composable
fun ColumnScope.Binge(summary: ReplaySummary, headline: List<HeadlineRun>) {
    Headline(headline)
    Spacer(Modifier.weight(1f))
    
    var triggered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { triggered = true }
    
    val targetHours = (summary.busiestDayMs / 3600000.0).toFloat()
    val animatedHours by animateFloatAsState(
        targetValue = if (triggered) targetHours else 0f,
        animationSpec = tween(2000, easing = FastOutSlowInEasing),
        label = "counter"
    )
    
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = String.format(Locale.ROOT, "%.1f", animatedHours),
            style = MaterialTheme.typography.displayLarge.copy(fontSize = 120.sp),
            color = Color.White
        )
        Text(
            text = "HOURS",
            style = MaterialTheme.typography.displayMedium,
            color = Color.White.copy(alpha = 0.7f)
        )
    }
    
    Spacer(Modifier.weight(1f))
    Text(
        text = "On your busiest day, you couldn't take your headphones off.",
        color = Color.White.copy(alpha = 0.8f),
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(32.dp)
    )
}

@Composable
fun ColumnScope.SkipRate(summary: ReplaySummary, headline: List<HeadlineRun>) {
    Headline(headline)
    Spacer(Modifier.weight(1f))
    
    var triggered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { triggered = true }
    
    val rate = summary.completionRate
    val animatedRate by animateFloatAsState(
        targetValue = if (triggered) rate else 0f,
        animationSpec = tween(1500, easing = FastOutSlowInEasing),
        label = "donut"
    )
    
    Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(48.dp)) {
            drawCircle(
                color = Color.White.copy(alpha = 0.1f),
                radius = size.minDimension / 2,
                style = Stroke(width = 60f)
            )
            drawArc(
                color = Color.White,
                startAngle = -90f,
                sweepAngle = 360f * animatedRate,
                useCenter = false,
                style = Stroke(width = 60f, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${(animatedRate * 100).toInt()}%", style = MaterialTheme.typography.displayLarge, color = Color.White)
            Text("Completed", style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.7f))
        }
    }
    
    Spacer(Modifier.weight(1f))
    Text(
        text = "You skipped ${(100 - (rate * 100).toInt())}% of the songs you started. No time for bad vibes.",
        color = Color.White.copy(alpha = 0.8f),
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(32.dp)
    )
}

@Composable
fun ColumnScope.Heatmap(summary: ReplaySummary, headline: List<HeadlineRun>) {
    Headline(headline)
    Spacer(Modifier.weight(1f))
    
    var triggered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { triggered = true }
    
    val grid = summary.activityGrid
    val cells = grid?.cells?.filter { !it.isFiller } ?: emptyList()
    val columns = grid?.columns?.coerceIn(6, 12) ?: 7
    
    if (cells.isNotEmpty()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            cells.chunked(columns).forEachIndexed { rowIndex, rowCells ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    rowCells.forEachIndexed { colIndex, cell ->
                        val animatedIntensity by animateFloatAsState(
                            targetValue = if (triggered) cell.intensity else 0f,
                            animationSpec = tween(700, delayMillis = (rowIndex * rowCells.size + colIndex) * 12),
                            label = "heat"
                        )
                        Box(
                            Modifier
                                .weight(1f)
                                .aspectRatio(1.2f)
                                .background(
                                    color = Color.White.copy(alpha = 0.08f + (animatedIntensity * 0.90f)),
                                    shape = RoundedCornerShape(4.dp)
                                )
                        )
                    }
                }
            }
        }
    } else {
        Box(Modifier.fillMaxWidth().height(140.dp), contentAlignment = Alignment.Center) {
            Text("No activity recorded yet", color = Color.White.copy(alpha = 0.5f))
        }
    }
    
    Spacer(Modifier.weight(1f))
    val caption = when (grid?.period) {
        ReplayPeriod.TODAY -> "Every block is an hour. The brighter the block, the heavier your listening."
        ReplayPeriod.THIS_WEEK -> "Every block is a day. The brighter the block, the heavier your listening."
        ReplayPeriod.THIS_MONTH -> "Every block is a day of this month. The brighter the block, the heavier your listening."
        ReplayPeriod.THIS_YEAR -> "Every block is a month of this year. The brighter the block, the heavier your listening."
        ReplayPeriod.ALL_TIME -> "Every block is a year of your history. The brighter the block, the heavier your listening."
        null -> "Every block is an activity interval. The brighter the block, the heavier the listening."
    }
    Text(
        text = caption,
        color = Color.White.copy(alpha = 0.8f),
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(32.dp)
    )
}

@Composable
fun ColumnScope.TimeOfDay(summary: ReplaySummary, headline: List<HeadlineRun>) {
    Headline(headline)
    Spacer(Modifier.weight(1f))
    
    var triggered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { triggered = true }
    
    val maxVal = summary.hourOfDay.maxOrNull()?.toFloat()?.takeIf { it > 0 } ?: 1f
    val animatedProgress by animateFloatAsState(
        targetValue = if (triggered) 1f else 0f,
        animationSpec = tween(2000, easing = LinearOutSlowInEasing),
        label = "curve"
    )
    
    Box(Modifier.fillMaxWidth().height(250.dp).padding(32.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val pts = summary.hourOfDay.map { it.toFloat() / maxVal }
            val w = size.width
            val h = size.height
            val step = w / 23f
            
            val path = Path()
            path.moveTo(0f, h - (pts[0] * h))
            
            for (i in 0 until (23 * animatedProgress).toInt()) {
                val x1 = i * step + step / 2
                val y1 = h - (pts[i] * h)
                val x2 = (i + 1) * step - step / 2
                val y2 = h - (pts[i + 1] * h)
                val xEnd = (i + 1) * step
                val yEnd = h - (pts[i + 1] * h)
                
                path.cubicTo(x1, y1, x2, y2, xEnd, yEnd)
            }
            
            drawPath(
                path = path,
                color = Color.White,
                style = Stroke(width = 8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
    
    Spacer(Modifier.weight(1f))
    Text(
        text = "Your daily rhythm. " + if (summary.peakHour in 0..5 || summary.peakHour in 20..23) "You are truly a night owl." else "Music gets you through the day.",
        color = Color.White.copy(alpha = 0.8f),
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(32.dp)
    )
}
