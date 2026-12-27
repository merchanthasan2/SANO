package com.sano.fasting.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sano.fasting.domain.Format
import com.sano.fasting.ui.theme.Brand
import com.sano.fasting.ui.theme.KairoMetrics
import com.sano.fasting.ui.theme.LocalDarkSurface
import com.sano.fasting.ui.theme.LocalSimpleMode
import com.sano.fasting.ui.theme.Sano
import com.sano.fasting.ui.theme.legible
import kotlin.math.cos
import kotlin.math.sin

/** Elevated frosted-glass card with crisp top specular rim and tactile spring feedback when clickable. */
@Composable
fun SanoCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    color: Color = Sano.extras.cardGlass,
    accent: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    val extras = Sano.extras
    val rimBrush = Brush.verticalGradient(
        listOf(
            if (accent != null) accent.copy(alpha = if (extras.isDark) 0.44f else 0.30f) else extras.cardRimTop,
            if (accent != null) accent.copy(alpha = 0.08f) else extras.cardRimBottom,
        ),
    )
    val surfaceBg = if (accent != null) {
        Brush.verticalGradient(listOf(accent.copy(alpha = if (extras.isDark) 0.11f else 0.065f), color))
    } else {
        Brush.verticalGradient(listOf(color, color))
    }

    if (onClick != null) {
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        val haptic = LocalHapticFeedback.current
        Box(
            modifier = modifier
                .sanoPress(pressed, scaleDown = 0.98f)
                .clip(shape)
                .background(surfaceBg, shape)
                .border(0.9.dp, rimBrush, shape)
                .clickable(interactionSource = interaction, indication = null) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
        ) {
            Column(Modifier.padding(contentPadding), content = content)
        }
    } else {
        Box(
            modifier = modifier
                .clip(shape)
                .background(surfaceBg, shape)
                .border(0.9.dp, rimBrush, shape),
        ) {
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
    val shape = RoundedCornerShape(24.dp)
    val rimBrush = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = 0.22f),
            Color.White.copy(alpha = 0.06f),
        ),
    )
    Box(
        modifier = modifier
            .shadow(
                elevation = if (Sano.extras.isDark) 12.dp else 10.dp,
                shape = shape,
                ambientColor = Brand.Teal.copy(alpha = 0.28f),
                spotColor = Brand.ForestDeep.copy(alpha = 0.40f),
            )
            .clip(shape)
            .background(Sano.extras.hero, shape)
            .border(1.dp, rimBrush, shape),
    ) {
        CompositionLocalProvider(LocalContentColor provides Sano.extras.heroContent, LocalDarkSurface provides true) {
            Column(Modifier.padding(contentPadding), content = content)
        }
    }
}

