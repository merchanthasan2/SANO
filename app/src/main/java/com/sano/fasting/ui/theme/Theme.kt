package com.sano.fasting.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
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
    // Deep Obsidian / Forest Slate for chronograph focal surfaces
    val Forest = Color(0xFF14211E)
    val ForestDeep = Color(0xFF0E1715)
    val ForestTile = Color(0xFF1B2B27)

    // Calibrated clinical palette
    val Mint = Color(0xFF5AD0AE)
    val MintSoft = Color(0xFFA2D7C6)
    val Teal = Color(0xFF0F6B57)
    val Lime = Color(0xFF83C58D)
    val Amber = Color(0xFFC87D1E)
    val Coral = Color(0xFFC94E3E)
    val Sky = Color(0xFF2B77B5)
    val Lilac = Color(0xFF6B5BB2)
    val Rose = Color(0xFFC2436B)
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
    val cycle: Color,
    val isDark: Boolean,
    val morningAmber: Color = Color(0xFFE09F4B),
    val afternoonMint: Color = Color(0xFF47B396),
    val eveningIndigo: Color = Color(0xFF6B5BB2),
    val nightSlate: Color = Color(0xFF5C7FA8),
    val cardGlass: Color = Color(0xCC141B19),
    val cardRimTop: Color = Color(0x33FFFFFF),
    val cardRimBottom: Color = Color(0x14FFFFFF),
    val auraPrimary: Color = Color(0x285AD0AE),
    val auraAccent: Color = Color(0x1EE09F4B),
)

val LocalSanoExtras = staticCompositionLocalOf {
    SanoExtras(
        fastColors = listOf(Brand.Teal, Brand.Mint),
        eatColors = listOf(Brand.Amber, Brand.Coral),
        hero = Brush.verticalGradient(listOf(Brand.ForestTile, Brand.ForestDeep)),
        heroContent = Color.White,
        heroMuted = Brand.MintSoft,
        heroTile = Color(0x16FFFFFF),
        water = Brand.Sky,
        success = Brand.Mint,
        warning = Brand.Amber,
        cycle = Brand.Rose,
        isDark = true,
    )
}

private val DarkColors = darkColorScheme(
    primary = Color(0xFF5AD0AE),
    onPrimary = Color(0xFF052A20),
    primaryContainer = Color(0xFF16352D),
    onPrimaryContainer = Color(0xFFB7F0DF),
    secondary = Color(0xFF9AC9BA),
    onSecondary = Color(0xFF0E2C23),
    secondaryContainer = Color(0xFF1E322C),
    onSecondaryContainer = Color(0xFFCBE8DF),
    tertiary = Color(0xFFE09F4B),
    onTertiary = Color(0xFF3A2300),
    tertiaryContainer = Color(0xFF4B3212),
    onTertiaryContainer = Color(0xFFFFDDB5),
    background = Color(0xFF0B0F0E),
    onBackground = Color(0xFFEDF2F0),
    surface = Color(0xFF0B0F0E),
    onSurface = Color(0xFFEDF2F0),
    surfaceVariant = Color(0xFF1B2321),
    onSurfaceVariant = Color(0xFF9CA9A4),
    surfaceContainerLowest = Color(0xFF070A09),
    surfaceContainerLow = Color(0xFF101514),
    surfaceContainer = Color(0xFF141B19),
    surfaceContainerHigh = Color(0xFF1B2421),
    surfaceContainerHighest = Color(0xFF232E2A),
    outline = Color(0xFF3B4A45),
    outlineVariant = Color(0xFF242F2C),
    error = Color(0xFFFF867C),
    onError = Color(0xFF590A05),
    inverseSurface = Color(0xFFEDF2F0),
    inverseOnSurface = Color(0xFF121A18),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0F6B57),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F1EC),
    onPrimaryContainer = Color(0xFF09392E),
    secondary = Color(0xFF3F655A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6EFEA),
    onSecondaryContainer = Color(0xFF123027),
    tertiary = Color(0xFFB56919),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFEBD6),
    onTertiaryContainer = Color(0xFF412300),
    background = Color(0xFFF5F7F6),
    onBackground = Color(0xFF111916),
    surface = Color(0xFFF5F7F6),
    onSurface = Color(0xFF111916),
    surfaceVariant = Color(0xFFE6ECE9),
    onSurfaceVariant = Color(0xFF556560),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAFBFA),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFEEF2F0),
    surfaceContainerHighest = Color(0xFFE3E9E6),
    outline = Color(0xFF9EACA6),
    outlineVariant = Color(0xFFE1E7E4),
    error = Color(0xFFC23535),
    onError = Color.White,
)

