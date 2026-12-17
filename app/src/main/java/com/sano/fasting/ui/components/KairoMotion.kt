package com.sano.fasting.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sano.fasting.ui.theme.Brand
import com.sano.fasting.ui.theme.Sano
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val TWO_PI = (2.0 * PI).toFloat()

/** Continuous smooth infinite phase [0f..1f] running on Choreographer vsync (>= 24fps silky motion). */
@Composable
fun rememberKairoPhase(periodMs: Int = 8000, label: String = "kairoPhase"): State<Float> {
    val transition = rememberInfiniteTransition(label = label)
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = periodMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = label,
    )
}

/** Smooth breathing scale / glow oscillation running seamlessly in Reverse mode. */
@Composable
fun rememberKairoPulse(
    periodMs: Int = 2600,
    min: Float = 0.94f,
    max: Float = 1.06f,
    label: String = "kairoPulse",
): State<Float> {
    val transition = rememberInfiniteTransition(label = label)
    return transition.animateFloat(
        initialValue = min,
        targetValue = max,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = periodMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = label,
    )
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

/** Elevated frosted-glass surface with top specular hairline rim and subtle depth glow. */
fun Modifier.kairoMaterialSurface(
    shape: Shape = RoundedCornerShape(20.dp),
    accent: Color? = null,
    elevated: Boolean = true,
): Modifier = composed {
    val extras = Sano.extras
    val baseFill = if (accent != null) {
        if (extras.isDark) Color(0xFF141B19).copy(alpha = 0.92f)
        else Color.White.copy(alpha = 0.96f)
    } else if (elevated) {
        extras.cardGlass
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val rimBrush = Brush.verticalGradient(
        listOf(
            if (accent != null) accent.copy(alpha = if (extras.isDark) 0.42f else 0.30f) else extras.cardRimTop,
            extras.cardRimBottom,
        ),
    )
    val bgBrush = if (accent != null) {
        Brush.verticalGradient(
            listOf(
                accent.copy(alpha = if (extras.isDark) 0.11f else 0.07f),
                baseFill,
            ),
        )
    } else {
        Brush.verticalGradient(listOf(baseFill, baseFill))
    }
    this
        .clip(shape)
        .background(bgBrush, shape)
        .border(0.9.dp, rimBrush, shape)
}

/** Diagonal animated specular light glint sweeping smoothly across hero buttons & badges. */
fun Modifier.kairoSpecularSweep(
    enabled: Boolean = true,
    periodMs: Int = 4600,
    sheenColor: Color = Color.White,
): Modifier = composed {
    if (!enabled) return@composed this
    val phase by rememberKairoPhase(periodMs = periodMs, label = "specularSweep")
    this.drawWithContent {
        drawContent()
        // Sweep happens actively in the first 35% of each period, leaving calm pause between glints
        val window = (phase / 0.35f).coerceIn(0f, 1.2f)
        if (phase < 0.35f && size.width > 0f && size.height > 0f) {
            val sweepX = -size.width * 0.45f + window * (size.width * 1.9f)
            val width = size.width * 0.42f
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        sheenColor.copy(alpha = 0.18f),
                        Color.Transparent,
                    ),
                    start = Offset(sweepX - width, 0f),
                    end = Offset(sweepX + width, size.height),
                ),
            )
        }
    }
}