@Composable
fun IconBadge(icon: ImageVector, tint: Color, modifier: Modifier = Modifier, size: Dp = 38.dp) {
    @Suppress("NAME_SHADOWING") val tint = tint.legible()
    val shape = RoundedCornerShape(size * 0.30f)
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(tint.copy(alpha = if (Sano.extras.isDark) 0.16f else 0.12f))
            .border(0.8.dp, tint.copy(alpha = 0.28f), shape),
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
    @Suppress("NAME_SHADOWING") val color = color.legible()
    Row(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.13f))
            .border(0.7.dp, color.copy(alpha = 0.22f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = color, modifier = Modifier.size(14.dp))
        Text(text, color = color, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** Tier 1 Primary CTA button: spring press physics, specular top edge & sweeping sheen. */
@Composable
fun SanoPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    colors: List<Color> = Sano.extras.fastColors,
    contentColor: Color? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = 50.dp,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(16.dp)
    val startColor = colors.first()
    val endColor = colors.last()
    val fg = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
        contentColor != null -> contentColor
        colors == Sano.extras.fastColors -> if (Sano.extras.isDark) Color(0xFF06291F) else Color.White
        else -> Color(0xFF0F1916)
    }
    val bgBrush = if (enabled) {
        Brush.linearGradient(listOf(startColor, endColor))
    } else {
        Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.surfaceContainerHighest,
                MaterialTheme.colorScheme.surfaceContainerHighest,
            ),
        )
    }
    val rimBrush = Brush.verticalGradient(
        listOf(
            if (enabled) Color.White.copy(alpha = 0.36f) else Color.Transparent,
            Color.Black.copy(alpha = if (enabled) 0.12f else 0f),
        ),
    )

    Box(
        modifier = modifier
            .heightIn(min = maxOf(height, if (LocalSimpleMode.current) 60.dp else 48.dp))
            .sanoPress(pressed && enabled, scaleDown = 0.965f)
            .then(
                if (enabled) {
                    Modifier.shadow(
                        elevation = 8.dp,
                        shape = shape,
                        ambientColor = endColor.copy(alpha = 0.35f),
                        spotColor = startColor.copy(alpha = 0.32f),
                    )
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .background(bgBrush, shape)
            .kairoSpecularSweep(enabled = enabled, periodMs = 4600)
            .border(0.9.dp, rimBrush, shape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interaction,
                indication = null,
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, color = fg, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        }
    }
}

/** Backwards-compatible alias delegating directly to [SanoPrimaryButton]. */
@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    colors: List<Color> = Sano.extras.fastColors,
    contentColor: Color? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) = SanoPrimaryButton(
    text = text,
    onClick = onClick,
    modifier = modifier,
    colors = colors,
    contentColor = contentColor,
    icon = icon,
    enabled = enabled,
)

/** Tier 2 Secondary Tonal Action button with hairline perimeter border and spring feedback. */
@Composable
fun SanoTonalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = 46.dp,
    onHeroSurface: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(15.dp)

    val bg = when {
        !enabled -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f)
        onHeroSurface -> Color.White.copy(alpha = 0.13f)
        else -> accent.copy(alpha = if (Sano.extras.isDark) 0.16f else 0.11f)
    }
    val fg = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
        onHeroSurface -> Color.White
        else -> accent.legible()
    }
    val borderColor = when {
        !enabled -> MaterialTheme.colorScheme.outlineVariant
        onHeroSurface -> Color.White.copy(alpha = 0.24f)
        else -> accent.copy(alpha = 0.28f)
    }

    Box(
        modifier = modifier
            .heightIn(min = maxOf(height, if (LocalSimpleMode.current) 60.dp else 48.dp))
            .sanoPress(pressed && enabled, scaleDown = 0.965f)
            .clip(shape)
            .background(bg, shape)
            .border(0.9.dp, borderColor, shape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interaction,
                indication = null,
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(icon, null, tint = fg, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(7.dp))
            }
            Text(text, color = fg, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        }
    }
}

/** Dual-segment Hero Split CTA button (`Primary Action | Options Arrow`). */
@Composable
fun SanoSplitButton(
    text: String,
    onPrimaryClick: () -> Unit,
    onSecondaryClick: () -> Unit,
    modifier: Modifier = Modifier,
    colors: List<Color> = Sano.extras.fastColors,
    icon: ImageVector? = null,
    secondaryDesc: String = "More options",
) {
    val startColor = colors.first()
    val endColor = colors.last()
    val fg = if (colors == Sano.extras.fastColors && Sano.extras.isDark) Color(0xFF06291F)
    else if (colors == Sano.extras.fastColors) Color.White
    else Color(0xFF0F1916)
    val interactionPrimary = remember { MutableInteractionSource() }
    val pressedPrimary by interactionPrimary.collectIsPressedAsState()
    val interactionSecondary = remember { MutableInteractionSource() }
    val pressedSecondary by interactionSecondary.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(16.dp)

    Row(
        modifier = modifier
            .height(if (LocalSimpleMode.current) 64.dp else 54.dp)
            .shadow(8.dp, shape, ambientColor = endColor.copy(alpha = 0.35f), spotColor = startColor.copy(alpha = 0.3f))
            .clip(shape)
            .background(Brush.linearGradient(listOf(startColor, endColor)), shape)
            .kairoSpecularSweep(periodMs = 4800)
            .border(0.9.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.36f), Color.Black.copy(alpha = 0.12f))), shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .sanoPress(pressedPrimary, scaleDown = 0.975f)
                .clickable(interactionSource = interactionPrimary, indication = null) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPrimaryClick()
                }
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, color = fg, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        }
        Box(Modifier.width(1.dp).height(24.dp).background(fg.copy(alpha = 0.22f)))
        Box(
            modifier = Modifier
                .width(50.dp)
                .fillMaxHeight()
                .sanoPress(pressedSecondary, scaleDown = 0.93f)
                .semantics { contentDescription = secondaryDesc }
                .clickable(interactionSource = interactionSecondary, indication = null) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSecondaryClick()
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.KeyboardArrowDown, null, tint = fg, modifier = Modifier.size(22.dp))
        }
    }
}

