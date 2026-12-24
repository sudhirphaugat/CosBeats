package com.cosbeats.music.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.cosbeats.music.R
import com.cosbeats.music.data.settings.AppFont

// Apple Music's signature red. No longer the primary accent, but kept for the
// spots (Replay's rank badge) that want that specific red regardless of theme.
val AccentRed = Color(0xFFFA2D48)

private val DarkColors = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color(0xFF0D0D0F),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1C1C1E),
    onSurfaceVariant = Color(0xFF8E8E93),
    outline = Color(0xFF2C2C2E),
    // Neutral container tones for Material dialogs and the frosted alert card.
    // The default Material palette is purple-tinted and its dark high tier is
    // too close to black, which left alert cards reading as the page itself.
    surfaceContainerLow = Color(0xFF141416),
    surfaceContainer = Color(0xFF1B1B1E),
    surfaceContainerHigh = Color(0xFF232326),
    surfaceContainerHighest = Color(0xFF2C2C2E),
)

private val LightColors = lightColorScheme(
    primary = Color.Black,
    onPrimary = Color.White,
    background = Color.White,
    onBackground = Color.Black,
    surface = Color(0xFFF7F7F9),
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFF2F2F7),
    onSurfaceVariant = Color(0xFF6E6E73),
    outline = Color(0xFFE5E5EA),
    surfaceContainerLow = Color(0xFFF7F7F9),
    surfaceContainer = Color(0xFFF2F2F7),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFFFFFFF),
)

/**
 * Geist Sans (SIL Open Font License 1.1) — the neutral Swiss-precise
 * alternative, with tabular figures that keep live timecodes and codec
 * readouts steady. Full Latin, Extended Latin, Cyrillic and Vietnamese
 * coverage; other scripts fall back to the platform, as they did before.
 */
val GeistSans = FontFamily(
    Font(R.font.geist_regular, FontWeight.W400),
    Font(R.font.geist_medium, FontWeight.W500),
    Font(R.font.geist_semibold, FontWeight.W600),
    Font(R.font.geist_bold, FontWeight.W700),
    Font(R.font.geist_extrabold, FontWeight.W800),
)

/**
 * Manrope (SIL Open Font License 1.1) — the default editorial geometric face,
 * keeping compact tracking for bold headlines and lists.
 */
val ManropeSans = FontFamily(
    Font(R.font.manrope_regular, FontWeight.W400),
    Font(R.font.manrope_medium, FontWeight.W500),
    Font(R.font.manrope_semibold, FontWeight.W600),
    Font(R.font.manrope_bold, FontWeight.W700),
    Font(R.font.manrope_extrabold, FontWeight.W800),
)

/**
 * Every Material slot is defined here, with its own line height, so a screen
 * cannot inherit a different rhythm by leaving one unset. Semantic roles on
 * top of these slots live in sharedUi's Type.kt.
 *
 * Both faces keep the same sizes and weights; only tracking changes, which is
 * each family's own optical correction.
 */