val Outfit = FontFamily(
    Font(R.font.outfit_400, FontWeight.Normal),
    Font(R.font.outfit_500, FontWeight.Medium),
    Font(R.font.outfit_600, FontWeight.SemiBold),
    Font(R.font.outfit_700, FontWeight.Bold),
    Font(R.font.outfit_800, FontWeight.ExtraBold),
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
    displayLarge = style(48, FontWeight.Bold, 54, -1.0, tnum = true),
    displayMedium = style(40, FontWeight.Bold, 46, -0.5, tnum = true),
    displaySmall = style(32, FontWeight.SemiBold, 38, -0.25, tnum = true),
    headlineLarge = style(28, FontWeight.SemiBold, 34, -0.2, tnum = true),
    headlineMedium = style(25, FontWeight.SemiBold, 31, -0.15, tnum = true),
    headlineSmall = style(21, FontWeight.SemiBold, 27, tnum = true),
    titleLarge = style(18, FontWeight.SemiBold, 24, tnum = true),
    titleMedium = style(16, FontWeight.SemiBold, 22, 0.05, tnum = true),
    titleSmall = style(14, FontWeight.SemiBold, 20, 0.05, tnum = true),
    bodyLarge = style(15, FontWeight.Normal, 22, 0.1),
    bodyMedium = style(14, FontWeight.Normal, 20, 0.15),
    bodySmall = style(12, FontWeight.Normal, 16, 0.2),
    labelLarge = style(14, FontWeight.SemiBold, 18, 0.1, tnum = true),
    labelMedium = style(12, FontWeight.Medium, 16, 0.3, tnum = true),
    labelSmall = style(11, FontWeight.Medium, 14, 0.5, tnum = true),
)

/** Calibrated optical typography tokens for biometric focal values and chart callouts. */
object KairoMetrics {
    val metricHero = style(32, FontWeight.Bold, 36, -0.6, tnum = true)
    val metricCard = style(26, FontWeight.Bold, 30, -0.4, tnum = true)
    val metricCompact = style(20, FontWeight.SemiBold, 24, -0.2, tnum = true)
    val metricUnit = style(12, FontWeight.Medium, 16, 0.2)
}

val SanoShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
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
        fastColors = if (dark) listOf(Color(0xFF47B396), Brand.Mint) else listOf(Brand.Teal, Color(0xFF1E8F75)),
        eatColors = listOf(Brand.Amber, Brand.Coral),
        hero = Brush.verticalGradient(listOf(Brand.ForestTile, Brand.ForestDeep)),
        heroContent = Color.White,
        heroMuted = Brand.MintSoft,
        heroTile = Color(0x16FFFFFF),
        water = if (dark) Color(0xFF5CA8E6) else Brand.Sky,
        success = if (dark) Brand.Mint else Brand.Teal,
        warning = if (dark) Color(0xFFE59B3E) else Brand.Amber,
        cycle = if (dark) Color(0xFFE06E90) else Brand.Rose,
        isDark = dark,
        morningAmber = if (dark) Color(0xFFE59B3E) else Brand.Amber,
        afternoonMint = if (dark) Brand.Mint else Brand.Teal,
        eveningIndigo = if (dark) Color(0xFF9387E0) else Brand.Lilac,
        nightSlate = if (dark) Color(0xFF7CA4CE) else Color(0xFF47698E),
        cardGlass = if (dark) Color(0xD8141B19) else Color(0xF2FFFFFF),
        cardRimTop = if (dark) Color(0x2EFFFFFF) else Color(0xFFFFFFFF),
        cardRimBottom = if (dark) Color(0x10FFFFFF) else Color(0xFFD5DFDB),
        auraPrimary = if (dark) Color(0x2E5AD0AE) else Color(0x180F6B57),
        auraAccent = if (dark) Color(0x1EE09F4B) else Color(0x14C87D1E),
    )
    CompositionLocalProvider(LocalSanoExtras provides extras) {
        MaterialTheme(colorScheme = colors, typography = SanoTypography, shapes = SanoShapes) {
            CompositionLocalProvider(LocalContentColor provides colors.onBackground, content = content)
        }
    }
}

object Sano {
    val extras: SanoExtras @Composable get() = LocalSanoExtras.current
}