/** Living multi-layer radial aura backdrop with slow bioluminescent drifting motes. */
@Composable
fun KairoAtmosphereBackdrop(
    modifier: Modifier = Modifier,
    accentPrimary: Color = Sano.extras.auraPrimary,
    accentSecondary: Color = Sano.extras.auraAccent,
    showParticles: Boolean = true,
    intensity: Float = 1f,
) {
    val phase1 by rememberKairoPhase(periodMs = 14000, label = "atmo1")
    val phase2 by rememberKairoPhase(periodMs = 19000, label = "atmo2")
    val particles = remember {
        List(16) { i ->
            ParticleSeed(
                xFrac = ((i * 73 + 19) % 100) / 100f,
                yOffset = ((i * 41 + 11) % 100) / 100f,
                speed = 0.6f + (i % 4) * 0.22f,
                radiusDp = 1.6f + (i % 3) * 0.9f,
                drift = ((i % 5) - 2) * 0.04f,
                alpha = 0.18f + (i % 4) * 0.09f,
            )
        }
    }
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val a1 = phase1 * TWO_PI
        val a2 = phase2 * TWO_PI

        val c1 = Offset(
            x = w * (0.28f + 0.16f * cos(a1)),
            y = h * (0.18f + 0.09f * sin(a1)),
        )
        val c2 = Offset(
            x = w * (0.76f + 0.14f * sin(a2)),
            y = h * (0.42f + 0.12f * cos(a2)),
        )
        val c3 = Offset(
            x = w * (0.45f + 0.12f * cos(a2 + 1.4f)),
            y = h * (0.82f + 0.08f * sin(a1 + 0.9f)),
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accentPrimary.copy(alpha = (accentPrimary.alpha * intensity).coerceIn(0f, 0.55f)), Color.Transparent),
                center = c1,
                radius = w * 0.85f,
            ),
            radius = w * 0.85f,
            center = c1,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accentSecondary.copy(alpha = (accentSecondary.alpha * intensity).coerceIn(0f, 0.45f)), Color.Transparent),
                center = c2,
                radius = w * 0.72f,
            ),
            radius = w * 0.72f,
            center = c2,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accentPrimary.copy(alpha = (accentPrimary.alpha * 0.55f * intensity).coerceIn(0f, 0.35f)), Color.Transparent),
                center = c3,
                radius = w * 0.68f,
            ),
            radius = w * 0.68f,
            center = c3,
        )

        if (showParticles) {
            particles.forEachIndexed { idx, p ->
                val yFrac = ((p.yOffset - phase1 * p.speed + 2f) % 1f)
                val xWobble = sin(a2 + idx) * p.drift
                val cx = ((p.xFrac + xWobble).coerceIn(0.03f, 0.97f)) * w
                val cy = yFrac * h
                val twinkle = 0.55f + 0.45f * sin(a1 * 2f + idx)
                drawCircle(
                    color = accentPrimary.copy(alpha = (p.alpha * twinkle * intensity).coerceIn(0.04f, 0.45f)),
                    radius = p.radiusDp.dp.toPx(),
                    center = Offset(cx, cy),
                )
            }
        }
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

/** Kinetic radial celebration particle burst triggered whenever [trigger] flips to true or increments. */
@Composable
fun KairoCelebrationBurst(
    trigger: Any?,
    modifier: Modifier = Modifier,
    accent: Color = Brand.Mint,
    secondary: Color = Brand.Amber,
) {
    val progress = remember { Animatable(0f) }
    var active by remember { mutableStateOf(false) }

    LaunchedEffect(trigger) {
        if (trigger == null || trigger == false || trigger == 0) return@LaunchedEffect
        active = true
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = 850, easing = FastOutSlowInEasing))
        active = false
    }

    if (!active) return
    val p = progress.value
    Canvas(modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxR = size.minDimension * 0.65f
        val alpha = (1f - p).coerceIn(0f, 1f)

        // Expanding shockwave halo ring
        drawCircle(
            color = accent.copy(alpha = alpha * 0.45f),
            radius = maxR * (0.2f + p * 0.85f),
            center = Offset(cx, cy),
            style = Stroke(width = (3.dp.toPx() * (1f - p * 0.7f))),
        )

        val spokes = 12
        for (i in 0 until spokes) {
            val angle = (i * (360f / spokes)) * (PI.toFloat() / 180f) + p * 0.35f
            val dist = maxR * (0.18f + p * (0.65f + (i % 3) * 0.16f))
            val px = cx + cos(angle) * dist
            val py = cy + sin(angle) * dist
            val c = if (i % 2 == 0) accent else secondary
            val r = (3.8.dp.toPx() - p * 1.8.dp.toPx()).coerceAtLeast(1f)
            if (i % 3 == 0) {
                rotate(degrees = p * 180f + i * 30f, pivot = Offset(px, py)) {
                    drawRect(
                        color = c.copy(alpha = alpha),
                        topLeft = Offset(px - r, py - r),
                        size = Size(r * 2f, r * 2f),
                    )
                }
            } else {
                drawCircle(color = c.copy(alpha = alpha), radius = r, center = Offset(px, py))
            }
        }
    }
}

/**
 * Dual-harmonic sloshing liquid water meter with meniscus sheen and rising micro-bubbles.
 */
