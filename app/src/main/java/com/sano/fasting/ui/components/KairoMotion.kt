package com.sano.fasting.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import com.sano.fasting.ui.theme.LocalSimpleMode
import kotlin.math.PI
import kotlin.math.floor

private const val TWO_PI = (2.0 * PI).toFloat()

/** Quantizes a normalized [0f..1f] phase to [targetFps] discrete steps per period (minimum 12 steps). */
internal fun quantizePhase(phase: Float, periodMs: Int, targetFps: Int = 24): Float {
    val clamped = phase.coerceIn(0f, 1f)
    val steps = ((periodMs / 1000f) * targetFps).toInt().coerceAtLeast(12)
    return floor(clamped * steps) / steps
}

/** Quantizes [value] within [min]..[max] at [targetFps] discrete steps per period. */
internal fun quantizeRange(value: Float, min: Float, max: Float, periodMs: Int, targetFps: Int = 24): Float {
    val span = (max - min).coerceAtLeast(0.0001f)
    val normalized = (value - min) / span
    return min + (max - min) * quantizePhase(normalized, periodMs, targetFps)
}

/** Continuous smooth infinite phase [0f..1f] quantized to 24fps to avoid excessive draw invalidations. */
@Composable
fun rememberKairoPhase(periodMs: Int = 8000, label: String = "kairoPhase"): State<Float> {
    val transition = rememberInfiniteTransition(label = label)
    val raw = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = periodMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = label,
    )
    return remember(periodMs, raw) {
        derivedStateOf { quantizePhase(raw.value, periodMs) }
    }
}

/** Smooth breathing scale / glow oscillation quantized to 24fps in Reverse mode. */
@Composable
fun rememberKairoPulse(
    periodMs: Int = 2600,
    min: Float = 0.94f,
    max: Float = 1.06f,
    label: String = "kairoPulse",
): State<Float> {
    if (LocalSimpleMode.current) return remember { androidx.compose.runtime.mutableFloatStateOf(1f) }
    val transition = rememberInfiniteTransition(label = label)
    val raw = transition.animateFloat(
        initialValue = min,
        targetValue = max,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = periodMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = label,
    )
    return remember(periodMs, min, max, raw) {
        derivedStateOf { quantizeRange(raw.value, min, max, periodMs) }
    }
}

/** Tactile spring press scale + micro elevation feel for buttons, pills and cards. */
fun Modifier.sanoPress(pressed: Boolean, scaleDown: Float = 0.965f): Modifier = composed {
    val scale by animateFloatAsState(
        targetValue = if (pressed) scaleDown else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "sanoPressScale",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** Staggered entrance animation (vertical slide + scale + alpha) when items appear in view. */
fun Modifier.kairoEntrance(index: Int = 0, stepMs: Int = 36): Modifier = composed {
    if (LocalSimpleMode.current) return@composed this
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val delay = (index.coerceIn(0, 9)) * stepMs
    val progress by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(durationMillis = 360, delayMillis = delay, easing = FastOutSlowInEasing),
        label = "kairoEntrance",
    )
    this.graphicsLayer {
        alpha = progress
        translationY = (1f - progress) * 26f
        val sc = 0.965f + progress * 0.035f
        scaleX = sc
        scaleY = sc
    }
}

private data class ParticleSeed(
    val xFrac: Float,
    val yOffset: Float,
    val speed: Float,
    val radiusDp: Float,
    val drift: Float,
    val alpha: Float,
)

/** Smooth vertical rolling text counter when metric digits or status labels update. */
@Composable
fun KairoRollingText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
) {
    AnimatedContent(
        targetState = text,
        modifier = modifier,
        transitionSpec = {
            (slideInVertically(tween(240, easing = FastOutSlowInEasing)) { h -> h / 3 } + fadeIn(tween(200)))
                .togetherWith(
                    slideOutVertically(tween(200)) { h -> -h / 3 } + fadeOut(tween(150)),
                )
                .using(SizeTransform(clip = false))
        },
        label = "kairoRollingText",
    ) { target ->
        Text(text = target, style = style, color = color, fontWeight = fontWeight, maxLines = 1)
    }
}

/** A glass-sided level: flat colour that rises with [progress]. */
@Composable
fun WaterLevel(progress: Float, color: Color, modifier: Modifier = Modifier) {
    val level by animateFloatAsState(progress.coerceIn(0f, 1f), tween(400), label = "water")
    val empty = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier) {
        drawRect(empty)
        val top = size.height * (1f - level)
        drawRect(color, Offset(0f, top), Size(size.width, size.height - top))
    }
}
