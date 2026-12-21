package com.cosbeats.music.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.unit.dp
import com.cosbeats.music.ui.haptics.Haptic
import com.cosbeats.music.ui.haptics.rememberHaptics
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * A studio-grade dynamic acoustic waveform seekbar rendered with neutral
 * monochrome tones.
 *
 * Shared by the Listen card and the full player. [progress] is read inside the
 * [Canvas] draw scope so the playhead's tick costs a redraw rather than a
 * recomposition; while a finger is down the bar follows its own drag fraction.
 *
 * [isPlaying] lets the bars near the playhead pulse. [loading] adds a travelling
 * highlight across the waveform for the player's version-switch wait, without
 * taking the progress away.
 */
@Composable
fun FancyWaveformSeekbar(
    /** Playhead as a 0..1 fraction, read in draw. */
    progress: () -> Float,
    isPlaying: Boolean,
    /** Seeds the waveform's shape so it stays recognisably the same per track. */
    songKey: Int,
    onScrubFinished: (Float) -> Unit,
    modifier: Modifier = Modifier,
    /** Reports the fraction throughout the drag, for a live timestamp preview. */
    onScrub: (Float) -> Unit = {},
    loading: Boolean = false,
) {
    val haptics = rememberHaptics()

    // Deterministic, natural acoustic envelope per song
    val barHeights = remember(songKey) {
        val count = 42
        val rand = Random(songKey.toLong())
        FloatArray(count) { i ->
            val norm = i.toFloat() / count
            // Natural audio spectrum envelope: gentle rise in bass/low-mids,
            // peak in mid-frequencies, taper towards treble.
            val envelope = sin(norm * PI.toFloat()) * 0.65f + 0.35f
            val variation = 0.45f + rand.nextFloat() * 0.55f
            (envelope * variation).coerceIn(0.20f, 1f)
        }
    }

    // Smooth living ripple near playhead while playing
    val infiniteTransition = rememberInfiniteTransition(label = "waveformPulse")
    val pulsePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
        ),
        label = "pulsePhase",
    )
    // One pass of light across the bars for the player's version-switch wait.
    val shimmerPhase by infiniteTransition.animateFloat(
        initialValue = -0.2f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "waveformShimmer",
    )

    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var lastHapticIndex by remember { mutableIntStateOf(-1) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    dragging = true
                    dragFraction = (down.position.x / size.width).coerceIn(0f, 1f)
                    lastHapticIndex = -1
                    onScrub(dragFraction)

                    while (true) {
                        val event = awaitPointerEvent()
                        val pointer = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!pointer.pressed) {
                            pointer.consume()
                            break
                        }
                        if (pointer.positionChanged()) {
                            dragFraction = (pointer.position.x / size.width).coerceIn(0f, 1f)
                            onScrub(dragFraction)
                            val currentBar = (dragFraction * barHeights.size).toInt()
                            if (currentBar != lastHapticIndex) {
                                lastHapticIndex = currentBar
                                haptics.play(Haptic.Tick)
                            }
                            pointer.consume()
                        }
                    }

                    dragging = false
                    onScrubFinished(dragFraction)
                    haptics.play(Haptic.Tap)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp),
        ) {
            val totalWidth = size.width
            val totalHeight = size.height
            val count = barHeights.size
            val barWidth = 3.dp.toPx()
            val totalBarWidth = count * barWidth
            val totalGapWidth = totalWidth - totalBarWidth
            val gap = if (count > 1) {
                (totalGapWidth / (count - 1)).coerceAtLeast(1.dp.toPx())
            } else {
                0f
            }

            val fraction = if (dragging) dragFraction else progress().coerceIn(0f, 1f)
            val playheadX = totalWidth * fraction
            val playheadIndex = (playheadX / (barWidth + gap)).toInt().coerceIn(0, count - 1)

            for (i in 0 until count) {
                val x = i * (barWidth + gap)
                val baseHeightRatio = barHeights[i]

                // Dynamic pulse for bars near playhead while playing
                val dist = abs(i - playheadIndex)
                val pulse = if (isPlaying && dist <= 4) {
                    val factor = 1f - (dist / 5f)
                    sin(pulsePhase + i * 0.6f) * 0.18f * factor
                } else {
                    0f
                }

                val heightRatio = (baseHeightRatio + pulse).coerceIn(0.18f, 1f)
                val barHeight = heightRatio * (totalHeight - 4.dp.toPx())
                val topY = (totalHeight - barHeight) / 2f

                val isPlayed = (x + barWidth / 2f) <= playheadX
                val playedAlpha = if (isPlayed) 0.95f else 0.28f
                // A soft band travelling left to right, only while loading.
                val shimmer = if (loading && count > 1) {
                    val normalized = i / (count - 1f)
                    (1f - abs(normalized - shimmerPhase) / 0.18f).coerceIn(0f, 1f)
                } else {
                    0f
                }
                val barColor = Color.White.copy(alpha = (playedAlpha + shimmer * 0.38f).coerceAtMost(1f))

                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(x, topY),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                )
            }
        }
    }
}
