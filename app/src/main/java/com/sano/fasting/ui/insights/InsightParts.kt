package com.sano.fasting.ui.insights

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sano.fasting.data.ChartNoteEntity
import com.sano.fasting.domain.Comparison
import com.sano.fasting.domain.Connection
import com.sano.fasting.domain.DayPart
import com.sano.fasting.domain.DayScore
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.HeatCell
import com.sano.fasting.domain.Highlight
import com.sano.fasting.domain.InRange
import com.sano.fasting.domain.Streak
import com.sano.fasting.domain.Tone
import com.sano.fasting.domain.TrendRange
import com.sano.fasting.domain.WeekCard
import com.sano.fasting.ui.components.DateTimePickerDialog
import com.sano.fasting.ui.components.ProgressRing
import com.sano.fasting.ui.components.SanoCard
import com.sano.fasting.ui.components.SanoChoicePill
import com.sano.fasting.ui.components.VitaIcon
import com.sano.fasting.ui.journal.TimeButton
import com.sano.fasting.ui.theme.Hue
import java.time.format.TextStyle
import java.util.Locale

/** The colour that says good, watch or neither. */
@Composable
fun toneColor(t: Tone): Color = when (t) {
    Tone.GOOD -> Hue.STEPS.tint
    Tone.WATCH -> Hue.FOOD.tint
    Tone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** A small round marker in front of a sentence. */
@Composable
private fun ToneDot(t: Tone) = Box(Modifier.padding(top = 7.dp).size(10.dp).clip(CircleShape).background(toneColor(t)))

@Composable
fun Sentence(text: String, tone: Tone) = Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    ToneDot(tone)
    Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
}

/** 1. The sentences at the top of Health. */
@Composable
fun HighlightsCard(items: List<Highlight>, modifier: Modifier = Modifier, onMore: (() -> Unit)? = null) {
    SanoCard(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            VitaIcon("trends", Hue.STEPS, size = 36.dp)
            Spacer(Modifier.width(10.dp))
            Text("This week", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (onMore != null) TextButton(onClick = onMore) { Text("Insights") }
        }
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { items.forEach { Sentence(it.text, it.tone) } }
    }
}

/** 3. The range switch above a chart. */
@Composable
fun RangeChips(range: TrendRange, onChange: (TrendRange) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TrendRange.entries.forEach { r -> SanoChoicePill(text = r.label, selected = range == r, onClick = { onChange(r) }) }
    }
}

/** 4. A stacked bar of low, on target and high, with the share on target in words. */
@Composable
fun InRangeCard(title: String, r: InRange, target: String, days: Int, modifier: Modifier = Modifier) {
    val low = Hue.WATER.tint; val ok = Hue.STEPS.tint; val high = Hue.FOOD.tint
    SanoCard(modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text("Last $days days, ${r.total} readings", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${r.pct}%", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = ok)
            Text("  $target", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 8.dp))
        }
        Spacer(Modifier.height(10.dp))
        Canvas(Modifier.fillMaxWidth().height(18.dp)) {
            val total = r.total.coerceAtLeast(1).toFloat()
            var x = 0f
            listOf(r.low to low, r.inRange to ok, r.high to high).forEach { (n, c) ->
                val w = size.width * n / total
                if (w > 0) drawRoundRect(c, Offset(x, 0f), Size(w, size.height), CornerRadius(size.height / 2))
                x += w
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Legend("Low ${r.lowPct}%", low); Legend("On target ${r.pct}%", ok); Legend("High ${r.highPct}%", high)
        }
    }
}

@Composable
fun Legend(label: String, color: Color) = Row(verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(10.dp).clip(CircleShape).background(color))
    Spacer(Modifier.width(6.dp))
    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** 10. Weekdays down, parts of the day across; darker means higher. */
@Composable
fun HeatmapCard(title: String, cells: List<HeatCell>, color: Color, caption: String?, valueLabel: (Double) -> String, modifier: Modifier = Modifier) {
    val filled = cells.filter { it.average != null }
    SanoCard(modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        if (caption != null) Text(caption, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(12.dp))
        if (filled.isEmpty()) {
            Text("Readings at different times of day will fill this in.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@SanoCard
        }
        val lo = filled.minOf { it.average!! }; val hi = filled.maxOf { it.average!! }
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.width(40.dp))
            DayPart.entries.forEach { p -> Text(p.label.take(4), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) }
        }
        cells.groupBy { it.day }.forEach { (day, row) ->
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(day.getDisplayName(TextStyle.SHORT, Locale.getDefault()), style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(40.dp))
                row.forEach { c ->
                    val a = c.average
                    val strength = if (a == null || hi == lo) 0.35f else (0.2f + 0.8f * ((a - lo) / (hi - lo)).toFloat())
                    Box(
                        Modifier.weight(1f).height(30.dp).padding(horizontal = 2.dp).clip(RoundedCornerShape(8.dp))
                            .background(if (a == null) MaterialTheme.colorScheme.surfaceVariant else color.copy(alpha = strength))
                            .semantics { contentDescription = if (a == null) "${c.part.label}: no readings" else "${day.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${c.part.label.lowercase()}: ${valueLabel(a)}" },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (a != null) Text(valueLabel(a), style = MaterialTheme.typography.labelSmall, color = if (strength > 0.6f) Color.White else MaterialTheme.colorScheme.onSurface, maxLines = 1)
                    }
                }
            }
        }
    }
}

