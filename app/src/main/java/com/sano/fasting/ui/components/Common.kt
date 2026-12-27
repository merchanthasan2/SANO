package com.sano.fasting.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sano.fasting.ui.theme.Hue
import com.sano.fasting.ui.theme.KairoMetrics
import com.sano.fasting.ui.theme.LocalSimpleMode
import com.sano.fasting.ui.theme.Sano
import com.sano.fasting.ui.theme.legible

/** Outer corners of a block, and the tight corners on either side of a gap. */
private val Outer = 24.dp
private val Inner = 6.dp

/** The gap that separates two pieces of the same thing, like the score line of a tablet. */
val SnapGap = 4.dp

val BlockShape = RoundedCornerShape(Outer)
fun pieceShape(first: Boolean, last: Boolean) = RoundedCornerShape(
    topStart = if (first) Outer else Inner, topEnd = if (first) Outer else Inner, bottomStart = if (last) Outer else Inner, bottomEnd = if (last) Outer else Inner,
)

/** Flat block of surface colour: no border, shadow or tint. */
@Composable
fun SanoCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    color: Color = MaterialTheme.colorScheme.surface,
    shape: Shape = BlockShape,
    content: @Composable ColumnScope.() -> Unit,
) = Column(
    modifier.clip(shape).background(color).then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier).padding(contentPadding),
    content = content,
)

/** A block filled with the colour of its subject. */
@Composable
fun ColourBlock(hue: Hue, modifier: Modifier = Modifier, shape: Shape = BlockShape, onClick: (() -> Unit)? = null, contentPadding: PaddingValues = PaddingValues(20.dp), content: @Composable ColumnScope.() -> Unit) =
    CompositionLocalProvider(LocalContentColor provides hue.colors.onFill) {
        SanoCard(modifier.fillMaxWidth(), onClick, contentPadding, hue.colors.fill, shape, content)
    }

/** Rows that belong together, stacked as separate pieces with a gap instead of dividers. */
@Composable
fun Pieces(modifier: Modifier = Modifier, rows: List<@Composable (Shape) -> Unit>) = Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(SnapGap)) {
    rows.forEachIndexed { i, row -> row(pieceShape(i == 0, i == rows.lastIndex)) }
}

/** One row of [Pieces]: icon, words and an optional button that moves below the words when the text is large. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PieceRow(
    shape: Shape, title: String, detail: String? = null, icon: String? = null, hue: Hue = Hue.LABS, modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null, detailColor: Color? = null,
    /** Lets a button move below the words when there is little room. */ wrap: Boolean = true, trailing: (@Composable () -> Unit)? = null,
) = Row(
    Modifier.clip(shape).then(modifier).fillMaxWidth().background(MaterialTheme.colorScheme.surface)
        .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
        .heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
) {
    if (icon != null) VitaIcon(icon, hue, size = 40.dp)
    FlowRow(Modifier.weight(1f), maxItemsInEachRow = 2, horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.align(Alignment.CenterVertically).then(if (wrap) Modifier else Modifier.weight(1f).padding(end = 10.dp))) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (!detail.isNullOrBlank()) Text(detail, style = MaterialTheme.typography.bodyMedium, color = detailColor ?: MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (trailing != null) Box(Modifier.align(Alignment.CenterVertically)) { trailing() }
    }
}

/** A titled run of [PieceRow]s. The group rounds the outer corners, so rows can come and go. */
@Composable
fun PieceGroup(title: String? = null, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    if (title != null) SectionTitle(title)
    Column(Modifier.fillMaxWidth().clip(BlockShape), verticalArrangement = Arrangement.spacedBy(SnapGap), content = content)
}

/** The shape of a row inside a [PieceGroup]. */
val InnerPiece = RoundedCornerShape(6.dp)

/** A settings row; the lambda after the brackets is the tap. [icon] shows only when the app has its own drawing for it. */
@Composable
fun SettingPiece(icon: ImageVector?, title: String, detail: String?, trailing: (@Composable () -> Unit)? = null, onClick: (() -> Unit)? = null) {
    val drawing = icon?.let { drawnIcon(it.name) }
    PieceRow(InnerPiece, title, detail, drawing, drawing?.let(::drawingHue) ?: Hue.LABS, onClick = onClick, trailing = trailing)
}

