package com.cosbeats.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cosbeats.music.data.settings.AppSettings
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi

/** UIAlertController's own metrics: fixed narrow width, 14pt corner, 44pt rows. */
internal val ALERT_WIDTH = 270.dp
internal val ALERT_CORNER = 14.dp
internal val ACTION_HEIGHT = 44.dp

/**
 * The dim behind an alert. Deeper on a dark page, where a light scrim of the
 * same value barely changes a black background and lets the card's edge vanish.
 */
@Composable
internal fun alertScrimColor(): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return Color.Black.copy(alpha = if (dark) 0.55f else 0.34f)
}

/** The share of the alert's card colour laid over the live blur. */
private const val ALERT_FROST_ALPHA = 0.86f

/**
 * The frosted card of every alert in this lineage: a softly blurred page under
 * a card fill that is deliberately lighter than the page's background, with a
 * hairline rim and a shadow. On a flat Settings page there is nothing for the
 * blur to pick up, so the fill, rim and shadow are what make the card read as
 * a separate surface rather than the page itself. Where the blur is switched
 * off or unavailable the same fill is painted opaque.
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
internal fun Modifier.alertCardSurface(
    hazeState: HazeState?,
    shape: Shape,
    frosted: Boolean = true,
): Modifier {
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val fill = MaterialTheme.colorScheme.surfaceContainerHigh
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val rim = MaterialTheme.colorScheme.onSurface.copy(alpha = if (dark) 0.16f else 0.09f)
    val canBlur = frosted && !reduceDynamicBlur && hazeState != null
    val shadowed = shadow(
        elevation = 24.dp,
        shape = shape,
        ambientColor = Color.Black.copy(alpha = 0.32f),
        spotColor = Color.Black.copy(alpha = 0.32f),
    )
    val base = if (canBlur) {
        val style = remember(fill) { menuFrost(fill, alpha = ALERT_FROST_ALPHA) }
        shadowed
            .clip(shape)
            .optimizedHazeEffect(state = hazeState!!, style = style)
    } else {
        shadowed
            .clip(shape)
            .background(fill)
    }
    return base.border(1.dp, rim, shape)
}

/**
 * Full-bleed action row. Tinted rather than filled, so the two read as equals
 * in weight and only the font differentiates the default action — the alert's
 * whole point is that neither choice is a trap.
 *
 * [destructive] is the one exception to that: an action that deletes something
 * is red in this lineage, because the point there *is* to break the symmetry.
 * It stays a plain row rather than a filled button, so it reads as a warning
 * and not as the thing to press.
 */
@Composable
internal fun AlertAction(
    label: String,
    emphasised: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
    destructive: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(ACTION_HEIGHT)
            // iOS washes the whole row instead of drawing a ripple inside it.
            .background(
                if (pressed) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f) else Color.Transparent,
            )
            .clickable(
                enabled = enabled,
                indication = null,
                interactionSource = interactionSource,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 17.sp,
                fontWeight = if (emphasised) FontWeight.W600 else FontWeight.W400,
            ),
            color = (if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                .copy(alpha = if (enabled) 1f else 0.4f),
        )
    }
}

/** Hairline separator — [HorizontalDivider][androidx.compose.material3.HorizontalDivider]'s 1dp reads as a bar at this scale. */
@Composable
internal fun AlertRule(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(0.5.dp)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)),
    )
}