/** Tactile pill chip with 48dp accessible touch height, spring squeeze, and active border glow. */
@Composable
fun SanoChoicePill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    leadingDot: Color? = null,
    count: String? = null,
    icon: ImageVector? = null,
    onDarkSurface: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val pillShape = RoundedCornerShape(19.dp)

    val container by animateColorAsState(
        targetValue = when {
            selected && onDarkSurface -> accent.copy(alpha = 0.28f)
            selected -> accent.copy(alpha = if (Sano.extras.isDark) 0.22f else 0.14f)
            onDarkSurface -> Color.White.copy(alpha = 0.08f)
            else -> MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = tween(180),
        label = "pillBg",
    )
    val border by animateColorAsState(
        targetValue = when {
            selected -> accent.copy(alpha = if (Sano.extras.isDark) 0.72f else 0.58f)
            onDarkSurface -> Color.White.copy(alpha = 0.14f)
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = tween(180),
        label = "pillBorder",
    )
    val contentColor = when {
        selected -> if (onDarkSurface) Color.White else accent.legible()
        onDarkSurface -> Color.White.copy(alpha = 0.85f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = if (LocalSimpleMode.current) 56.dp else 48.dp)
            .sanoPress(pressed, scaleDown = 0.945f)
            .clickable(interactionSource = interaction, indication = null) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 38.dp)
                .clip(pillShape)
                .background(container, pillShape)
                .border(1.dp, border, pillShape)
                .padding(horizontal = 13.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (leadingDot != null) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(leadingDot))
            }
            if (icon != null) {
                Icon(icon, null, tint = contentColor, modifier = Modifier.size(15.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (count != null) {
                Text(
                    text = count,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.78f),
                )
            }
        }
    }
}

/** Calibrated 38dp bordered icon well inside a 48dp touch area with spring feedback. */
@Composable
fun SanoIconWell(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    badgeDot: Color? = null,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val wellShape = RoundedCornerShape(12.dp)

    Box(
        modifier = modifier
            .size(if (LocalSimpleMode.current) 56.dp else 48.dp)
            .sanoPress(pressed && enabled, scaleDown = 0.90f)
            .semantics { if (contentDescription != null) this.contentDescription = contentDescription }
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interaction,
                indication = null,
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(38.dp)
                .clip(wellShape)
                .background(containerColor, wellShape)
                .border(0.9.dp, borderColor, wellShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (enabled) tint else tint.copy(alpha = 0.35f),
                modifier = Modifier.size(19.dp),
            )
            if (badgeDot != null) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(badgeDot),
                )
            }
        }
    }
}

enum class DoseVisualState { UPCOMING, DUE_NOW, OVERDUE, TAKEN, SKIPPED }

