package com.sano.fasting.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs

data class ChartPoint(val time: Long, val value: Float)

private class LineGeometry(val left: Float, val right: Float, val top: Float, val bottom: Float, val minT: Long, val maxT: Long, val minV: Float, val maxV: Float) {
    fun x(t: Long) = if (maxT == minT) (left + right) / 2 else left + (t - minT).toFloat() / (maxT - minT) * (right - left)
    fun y(v: Float) = bottom - (v - minV) / (maxV - minV) * (bottom - top)
}

/** Smooth, gradient-filled line chart with goal line and drag-to-inspect tooltip. */
@Composable
fun LineChart(
    points: List<ChartPoint>,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    goal: Float? = null,
    height: Dp = 220.dp,
    valueLabel: (Float) -> String,
    dateLabel: (Long) -> String,
    secondary: List<ChartPoint> = emptyList(),
    secondaryColor: Color = MaterialTheme.colorScheme.tertiary,
    band: Pair<Float?, Float?>? = null,
    tooltip: ((Int) -> String)? = null,
    /** Dashed line at the person's average over what is shown. */
    average: Float? = null,
    /** Notes pinned to dates: a dotted line and a dot at each, inside the shown dates. */
    notes: List<Long> = emptyList(),
    bandLabel: String = "Normal range",
) {
    if (points.isEmpty()) {
        Box(modifier.fillMaxWidth().height(height), contentAlignment = Alignment.Center) {
            Text("Add entries to see your trend", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        return
    }
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val tipStyle = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.inverseOnSurface, fontWeight = FontWeight.SemiBold)
    val tipBg = MaterialTheme.colorScheme.inverseSurface
    val grid = MaterialTheme.colorScheme.outlineVariant
    val goalColor = MaterialTheme.colorScheme.tertiary
    val surface = MaterialTheme.colorScheme.surfaceContainer
    var selected by remember(points) { mutableStateOf<Int?>(null) }
    val reveal = remember(points) { Animatable(0f) }
    LaunchedEffect(points) { reveal.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }

    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 10f)) }
    val fillColors = remember(color) { listOf(color.copy(alpha = 0.32f), color.copy(alpha = 0f)) }
    val linePath = remember { Path() }
    val fillPath = remember { Path() }
    val secLinePath = remember { Path() }
    val normalLabelStyle = labelStyle.copy(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f))
    val goalLabelStyle = labelStyle.copy(color = goalColor, fontWeight = FontWeight.Bold)

    val bandColor = MaterialTheme.colorScheme.primary
    val noteColor = MaterialTheme.colorScheme.secondary
    val values = points.map { it.value } + secondary.map { it.value } + listOfNotNull(goal, band?.first, band?.second, average)
    var minV = values.min(); var maxV = values.max()
    val pad = maxOf((maxV - minV) * 0.18f, 0.6f)
    minV -= pad; maxV += pad
    val minT = minOf(points.first().time, secondary.firstOrNull()?.time ?: Long.MAX_VALUE)
    val maxT = maxOf(points.last().time, secondary.lastOrNull()?.time ?: Long.MIN_VALUE)

    fun geometry(w: Float, h: Float, density: Float) = LineGeometry(
        left = 40 * density, right = w - 14 * density, top = 14 * density, bottom = h - 24 * density,
        minT = minT, maxT = maxT, minV = minV, maxV = maxV,
    )
    fun nearest(x: Float, g: LineGeometry) = points.indices.minByOrNull { abs(g.x(points[it].time) - x) }

    Canvas(
        modifier.fillMaxWidth().height(height)
            .pointerInput(points) {
                detectTapGestures { o ->
                    val g = geometry(size.width.toFloat(), size.height.toFloat(), density)
                    val n = nearest(o.x, g); selected = if (selected == n) null else n
                }
            }
            .pointerInput(points) {
                detectHorizontalDragGestures(onDragEnd = { }) { change, _ ->
                    val g = geometry(size.width.toFloat(), size.height.toFloat(), density)
                    selected = nearest(change.position.x, g)
                }
            }
    ) {
        val g = geometry(size.width, size.height, density)
        // grid + y labels
        for (i in 0..3) {
            val v = minV + (maxV - minV) * i / 3f
            val y = g.y(v)
            drawLine(grid, Offset(g.left, y), Offset(g.right, y), strokeWidth = 1.dp.toPx())
            val layout = measurer.measure(valueLabel(v), labelStyle)
            drawText(layout, topLeft = Offset(0f, y - layout.size.height / 2f))
        }
        // x labels
        val first = measurer.measure(dateLabel(minT), labelStyle)
        drawText(first, topLeft = Offset(g.left, size.height - first.size.height))
        if (maxT != minT) {
            val last = measurer.measure(dateLabel(maxT), labelStyle)
            drawText(last, topLeft = Offset(g.right - last.size.width, size.height - last.size.height))
        }
        // reference range
        if (band != null && (band.first != null || band.second != null)) {
            val top = g.y(band.second ?: maxV); val bottom = g.y(band.first ?: minV)
            drawRect(bandColor.copy(alpha = 0.09f), Offset(g.left, top), Size(g.right - g.left, bottom - top))
            val bl = measurer.measure(bandLabel, normalLabelStyle)
            drawText(bl, topLeft = Offset(g.left + 6.dp.toPx(), top + 2.dp.toPx()))
        }
        // goal
        if (goal != null) {
            val y = g.y(goal)
            drawLine(goalColor, Offset(g.left, y), Offset(g.right, y), strokeWidth = 1.5.dp.toPx(), pathEffect = dashEffect)
            val gl = measurer.measure("Goal", goalLabelStyle)
            drawText(gl, topLeft = Offset(g.right - gl.size.width, y - gl.size.height - 2.dp.toPx()))
        }
        if (average != null) {
            val y = g.y(average)
            drawLine(color.copy(alpha = 0.7f), Offset(g.left, y), Offset(g.right, y), strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 8f)))
            val al = measurer.measure("Average", labelStyle.copy(color = color, fontWeight = FontWeight.SemiBold))
            drawText(al, topLeft = Offset(g.left + 6.dp.toPx(), y - al.size.height - 1.dp.toPx()))
        }
        notes.filter { it in minT..maxT }.forEach { t ->
            val x = g.x(t)
            drawLine(noteColor.copy(alpha = 0.6f), Offset(x, g.top), Offset(x, g.bottom), strokeWidth = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 6f)))
            drawCircle(noteColor, 4.dp.toPx(), Offset(x, g.top))
        }
        // line
        val pts = points.map { Offset(g.x(it.time), g.y(it.value)) }
        val clipRight = g.left + (g.right - g.left) * reveal.value + 2
        val lineStroke = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        linePath.reset()
        linePath.moveTo(pts[0].x, pts[0].y)
        for (i in 1 until pts.size) {
            val p0 = pts[i - 1]; val p1 = pts[i]; val mx = (p0.x + p1.x) / 2
            linePath.cubicTo(mx, p0.y, mx, p1.y, p1.x, p1.y)
        }
        fillPath.reset()
        fillPath.addPath(linePath)
        fillPath.lineTo(pts.last().x, g.bottom)
        fillPath.lineTo(pts.first().x, g.bottom)
        fillPath.close()
        if (secondary.isNotEmpty()) {
            val sp = secondary.map { Offset(g.x(it.time), g.y(it.value)) }
            secLinePath.reset()
            secLinePath.moveTo(sp[0].x, sp[0].y)
            for (i in 1 until sp.size) {
                val p0 = sp[i - 1]; val p1 = sp[i]; val mx = (p0.x + p1.x) / 2
                secLinePath.cubicTo(mx, p0.y, mx, p1.y, p1.x, p1.y)
            }
            clipRect(right = clipRight) {
                if (sp.size > 1) drawPath(secLinePath, secondaryColor, style = lineStroke)
                if (sp.size <= 40) sp.forEach { drawCircle(surface, 4.dp.toPx(), it); drawCircle(secondaryColor, 2.5.dp.toPx(), it) }
            }
            drawCircle(secondaryColor, 5.dp.toPx(), sp.last())
        }
        clipRect(right = clipRight) {
            if (pts.size > 1) drawPath(linePath, color, style = lineStroke)
            if (pts.size <= 40) pts.forEach { drawCircle(surface, 4.dp.toPx(), it); drawCircle(color, 2.5.dp.toPx(), it) }
        }
        drawCircle(color, 6.dp.toPx(), pts.last())
        // tooltip
        selected?.let { i ->
            val p = pts[i]
            drawLine(color.copy(alpha = 0.5f), Offset(p.x, g.top), Offset(p.x, g.bottom), strokeWidth = 1.dp.toPx())
            drawCircle(surface, 6.dp.toPx(), p); drawCircle(color, 4.dp.toPx(), p)
            val tip = measurer.measure(tooltip?.invoke(i) ?: "${valueLabel(points[i].value)}, ${dateLabel(points[i].time)}", tipStyle)
            val w = tip.size.width + 20.dp.toPx(); val h = tip.size.height + 12.dp.toPx()
            val x = (p.x - w / 2).coerceIn(0f, size.width - w)
            val y = (p.y - h - 12.dp.toPx()).coerceAtLeast(0f)
            drawRoundRect(tipBg, Offset(x, y), Size(w, h), CornerRadius(h / 2))
            drawText(tip, topLeft = Offset(x + 10.dp.toPx(), y + 6.dp.toPx()))
        }
    }
}