/** A settings row with a switch. With [onClick] the row opens something and only the switch switches. */
@Composable
fun SwitchPiece(icon: ImageVector?, title: String, detail: String?, checked: Boolean, onClick: (() -> Unit)? = null, onChange: (Boolean) -> Unit) {
    val drawing = icon?.let { drawnIcon(it.name) }
    PieceRow(
        InnerPiece, title, detail, drawing, drawing?.let(::drawingHue) ?: Hue.LABS,
        if (onClick == null) Modifier.toggleable(checked, role = Role.Switch, onValueChange = onChange) else Modifier, onClick, wrap = false,
    ) { SanoSwitch(checked, if (onClick == null) null else onChange, if (onClick == null) Modifier else Modifier.semantics { contentDescription = title }) }
}

/** The top of every page below the four tabs: back, then the page's name. */
@Composable
fun PageTop(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) = Row(
    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    SanoIconWell(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack)
    Text(title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f).semantics { heading() })
    actions()
}

/** A tick on a disc, for lists where several things can be chosen. The row around it carries the meaning for screen readers. */
@Composable
fun TickDisc(checked: Boolean, enabled: Boolean = true) {
    val scheme = MaterialTheme.colorScheme
    Canvas(Modifier.size(28.dp)) {
        val u = size.width / 28f
        if (checked) {
            drawCircle(scheme.primary)
            drawLine(scheme.onPrimary, Offset(8 * u, 14.5f * u), Offset(12.2f * u, 18.6f * u), 3 * u, StrokeCap.Round)
            drawLine(scheme.onPrimary, Offset(12.2f * u, 18.6f * u), Offset(20 * u, 10 * u), 3 * u, StrokeCap.Round)
        } else drawCircle(scheme.outline.copy(alpha = if (enabled) 1f else 0.4f), 12.5f * u, style = Stroke(2.5f * u))
    }
}

/** Block for the one thing a screen is about. */
@Composable
fun HeroCard(modifier: Modifier = Modifier, contentPadding: PaddingValues = PaddingValues(20.dp), content: @Composable ColumnScope.() -> Unit) =
    SanoCard(modifier, contentPadding = contentPadding, content = content)

/** An icon standing directly on its surface. Health subjects use the app's own drawings. */
@Composable
fun IconBadge(icon: ImageVector, tint: Color, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val drawn = drawnIcon(icon.name)
    val hue = Hue.of(tint)
    when {
        drawn != null && hue != null -> VitaIcon(drawn, hue, modifier, size)
        drawn != null -> VitaGlyph(drawn, tint, modifier, size)
        else -> Box(modifier.size(size), contentAlignment = Alignment.Center) { Icon(icon, null, tint = tint.legible(), modifier = Modifier.size(size * 0.75f)) }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(start = 4.dp, top = 10.dp).heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
        if (action != null && onAction != null) {
            TextButton(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) { Text(action, style = MaterialTheme.typography.labelLarge) }
        }
    }
}

/** Small label in the colour of its subject. */
@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val c = Hue.of(color)?.colors
    val bg = c?.fill ?: MaterialTheme.colorScheme.surfaceVariant
    val fg = c?.onFill ?: MaterialTheme.colorScheme.onSurface
    Row(modifier.clip(CircleShape).background(bg).padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(16.dp))
        Text(text, color = fg, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** Every button is a capsule of solid colour. */
@Composable
fun CapsuleButton(
    text: String, onClick: () -> Unit, container: Color, content: Color, modifier: Modifier = Modifier, icon: ImageVector? = null,
    enabled: Boolean = true, height: Dp = 56.dp, outline: Color? = null, padding: Dp = 22.dp,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val fg = if (enabled) content else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier.heightIn(min = maxOf(height, if (LocalSimpleMode.current) 60.dp else 48.dp)).sanoPress(pressed && enabled, scaleDown = 0.98f)
            .clip(CircleShape).background(if (enabled) container else MaterialTheme.colorScheme.surfaceVariant)
            .then(if (outline != null) Modifier.border(2.dp, outline, CircleShape) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, interactionSource = interaction, indication = LocalIndication.current) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onClick()
            }
            .padding(horizontal = padding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) { Icon(icon, null, tint = fg, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, color = fg, style = if (height < 56.dp) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
    }
}

/** The main action on a screen. */
@Composable
fun SanoPrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, height: Dp = 56.dp) =
    CapsuleButton(text, onClick, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary, modifier, icon, enabled, height)