@Composable
fun KairoWaterWave(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    showBubbles: Boolean = true,
) {
    val level by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
        label = "waterLevel",
    )
    val wavePhase by rememberKairoPhase(periodMs = 3400, label = "waterWave")
    val bubblePhase by rememberKairoPhase(periodMs = 4800, label = "waterBubble")
    val wavePath = remember { Path() }
    val clipRectPath = remember { Path() }

    Canvas(modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val r = cornerRadius.toPx()

        clipRectPath.reset()
        clipRectPath.addRoundRect(
            androidx.compose.ui.geometry.RoundRect(0f, 0f, w, h, CornerRadius(r, r)),
        )

        clipPath(clipRectPath) {
            drawRect(color.copy(alpha = 0.08f))
            if (level > 0.01f) {
                val waterY = h * (1f - level)
                val amp = if (level in 0.04f..0.96f) (h * 0.048f).coerceIn(3f, 11f) else 1.5f
                val step = (w / 18f).coerceAtLeast(4f)

                // Back secondary wave
                wavePath.reset()
                wavePath.moveTo(0f, h)
                var x = 0f
                while (x <= w + step) {
                    val theta = (x / w) * TWO_PI * 1.15f - wavePhase * TWO_PI
                    val y = waterY + sin(theta + 1.2f) * (amp * 0.85f)
                    wavePath.lineTo(x, y)
                    x += step
                }
                wavePath.lineTo(w, h)
                wavePath.close()
                drawPath(wavePath, color = color.copy(alpha = 0.34f))

                // Front luminous wave
                wavePath.reset()
                wavePath.moveTo(0f, h)
                x = 0f
                while (x <= w + step) {
                    val theta = (x / w) * TWO_PI * 1.3f + wavePhase * TWO_PI
                    val y = waterY + sin(theta) * amp
                    wavePath.lineTo(x, y)
                    x += step
                }
                wavePath.lineTo(w, h)
                wavePath.close()
                drawPath(
                    wavePath,
                    brush = Brush.verticalGradient(
                        listOf(color.copy(alpha = 0.78f), color.copy(alpha = 0.50f)),
                        startY = waterY - amp,
                        endY = h,
                    ),
                )

                // Rising micro-bubbles inside the filled water column
                if (showBubbles && level > 0.16f) {
                    for (i in 0 until 5) {
                        val bFrac = ((bubblePhase + i * 0.21f) % 1f)
                        val bx = w * (0.18f + i * 0.16f) + sin(bFrac * TWO_PI + i) * 4.dp.toPx()
                        val by = h - bFrac * (h - waterY - amp)
                        if (by > waterY + amp) {
                            drawCircle(
                                color = Color.White.copy(alpha = (1f - bFrac) * 0.45f),
                                radius = (1.6f + (i % 2) * 0.9f).dp.toPx(),
                                center = Offset(bx, by),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Multi-layer kinetic fasting Chronograph ring:
 * - 60 precision micro-ticks around perimeter
 * - Breathing glow halo when fast is active
 * - Gradient progress arc with luminous comet tip & orbiting spore particle
 * - Glowing metabolic stage beads along circumference
 */
@Composable
fun KairoChronographOrb(
    progress: Float,
    active: Boolean,
    reached: Boolean,
    colors: List<Color>,
    stageFractions: List<Float> = emptyList(),
    modifier: Modifier = Modifier,
    stroke: Dp = 20.dp,
    trackColor: Color = Color(0x22FFFFFF),
    tickColor: Color = Color.White.copy(alpha = 0.16f),
) {
    val animProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "chronoProgress",
    )
    val pulse by rememberKairoPulse(periodMs = 2800, min = 0.94f, max = 1.06f, label = "chronoPulse")
    val orbitPhase by rememberKairoPhase(periodMs = 9500, label = "chronoOrbit")
    val effectiveColors = colors.ifEmpty { listOf(Brand.Teal, Brand.Mint) }
    val glowColor = if (reached) Brand.Amber else effectiveColors.last()

    Canvas(modifier) {
        val strokePx = stroke.toPx()
        val inset = strokePx / 2f + 10.dp.toPx()
        val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
        if (arcSize.width <= 0f || arcSize.height <= 0f) return@Canvas
        val topLeft = Offset(inset, inset)
        val cx = size.width / 2f
        val cy = size.height / 2f
        val radius = arcSize.width / 2f

        // 1. Living breathing aura behind ring when active
        if (active) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glowColor.copy(alpha = 0.18f * pulse),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = (size.minDimension / 2f) * pulse,
                ),
                radius = (size.minDimension / 2f) * pulse,
                center = Offset(cx, cy),
            )
        }

        // 2. Clockwork outer perimeter ticks (60 crisp precision marks)
        val outerR = radius + strokePx * 0.72f
        for (i in 0 until 60) {
            val angleRad = (-90.0 + i * 6.0) * (PI / 180.0)
            val isMajor = i % 5 == 0
            val len = if (isMajor) 5.dp.toPx() else 2.5.dp.toPx()
            val start = Offset(cx + cos(angleRad).toFloat() * outerR, cy + sin(angleRad).toFloat() * outerR)
            val end = Offset(cx + cos(angleRad).toFloat() * (outerR - len), cy + sin(angleRad).toFloat() * (outerR - len))
            drawLine(
                color = if (isMajor) tickColor.copy(alpha = tickColor.alpha * 1.7f) else tickColor,
                start = start,
                end = end,
                strokeWidth = if (isMajor) 1.5.dp.toPx() else 0.9.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        // 3. Base track
        drawArc(
            color = trackColor,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(strokePx, cap = StrokeCap.Round),
        )

        // 4. Stage milestone beads along ring
        stageFractions.forEach { frac ->
            val deg = -90.0 + frac.coerceIn(0f, 1f) * 360.0
            val rad = deg * (PI / 180.0)
            val bx = cx + cos(rad).toFloat() * radius
            val by = cy + sin(rad).toFloat() * radius
            val passed = animProgress >= frac
            drawCircle(
                color = if (passed) Color.White.copy(alpha = 0.9f) else tickColor,
                radius = if (passed) 3.dp.toPx() else 2.dp.toPx(),
                center = Offset(bx, by),
            )
        }

        // 5. Gradient arc + halo bloom + luminous comet tip
        if (animProgress > 0.005f) {
            val sweep = animProgress * 360f
            val sweepBrush = Brush.sweepGradient(
                colorStops = effectiveColors.mapIndexed { idx, color ->
                    val stop = if (effectiveColors.size == 1) 1f else idx.toFloat() / (effectiveColors.size - 1)
                    stop to color
                }.toTypedArray(),
                center = Offset(cx, cy),
            )

            // Soft bloom halo stroke under main arc
            if (active) {
                drawArc(
                    color = glowColor.copy(alpha = 0.25f * pulse),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(strokePx * 1.45f, cap = StrokeCap.Round),
                )
            }

            rotate(degrees = -90f, pivot = Offset(cx, cy)) {
                drawArc(
                    brush = sweepBrush,
                    startAngle = 0f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(strokePx, cap = StrokeCap.Round),
                )
            }

            // Luminous comet head at exact arc endpoint
            val tipRad = (-90.0 + sweep) * (PI / 180.0)
            val tipX = cx + cos(tipRad).toFloat() * radius
            val tipY = cy + sin(tipRad).toFloat() * radius
            if (active) {
                drawCircle(
                    color = glowColor.copy(alpha = 0.35f * pulse),
                    radius = strokePx * 0.65f,
                    center = Offset(tipX, tipY),
                )
            }
            drawCircle(
                color = Color.White,
                radius = strokePx * 0.24f,
                center = Offset(tipX, tipY),
            )
        }

        // 6. Subtle orbiting energy spore on outer circumference while active
        if (active) {
            val orbitR = radius + strokePx * 0.85f
            val sporeRad = (orbitPhase * 360.0 - 90.0) * (PI / 180.0)
            val sx = cx + cos(sporeRad).toFloat() * orbitR
            val sy = cy + sin(sporeRad).toFloat() * orbitR
            drawCircle(
                color = glowColor.copy(alpha = 0.32f),
                radius = 5.dp.toPx(),
                center = Offset(sx, sy),
            )
            drawCircle(
                color = glowColor,
                radius = 2.2.dp.toPx(),
                center = Offset(sx, sy),
            )
        }
    }
}

/** Animated glowing conduit showing active on-device health sync flow. */
@Composable
fun KairoSyncConduit(
    syncing: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val phase by rememberKairoPhase(periodMs = if (syncing) 950 else 3200, label = "syncConduit")
    Canvas(modifier) {
        val w = size.width
        val cy = size.height / 2f
        if (w <= 0f) return@Canvas
        drawLine(
            color = accent.copy(alpha = 0.22f),
            start = Offset(0f, cy),
            end = Offset(w, cy),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )
        val count = if (syncing) 3 else 1
        for (i in 0 until count) {
            val frac = ((phase + i * (1f / count)) % 1f)
            val px = frac * w
            drawCircle(
                color = accent.copy(alpha = if (syncing) 0.4f else 0.25f),
                radius = if (syncing) 6.dp.toPx() else 4.dp.toPx(),
                center = Offset(px, cy),
            )
            drawCircle(
                color = accent,
                radius = if (syncing) 3.dp.toPx() else 2.2.dp.toPx(),
                center = Offset(px, cy),
            )
        }
    }
}
