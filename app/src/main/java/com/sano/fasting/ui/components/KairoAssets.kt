package com.sano.fasting.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sano.fasting.ui.theme.Brand
import com.sano.fasting.ui.theme.Sano
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

private const val TWO_PI_F = (2.0 * PI).toFloat()

/**
 * Signature Kairo crest: subtle orbiting meridian ring, botanical emerald eclipse core,
 * and glowing rhythm pulse curve — engineered cleanly in Compose Canvas.
 */
@Composable
fun KairoBrandCrest(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    animated: Boolean = true,
    accent: Color = Brand.Mint,
) {
    val orbit = if (animated) rememberKairoPhase(periodMs = 14000, label = "crestOrbit").value else 0f
    val pulse = if (animated) rememberKairoPulse(periodMs = 3000, min = 0.92f, max = 1.06f, label = "crestPulse").value else 1f
    val leafPath = remember { Path() }
    val pulsePath = remember { Path() }

    Canvas(modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = this.size.minDimension / 2f

        // Ambient emerald bloom
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = 0.24f * pulse), Color.Transparent),
                center = Offset(cx, cy),
                radius = r * 0.98f,
            ),
            radius = r * 0.98f,
            center = Offset(cx, cy),
        )

        // Outer hairline meridian orbit with traveling orbital bead
        rotate(degrees = orbit * 360f, pivot = Offset(cx, cy)) {
            drawCircle(
                brush = Brush.sweepGradient(
                    listOf(
                        accent.copy(alpha = 0.08f),
                        accent.copy(alpha = 0.75f),
                        accent.copy(alpha = 0.14f),
                    ),
                ),
                radius = r * 0.86f,
                center = Offset(cx, cy),
                style = Stroke(width = (r * 0.055f).coerceAtLeast(1.4.dp.toPx())),
            )
            drawCircle(
                color = Color.White,
                radius = (r * 0.075f).coerceAtLeast(2.dp.toPx()),
                center = Offset(cx + r * 0.86f, cy),
            )
        }

        // Inner circular vessel
        drawCircle(
            brush = Brush.verticalGradient(listOf(Brand.ForestTile, Brand.ForestDeep)),
            radius = r * 0.68f,
            center = Offset(cx, cy),
        )
        drawCircle(
            color = accent.copy(alpha = 0.45f),
            radius = r * 0.68f,
            center = Offset(cx, cy),
            style = Stroke(width = 1.dp.toPx()),
        )

        // Stylized botanical crest petal + heartbeat rhythm line inside
        val k = r * 0.38f
        leafPath.reset()
        leafPath.moveTo(cx, cy - k * 0.92f)
        leafPath.cubicTo(cx + k * 0.95f, cy - k * 0.4f, cx + k * 0.85f, cy + k * 0.72f, cx, cy + k * 0.92f)
        leafPath.cubicTo(cx - k * 0.85f, cy + k * 0.72f, cx - k * 0.95f, cy - k * 0.4f, cx, cy - k * 0.92f)
        leafPath.close()
        drawPath(
            path = leafPath,
            brush = Brush.linearGradient(
                listOf(accent.copy(alpha = 0.32f), Brand.Teal.copy(alpha = 0.18f)),
                start = Offset(cx - k, cy - k),
                end = Offset(cx + k, cy + k),
            ),
        )
        drawPath(
            path = leafPath,
            color = accent.copy(alpha = 0.85f),
            style = Stroke(width = (r * 0.055f).coerceAtLeast(1.4.dp.toPx()), join = StrokeJoin.Round),
        )

        // Crisp rhythm waveform crossing petal center
        pulsePath.reset()
        pulsePath.moveTo(cx - k * 0.85f, cy + k * 0.08f)
        pulsePath.lineTo(cx - k * 0.34f, cy + k * 0.08f)
        pulsePath.lineTo(cx - k * 0.12f, cy - k * 0.38f)
        pulsePath.lineTo(cx + k * 0.14f, cy + k * 0.38f)
        pulsePath.lineTo(cx + k * 0.34f, cy - k * 0.04f)
        pulsePath.lineTo(cx + k * 0.85f, cy - k * 0.04f)
        drawPath(
            path = pulsePath,
            color = Color.White,
            style = Stroke(
                width = (r * 0.06f).coerceAtLeast(1.5.dp.toPx()),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

/**
 * Animated Daypart horizon vector badge:
 * 0 = Morning (rising golden sun cresting horizon)
 * 1 = Afternoon (radiant zenith emerald disc)
 * 2 = Evening (twilight indigo setting sun over calm ripple)
 * 3 = Night (crescent moon & twinkling star glints)
 */
@Composable
fun DaypartHorizonBadge(
    partIndex: Int,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    animated: Boolean = true,
) {
    val extras = Sano.extras
    val accent = when (partIndex) {
        0 -> extras.morningAmber
        1 -> extras.afternoonMint
        2 -> extras.eveningIndigo
        else -> extras.nightSlate
    }
    val phase = if (animated) rememberKairoPhase(periodMs = 6000, label = "daypart").value else 0f
    val pulse = if (animated) rememberKairoPulse(periodMs = 2800, min = 0.85f, max = 1.08f, label = "daypartPulse").value else 1f
    val surfaceBg = MaterialTheme.colorScheme.surface

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(11.dp))
            .border(0.9.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(11.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            drawRoundRect(
                color = accent.copy(alpha = if (extras.isDark) 0.16f else 0.12f),
                cornerRadius = CornerRadius(11.dp.toPx(), 11.dp.toPx()),
            )
            val cx = w / 2f
            val cy = h / 2f
            val unit = w * 0.25f

            when (partIndex) {
                0 -> { // Morning: rising sun + shimmering horizon wave
                    val sunY = cy + unit * 0.18f - (pulse - 0.96f) * unit * 0.6f
                    drawCircle(color = accent.copy(alpha = 0.25f), radius = unit * 0.92f, center = Offset(cx, sunY))
                    drawCircle(color = accent, radius = unit * 0.56f, center = Offset(cx, sunY))
                    for (deg in listOf(-45f, 0f, 45f)) {
                        val rad = (-90f + deg) * (PI.toFloat() / 180f)
                        drawLine(
                            color = accent,
                            start = Offset(cx + cos(rad) * unit * 0.78f, sunY + sin(rad) * unit * 0.78f),
                            end = Offset(cx + cos(rad) * unit * 1.12f, sunY + sin(rad) * unit * 1.12f),
                            strokeWidth = 1.6.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                    drawLine(
                        color = accent.copy(alpha = 0.85f),
                        start = Offset(cx - unit * 1.15f, cy + unit * 0.62f),
                        end = Offset(cx + unit * 1.15f, cy + unit * 0.62f),
                        strokeWidth = 1.7.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
                1 -> { // Afternoon: zenith crisp orb with rotating micro crown rays
                    drawCircle(color = accent.copy(alpha = 0.22f * pulse), radius = unit * 1.0f, center = Offset(cx, cy))
                    drawCircle(color = accent, radius = unit * 0.58f, center = Offset(cx, cy))
                    rotate(degrees = phase * 90f, pivot = Offset(cx, cy)) {
                        for (i in 0 until 6) {
                            val rad = (i * 60f) * (PI.toFloat() / 180f)
                            drawLine(
                                color = accent.copy(alpha = 0.9f),
                                start = Offset(cx + cos(rad) * unit * 0.82f, cy + sin(rad) * unit * 0.82f),
                                end = Offset(cx + cos(rad) * unit * 1.12f, cy + sin(rad) * unit * 1.12f),
                                strokeWidth = 1.5.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }
                    }
                }
                2 -> { // Evening: setting sun settling into twilight dual wave lines
                    drawCircle(color = accent.copy(alpha = 0.24f), radius = unit * 0.92f, center = Offset(cx, cy - unit * 0.1f))
                    drawCircle(color = accent, radius = unit * 0.55f, center = Offset(cx, cy - unit * 0.05f))
                    val offset = sin(phase * TWO_PI_F) * 1.dp.toPx()
                    drawLine(
                        color = surfaceBg,
                        start = Offset(cx - unit * 1.25f, cy + unit * 0.24f),
                        end = Offset(cx + unit * 1.25f, cy + unit * 0.24f),
                        strokeWidth = 3.2.dp.toPx(),
                    )
                    drawLine(
                        color = accent,
                        start = Offset(cx - unit * 1.15f + offset, cy + unit * 0.24f),
                        end = Offset(cx + unit * 1.15f + offset, cy + unit * 0.24f),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = accent.copy(alpha = 0.65f),
                        start = Offset(cx - unit * 0.72f - offset, cy + unit * 0.72f),
                        end = Offset(cx + unit * 0.72f - offset, cy + unit * 0.72f),
                        strokeWidth = 1.5.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
                else -> { // Night: clean crescent moon + 2 twinkling stars
                    val bg = if (extras.isDark) Color(0xFF141B19) else Color.White
                    drawCircle(color = accent, radius = unit * 0.85f, center = Offset(cx - unit * 0.1f, cy + unit * 0.05f))
                    drawCircle(color = bg, radius = unit * 0.70f, center = Offset(cx + unit * 0.26f, cy - unit * 0.18f))
                    val sAlpha = 0.45f + 0.5f * sin(phase * TWO_PI_F)
                    drawCircle(color = accent.copy(alpha = sAlpha), radius = 1.7.dp.toPx(), center = Offset(cx + unit * 0.75f, cy - unit * 0.65f))
                    drawCircle(color = accent.copy(alpha = 1f - sAlpha * 0.45f), radius = 1.3.dp.toPx(), center = Offset(cx + unit * 0.52f, cy + unit * 0.58f))
                }
            }
        }
    }
}

/**
 * Custom clinical vector badge replacing emojis across all 16 health tracking domains.
 */
@Composable
fun ClinicalPanelMark(
    areaKey: String,
    accent: Color,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    animated: Boolean = true,
) {
    val phase = if (animated) rememberKairoPhase(periodMs = 7000, label = "panelMark").value else 0f
    val containerShape = RoundedCornerShape((size.value * 0.30f).dp)

    Box(
        modifier = modifier
            .size(size)
            .clip(containerShape)
            .border(0.9.dp, accent.copy(alpha = 0.28f), containerShape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize().padding(size * 0.22f)) {
            drawClinicalGlyph(areaKey, accent, phase)
        }
    }
}

private fun DrawScope.drawClinicalGlyph(key: String, accent: Color, phase: Float) {
    val w = size.width
    val h = size.height
    val cx = w / 2f
    val cy = h / 2f
    val r = size.minDimension / 2f
    val stroke = Stroke(width = (r * 0.19f).coerceAtLeast(1.5.dp.toPx()), cap = StrokeCap.Round, join = StrokeJoin.Round)
    val path = Path()

    when (key) {
        "thyroid" -> {
            // Symmetric butterfly endocrine emblem
            path.moveTo(cx, cy - r * 0.25f)
            path.cubicTo(cx + r * 0.85f, cy - r * 0.95f, cx + r * 1.0f, cy + r * 0.2f, cx + r * 0.25f, cy + r * 0.18f)
            path.cubicTo(cx + r * 0.72f, cy + r * 0.75f, cx + r * 0.18f, cy + r * 0.92f, cx, cy + r * 0.42f)
            path.cubicTo(cx - r * 0.18f, cy + r * 0.92f, cx - r * 0.72f, cy + r * 0.75f, cx - r * 0.25f, cy + r * 0.18f)
            path.cubicTo(cx - r * 1.0f, cy + r * 0.2f, cx - r * 0.85f, cy - r * 0.95f, cx, cy - r * 0.25f)
            drawPath(path, color = accent.copy(alpha = 0.18f))
            drawPath(path, color = accent, style = stroke)
            drawCircle(color = accent, radius = r * 0.14f, center = Offset(cx, cy))
        }
        "bp", "heart" -> {
            // Arterial pulse trace inside calm rounded wave
            path.moveTo(0f, cy + r * 0.1f)
            path.lineTo(w * 0.26f, cy + r * 0.1f)
            path.lineTo(w * 0.42f, cy - r * 0.65f)
            path.lineTo(w * 0.58f, cy + r * 0.62f)
            path.lineTo(w * 0.74f, cy - r * 0.1f)
            path.lineTo(w, cy - r * 0.1f)
            drawPath(path, color = accent, style = stroke)
            drawCircle(color = accent.copy(alpha = 0.5f + 0.4f * sin(phase * TWO_PI_F)), radius = r * 0.14f, center = Offset(w * 0.88f, cy - r * 0.1f))
        }
        "glucose", "ketones" -> {
            // Faceted crystal drop / ketone hexagon
            path.moveTo(cx, 0f)
            path.cubicTo(cx + r * 0.85f, cy + r * 0.1f, cx + r * 0.75f, h, cx, h)
            path.cubicTo(cx - r * 0.75f, h, cx - r * 0.85f, cy + r * 0.1f, cx, 0f)
            drawPath(path, color = accent.copy(alpha = 0.18f))
            drawPath(path, color = accent, style = stroke)
            drawCircle(color = accent, radius = r * 0.22f, center = Offset(cx, cy + r * 0.22f))
        }
        "lipids" -> {
            // Concentric balanced rings
            drawCircle(color = accent.copy(alpha = 0.25f), radius = r * 0.86f, center = Offset(cx, cy), style = stroke)
            drawCircle(color = accent, radius = r * 0.45f, center = Offset(cx, cy), style = stroke)
            drawCircle(color = accent, radius = r * 0.14f, center = Offset(cx, cy))
        }
        "organs" -> {
            // Paired filtration capsule arcs
            drawArc(accent, startAngle = 110f, sweepAngle = 220f, useCenter = false, topLeft = Offset(0f, r * 0.15f), size = Size(r * 0.9f, r * 1.55f), style = stroke)
            drawArc(accent, startAngle = 210f, sweepAngle = 220f, useCenter = false, topLeft = Offset(r * 1.1f, r * 0.15f), size = Size(r * 0.9f, r * 1.55f), style = stroke)
        }
        "vitamins" -> {
            // Radiant 8-point geometric star/molecule
            rotate(degrees = phase * 45f, pivot = Offset(cx, cy)) {
                for (i in 0 until 8) {
                    val a = i * 45f * (PI.toFloat() / 180f)
                    val inner = if (i % 2 == 0) r * 0.34f else r * 0.45f
                    val outer = if (i % 2 == 0) r * 0.95f else r * 0.72f
                    drawLine(accent, Offset(cx + cos(a) * inner, cy + sin(a) * inner), Offset(cx + cos(a) * outer, cy + sin(a) * outer), strokeWidth = stroke.width, cap = StrokeCap.Round)
                }
            }
            drawCircle(accent, radius = r * 0.26f, center = Offset(cx, cy))
        }
        "cycle" -> {
            // Orbital lunar halo + ovulatory node
            drawCircle(color = accent.copy(alpha = 0.28f), radius = r * 0.82f, center = Offset(cx, cy), style = stroke)
            drawArc(accent, startAngle = -75f, sweepAngle = 225f, useCenter = false, topLeft = Offset(cx - r * 0.82f, cy - r * 0.82f), size = Size(r * 1.64f, r * 1.64f), style = stroke)
            val rad = (-75f + 225f) * (PI.toFloat() / 180f)
            drawCircle(accent, radius = r * 0.24f, center = Offset(cx + cos(rad) * r * 0.82f, cy + sin(rad) * r * 0.82f))
        }
        "meds" -> {
            // 45-degree precision botanical capsule
            rotate(degrees = -40f, pivot = Offset(cx, cy)) {
                drawRoundRect(
                    color = accent.copy(alpha = 0.20f),
                    topLeft = Offset(cx - r * 0.38f, cy - r * 0.88f),
                    size = Size(r * 0.76f, r * 1.76f),
                    cornerRadius = CornerRadius(r * 0.38f, r * 0.38f),
                )
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(cx - r * 0.38f, cy - r * 0.88f),
                    size = Size(r * 0.76f, r * 1.76f),
                    cornerRadius = CornerRadius(r * 0.38f, r * 0.38f),
                    style = stroke,
                )
                drawLine(accent, Offset(cx - r * 0.38f, cy), Offset(cx + r * 0.38f, cy), strokeWidth = stroke.width)
            }
        }
        "water" -> {
            // Vessel meniscus wave
            path.moveTo(cx, 0f)
            path.cubicTo(cx + r * 0.88f, cy + r * 0.12f, cx + r * 0.72f, h, cx, h)
            path.cubicTo(cx - r * 0.72f, h, cx - r * 0.88f, cy + r * 0.12f, cx, 0f)
            drawPath(path, accent.copy(alpha = 0.20f))
            drawPath(path, accent, style = stroke)
        }
        "meals" -> {
            // Minimalist cloche / nourishment bowl curve
            drawArc(accent, startAngle = 0f, sweepAngle = 180f, useCenter = false, topLeft = Offset(cx - r * 0.85f, cy - r * 0.35f), size = Size(r * 1.7f, r * 1.35f), style = stroke)
            drawLine(accent, Offset(cx - r * 0.92f, cy + r * 0.32f), Offset(cx + r * 0.92f, cy + r * 0.32f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            drawCircle(accent, radius = r * 0.18f, center = Offset(cx, cy - r * 0.38f))
        }
        "fasting" -> {
            // Circadian chronometer arc
            drawArc(accent, startAngle = -90f, sweepAngle = 270f, useCenter = false, topLeft = Offset(cx - r * 0.82f, cy - r * 0.82f), size = Size(r * 1.64f, r * 1.64f), style = stroke)
            drawLine(accent, Offset(cx, cy), Offset(cx, cy - r * 0.45f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            drawLine(accent, Offset(cx, cy), Offset(cx + r * 0.38f, cy + r * 0.16f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        }
        else -> {
            // Calibrated ruler / report folio / biometric square grid
            drawRoundRect(
                color = accent,
                topLeft = Offset(cx - r * 0.78f, cy - r * 0.78f),
                size = Size(r * 1.56f, r * 1.56f),
                cornerRadius = CornerRadius(r * 0.34f, r * 0.34f),
                style = stroke,
            )
            drawLine(accent, Offset(cx - r * 0.38f, cy - r * 0.18f), Offset(cx + r * 0.38f, cy - r * 0.18f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            drawLine(accent, Offset(cx - r * 0.38f, cy + r * 0.24f), Offset(cx + r * 0.18f, cy + r * 0.24f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        }
    }
}

/** Crisp geometric expression glyph replacing mood emojis (0=Tough .. 4=Amazing). */
@Composable
fun MoodVectorMark(
    index: Int,
    accent: Color,
    modifier: Modifier = Modifier,
    size: Dp = 26.dp,
    selected: Boolean = false,
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.12f else 1f,
        animationSpec = tween(220),
        label = "moodScale",
    )
    Canvas(modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = (this.size.minDimension / 2f) * 0.85f * scale
        val strokeW = (r * 0.16f).coerceAtLeast(1.5.dp.toPx())

        drawCircle(
            color = accent.copy(alpha = if (selected) 0.22f else 0.08f),
            radius = r,
            center = Offset(cx, cy),
        )
        drawCircle(
            color = accent,
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = strokeW),
        )

        // Subtle geometric eyes
        val eyeY = cy - r * 0.22f
        val eyeDx = r * 0.34f
        drawCircle(color = accent, radius = r * 0.09f, center = Offset(cx - eyeDx, eyeY))
        drawCircle(color = accent, radius = r * 0.09f, center = Offset(cx + eyeDx, eyeY))

        // Expression mouth contour
        val mouth = Path()
        when (index.coerceIn(0, 4)) {
            0 -> { // Tough: downward arc
                mouth.moveTo(cx - r * 0.42f, cy + r * 0.42f)
                mouth.quadraticBezierTo(cx, cy + r * 0.06f, cx + r * 0.42f, cy + r * 0.42f)
            }
            1 -> { // Meh: slight tilt
                mouth.moveTo(cx - r * 0.38f, cy + r * 0.32f)
                mouth.lineTo(cx + r * 0.38f, cy + r * 0.20f)
            }
            2 -> { // Okay: level line
                mouth.moveTo(cx - r * 0.38f, cy + r * 0.26f)
                mouth.lineTo(cx + r * 0.38f, cy + r * 0.26f)
            }
            3 -> { // Good: calm smile
                mouth.moveTo(cx - r * 0.42f, cy + r * 0.16f)
                mouth.quadraticBezierTo(cx, cy + r * 0.56f, cx + r * 0.42f, cy + r * 0.16f)
            }
            else -> { // Amazing: wide vibrant arc + glint dot above
                mouth.moveTo(cx - r * 0.48f, cy + r * 0.12f)
                mouth.quadraticBezierTo(cx, cy + r * 0.68f, cx + r * 0.48f, cy + r * 0.12f)
                drawCircle(color = accent, radius = r * 0.10f, center = Offset(cx + r * 0.65f, cy - r * 0.68f))
            }
        }
        drawPath(mouth, color = accent, style = Stroke(width = strokeW, cap = StrokeCap.Round))
    }
}

/** Geometric culinary badge replacing meal quality emojis (0=Nourishing, 1=Balanced, 2=Indulgent). */
@Composable
fun MealQualityVectorMark(
    index: Int,
    accent: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
) {
    Canvas(modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = this.size.minDimension * 0.42f
        val stroke = Stroke(width = (r * 0.2f).coerceAtLeast(1.4.dp.toPx()), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val p = Path()

        when (index.coerceIn(0, 2)) {
            0 -> { // Nourishing: organic twin-leaf sprout
                p.moveTo(cx, cy + r)
                p.cubicTo(cx + r * 0.9f, cy + r * 0.5f, cx + r * 0.85f, cy - r * 0.7f, cx, cy - r * 0.95f)
                p.cubicTo(cx - r * 0.85f, cy - r * 0.7f, cx - r * 0.9f, cy + r * 0.5f, cx, cy + r)
                drawPath(p, color = accent.copy(alpha = 0.22f))
                drawPath(p, color = accent, style = stroke)
                drawLine(accent, Offset(cx, cy + r * 0.8f), Offset(cx, cy - r * 0.4f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            }
            1 -> { // Balanced: calibrated bisected vessel circle
                drawCircle(accent.copy(alpha = 0.16f), radius = r, center = Offset(cx, cy))
                drawCircle(accent, radius = r, center = Offset(cx, cy), style = stroke)
                drawLine(accent, Offset(cx - r * 0.85f, cy), Offset(cx + r * 0.85f, cy), strokeWidth = stroke.width)
            }
            else -> { // Indulgent: warm faceted diamond crest
                p.moveTo(cx, cy - r)
                p.lineTo(cx + r, cy)
                p.lineTo(cx, cy + r)
                p.lineTo(cx - r, cy)
                p.close()
                drawPath(p, color = accent.copy(alpha = 0.22f))
                drawPath(p, color = accent, style = stroke)
                drawCircle(accent, radius = r * 0.22f, center = Offset(cx, cy))
            }
        }
    }
}

enum class KairoEmptyScene { NO_MEDS, NO_REMINDERS, NO_LABS, NO_REPORTS, ALL_CAUGHT_UP, NO_FASTS }

/** Multi-plane illustrated empty state scenes with gentle ambient motion. */
@Composable
fun KairoSpotEmptyScene(
    scene: KairoEmptyScene,
    accent: Color,
    modifier: Modifier = Modifier,
    size: Dp = 88.dp,
) {
    val phase by rememberKairoPhase(periodMs = 5400, label = "emptyScene")
    val bob = sin(phase * TWO_PI_F) * 2.5f
    val path = remember { Path() }

    Canvas(modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = this.size.minDimension / 2f
        val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Back tonal radial halo + horizon ring
        drawCircle(
            brush = Brush.radialGradient(listOf(accent.copy(alpha = 0.18f), Color.Transparent), center = Offset(cx, cy), radius = r * 0.96f),
            radius = r * 0.96f,
            center = Offset(cx, cy),
        )
        drawCircle(
            color = accent.copy(alpha = 0.14f),
            radius = r * 0.72f,
            center = Offset(cx, cy),
            style = Stroke(width = 1.dp.toPx()),
        )

        val dy = bob.dp.toPx()
        when (scene) {
            KairoEmptyScene.NO_MEDS -> {
                rotate(degrees = -34f, pivot = Offset(cx, cy + dy)) {
                    drawRoundRect(
                        color = accent.copy(alpha = 0.22f),
                        topLeft = Offset(cx - r * 0.20f, cy - r * 0.44f + dy),
                        size = Size(r * 0.40f, r * 0.88f),
                        cornerRadius = CornerRadius(r * 0.20f, r * 0.20f),
                    )
                    drawRoundRect(
                        color = accent,
                        topLeft = Offset(cx - r * 0.20f, cy - r * 0.44f + dy),
                        size = Size(r * 0.40f, r * 0.88f),
                        cornerRadius = CornerRadius(r * 0.20f, r * 0.20f),
                        style = stroke,
                    )
                    drawLine(accent, Offset(cx - r * 0.20f, cy + dy), Offset(cx + r * 0.20f, cy + dy), strokeWidth = 1.8.dp.toPx())
                }
                drawCircle(accent.copy(alpha = 0.7f), radius = 2.dp.toPx(), center = Offset(cx + r * 0.45f, cy - r * 0.35f - dy))
                drawCircle(accent.copy(alpha = 0.45f), radius = 1.4.dp.toPx(), center = Offset(cx - r * 0.46f, cy + r * 0.28f + dy))
            }
            KairoEmptyScene.NO_REMINDERS -> {
                // Resonating ripple chimes
                drawCircle(accent.copy(alpha = 0.22f), radius = r * 0.46f, center = Offset(cx, cy + dy), style = Stroke(1.3.dp.toPx()))
                drawArc(accent, startAngle = 210f, sweepAngle = 120f, useCenter = false, topLeft = Offset(cx - r * 0.36f, cy - r * 0.38f + dy), size = Size(r * 0.72f, r * 0.72f), style = stroke)
                drawCircle(accent, radius = r * 0.24f, center = Offset(cx, cy + dy), style = stroke)
                drawCircle(accent, radius = 2.4.dp.toPx(), center = Offset(cx, cy + r * 0.36f + dy))
            }
            KairoEmptyScene.NO_LABS -> {
                // Calibrated glass vial with floating meniscus
                drawRoundRect(
                    color = accent.copy(alpha = 0.14f),
                    topLeft = Offset(cx - r * 0.18f, cy - r * 0.42f + dy),
                    size = Size(r * 0.36f, r * 0.84f),
                    cornerRadius = CornerRadius(r * 0.18f, r * 0.18f),
                )
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(cx - r * 0.18f, cy - r * 0.42f + dy),
                    size = Size(r * 0.36f, r * 0.84f),
                    cornerRadius = CornerRadius(r * 0.18f, r * 0.18f),
                    style = stroke,
                )
                drawLine(accent.copy(alpha = 0.6f), Offset(cx - r * 0.28f, cy - r * 0.42f + dy), Offset(cx + r * 0.28f, cy - r * 0.42f + dy), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                drawLine(accent, Offset(cx - r * 0.14f, cy + r * 0.08f + dy), Offset(cx + r * 0.14f, cy + r * 0.08f + dy), strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)
            }
            KairoEmptyScene.NO_REPORTS -> {
                // Minimal clinical folio page + sealed dot
                drawRoundRect(
                    color = accent.copy(alpha = 0.14f),
                    topLeft = Offset(cx - r * 0.34f, cy - r * 0.42f + dy),
                    size = Size(r * 0.68f, r * 0.84f),
                    cornerRadius = CornerRadius(r * 0.12f, r * 0.12f),
                )
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(cx - r * 0.34f, cy - r * 0.42f + dy),
                    size = Size(r * 0.68f, r * 0.84f),
                    cornerRadius = CornerRadius(r * 0.12f, r * 0.12f),
                    style = stroke,
                )
                drawLine(accent, Offset(cx - r * 0.18f, cy - r * 0.14f + dy), Offset(cx + r * 0.18f, cy - r * 0.14f + dy), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
                drawLine(accent.copy(alpha = 0.6f), Offset(cx - r * 0.18f, cy + r * 0.08f + dy), Offset(cx + r * 0.08f, cy + r * 0.08f + dy), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
                drawCircle(accent, radius = 2.4.dp.toPx(), center = Offset(cx + r * 0.16f, cy + r * 0.24f + dy))
            }
            KairoEmptyScene.ALL_CAUGHT_UP -> {
                drawCircle(accent.copy(alpha = 0.20f), radius = r * 0.42f, center = Offset(cx, cy + dy))
                drawCircle(accent, radius = r * 0.42f, center = Offset(cx, cy + dy), style = stroke)
                path.reset()
                path.moveTo(cx - r * 0.18f, cy + dy)
                path.lineTo(cx - r * 0.04f, cy + r * 0.15f + dy)
                path.lineTo(cx + r * 0.22f, cy - r * 0.14f + dy)
                drawPath(path, color = accent, style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            KairoEmptyScene.NO_FASTS -> {
                drawArc(accent, startAngle = -90f, sweepAngle = 240f, useCenter = false, topLeft = Offset(cx - r * 0.42f, cy - r * 0.42f + dy), size = Size(r * 0.84f, r * 0.84f), style = stroke)
                drawCircle(accent, radius = 2.5.dp.toPx(), center = Offset(cx, cy + dy))
                drawLine(accent, Offset(cx, cy + dy), Offset(cx, cy - r * 0.24f + dy), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
                drawLine(accent.copy(alpha = 0.7f), Offset(cx, cy + dy), Offset(cx + r * 0.18f, cy + r * 0.10f + dy), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
            }
        }
    }
}

/**
 * Animated 28-day endocrine phase wave for the Period & Cycle Hero card.
 * Plots smooth Estrogen & LH bell curves gliding gently behind a highlighted day-of-cycle beacon.
 */
@Composable
fun KairoHormoneWave(
    cycleDay: Int,
    cycleLength: Int,
    accent: Color,
    ovulationColor: Color,
    modifier: Modifier = Modifier,
) {
    val phase by rememberKairoPhase(periodMs = 6800, label = "hormoneWave")
    val p1 = remember { Path() }
    val p2 = remember { Path() }
    val len = cycleLength.coerceIn(21, 45)
    val ovuDay = (len - 14).coerceIn(8, len - 5)

    Canvas(modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val baseline = h * 0.82f
        val sway = sin(phase * TWO_PI_F) * 2.5.dp.toPx()

        p1.reset()
        p2.reset()
        val steps = 48
        for (s in 0..steps) {
            val frac = s.toFloat() / steps
            val d = 1f + frac * (len - 1)
            val x = frac * w
            // Estrogen bimodal wave (peaks just before ovulation + mid-luteal)
            val dOvu = d - (ovuDay - 1.5f)
            val dLut = d - (ovuDay + 7f)
            val est = 0.15f + 0.62f * exp(-(dOvu * dOvu) / 14f) + 0.38f * exp(-(dLut * dLut) / 16f)
            // LH narrow ovulation surge
            val dLh = d - ovuDay.toFloat()
            val lh = 0.12f + 0.78f * exp(-(dLh * dLh) / 3.2f)

            val yEst = (baseline - est * (h * 0.64f)) + sway * sin(frac * PI.toFloat())
            val yLh = (baseline - lh * (h * 0.68f)) - sway * cos(frac * PI.toFloat())
            if (s == 0) {
                p1.moveTo(x, yEst)
                p2.moveTo(x, yLh)
            } else {
                p1.lineTo(x, yEst)
                p2.lineTo(x, yLh)
            }
        }

        drawPath(p1, color = accent.copy(alpha = 0.72f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        drawPath(p2, color = ovulationColor.copy(alpha = 0.82f), style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))

        // Vertical current-day beacon
        val dayFrac = ((cycleDay.coerceIn(1, len) - 1).toFloat() / (len - 1).coerceAtLeast(1))
        val dayX = dayFrac * w
        drawLine(
            color = Color.White.copy(alpha = 0.25f),
            start = Offset(dayX, h * 0.12f),
            end = Offset(dayX, baseline),
            strokeWidth = 1.2.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.32f),
            radius = 7.dp.toPx(),
            center = Offset(dayX, baseline),
        )
        drawCircle(
            color = Color.White,
            radius = 3.2.dp.toPx(),
            center = Offset(dayX, baseline),
        )
    }
}