/** Any other action. */
@Composable
fun SanoTonalButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, height: Dp = 48.dp) =
    CapsuleButton(text, onClick, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurface, modifier, icon, enabled, height)

/** A choice. Chosen ones are filled and carry a tick, so colour is never the only sign. */
@Composable
fun SanoChoicePill(
    text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, accent: Color? = null, icon: ImageVector? = null, count: String? = null,
) {
    val hue = accent?.let(Hue::of)?.colors
    val bg = if (selected) hue?.fill ?: MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (selected) hue?.onFill ?: MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val haptic = LocalHapticFeedback.current
    Row(
        modifier.heightIn(min = if (LocalSimpleMode.current) 56.dp else 48.dp).clip(CircleShape).background(bg)
            .selectable(selected, role = Role.Button) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onClick() }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (selected || icon != null) Icon(if (selected) Icons.Rounded.Check else icon!!, null, tint = fg, modifier = Modifier.size(20.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = fg)
        if (count != null) Text(count, style = MaterialTheme.typography.labelMedium, color = fg)
    }
}

/** Same as [SanoChoicePill], for places that pass their label as content. */
@Composable
fun ChoiceChip(selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, label: @Composable () -> Unit) {
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Row(
        modifier.padding(vertical = 4.dp).heightIn(min = if (LocalSimpleMode.current) 56.dp else 48.dp).clip(CircleShape)
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .selectable(selected, role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (selected) Icon(Icons.Rounded.Check, null, tint = fg, modifier = Modifier.size(20.dp))
        CompositionLocalProvider(LocalContentColor provides fg) { ProvideTextStyle(MaterialTheme.typography.labelLarge, label) }
    }
}

/** Switch drawn from the tablet: a tick when on, a score line when off. */
@Composable
fun SanoSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val x by animateFloatAsState(if (checked) 1f else 0f, tween(140), label = "switch")
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier.then(if (onCheckedChange != null) Modifier.size(56.dp, 48.dp).toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange) else Modifier.size(56.dp, 32.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(56.dp, 32.dp)) {
            val r = size.height / 2
            drawRoundRect(if (checked) scheme.primary else scheme.surfaceVariant, cornerRadius = CornerRadius(r))
            val line = 2.dp.toPx()
            if (!checked) drawRoundRect(scheme.outline, Offset(line / 2, line / 2), Size(size.width - line, size.height - line), CornerRadius(r - line / 2), style = Stroke(line))
            val c = Offset(r + x * (size.width - 2 * r), r)
            drawCircle(if (checked) scheme.onPrimary else scheme.outline, 11.dp.toPx(), c)
            val mark = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            fun at(dx: Float, dy: Float) = Offset(c.x + dx.dp.toPx(), c.y + dy.dp.toPx())
            if (checked) {
                drawPath(Path().apply { at(-4.5f, 0.5f).let { moveTo(it.x, it.y) }; at(-1.5f, 3.5f).let { lineTo(it.x, it.y) }; at(4.5f, -3.5f).let { lineTo(it.x, it.y) } }, scheme.primary, style = mark)
            } else drawLine(scheme.surfaceVariant, at(-3.5f, 3.5f), at(3.5f, -3.5f), mark.width, StrokeCap.Round)
        }
    }
}

/** Round icon-only button. */
@Composable
fun SanoIconWell(icon: ImageVector, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) = Box(
    modifier.size(if (LocalSimpleMode.current) 56.dp else 48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface)
        .clickable(enabled = enabled, role = Role.Button, onClickLabel = contentDescription, onClick = onClick),
    contentAlignment = Alignment.Center,
) { Icon(icon, contentDescription, tint = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline, modifier = Modifier.size(24.dp)) }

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
fun LinearMeter(progress: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 10.dp, track: Color = MaterialTheme.colorScheme.surfaceContainerHighest) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(650, easing = FastOutSlowInEasing), label = "meter")
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(track)) {
        if (p > 0f) Box(Modifier.fillMaxWidth(p).height(height).clip(CircleShape).background(color))
    }
}

