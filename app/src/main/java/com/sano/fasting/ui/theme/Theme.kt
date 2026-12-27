package com.sano.fasting.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sano.fasting.R
import com.sano.fasting.data.ThemeMode

@Immutable
data class SanoExtras(
    /** Colours of the fasting ring and its bars. */
    val fastColors: List<Color>,
    val eatColors: List<Color>,
    val water: Color,
    val success: Color,
    val warning: Color,
    val cycle: Color,
    val isDark: Boolean,
)

private val DarkExtras = extrasFor(dark = true)
private val LightExtras = extrasFor(dark = false)

val LocalSanoExtras = staticCompositionLocalOf { LightExtras }

private fun extrasFor(dark: Boolean): SanoExtras {
    fun c(h: Hue) = if (dark) h.dark else h.light
    return SanoExtras(
        fastColors = listOf(c(Hue.FASTING).fill), eatColors = listOf(c(Hue.FOOD).fill), water = c(Hue.WATER).fill,
        success = c(Hue.STEPS).fill, warning = c(Hue.MEDICINES).fill, cycle = c(Hue.WOMEN).fill, isDark = dark,
    )
}

/** Lamplight on deep plum. Marigold is the action colour because it is the strongest one in the dark. */
private val DarkColors = Color(0xFF332A3B).let { surface ->
    darkColorScheme(
        primary = Color(0xFFFFC247), onPrimary = Color(0xFF33200A), primaryContainer = Color(0xFF5B4520), onPrimaryContainer = Color(0xFFFFE3A6),
        secondary = Color(0xFFFFC247), onSecondary = Color(0xFF33200A), secondaryContainer = Color(0xFF463B50), onSecondaryContainer = Color(0xFFF8F1EA),
        tertiary = Hue.MEDICINES.dark.ink, onTertiary = Color(0xFF33200A), tertiaryContainer = Color(0xFF5B4520), onTertiaryContainer = Color(0xFFFFE3A6),
        background = Color(0xFF241D2B), onBackground = Color(0xFFF8F1EA), surface = surface, onSurface = Color(0xFFF8F1EA),
        surfaceVariant = Color(0xFF463B50), onSurfaceVariant = Color(0xFFCDBFCF),
        surfaceContainerLowest = surface, surfaceContainerLow = surface, surfaceContainer = surface, surfaceContainerHigh = surface,
        surfaceContainerHighest = Color(0xFF463B50), surfaceTint = surface, outline = Color(0xFF9C8EA6), outlineVariant = Color(0xFF54485E),
        error = Color(0xFFFF9C92), onError = Color(0xFF4A0A0C), errorContainer = Color(0xFF6B2328), onErrorContainer = Color(0xFFFFDAD6),
        inverseSurface = Color(0xFFF8F1EA), inverseOnSurface = Color(0xFF241D2B),
    )
}

/** Printed ink on pale clinic green. */
private val LightColors = Color.White.let { surface ->
    lightColorScheme(
        primary = Color(0xFF1F3550), onPrimary = Color.White, primaryContainer = Color(0xFFFFDD8F), onPrimaryContainer = Color(0xFF3A2500),
        secondary = Color(0xFF1F3550), onSecondary = Color.White, secondaryContainer = Color(0xFFD3DDDC), onSecondaryContainer = Color(0xFF1B2A3A),
        tertiary = Hue.MEDICINES.light.ink, onTertiary = Color.White, tertiaryContainer = Color(0xFFFFDD8F), onTertiaryContainer = Color(0xFF3A2500),
        background = Color(0xFFE4EBEA), onBackground = Color(0xFF1B2A3A), surface = surface, onSurface = Color(0xFF1B2A3A),
        surfaceVariant = Color(0xFFD3DDDC), onSurfaceVariant = Color(0xFF46565F),
        surfaceContainerLowest = surface, surfaceContainerLow = surface, surfaceContainer = surface, surfaceContainerHigh = surface,
        surfaceContainerHighest = Color(0xFFD3DDDC), surfaceTint = surface, outline = Color(0xFF647476), outlineVariant = Color(0xFFBECBCB),
        error = Color(0xFFB3202C), onError = Color.White, errorContainer = Color(0xFFF9D3D3), onErrorContainer = Color(0xFF5C0A12),
        inverseSurface = Color(0xFF1B2A3A), inverseOnSurface = Color(0xFFE4EBEA),
    )
}