private fun buildTypography(family: FontFamily, tightTracking: Boolean): Typography {
    val displayTracking = if (tightTracking) (-0.7).sp else (-0.5).sp
    val displayMediumTracking = if (tightTracking) (-0.6).sp else (-0.4).sp
    val displaySmallTracking = if (tightTracking) (-0.5).sp else (-0.3).sp
    val headlineLargeTracking = if (tightTracking) (-0.6).sp else (-0.4).sp
    val headlineMediumTracking = if (tightTracking) (-0.35).sp else (-0.25).sp
    val headlineSmallTracking = if (tightTracking) (-0.2).sp else (-0.1).sp
    val titleLargeTracking = if (tightTracking) (-0.25).sp else (-0.2).sp
    val titleMediumTracking = if (tightTracking) (-0.15).sp else 0.sp
    val titleSmallTracking = if (tightTracking) (-0.1).sp else 0.sp
    val bodyTracking = if (tightTracking) 0.sp else 0.1.sp
    val bodyMediumTracking = if (tightTracking) 0.sp else 0.15.sp
    val bodySmallTracking = if (tightTracking) 0.sp else 0.2.sp
    val labelTracking = if (tightTracking) 0.sp else 0.2.sp

    return Typography(
        displayLarge = TextStyle(
            fontWeight = FontWeight.W800,
            fontSize = 34.sp,
            lineHeight = 40.sp,
            letterSpacing = displayTracking,
        ),
        displayMedium = TextStyle(
            fontWeight = FontWeight.W800,
            fontSize = 30.sp,
            lineHeight = 36.sp,
            letterSpacing = displayMediumTracking,
        ),
        displaySmall = TextStyle(
            fontWeight = FontWeight.W800,
            fontSize = 24.sp,
            lineHeight = 28.sp,
            letterSpacing = displaySmallTracking,
        ),
        headlineLarge = TextStyle(
            fontWeight = FontWeight.W800,
            fontSize = 30.sp,
            lineHeight = 36.sp,
            letterSpacing = headlineLargeTracking,
        ),
        headlineMedium = TextStyle(
            fontWeight = FontWeight.W700,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            letterSpacing = headlineMediumTracking,
        ),
        headlineSmall = TextStyle(
            fontWeight = FontWeight.W600,
            fontSize = 18.sp,
            lineHeight = 24.sp,
            letterSpacing = headlineSmallTracking,
        ),
        titleLarge = TextStyle(
            fontWeight = FontWeight.W700,
            fontSize = 20.sp,
            lineHeight = 26.sp,
            letterSpacing = titleLargeTracking,
        ),
        titleMedium = TextStyle(
            fontWeight = FontWeight.W600,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            letterSpacing = titleMediumTracking,
        ),
        titleSmall = TextStyle(
            fontWeight = FontWeight.W600,
            fontSize = 14.sp,
            lineHeight = 18.sp,
            letterSpacing = titleSmallTracking,
        ),
        bodyLarge = TextStyle(
            fontWeight = FontWeight.W400,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            letterSpacing = bodyTracking,
        ),
        bodyMedium = TextStyle(
            fontWeight = FontWeight.W400,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = bodyMediumTracking,
        ),
        bodySmall = TextStyle(
            fontWeight = FontWeight.W400,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = bodySmallTracking,
        ),
        labelLarge = TextStyle(
            fontWeight = FontWeight.W600,
            fontSize = 14.sp,
            lineHeight = 18.sp,
            letterSpacing = bodyTracking,
        ),
        labelMedium = TextStyle(
            fontWeight = FontWeight.W600,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = labelTracking,
            // Geist's default figures are proportional; timers and codec
            // readouts need the tabular set so a second changing from 1 to 2
            // does not move the line around it.
            fontFeatureSettings = "tnum",
        ),
        labelSmall = TextStyle(
            fontWeight = FontWeight.W600,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            letterSpacing = if (tightTracking) 0.sp else 0.25.sp,
            fontFeatureSettings = "tnum",
        ),
    ).withFamily(family)
}

private val ManropeTypography = buildTypography(ManropeSans, tightTracking = true)
private val GeistTypography = buildTypography(GeistSans, tightTracking = false)

/** Applies [family] to every style in the scale, so nothing is left on Roboto. */
private fun Typography.withFamily(family: FontFamily) = Typography(
    displayLarge = displayLarge.copy(fontFamily = family),
    displayMedium = displayMedium.copy(fontFamily = family),
    displaySmall = displaySmall.copy(fontFamily = family),
    headlineLarge = headlineLarge.copy(fontFamily = family),
    headlineMedium = headlineMedium.copy(fontFamily = family),
    headlineSmall = headlineSmall.copy(fontFamily = family),
    titleLarge = titleLarge.copy(fontFamily = family),
    titleMedium = titleMedium.copy(fontFamily = family),
    titleSmall = titleSmall.copy(fontFamily = family),
    bodyLarge = bodyLarge.copy(fontFamily = family),
    bodyMedium = bodyMedium.copy(fontFamily = family),
    bodySmall = bodySmall.copy(fontFamily = family),
    labelLarge = labelLarge.copy(fontFamily = family),
    labelMedium = labelMedium.copy(fontFamily = family),
    labelSmall = labelSmall.copy(fontFamily = family),
)

@Composable
fun CosBeatsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    font: AppFont = AppFont.MANROPE,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = when (font) {
            AppFont.MANROPE -> ManropeTypography
            AppFont.GEIST -> GeistTypography
        },
        content = content,
    )
}

/**
 * Draws the status and navigation bar glyphs dark or light.
 *
 * `enableEdgeToEdge()` decides this from the *system* dark-mode setting, which
 * is the wrong input the moment the in-app theme disagrees with it: Light theme
 * on a phone in dark mode left white icons on a white bar, invisible. The bars
 * have to follow the content the app is actually painting. The player supplies
 * its own stable light-icon value and paints contrast behind it; every other
 * surface follows the theme. Hence a parameter rather than reading it here.
 */
@Composable
fun SystemBarIcons(dark: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val window = findWindow(view) ?: return
    SideEffect {
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = dark
            isAppearanceLightNavigationBars = dark
        }
    }
}