/**
 * Calibrated clinical reference-range horizontal gauge replacing basic progress bars:
 * displays distinct Low / Normal / High range bands, animated marker position, and crisp bound ticks.
 */
@Composable
fun ClinicalRangeGauge(
    value: Double,
    low: Double?,
    high: Double?,
    indicatorColor: Color,
    modifier: Modifier = Modifier,
    showBounds: Boolean = true,
) {
    val (minDomain, maxDomain) = when {
        low != null && high != null -> {
            val span = (high - low).coerceAtLeast(0.01)
            (low - span * 0.48) to (high + span * 0.48)
        }
        high != null -> 0.0 to (high * 1.48).coerceAtLeast(1.0)
        low != null -> 0.0 to (low * 2.0).coerceAtLeast(1.0)
        else -> 0.0 to 1.0
    }
    val total = (maxDomain - minDomain).coerceAtLeast(0.001)
    val safeStartFrac = ((low ?: minDomain) - minDomain).toFloat().div(total.toFloat()).coerceIn(0f, 1f)
    val safeEndFrac = ((high ?: maxDomain) - minDomain).toFloat().div(total.toFloat()).coerceIn(safeStartFrac, 1f)
    val targetFrac = ((value - minDomain) / total).toFloat().coerceIn(0.04f, 0.96f)

    val markerFrac by animateFloatAsState(
        targetValue = targetFrac,
        animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing),
        label = "gaugeMarker",
    )

    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val warningBand = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f)
    val safeBand = Sano.extras.success.copy(alpha = if (Sano.extras.isDark) 0.30f else 0.22f)
    val safeTick = Sano.extras.success.copy(alpha = 0.7f)
    val borderColor = MaterialTheme.colorScheme.surfaceContainer

    Column(modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(20.dp)) {
            val barH = 8.dp.toPx()
            val cy = size.height / 2f
            val barTop = cy - barH / 2f
            val r = CornerRadius(barH / 2f, barH / 2f)

            drawRoundRect(color = trackColor, topLeft = Offset(0f, barTop), size = Size(size.width, barH), cornerRadius = r)

            if (low != null || high != null) {
                val leftPx = size.width * safeStartFrac
                val rightPx = size.width * safeEndFrac
                if (low != null && leftPx > 2f) {
                    drawRoundRect(color = warningBand, topLeft = Offset(0f, barTop), size = Size(leftPx, barH), cornerRadius = r)
                }
                if (high != null && size.width - rightPx > 2f) {
                    drawRoundRect(color = warningBand, topLeft = Offset(rightPx, barTop), size = Size(size.width - rightPx, barH), cornerRadius = r)
                }
                if (rightPx > leftPx) {
                    drawRoundRect(color = safeBand, topLeft = Offset(leftPx, barTop), size = Size(rightPx - leftPx, barH), cornerRadius = r)
                }
                if (low != null) {
                    drawLine(safeTick, Offset(leftPx, barTop - 2.dp.toPx()), Offset(leftPx, barTop + barH + 2.dp.toPx()), strokeWidth = 1.4.dp.toPx(), cap = StrokeCap.Round)
                }
                if (high != null) {
                    drawLine(safeTick, Offset(rightPx, barTop - 2.dp.toPx()), Offset(rightPx, barTop + barH + 2.dp.toPx()), strokeWidth = 1.4.dp.toPx(), cap = StrokeCap.Round)
                }
            }

            val dotX = size.width * markerFrac
            drawCircle(color = borderColor, radius = 6.dp.toPx(), center = Offset(dotX, cy))
            drawCircle(color = indicatorColor, radius = 4.2.dp.toPx(), center = Offset(dotX, cy))
        }

        if (showBounds && (low != null || high != null)) {
            Row(Modifier.fillMaxWidth().padding(top = 1.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = low?.let { "Low < ${formatBound(it)}" } ?: "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (low != null && high != null) "Normal" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = Sano.extras.success,
                )
                Text(
                    text = high?.let { "High > ${formatBound(it)}" } ?: "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun formatBound(v: Double): String {
    val s = String.format(java.util.Locale.getDefault(), "%.2f", v)
    return if (s.contains('.')) s.trimEnd('0').trimEnd('.') else s
}

/** Backwards-compatible alias delegating cleanly to [ClinicalRangeGauge]. */
@Composable
fun LabRangeBar(
    value: Double,
    low: Double?,
    high: Double?,
    indicatorColor: Color,
    modifier: Modifier = Modifier,
) = ClinicalRangeGauge(
    value = value,
    low = low,
    high = high,
    indicatorColor = indicatorColor,
    modifier = modifier,
    showBounds = true,
)

/** Latest value of one reading in the colour of its subject, with a small line of the recent ones. Without a reading it stays plain. */
@Composable
fun ReadingTile(
    title: String, icon: String, hue: Hue, value: String?, unit: String, status: String, modifier: Modifier = Modifier, series: List<Float> = emptyList(), onClick: () -> Unit,
) {
    val has = value != null
    val fg = if (has) hue.colors.onFill else MaterialTheme.colorScheme.onSurface
    SanoCard(modifier, onClick, PaddingValues(horizontal = 16.dp, vertical = 14.dp), if (has) hue.colors.fill else MaterialTheme.colorScheme.surface) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = fg, modifier = Modifier.weight(1f))
            VitaIcon(icon, hue, size = 30.dp, onFill = has)
        }
        if (has) {
            Row(Modifier.padding(top = 4.dp)) {
                Text(value!!, style = KairoMetrics.metricCard, color = fg, modifier = Modifier.alignByBaseline(), maxLines = 1)
                if (unit.isNotEmpty()) Text(" $unit", style = KairoMetrics.metricUnit, color = fg, modifier = Modifier.alignByBaseline(), maxLines = 1)
            }
            if (series.size >= 3) Canvas(Modifier.fillMaxWidth().padding(vertical = 6.dp).height(26.dp)) {
                val lo = series.min(); val span = (series.max() - lo).coerceAtLeast(0.001f)
                val r = 5.dp.toPx()
                val pts = series.mapIndexed { i, v -> Offset(r + i * (size.width - 2 * r) / (series.size - 1), r + (1 - (v - lo) / span) * (size.height - 2 * r)) }
                pts.zipWithNext { p, q -> drawLine(fg, p, q, 3.dp.toPx(), StrokeCap.Round) }
                drawCircle(fg, r, pts.last())
            }
        }
        Text(status, style = MaterialTheme.typography.bodyMedium, color = if (has) fg else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Ring of solid colour. */
@Composable
fun ProgressRing(
    progress: Float,
    colors: List<Color>,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 16.dp,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(600, easing = FastOutSlowInEasing), label = "ring")
    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = strokeWidth.toPx()
            val box = Size(size.width - w, size.height - w)
            val at = Offset(w / 2, w / 2)
            drawArc(trackColor, 0f, 360f, false, at, box, style = Stroke(w))
            if (p > 0f) drawArc(colors.first(), -90f, 360f * p, false, at, box, style = Stroke(w, cap = StrokeCap.Round))
        }
        content()
    }
}

@Composable
fun RowScope.Weighted(weight: Float = 1f, content: @Composable BoxScope.() -> Unit) =
    Box(Modifier.weight(weight), content = content)

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    scene: KairoEmptyScene? = null,
    accent: Color = MaterialTheme.colorScheme.primary,
) {
    Column(modifier.fillMaxWidth().padding(vertical = 22.dp, horizontal = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (scene != null) {
            VitaPicture(scene.picture, Modifier.size(140.dp))
        } else {
            IconBadge(icon, accent, size = 50.dp)
        }
        Spacer(Modifier.height(10.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun HSpace(w: Dp) = Spacer(Modifier.width(w))

@Composable
fun VSpace(h: Dp) = Spacer(Modifier.height(h))