/**
 * Tactile 48dp hit target around a 32dp animated 5-state ring button:
 * - TAKEN draws an animated PathMeasure checkmark + subtle pop burst
 * - DUE_NOW pulses with an ambient radar halo
 * - OVERDUE highlights in soft coral
 * - SKIPPED shows calm neutral dash
 * Single tap completes / toggles; long press skips.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DoseStatusRingButton(
    state: DoseVisualState,
    accent: Color,
    onTap: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val pulse by rememberKairoPulse(periodMs = 2200, min = 0.85f, max = 1.18f, label = "dosePulse")
    val checkProgress by animateFloatAsState(
        targetValue = if (state == DoseVisualState.TAKEN) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium),
        label = "doseCheck",
    )
    val checkPath = remember { Path() }
    val drawnPath = remember { Path() }
    val pathMeasure = remember { PathMeasure() }

    val overdueColor = MaterialTheme.colorScheme.error
    val neutralOutline = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    val checkInk = if (Sano.extras.isDark) Color(0xFF06291F) else Color.White
    val skippedBg = MaterialTheme.colorScheme.surfaceContainerHighest
    val skippedInk = MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .size(48.dp)
            .sanoPress(pressed, scaleDown = 0.88f)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onTap()
                },
                onLongClick = {
                    if (onLongPress != null) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPress()
                    }
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Spacer(
            Modifier
                .size(34.dp)
                .drawWithCache {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val r = 13.5.dp.toPx()
                    val activeRingStroke = Stroke(2.2.dp.toPx())
                    val checkStroke = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val idleStroke = Stroke(width = 1.6.dp.toPx())

                    onDrawBehind {
                        when (state) {
                            DoseVisualState.DUE_NOW -> {
                                drawCircle(
                                    color = accent.copy(alpha = (0.34f / pulse).coerceIn(0.06f, 0.35f)),
                                    radius = r * pulse * 1.14f,
                                    center = Offset(cx, cy),
                                )
                                drawCircle(color = accent.copy(alpha = 0.14f), radius = r, center = Offset(cx, cy))
                                drawCircle(color = accent, radius = r, center = Offset(cx, cy), style = activeRingStroke)
                                drawCircle(color = accent, radius = 3.5.dp.toPx(), center = Offset(cx, cy))
                            }
                            DoseVisualState.OVERDUE -> {
                                drawCircle(
                                    color = overdueColor.copy(alpha = 0.24f),
                                    radius = r * pulse * 1.06f,
                                    center = Offset(cx, cy),
                                )
                                drawCircle(color = overdueColor.copy(alpha = 0.16f), radius = r, center = Offset(cx, cy))
                                drawCircle(color = overdueColor, radius = r, center = Offset(cx, cy), style = activeRingStroke)
                                drawLine(overdueColor, Offset(cx, cy - 4.dp.toPx()), Offset(cx, cy + 1.5.dp.toPx()), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                                drawCircle(overdueColor, radius = 1.2.dp.toPx(), center = Offset(cx, cy + 4.8.dp.toPx()))
                            }
                            DoseVisualState.TAKEN -> {
                                drawCircle(color = accent, radius = r, center = Offset(cx, cy))
                                checkPath.reset()
                                checkPath.moveTo(cx - 5.2.dp.toPx(), cy + 0.3.dp.toPx())
                                checkPath.lineTo(cx - 1.3.dp.toPx(), cy + 4.4.dp.toPx())
                                checkPath.lineTo(cx + 5.8.dp.toPx(), cy - 4.2.dp.toPx())
                                pathMeasure.setPath(checkPath, false)
                                drawnPath.reset()
                                pathMeasure.getSegment(0f, pathMeasure.length * checkProgress, drawnPath, true)
                                drawPath(drawnPath, color = checkInk, style = checkStroke)
                            }
                            DoseVisualState.SKIPPED -> {
                                drawCircle(color = skippedBg, radius = r, center = Offset(cx, cy))
                                drawLine(
                                    color = skippedInk,
                                    start = Offset(cx - 4.5.dp.toPx(), cy),
                                    end = Offset(cx + 4.5.dp.toPx(), cy),
                                    strokeWidth = 2.dp.toPx(),
                                    cap = StrokeCap.Round,
                                )
                            }
                            DoseVisualState.UPCOMING -> {
                                drawCircle(color = neutralOutline.copy(alpha = 0.25f), radius = r, center = Offset(cx, cy))
                                drawCircle(color = neutralOutline, radius = r, center = Offset(cx, cy), style = idleStroke)
                            }
                        }
                    }
                },
        )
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
            drawCircle(color = indicatorColor.copy(alpha = 0.28f), radius = 8.5.dp.toPx(), center = Offset(dotX, cy))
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

/**
 * Biometric focal card pairing a calibrated tabular number + status dot with a draw-on Bezier area sparkline.
 */
