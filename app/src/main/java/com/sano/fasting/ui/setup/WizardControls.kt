package com.sano.fasting.ui.setup

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sano.fasting.ui.components.BlockShape
import com.sano.fasting.ui.components.SegmentedChoice
import com.sano.fasting.ui.components.VitaIcon
import com.sano.fasting.ui.theme.Hue
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

private val TileShape = BlockShape

/** A full-width answer. Chosen answers get the colour block and a tick, so colour is never the only sign. */
@Composable
fun AnswerTile(
    text: String, hue: Hue, selected: Boolean, icon: String? = null, detail: String? = null,
    multi: Boolean = false, iconHue: Hue = hue, stacked: Boolean = false, modifier: Modifier = Modifier,
    shape: Shape = TileShape, trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val click = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onClick() }
    val on = if (selected) hue.colors.onFill else MaterialTheme.colorScheme.onSurface
    val box = modifier.fillMaxWidth().heightIn(min = 64.dp).clip(shape)
        .background(if (selected) hue.colors.fill else MaterialTheme.colorScheme.surface)
        .then(if (multi) Modifier.toggleable(selected, role = Role.Checkbox) { click() } else Modifier.selectable(selected, role = Role.RadioButton, onClick = click))
        .padding(horizontal = 16.dp, vertical = 12.dp)
    @Composable fun words(m: Modifier) = Column(m) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = on)
        if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium, color = if (selected) on else MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (stacked) Column(box, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) VitaIcon(icon, if (selected) hue else iconHue, size = 40.dp, onFill = selected)
            Spacer(Modifier.weight(1f))
            if (selected) Icon(Icons.Rounded.Check, null, tint = on)
        }
        words(Modifier)
    } else Row(box, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        if (icon != null) VitaIcon(icon, if (selected) hue else iconHue, size = 44.dp, onFill = selected)
        words(Modifier.weight(1f))
        if (trailing != null) trailing()
        if (selected) Icon(Icons.Rounded.Check, null, tint = on)
    }
}