/** 9. Three wins and one thing to watch. */
@Composable
fun WeekCardView(card: WeekCard, modifier: Modifier = Modifier, onClose: (() -> Unit)? = null) {
    SanoCard(modifier.fillMaxWidth(), color = Hue.STEPS.colors.fill) {
        val fg = Hue.STEPS.colors.onFill
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Your week", style = MaterialTheme.typography.titleLarge, color = fg, modifier = Modifier.weight(1f))
            if (onClose != null) TextButton(onClick = onClose) { Text("Close", color = fg) }
        }
        Spacer(Modifier.height(8.dp))
        card.wins.forEach { w ->
            Row(Modifier.padding(vertical = 3.dp)) {
                Text("✓", style = MaterialTheme.typography.titleMedium, color = fg, modifier = Modifier.width(24.dp))
                Text(w, style = MaterialTheme.typography.bodyLarge, color = fg)
            }
        }
        card.watch?.let { w ->
            Spacer(Modifier.height(6.dp))
            Text("To watch", style = MaterialTheme.typography.labelLarge, color = fg)
            Text(w, style = MaterialTheme.typography.bodyLarge, color = fg)
        }
    }
}

/** 13. The day score with each part and its reason. */
@Composable
fun ScoreCard(score: DayScore, modifier: Modifier = Modifier) {
    val color = when { score.score >= 75 -> Hue.STEPS.tint; score.score >= 50 -> Hue.MEDICINES.tint; else -> Hue.FOOD.tint }
    SanoCard(modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProgressRing(score.score / 100f, listOf(color, color), Modifier.size(84.dp), strokeWidth = 8.dp) {
                Text("${score.score}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center))
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("Yesterday's score", style = MaterialTheme.typography.titleLarge)
                Text("From ${score.parts.joinToString(", ") { it.label.lowercase() }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(10.dp))
        score.parts.forEach { p ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("+${p.points}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = if (p.points >= p.max * 0.75) Hue.STEPS.tint else MaterialTheme.colorScheme.onSurface, modifier = Modifier.width(48.dp))
                Text("${p.label}: ${p.reason}", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Text("of ${p.max}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** 7. Links found in the person's own data. */
@Composable
fun ConnectionsCard(items: List<Connection>, modifier: Modifier = Modifier) {
    SanoCard(modifier.fillMaxWidth()) {
        Text("Connections", style = MaterialTheme.typography.titleLarge)
        Text("Patterns in your own data. They show what tends to go together, not what causes what.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        if (items.isEmpty()) Text(
            "Nothing clear yet. Links appear once there are at least 14 days with both things logged, such as sleep and morning blood pressure.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items.forEach { c ->
                Sentence(c.text, c.tone)
                Text("From ${c.days} days", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 20.dp))
            }
        }
    }
}

/** 15. This month against last month. */
@Composable
fun CompareCard(rows: List<Comparison>, modifier: Modifier = Modifier) {
    SanoCard(modifier.fillMaxWidth()) {
        Text("This month and last", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.weight(1.4f))
            Text("This month", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            Text("Last month", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        }
        rows.forEach { r ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                Text(r.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1.4f))
                Text(r.now, style = MaterialTheme.typography.titleMedium, color = if (r.tone == Tone.NEUTRAL) MaterialTheme.colorScheme.onSurface else toneColor(r.tone), modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                Text(r.before, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            }
        }
    }
}

/** 14. Current and best runs. */
@Composable
fun StreaksCard(items: List<Streak>, modifier: Modifier = Modifier) {
    SanoCard(modifier.fillMaxWidth()) {
        Text("Streaks", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        items.forEach { s ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(s.label, style = MaterialTheme.typography.bodyLarge)
                    Text("Best ${s.best} days", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(if (s.current > 0) "🔥 ${s.current}" else "0", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** 18. Writes a note for a date, shown on every chart. */
@Composable
fun ChartNoteDialog(onDismiss: () -> Unit, onSave: (Long, String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var time by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var picking by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Note on your charts") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("For example \"started new medicine\" or \"had flu\". It shows as a dotted line on every chart.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(text, { if (it.length <= 60) text = it }, label = { Text("Note") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium)
                TimeButton("Date", time, { picking = true }, Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = { onSave(time, text) }, enabled = text.isNotBlank()) { Text("Add note") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
    if (picking) DateTimePickerDialog(time, "Date of the note", onDismiss = { picking = false }) { time = it; picking = false }
}

/** The notes that fall inside a chart's dates, under the chart. */
@Composable
fun ChartNotesList(notes: List<ChartNoteEntity>, onDelete: (ChartNoteEntity) -> Unit) {
    if (notes.isEmpty()) return
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        notes.forEach { n ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondary))
                Spacer(Modifier.width(8.dp))
                Text("${Format.shortDate(n.time)}: ${n.text}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { onDelete(n) }) { Text("Remove") }
            }
        }
    }
}