val Outfit = FontFamily(
    Font(R.font.outfit_400, FontWeight.Normal),
    Font(R.font.outfit_500, FontWeight.Medium),
    Font(R.font.outfit_600, FontWeight.SemiBold),
    Font(R.font.outfit_700, FontWeight.Bold),
)

private fun style(size: Int, weight: FontWeight, line: Int, spacing: Double = 0.0, tnum: Boolean = false) =
    TextStyle(
        fontFamily = Outfit,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = line.sp,
        letterSpacing = spacing.sp,
        fontFeatureSettings = if (tnum) "tnum" else null,
    )

val SanoTypography = Typography(
    displayLarge = style(64, FontWeight.Bold, 68, tnum = true),
    displayMedium = style(44, FontWeight.Bold, 50, tnum = true),
    displaySmall = style(32, FontWeight.SemiBold, 38, tnum = true),
    headlineLarge = style(28, FontWeight.SemiBold, 34, tnum = true),
    headlineMedium = style(28, FontWeight.SemiBold, 34, tnum = true),
    headlineSmall = style(22, FontWeight.SemiBold, 28, tnum = true),
    titleLarge = style(20, FontWeight.SemiBold, 26, tnum = true),
    titleMedium = style(18, FontWeight.SemiBold, 24, tnum = true),
    titleSmall = style(17, FontWeight.SemiBold, 22, tnum = true),
    bodyLarge = style(17, FontWeight.Normal, 24),
    bodyMedium = style(16, FontWeight.Normal, 23),
    bodySmall = style(15, FontWeight.Normal, 21),
    labelLarge = style(16, FontWeight.SemiBold, 20, tnum = true),
    labelMedium = style(14, FontWeight.Medium, 19, tnum = true),
    labelSmall = style(14, FontWeight.Medium, 18, tnum = true),
)

/** Simple mode: nothing below 18sp. */
val SimpleTypography = Typography(
    displayLarge = style(52, FontWeight.Bold, 58, tnum = true),
    displayMedium = style(44, FontWeight.Bold, 50, tnum = true),
    displaySmall = style(36, FontWeight.SemiBold, 42, tnum = true),
    headlineLarge = style(32, FontWeight.SemiBold, 38, tnum = true),
    headlineMedium = style(30, FontWeight.SemiBold, 36, tnum = true),
    headlineSmall = style(26, FontWeight.SemiBold, 32, tnum = true),
    titleLarge = style(24, FontWeight.SemiBold, 30, tnum = true),
    titleMedium = style(22, FontWeight.SemiBold, 28, tnum = true),
    titleSmall = style(20, FontWeight.SemiBold, 26, tnum = true),
    bodyLarge = style(20, FontWeight.Normal, 28),
    bodyMedium = style(20, FontWeight.Normal, 28),
    bodySmall = style(18, FontWeight.Normal, 25),
    labelLarge = style(20, FontWeight.SemiBold, 25, tnum = true),
    labelMedium = style(18, FontWeight.Medium, 23, tnum = true),
    labelSmall = style(18, FontWeight.Medium, 23, tnum = true),
)

/** Calibrated optical typography tokens for biometric focal values and chart callouts. */
object KairoMetrics {
    val metricHero = style(32, FontWeight.Bold, 36, tnum = true)
    val metricCard = style(26, FontWeight.Bold, 30, tnum = true)
    val metricCompact = style(20, FontWeight.SemiBold, 24, tnum = true)
    val metricUnit = style(14, FontWeight.Medium, 18)
}

val SanoShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun SanoTheme(mode: ThemeMode = ThemeMode.SYSTEM, simple: Boolean = false, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = if (dark) DarkColors else LightColors
    val extras = if (dark) DarkExtras else LightExtras
    CompositionLocalProvider(LocalSanoExtras provides extras, LocalSimpleMode provides simple) {
        MaterialTheme(colorScheme = colors, typography = if (simple) SimpleTypography else SanoTypography, shapes = SanoShapes) {
            CompositionLocalProvider(LocalContentColor provides colors.onBackground, content = content)
        }
    }
}

/** True in Simple mode: larger text and controls, and no decorative motion. */
val LocalSimpleMode = staticCompositionLocalOf { false }

/** Block colours are mid-tones; this gives the shade of the same hue that stays readable as text or an icon on the current theme. */
@Composable
fun Color.legible(): Color = Hue.of(this)?.colors?.ink ?: this

object Sano {
    val extras: SanoExtras @Composable get() = LocalSanoExtras.current
}
