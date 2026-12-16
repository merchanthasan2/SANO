package com.sano.fasting.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import com.sano.fasting.ui.theme.Brand
import kotlin.math.sin
import kotlin.random.Random

private class Piece(val x: Float, val delay: Float, val speed: Float, val drift: Float, val spin: Float, val size: Float, val color: Color, val round: Boolean)

/**
 * A short burst of falling confetti. Changing [key] fires it again. Draws nothing once it has finished,
 * so it can stay in the layout.
 */
@Composable
fun Confetti(key: Any?, modifier: Modifier = Modifier.fillMaxSize(), count: Int = 90) {
    val progress = remember(key) { Animatable(0f) }
    val pieces = remember(key) {
        val colors = listOf(Brand.Mint, Brand.Lime, Brand.Amber, Brand.Coral, Brand.Sky, Brand.Lilac, Brand.Rose, Color.White)
        val r = Random(key.hashCode())
        List(count) {
            Piece(
                x = r.nextFloat(), delay = r.nextFloat() * 0.35f, speed = 0.8f + r.nextFloat() * 0.7f,
                drift = (r.nextFloat() - 0.5f) * 0.25f, spin = (r.nextFloat() - 0.5f) * 900f,
                size = 6f + r.nextFloat() * 8f, color = colors[r.nextInt(colors.size)], round = r.nextBoolean(),
            )
        }
    }
    LaunchedEffect(key) {
        if (key == null) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(2600, easing = LinearEasing))
    }
    if (key == null) return
    Canvas(modifier) {
        val t = progress.value
        if (t <= 0f || t >= 1f) return@Canvas
        pieces.forEach { p ->
            val local = ((t - p.delay) / (1f - p.delay)).coerceIn(0f, 1f)
            if (local <= 0f) return@forEach
            val y = -40f + local * p.speed * (size.height + 80f)
            val x = (p.x + p.drift * local + 0.03f * sin(local * 12f + p.x * 10f)) * size.width
            val alpha = if (local > 0.8f) (1f - local) / 0.2f else 1f
            val s = p.size * density / 2.2f
            rotate(p.spin * local, Offset(x, y)) {
                if (p.round) drawCircle(p.color.copy(alpha = alpha), s / 2, Offset(x, y))
                else drawRect(p.color.copy(alpha = alpha), Offset(x - s / 2, y - s / 4), Size(s, s / 2))
            }
        }
    }
}
