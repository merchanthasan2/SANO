package com.sano.fasting.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sano.fasting.ui.theme.Hue
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

private const val TWO_PI_F = (2.0 * PI).toFloat()
private val MORNING_RAY_DEGREES = floatArrayOf(-45f, 0f, 45f)

private fun DrawScope.drawClinicalGlyph(key: String, accent: Color, phase: Float, stroke: Stroke, path: Path) {
    val w = size.width
    val h = size.height
    val cx = w / 2f
    val cy = h / 2f
    val r = size.minDimension / 2f
    path.reset()

    when (key) {
        "thyroid" -> {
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
            path.moveTo(cx, 0f)
            path.cubicTo(cx + r * 0.85f, cy + r * 0.1f, cx + r * 0.75f, h, cx, h)
            path.cubicTo(cx - r * 0.75f, h, cx - r * 0.85f, cy + r * 0.1f, cx, 0f)
            drawPath(path, color = accent.copy(alpha = 0.18f))
            drawPath(path, color = accent, style = stroke)
            drawCircle(color = accent, radius = r * 0.22f, center = Offset(cx, cy + r * 0.22f))
        }
        "lipids" -> {
            drawCircle(color = accent.copy(alpha = 0.25f), radius = r * 0.86f, center = Offset(cx, cy), style = stroke)
            drawCircle(color = accent, radius = r * 0.45f, center = Offset(cx, cy), style = stroke)
            drawCircle(color = accent, radius = r * 0.14f, center = Offset(cx, cy))
        }
        "organs" -> {
            drawArc(accent, startAngle = 110f, sweepAngle = 220f, useCenter = false, topLeft = Offset(0f, r * 0.15f), size = Size(r * 0.9f, r * 1.55f), style = stroke)
            drawArc(accent, startAngle = 210f, sweepAngle = 220f, useCenter = false, topLeft = Offset(r * 1.1f, r * 0.15f), size = Size(r * 0.9f, r * 1.55f), style = stroke)
        }
        "vitamins" -> {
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
            drawCircle(color = accent.copy(alpha = 0.28f), radius = r * 0.82f, center = Offset(cx, cy), style = stroke)
            drawArc(accent, startAngle = -75f, sweepAngle = 225f, useCenter = false, topLeft = Offset(cx - r * 0.82f, cy - r * 0.82f), size = Size(r * 1.64f, r * 1.64f), style = stroke)
            val rad = (-75f + 225f) * (PI.toFloat() / 180f)
            drawCircle(accent, radius = r * 0.24f, center = Offset(cx + cos(rad) * r * 0.82f, cy + sin(rad) * r * 0.82f))
        }
        "meds" -> {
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
            path.moveTo(cx, 0f)
            path.cubicTo(cx + r * 0.88f, cy + r * 0.12f, cx + r * 0.72f, h, cx, h)
            path.cubicTo(cx - r * 0.72f, h, cx - r * 0.88f, cy + r * 0.12f, cx, 0f)
            drawPath(path, accent.copy(alpha = 0.20f))
            drawPath(path, accent, style = stroke)
        }
        "meals" -> {
            drawArc(accent, startAngle = 0f, sweepAngle = 180f, useCenter = false, topLeft = Offset(cx - r * 0.85f, cy - r * 0.35f), size = Size(r * 1.7f, r * 1.35f), style = stroke)
            drawLine(accent, Offset(cx - r * 0.92f, cy + r * 0.32f), Offset(cx + r * 0.92f, cy + r * 0.32f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            drawCircle(accent, radius = r * 0.18f, center = Offset(cx, cy - r * 0.38f))
        }
        "fasting" -> {
            drawArc(accent, startAngle = -90f, sweepAngle = 270f, useCenter = false, topLeft = Offset(cx - r * 0.82f, cy - r * 0.82f), size = Size(r * 1.64f, r * 1.64f), style = stroke)
            drawLine(accent, Offset(cx, cy), Offset(cx, cy - r * 0.45f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            drawLine(accent, Offset(cx, cy), Offset(cx + r * 0.38f, cy + r * 0.16f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        }
        else -> {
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
    val mouth = remember { Path() }
    val fillAlpha = if (selected) 0.22f else 0.08f

    Spacer(
        modifier
            .size(size)
            .drawWithCache {
                val rBase = (this.size.minDimension / 2f) * 0.85f
                val stroke = Stroke(width = (rBase * 0.16f).coerceAtLeast(1.5.dp.toPx()), cap = StrokeCap.Round)
                onDrawBehind {
                    val cx = this.size.width / 2f
                    val cy = this.size.height / 2f
                    val r = rBase * scale

                    drawCircle(color = accent.copy(alpha = fillAlpha), radius = r, center = Offset(cx, cy))
                    drawCircle(color = accent, radius = r, center = Offset(cx, cy), style = stroke)

                    val eyeY = cy - r * 0.22f
                    val eyeDx = r * 0.34f
                    drawCircle(color = accent, radius = r * 0.09f, center = Offset(cx - eyeDx, eyeY))
                    drawCircle(color = accent, radius = r * 0.09f, center = Offset(cx + eyeDx, eyeY))

                    mouth.reset()
                    when (index.coerceIn(0, 4)) {
                        0 -> {
                            mouth.moveTo(cx - r * 0.42f, cy + r * 0.42f)
                            mouth.quadraticBezierTo(cx, cy + r * 0.06f, cx + r * 0.42f, cy + r * 0.42f)
                        }
                        1 -> {
                            mouth.moveTo(cx - r * 0.38f, cy + r * 0.32f)
                            mouth.lineTo(cx + r * 0.38f, cy + r * 0.20f)
                        }
                        2 -> {
                            mouth.moveTo(cx - r * 0.38f, cy + r * 0.26f)
                            mouth.lineTo(cx + r * 0.38f, cy + r * 0.26f)
                        }
                        3 -> {
                            mouth.moveTo(cx - r * 0.42f, cy + r * 0.16f)
                            mouth.quadraticBezierTo(cx, cy + r * 0.56f, cx + r * 0.42f, cy + r * 0.16f)
                        }
                        else -> {
                            mouth.moveTo(cx - r * 0.48f, cy + r * 0.12f)
                            mouth.quadraticBezierTo(cx, cy + r * 0.68f, cx + r * 0.48f, cy + r * 0.12f)
                            drawCircle(color = accent, radius = r * 0.10f, center = Offset(cx + r * 0.65f, cy - r * 0.68f))
                        }
                    }
                    drawPath(mouth, color = accent, style = stroke)
                }
            },
    )
}

/** Geometric culinary badge replacing meal quality emojis (0=Nourishing, 1=Balanced, 2=Indulgent). */
@Composable
fun MealQualityVectorMark(
    index: Int,
    accent: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
) {
    val p = remember { Path() }
    Spacer(
        modifier
            .size(size)
            .drawWithCache {
                val cx = this.size.width / 2f
                val cy = this.size.height / 2f
                val r = this.size.minDimension * 0.42f
                val stroke = Stroke(width = (r * 0.2f).coerceAtLeast(1.4.dp.toPx()), cap = StrokeCap.Round, join = StrokeJoin.Round)
                onDrawBehind {
                    p.reset()
                    when (index.coerceIn(0, 2)) {
                        0 -> {
                            p.moveTo(cx, cy + r)
                            p.cubicTo(cx + r * 0.9f, cy + r * 0.5f, cx + r * 0.85f, cy - r * 0.7f, cx, cy - r * 0.95f)
                            p.cubicTo(cx - r * 0.85f, cy - r * 0.7f, cx - r * 0.9f, cy + r * 0.5f, cx, cy + r)
                            drawPath(p, color = accent.copy(alpha = 0.22f))
                            drawPath(p, color = accent, style = stroke)
                            drawLine(accent, Offset(cx, cy + r * 0.8f), Offset(cx, cy - r * 0.4f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                        }
                        1 -> {
                            drawCircle(accent.copy(alpha = 0.16f), radius = r, center = Offset(cx, cy))
                            drawCircle(accent, radius = r, center = Offset(cx, cy), style = stroke)
                            drawLine(accent, Offset(cx - r * 0.85f, cy), Offset(cx + r * 0.85f, cy), strokeWidth = stroke.width)
                        }
                        else -> {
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
            },
    )
}

/** Which picture an empty screen shows. */
enum class KairoEmptyScene(val picture: String) {
    NO_MEDS("empty_medicines"), NO_REMINDERS("morning"), NO_LABS("afternoon"), NO_REPORTS("afternoon"), ALL_CAUGHT_UP("all_done"), NO_FASTS("evening")
}

/** The app's mark: a round tablet snapped on its score line. */
@Composable
fun BrandMark(modifier: Modifier = Modifier, size: Dp = 64.dp) = VitaIcon("brand", Hue.MEDICINES, modifier, size)

/** The drawing for a tracked area, by its key. */
@Composable
fun AreaMark(areaKey: String, accent: Color, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val hue = Hue.of(accent)
    val name = areaDrawing(areaKey)
    if (hue != null) VitaIcon(name, hue, modifier, size) else VitaGlyph(name, accent, modifier, size)
}

fun areaDrawing(areaKey: String): String = when (areaKey) {
    "fasting" -> "fasting"; "meals" -> "food"; "water" -> "water"; "sleep" -> "sleep"; "weight" -> "weight"; "measurements" -> "measure"
    "bp" -> "heart_pressure"; "glucose" -> "blood_sugar"; "vitals" -> "pulse"; "ketones" -> "lab"; "thyroid" -> "thyroid"
    "lipids" -> "lab"; "organs" -> "kidney"; "vitamins" -> "vitamins"; "cycle" -> "cycle"; "meds" -> "medicines"; else -> "checkup"
}

/** Animated 28-day endocrine phase wave for the Period & Cycle Hero card. */
@Composable
fun KairoHormoneWave(
    cycleDay: Int,
    cycleLength: Int,
    accent: Color,
    ovulationColor: Color,
    modifier: Modifier = Modifier,
) {
    val marker = MaterialTheme.colorScheme.onSurface
    val p1 = remember { Path() }
    val p2 = remember { Path() }
    val len = cycleLength.coerceIn(21, 45)
    val ovuDay = (len - 14).coerceIn(8, len - 5)

    Spacer(
        modifier.drawWithCache {
            val estStroke = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
            val lhStroke = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
            onDrawBehind {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@onDrawBehind
                val baseline = h * 0.82f
                val sway = 0f

                p1.reset()
                p2.reset()
                val steps = 48
                for (s in 0..steps) {
                    val frac = s.toFloat() / steps
                    val d = 1f + frac * (len - 1)
                    val x = frac * w
                    val dOvu = d - (ovuDay - 1.5f)
                    val dLut = d - (ovuDay + 7f)
                    val est = 0.15f + 0.62f * exp(-(dOvu * dOvu) / 14f) + 0.38f * exp(-(dLut * dLut) / 16f)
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

                drawPath(p1, color = accent.copy(alpha = 0.72f), style = estStroke)
                drawPath(p2, color = ovulationColor.copy(alpha = 0.82f), style = lhStroke)

                val dayFrac = ((cycleDay.coerceIn(1, len) - 1).toFloat() / (len - 1).coerceAtLeast(1))
                val dayX = dayFrac * w
                drawLine(
                    color = marker.copy(alpha = 0.4f),
                    start = Offset(dayX, h * 0.12f),
                    end = Offset(dayX, baseline),
                    strokeWidth = 1.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                                drawCircle(color = marker, radius = 5.dp.toPx(), center = Offset(dayX, baseline))
            }
        },
    )
}