@Composable
fun VitalSparkCard(
    title: String,
    value: String,
    unit: String,
    series: List<Float>,
    accent: Color,
    modifier: Modifier = Modifier,
    statusLabel: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(series) {
        reveal.snapTo(0f)
        reveal.animateTo(1f, tween(durationMillis = 680, easing = FastOutSlowInEasing))
    }
    val pulse by rememberKairoPulse(periodMs = 2400, min = 0.85f, max = 1.25f, label = "sparkDot")
    val linePath = remember { Path() }
    val areaPath = remember { Path() }
    val drawnLine = remember { Path() }
    val pathMeasure = remember { PathMeasure() }

    SanoCard(modifier = modifier, onClick = onClick, contentPadding = PaddingValues(14.dp), accent = accent) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(accent))
            Spacer(Modifier.width(6.dp))
            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            KairoRollingText(
                text = value,
                style = KairoMetrics.metricCard,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (unit.isNotBlank()) {
                Spacer(Modifier.width(4.dp))
                Text(unit, style = KairoMetrics.metricUnit, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 3.dp))
            }
        }
        if (statusLabel != null) {
            Text(statusLabel, style = MaterialTheme.typography.labelSmall, color = accent.legible(), minLines = 2, maxLines = 2)
        }
    Spacer(Modifier.height(8.dp))
        val fallbackSeries = remember { listOf(0.5f, 0.5f) }
        val pts = if (series.size >= 2) series else fallbackSeries
        val areaColors = remember(accent) { listOf(accent.copy(alpha = 0.24f), Color.Transparent) }

        Spacer(
            Modifier
                .fillMaxWidth()
                .height(34.dp)
                .drawWithCache {
                    val minV = pts.minOrNull() ?: 0f
                    val maxV = pts.maxOrNull() ?: 1f
                    val span = (maxV - minV).coerceAtLeast(0.001f)
                    val w = size.width
                    val h = size.height
                    val padY = 4.dp.toPx()
                    val usableH = (h - padY * 2f).coerceAtLeast(2f)
                    val lineStroke = Stroke(2.dp.toPx(), cap = StrokeCap.Round)
                    val areaBrush = Brush.verticalGradient(areaColors)

                    linePath.reset()
                    areaPath.reset()
                    var prevX = 0f
                    var prevY = 0f
                    var lastX = 0f
                    var lastY = 0f
                    val denom = (pts.size - 1).coerceAtLeast(1)

                    for (i in pts.indices) {
                        val x = (i.toFloat() / denom) * w
                        val norm = ((pts[i] - minV) / span).coerceIn(0f, 1f)
                        val y = padY + (1f - norm) * usableH
                        if (i == 0) {
                            linePath.moveTo(x, y)
                            areaPath.moveTo(x, h)
                            areaPath.lineTo(x, y)
                        } else {
                            val midX = (prevX + x) / 2f
                            linePath.cubicTo(midX, prevY, midX, y, x, y)
                            areaPath.cubicTo(midX, prevY, midX, y, x, y)
                        }
                        prevX = x
                        prevY = y
                        lastX = x
                        lastY = y
                    }
                    areaPath.lineTo(lastX, h)
                    areaPath.close()
                    pathMeasure.setPath(linePath, false)
                    val totalLen = pathMeasure.length
                    val dotOuter = 5.dp.toPx()
                    val dotInner = 2.8.dp.toPx()

                    onDrawBehind {
                        val p = reveal.value
                        drawPath(areaPath, brush = areaBrush, alpha = p)
                        drawnLine.reset()
                        pathMeasure.getSegment(0f, totalLen * p, drawnLine, true)
                        drawPath(drawnLine, color = accent, style = lineStroke)
                        if (p > 0.85f) {
                            val last = Offset(lastX, lastY)
                            drawCircle(color = accent.copy(alpha = 0.28f), radius = dotOuter * pulse, center = last)
                            drawCircle(color = accent, radius = dotInner, center = last)
                        }
                    }
                },
        )
    }
}

