package com.sano.fasting.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sano.fasting.R
import com.sano.fasting.data.ThemeMode

object Brand {
    val Forest = Color(0xFF1E4038)
    val ForestDeep = Color(0xFF0F241F)
    val ForestTile = Color(0xFF2A5547)
    val Mint = Color(0xFF7CE8BE)
    val MintSoft = Color(0xFFA6D9C5)
    val Teal = Color(0xFF2BC59B)
    val Lime = Color(0xFFD7F8A6)
    val Amber = Color(0xFFFFB45C)
    val Coral = Color(0xFFFF8A70)
    val Sky = Color(0xFF7CC4FF)
    val Lilac = Color(0xFFB9A7FF)
    val Rose = Color(0xFFFF8FA3)
}

@Immutable
data class SanoExtras(
    val fastColors: List<Color>,
    val eatColors: List<Color>,
    val hero: Brush,
    val heroContent: Color,
    val heroMuted: Color,
    val heroTile: Color,
    val water: Color,
    val success: Color,
    val warning: Color,
    val isDark: Boolean,
)

val LocalSanoExtras = staticCompositionLocalOf {
    SanoExtras(
        listOf(Brand.Teal, Brand.Mint, Brand.Lime), listOf(Brand.Amber, Brand.Coral),
        Brush.linearGradient(listOf(Brand.ForestTile, Brand.Forest, Brand.ForestDeep)), Color.White, Brand.MintSoft,
        Color(0x1FFFFFFF), Brand.Sky, Brand.Mint, Brand.Amber, true,
    )
}

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7CE8BE), onPrimary = Color(0xFF003827),
    primaryContainer = Color(0xFF1E4038), onPrimaryContainer = Color(0xFFB8F5DA),
    secondary = Color(0xFFA6D9C5), onSecondary = Color(0xFF0F3428),
    secondaryContainer = Color(0xFF2A5547), onSecondaryContainer = Color(0xFFCBEFE0),
    tertiary = Color(0xFFFFC27A), onTertiary = Color(0xFF452B00),
    tertiaryContainer = Color(0xFF5C3B10), onTertiaryContainer = Color(0xFFFFDDB3),
    background = Color(0xFF0B1714), onBackground = Color(0xFFE3EEE9),
    surface = Color(0xFF0B1714), onSurface = Color(0xFFE3EEE9),
    surfaceVariant = Color(0xFF1A322C), onSurfaceVariant = Color(0xFFA9BDB5),
    surfaceContainerLowest = Color(0xFF08110F), surfaceContainerLow = Color(0xFF0F1F1B),
    surfaceContainer = Color(0xFF132622), surfaceContainerHigh = Color(0xFF1A302A),
    surfaceContainerHighest = Color(0xFF213A33),
    outline = Color(0xFF3E5750), outlineVariant = Color(0xFF24382F),
    error = Color(0xFFFF8A80), onError = Color(0xFF5C0A05),
    inverseSurface = Color(0xFFE3EEE9), inverseOnSurface = Color(0xFF14201C),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF1E6B55), onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEFE2), onPrimaryContainer = Color(0xFF0C3A2D),
    secondary = Color(0xFF3B6A5C), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD3EBE1), onSecondaryContainer = Color(0xFF0F3428),
    tertiary = Color(0xFFB0611A), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE0C2), onTertiaryContainer = Color(0xFF452B00),
    background = Color(0xFFF4F7F5), onBackground = Color(0xFF14201C),
    surface = Color(0xFFF4F7F5), onSurface = Color(0xFF14201C),
    surfaceVariant = Color(0xFFE1EAE5), onSurfaceVariant = Color(0xFF4F635B),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF9FBFA),
    surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFEDF2EF),
    surfaceContainerHighest = Color(0xFFE3EBE7),
    outline = Color(0xFFA3B5AD), outlineVariant = Color(0xFFDDE6E1),
    error = Color(0xFFC62828), onError = Color.White,
)

val Outfit = FontFamily(
    Font(R.font.outfit_400, FontWeight.Normal),
    Font(R.font.outfit_500, FontWeight.Medium),
    Font(R.font.outfit_600, FontWeight.SemiBold),
    Font(R.font.outfit_700, FontWeight.Bold),
    Font(R.font.outfit_800, FontWeight.ExtraBold),
)

private fun style(size: Int, weight: FontWeight, line: Int, spacing: Double = 0.0) =
    TextStyle(fontFamily = Outfit, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = spacing.sp)

val SanoTypography = Typography(
    displayLarge = style(56, FontWeight.Bold, 60, -1.0),
    displayMedium = style(44, FontWeight.Bold, 50, -0.5),
    displaySmall = style(36, FontWeight.Bold, 42, -0.25),
    headlineLarge = style(32, FontWeight.Bold, 38),
    headlineMedium = style(28, FontWeight.SemiBold, 34),
    headlineSmall = style(24, FontWeight.SemiBold, 30),
    titleLarge = style(21, FontWeight.SemiBold, 28),
    titleMedium = style(17, FontWeight.SemiBold, 24, 0.1),
    titleSmall = style(15, FontWeight.Medium, 20, 0.1),
    bodyLarge = style(16, FontWeight.Normal, 24, 0.2),
    bodyMedium = style(14, FontWeight.Normal, 20, 0.2),
    bodySmall = style(12, FontWeight.Normal, 16, 0.3),
    labelLarge = style(15, FontWeight.SemiBold, 20, 0.2),
    labelMedium = style(13, FontWeight.Medium, 16, 0.4),
    labelSmall = style(11, FontWeight.Medium, 14, 0.6),
)

val SanoShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun SanoTheme(mode: ThemeMode = ThemeMode.SYSTEM, dynamic: Boolean = false, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val colors = when {
        dynamic && Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkColors
        else -> LightColors
    }
    val extras = SanoExtras(
        fastColors = listOf(Brand.Teal, Brand.Mint, Brand.Lime),
        eatColors = listOf(Brand.Amber, Brand.Coral),
        hero = Brush.linearGradient(listOf(Brand.ForestTile, Brand.Forest, Brand.ForestDeep)),
        heroContent = Color.White,
        heroMuted = Brand.MintSoft,
        heroTile = Color(0x1FFFFFFF),
        water = if (dark) Brand.Sky else Color(0xFF2B8BD8),
        success = if (dark) Brand.Mint else Color(0xFF1E8A66),
        warning = if (dark) Brand.Amber else Color(0xFFC9711E),
        isDark = dark,
    )
    CompositionLocalProvider(LocalSanoExtras provides extras) {
        MaterialTheme(colorScheme = colors, typography = SanoTypography, shapes = SanoShapes, content = content)
    }
}

object Sano {
    val extras: SanoExtras @Composable get() = LocalSanoExtras.current
}
