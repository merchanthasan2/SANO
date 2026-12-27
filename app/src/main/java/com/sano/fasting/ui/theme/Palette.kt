package com.sano.fasting.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** [fill] is a block of colour, [onFill] what sits on it, and [ink] text or an icon on the normal background. All pairs are at least 4.5:1. */
@Immutable
data class HueColors(val fill: Color, val onFill: Color, val ink: Color)

/** Every subject owns one colour, so colour always means something. */
enum class Hue(val light: HueColors, val dark: HueColors) {
    MEDICINES(hue(0xFFFFBE3D, 0xFF3A2500, 0xFF805000), hue(0xFFFFC247, 0xFF33200A, 0xFFFFE9BD)),
    HEART(hue(0xFFF47C66, 0xFF43100A, 0xFFAD3520), hue(0xFFE8644C, 0xFF2B0502, 0xFFFFC6BA)),
    SUGAR(hue(0xFFF09ABB, 0xFF4A0E2B, 0xFFA32C62), hue(0xFFD96C97, 0xFF2E0518, 0xFFFFCADD)),
    WOMEN(hue(0xFFB79BEA, 0xFF2B1552, 0xFF6440A8), hue(0xFF9A78DC, 0xFF160634, 0xFFDFD0FF)),
    MEN(hue(0xFFB9BF52, 0xFF2A2D05, 0xFF5E640E), hue(0xFF9BA238, 0xFF1B1D02, 0xFFE3E8A0)),
    SENIOR(hue(0xFF4FB8AC, 0xFF04312D, 0xFF0B6B62), hue(0xFF2F9E92, 0xFF011F1C, 0xFFA5EADF)),
    BODY(hue(0xFFD7B48C, 0xFF3B260E, 0xFF7C5427), hue(0xFFB58A5C, 0xFF241405, 0xFFF2DDC4)),
    FOOD(hue(0xFFFF9A52, 0xFF431D00, 0xFF9B4506), hue(0xFFE77C30, 0xFF2A1000, 0xFFFFD0A8)),
    WATER(hue(0xFF6BC0EE, 0xFF06304A, 0xFF0E6390), hue(0xFF3D9BD0, 0xFF021D30, 0xFFB5E2FB)),
    STEPS(hue(0xFF82C96E, 0xFF12340A, 0xFF316C1E), hue(0xFF5CA948, 0xFF082003, 0xFFC3EDB5)),
    FASTING(hue(0xFF91A6F2, 0xFF13225C, 0xFF3B51AE), hue(0xFF6C84DE, 0xFF070F35, 0xFFCCD6FF)),
    LABS(hue(0xFFA9BDC9, 0xFF1C303B, 0xFF456272), hue(0xFF8097A5, 0xFF0C1A22, 0xFFD3E0E7)),
    EMERGENCY(hue(0xFFCF2B36, 0xFFFFFFFF, 0xFF9E1822), hue(0xFFD93A44, 0xFFFFFFFF, 0xFFFFB4AC));

    val colors: HueColors @Composable get() = if (Sano.extras.isDark) dark else light

    /** The colour used to name this hue where only a [Color] can be passed; [legible] turns it back into readable ink. */
    val tint: Color get() = light.fill

    companion object {
        fun of(c: Color): Hue? = entries.firstOrNull { it.light.fill == c || it.dark.fill == c }
    }
}

private fun hue(fill: Long, onFill: Long, ink: Long) = HueColors(Color(fill), Color(onFill), Color(ink))

/** Names used by older screens, each tied to the hue of its subject. */
object Brand {
    val Mint = Hue.SENIOR.tint
    val MintSoft = Hue.LABS.tint
    val Teal = Hue.SENIOR.tint
    val Lime = Hue.STEPS.tint
    val Amber = Hue.MEDICINES.tint
    val Coral = Hue.HEART.tint
    val Sky = Hue.WATER.tint
    val Lilac = Hue.WOMEN.tint
    val Rose = Hue.SUGAR.tint
}

/** Colours of the scenes. They stay the same in light and dark. */
object Scene {
    val Ink = Color(0xFF1F3550)
    val DarkSill = Color(0xFF171120)
    val colors = mapOf(
        "dawn" to Color(0xFFBFE3E8), "day" to Color(0xFF8FD0F0), "dusk" to Color(0xFFF79C80), "night" to Color(0xFF2C3E70),
        "sill" to Color(0xFF2B4F70), "sillNight" to Color(0xFF6F7FC0), "ink" to Ink, "paper" to Color.White, "glow" to Color(0xFFFFE08A),
        "hill" to Color(0xFFC9627A), "silver" to Color(0xFFE9EDF1), "skinA" to Color(0xFFC68B62), "skinB" to Color(0xFF9A6242),
    )
}
