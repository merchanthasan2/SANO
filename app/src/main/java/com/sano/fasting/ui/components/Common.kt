package com.sano.fasting.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sano.fasting.ui.theme.Sano
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SanoCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    if (onClick != null) {
        Surface(onClick = onClick, modifier = modifier, shape = shape, color = color, border = border) {
            Column(Modifier.padding(contentPadding), content = content)
        }
    } else {
        Surface(modifier = modifier, shape = shape, color = color, border = border) {
            Column(Modifier.padding(contentPadding), content = content)
        }
    }
}

/** Focused chronograph slate surface for active instruments like the fasting timer or primary metrics. */
@Composable
fun HeroCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
    ) {
        Column(
            Modifier
                .background(Sano.extras.hero)
                .padding(contentPadding),
            content = content,
        )
    }
}

@Composable
fun IconBadge(icon: ImageVector, tint: Color, modifier: Modifier = Modifier, size: Dp = 38.dp) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.30f))
            .background(tint.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.52f))
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) {
            TextButton(onClick = onAction, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                Text(action, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Row(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = color, modifier = Modifier.size(14.dp))
        Text(text, color = color, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** Crisp primary CTA button (flat tonal-free solid accent with subtle dark text/light text contrast). */
@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    colors: List<Color> = Sano.extras.fastColors,
    contentColor: Color? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val bg = when {
        !enabled -> MaterialTheme.colorScheme.surfaceContainerHighest
        else -> colors.first()
    }
    val fg = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
        contentColor != null -> contentColor
        colors == Sano.extras.fastColors -> if (Sano.extras.isDark) Color(0xFF06291F) else Color.White
        else -> Color(0xFF0F1916)
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(50.dp),
        shape = RoundedCornerShape(14.dp),
        color = bg,
    ) {
        Row(
            Modifier.padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, color = fg, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
fun StatTile(
    icon: ImageVector,
    value: String,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    SanoCard(modifier = modifier, onClick = onClick, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, tint, size = 32.dp)
            Spacer(Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Text(value, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun LinearMeter(progress: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 7.dp, track: Color = MaterialTheme.colorScheme.surfaceContainerHighest) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(650, easing = FastOutSlowInEasing), label = "meter")
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(track)) {
        if (p > 0f) Box(Modifier.fillMaxWidth(p).height(height).clip(CircleShape).background(color))
    }
}

/**
 * Clinical reference-range indicator bar placing [value] visually against [low]..[high].
 */
@Composable
fun LabRangeBar(
    value: Double,
    low: Double?,
    high: Double?,
    indicatorColor: Color,
    modifier: Modifier = Modifier,
) {
    val (minDomain, maxDomain) = when {
        low != null && high != null -> {
            val span = (high - low).coerceAtLeast(0.01)
            (low - span * 0.45) to (high + span * 0.45)
        }
        high != null -> 0.0 to (high * 1.45).coerceAtLeast(1.0)
        low != null -> 0.0 to (low * 2.0).coerceAtLeast(1.0)
        else -> 0.0 to 1.0
    }
    val total = (maxDomain - minDomain).coerceAtLeast(0.001)
    val safeStartFrac = ((low ?: minDomain) - minDomain).toFloat().div(total.toFloat()).coerceIn(0f, 1f)
    val safeEndFrac = ((high ?: maxDomain) - minDomain).toFloat().div(total.toFloat()).coerceIn(safeStartFrac, 1f)
    val valueFrac = ((value - minDomain) / total).toFloat().coerceIn(0.03f, 0.97f)
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val safeColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
    val borderColor = MaterialTheme.colorScheme.surfaceContainer

    Canvas(modifier.fillMaxWidth().height(12.dp)) {
        val barH = 5.dp.toPx()
        val cy = size.height / 2f
        val barTop = cy - barH / 2f
        drawRoundRect(
            color = trackColor,
            topLeft = Offset(0f, barTop),
            size = Size(size.width, barH),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(barH / 2f, barH / 2f),
        )
        if (low != null || high != null) {
            val leftPx = size.width * safeStartFrac
            val rightPx = size.width * safeEndFrac
            if (rightPx > leftPx) {
                drawRoundRect(
                    color = safeColor,
                    topLeft = Offset(leftPx, barTop),
                    size = Size(rightPx - leftPx, barH),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(barH / 2f, barH / 2f),
                )
            }
        }
        val dotX = size.width * valueFrac
        drawCircle(color = borderColor, radius = 5.5.dp.toPx(), center = Offset(dotX, cy))
        drawCircle(color = indicatorColor, radius = 4.dp.toPx(), center = Offset(dotX, cy))
    }
}

/**
 * Clean precision gauge with subtle ticks, single crisp arc, stage markers and minimalist indicator.
 */
@Composable
fun ProgressRing(
    progress: Float,
    colors: List<Color>,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 16.dp,
    markers: List<Float> = emptyList(),
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    tickColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
    content: @Composable BoxScope.() -> Unit = {},
) {
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), tween(900, easing = FastOutSlowInEasing), label = "ring")
    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2 + 4.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            val radius = arcSize.width / 2
            val tickOuter = radius - stroke / 2 - 7.dp.toPx()
            for (i in 0 until 60) {
                val a = Math.toRadians(i * 6.0 - 90)
                val len = if (i % 5 == 0) 7.dp.toPx() else 3.dp.toPx()
                val start = Offset(center.x + (tickOuter - len) * cos(a).toFloat(), center.y + (tickOuter - len) * sin(a).toFloat())
                val end = Offset(center.x + tickOuter * cos(a).toFloat(), center.y + tickOuter * sin(a).toFloat())
                drawLine(
                    tickColor.copy(alpha = if (i % 5 == 0) tickColor.alpha else tickColor.alpha * 0.45f),
                    start, end, strokeWidth = 1.25.dp.toPx(), cap = StrokeCap.Round,
                )
            }
            drawArc(trackColor, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            if (animated > 0f) {
                val brush = if (colors.size >= 2) Brush.sweepGradient(colors + colors.first(), center) else null
                rotate(-90f) {
                    if (brush != null) {
                        drawArc(brush, 0f, 360f * animated, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                    } else {
                        drawArc(colors.first(), 0f, 360f * animated, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                    }
                }
            }
            markers.filter { it in 0.001f..0.999f }.forEach { f ->
                val a = Math.toRadians(360.0 * f - 90)
                val pos = Offset(center.x + radius * cos(a).toFloat(), center.y + radius * sin(a).toFloat())
                drawCircle(if (f <= animated) Color.White.copy(alpha = 0.9f) else tickColor, radius = stroke * 0.16f, center = pos)
            }
            if (animated > 0f) {
                val a = Math.toRadians(360.0 * animated - 90)
                val pos = Offset(center.x + radius * cos(a).toFloat(), center.y + radius * sin(a).toFloat())
                drawCircle(Color.White, radius = stroke * 0.34f, center = pos)
                drawCircle(colors.last(), radius = stroke * 0.19f, center = pos)
            }
        }
        content()
    }
}

@Composable
fun SettingRowIcon(icon: ImageVector, tint: Color) = IconBadge(icon, tint, size = 36.dp)

@Composable
fun RowScope.Weighted(weight: Float = 1f, content: @Composable BoxScope.() -> Unit) =
    Box(Modifier.weight(weight), content = content)

@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(vertical = 22.dp, horizontal = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        IconBadge(icon, MaterialTheme.colorScheme.primary, size = 48.dp)
        Spacer(Modifier.height(10.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
fun HSpace(w: Dp) = Spacer(Modifier.width(w))

@Composable
fun VSpace(h: Dp) = Spacer(Modifier.height(h))