/** Rounded bar chart with optional goal line; the highlighted bar shows its value. */
@Composable
fun BarChart(
    values: List<Float>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    colors: List<Color>,
    goal: Float? = null,
    highlight: Int = values.lastIndex,
    height: Dp = 200.dp,
    valueLabel: (Float) -> String,
) {
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val selectedLabelStyle = labelStyle.copy(fontWeight = FontWeight.Bold)
    val valueStyle = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val goalColor = MaterialTheme.colorScheme.tertiary
    val reversedColors = remember(colors) { colors.reversed() }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 10f)) }
    var selected by remember(values) { mutableStateOf(highlight) }
    val grow = remember(values) { Animatable(0f) }
    LaunchedEffect(values) { grow.animateTo(1f, tween(800, easing = FastOutSlowInEasing)) }

    Canvas(
        modifier.fillMaxWidth().height(height).pointerInput(values) {
            detectTapGestures { o ->
                val slot = size.width.toFloat() / values.size.coerceAtLeast(1)
                selected = (o.x / slot).toInt().coerceIn(0, values.lastIndex)
            }
        }
    ) {
        if (values.isEmpty()) return@Canvas
        val maxV = maxOf(values.max(), goal ?: 0f, 1f) * 1.15f
        val labelH = 22.dp.toPx(); val valueH = 22.dp.toPx()
        val bottom = size.height - labelH
        val top = valueH
        val slot = size.width / values.size
        val barW = (slot * 0.52f).coerceAtMost(34.dp.toPx())
        values.forEachIndexed { i, v ->
            val cx = slot * i + slot / 2
            val left = cx - barW / 2
            drawRoundRect(track, Offset(left, top), Size(barW, bottom - top), CornerRadius(barW / 2))
            val h = (bottom - top) * (v / maxV) * grow.value
            if (h > 0.5f) {
                drawRoundRect(colors.first(), Offset(left, bottom - h), Size(barW, h), CornerRadius(barW / 2), alpha = if (i == selected) 1f else 0.6f)
            }
            val l = measurer.measure(labels.getOrElse(i) { "" }, if (i == selected) selectedLabelStyle else labelStyle)
            drawText(l, topLeft = Offset(cx - l.size.width / 2f, size.height - l.size.height))
            if (i == selected) {
                val t = measurer.measure(valueLabel(v), valueStyle)
                drawText(t, topLeft = Offset((cx - t.size.width / 2f).coerceIn(0f, size.width - t.size.width), (bottom - h - t.size.height - 4.dp.toPx()).coerceAtLeast(0f)))
            }
        }
        if (goal != null && goal > 0f) {
            val y = bottom - (bottom - top) * (goal / maxV)
            drawLine(goalColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5.dp.toPx(), pathEffect = dashEffect)
        }
    }
}