/**
 * Precision gauge with subtle ticks, smooth gradient arc, luminous comet tip, and stage markers.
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
    val ringColors = remember(colors) { if (colors.size >= 2) colors + colors.first() else colors }

    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        Spacer(
            Modifier
                .fillMaxSize()
                .drawWithCache {
                    val stroke = strokeWidth.toPx()
                    val inset = stroke / 2 + 4.dp.toPx()
                    val arcSize = Size((size.width - inset * 2).coerceAtLeast(1f), (size.height - inset * 2).coerceAtLeast(1f))
                    val topLeft = Offset(inset, inset)
                    val radius = arcSize.width / 2
                    val tickOuter = radius - stroke / 2 - 7.dp.toPx()
                    val baseTrackStroke = Stroke(stroke)
                    val roundArcStroke = Stroke(stroke, cap = StrokeCap.Round)
                    val sweepCenter = Offset(size.width / 2f, size.height / 2f)
                    val sweepBrush = if (ringColors.size >= 2) Brush.sweepGradient(ringColors, sweepCenter) else null
                    val majorLen = 7.dp.toPx()
                    val minorLen = 3.dp.toPx()
                    val tickW = 1.25.dp.toPx()

                    onDrawBehind {
                        for (i in 0 until 60) {
                            val a = Math.toRadians(i * 6.0 - 90)
                            val cosA = cos(a).toFloat()
                            val sinA = sin(a).toFloat()
                            val len = if (i % 5 == 0) majorLen else minorLen
                            drawLine(
                                tickColor.copy(alpha = if (i % 5 == 0) tickColor.alpha else tickColor.alpha * 0.45f),
                                Offset(center.x + (tickOuter - len) * cosA, center.y + (tickOuter - len) * sinA),
                                Offset(center.x + tickOuter * cosA, center.y + tickOuter * sinA),
                                strokeWidth = tickW,
                                cap = StrokeCap.Round,
                            )
                        }
                        drawArc(trackColor, 0f, 360f, false, topLeft, arcSize, style = baseTrackStroke)
                        if (animated > 0f) {
                            rotate(-90f) {
                                if (sweepBrush != null) {
                                    drawArc(sweepBrush, 0f, 360f * animated, false, topLeft, arcSize, style = roundArcStroke)
                                } else {
                                    drawArc(colors.first(), 0f, 360f * animated, false, topLeft, arcSize, style = roundArcStroke)
                                }
                            }
                        }
                        for (i in markers.indices) {
                            val f = markers[i]
                            if (f in 0.001f..0.999f) {
                                val a = Math.toRadians(360.0 * f - 90)
                                val pos = Offset(center.x + radius * cos(a).toFloat(), center.y + radius * sin(a).toFloat())
                                drawCircle(if (f <= animated) Color.White.copy(alpha = 0.9f) else tickColor, radius = stroke * 0.16f, center = pos)
                            }
                        }
                        if (animated > 0f) {
                            val a = Math.toRadians(360.0 * animated - 90)
                            val pos = Offset(center.x + radius * cos(a).toFloat(), center.y + radius * sin(a).toFloat())
                            drawCircle(colors.last().copy(alpha = 0.35f), radius = stroke * 0.48f, center = pos)
                            drawCircle(Color.White, radius = stroke * 0.30f, center = pos)
                            drawCircle(colors.last(), radius = stroke * 0.17f, center = pos)
                        }
                    }
                },
        )
        content()
    }
}

@Composable
fun SettingRowIcon(icon: ImageVector, tint: Color) = IconBadge(icon, tint, size = 36.dp)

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
            KairoSpotEmptyScene(scene = scene, accent = accent, size = 84.dp)
        } else {
            IconBadge(icon, accent, size = 50.dp)
        }
        Spacer(Modifier.height(10.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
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