/** Two tiles a row, equal heights; one a row when the text is very large. */
@Composable
fun <T> TileGrid(items: List<T>, tile: @Composable (T) -> Unit) {
    val columns = if (LocalDensity.current.fontScale > 1.35f) 1 else 2
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.chunked(columns).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { Box(Modifier.weight(1f).fillMaxHeight(), propagateMinConstraints = true) { tile(it) } }
                if (row.size < columns) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** Big square number buttons, four to a row. */
@Composable
fun NumberPad(numbers: List<Int>, value: Int?, hue: Hue, label: (Int) -> String, describe: (Int) -> String = label, columns: Int = 4, onPick: (Int) -> Unit) =
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        numbers.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { n ->
                    val on = n == value
                    Box(
                        Modifier.weight(1f).heightIn(min = 76.dp).clip(TileShape).background(if (on) hue.colors.fill else MaterialTheme.colorScheme.surface)
                            .selectable(on, role = Role.RadioButton) { onPick(n) }.semantics { contentDescription = describe(n) },
                        contentAlignment = Alignment.Center,
                    ) { Text(label(n), style = MaterialTheme.typography.headlineSmall, color = if (on) hue.colors.onFill else MaterialTheme.colorScheme.onSurface) }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }

/** Two taps, no keyboard: the decade, then the year. */
@Composable
fun BirthYearPicker(year: Int?, hue: Hue, onPick: (Int?) -> Unit) {
    val now = LocalDate.now().year
    var decade by rememberSaveable { mutableIntStateOf(year?.let { it / 10 * 10 } ?: 0) }
    if (decade == 0) {
        val first = (now - 100) / 10 * 10
        NumberPad((first..now step 10).toList(), null, hue, { "${it}s" }, columns = 3) { decade = it }
    } else {
        NumberPad((decade..decade + 9).filter { it <= now }, year, hue, { "$it" }, columns = 3, onPick = onPick)
        if (year != null) Text("$year, so ${now - year} this year", style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = { decade = 0; onPick(null) }) { Text("Different decade", style = MaterialTheme.typography.titleSmall) }
    }
}

@Composable
fun UnitSwitch(options: List<String>, selected: Int, onSelect: (Int) -> Unit) =
    SegmentedChoice(options.indices.toList(), selected, { options[it] }, onSelect)

/** A measuring tape: drag it, or use the buttons for one step at a time. */
@Composable
fun Ruler(value: Double, min: Double, max: Double, step: Double, hue: Hue, unit: String, label: (Double) -> String, major: Int = 10, tickLabel: (Double) -> String = { "${it.toInt()}" }, onChange: (Double) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val gap = with(LocalDensity.current) { 12.dp.toPx() }
    val ticks = ((max - min) / step).roundToInt()
    val now = ((value - min) / step).roundToInt().coerceIn(0, ticks)
    val current by rememberUpdatedState(now)
    val change by rememberUpdatedState(onChange)
    var rest by remember { mutableFloatStateOf(0f) }
    fun go(tick: Int) {
        val t = tick.coerceIn(0, ticks)
        if (t != current) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); change(min + t * step) }
    }
    val drag = rememberDraggableState { dx ->
        rest -= dx
        val moved = (rest / gap).toInt()
        if (moved != 0) { rest -= moved * gap; go(current + moved) }
    }
    val c = hue.colors
    val measurer = rememberTextMeasurer()
    val tickStyle = MaterialTheme.typography.titleSmall.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.onFill)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            StepButton(Icons.Rounded.Remove, "Less") { go(now - 1) }
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.Bottom) {
                Text(label(min + now * step), style = MaterialTheme.typography.displayLarge.copy(fontSize = 56.sp), textAlign = TextAlign.Center)
                if (unit.isNotEmpty()) Text(" $unit", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 5.dp))
            }
            StepButton(Icons.Rounded.Add, "More") { go(now + 1) }
        }
        Spacer(Modifier.height(16.dp))
        Box(
            Modifier.fillMaxWidth().height(104.dp).clip(RoundedCornerShape(20.dp)).background(c.fill)
                .draggable(drag, Orientation.Horizontal)
                .semantics {
                    progressBarRangeInfo = ProgressBarRangeInfo(now.toFloat(), 0f..ticks.toFloat(), ticks - 1)
                    stateDescription = "${label(min + now * step)} $unit"
                    setProgress { go(it.roundToInt()); true }
                },
        ) {
            Canvas(Modifier.fillMaxWidth().height(104.dp)) {
                val mid = size.width / 2
                val reach = (mid / gap).toInt() + 1
                // Count from zero, so the long marks land on round numbers.
                val zero = (min / step).roundToInt()
                for (t in (now - reach).coerceAtLeast(0)..(now + reach).coerceAtMost(ticks)) {
                    val x = mid + (t - now) * gap - rest
                    val n = t + zero
                    val length = when { n % major == 0 -> 46.dp; n % major == major / 2 -> 32.dp; else -> 20.dp }.toPx()
                    drawLine(c.onFill.copy(alpha = if (abs(x - mid) < gap / 2) 0f else 0.75f), Offset(x, 0f), Offset(x, length), 2.5.dp.toPx(), StrokeCap.Round)
                    // The big number above already says what the pointer is on.
                    if (n % major == 0 && abs(x - mid) > 24.dp.toPx()) {
                        val words = measurer.measure(tickLabel(min + t * step), tickStyle)
                        val left = x - words.size.width / 2
                        if (left >= 0 && left + words.size.width <= size.width) drawText(words, topLeft = Offset(left, 60.dp.toPx()))
                    }
                }
                drawLine(c.onFill, Offset(mid, 0f), Offset(mid, 50.dp.toPx()), 6.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun StepButton(icon: ImageVector, label: String, onClick: () -> Unit) = Box(
    Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center,
) { Icon(icon, label, modifier = Modifier.size(28.dp)) }

/** Shows what Simple mode looks like, at its real size. */
@Composable
fun LargeSample(hue: Hue, selected: Boolean, onClick: () -> Unit) {
    val on = if (selected) hue.colors.onFill else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier.fillMaxWidth().clip(TileShape).background(if (selected) hue.colors.fill else MaterialTheme.colorScheme.surface)
            .selectable(selected, role = Role.RadioButton, onClick = onClick).padding(horizontal = 16.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Simple", style = MaterialTheme.typography.titleLarge.copy(fontSize = 26.sp, lineHeight = 32.sp), color = on)
            Text("Bigger text and buttons, fewer things on screen", style = MaterialTheme.typography.bodyLarge.copy(fontSize = 20.sp, lineHeight = 28.sp), color = on)
        }
        if (selected) Icon(Icons.Rounded.Check, null, tint = on, modifier = Modifier.size(28.dp))
    }
}
