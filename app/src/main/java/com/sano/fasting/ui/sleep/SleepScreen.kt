package com.sano.fasting.ui.sleep

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Sync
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sano.fasting.data.SleepEntity
import com.sano.fasting.data.UserSettings
import com.sano.fasting.domain.Analytics
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.Insight
import com.sano.fasting.domain.Metric
import com.sano.fasting.domain.SleepStats
import com.sano.fasting.domain.TrendRange
import com.sano.fasting.health.WearableRegistry
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.components.BarChart
import com.sano.fasting.ui.components.ChartPoint
import com.sano.fasting.ui.components.LineChart
import com.sano.fasting.ui.components.PageTop
import com.sano.fasting.ui.components.PieceGroup
import com.sano.fasting.ui.components.SanoCard
import com.sano.fasting.ui.components.SanoChoicePill
import com.sano.fasting.ui.components.SanoIconWell
import com.sano.fasting.ui.components.SanoPrimaryButton
import com.sano.fasting.ui.components.SanoTonalButton
import com.sano.fasting.ui.components.SectionTitle
import com.sano.fasting.ui.components.SettingPiece
import com.sano.fasting.ui.components.StatTile
import com.sano.fasting.ui.components.SwitchPiece
import com.sano.fasting.ui.components.TimeOfDayDialog
import com.sano.fasting.ui.components.ChoiceDialog
import com.sano.fasting.ui.components.DateTimePickerDialog
import com.sano.fasting.ui.components.VitaIcon
import com.sano.fasting.ui.insights.ChartNotesList
import com.sano.fasting.ui.insights.ConnectionsCard
import com.sano.fasting.ui.insights.Legend
import com.sano.fasting.ui.insights.RangeChips
import com.sano.fasting.ui.journal.SheetScaffold
import com.sano.fasting.ui.journal.TimeButton
import com.sano.fasting.ui.theme.Hue
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private val restedLabels = listOf("Exhausted", "Tired", "OK", "Rested", "Great")

private fun hours(min: Int) = min / 60f

@Composable
fun SleepScreen(vm: SanoViewModel, s: UserSettings, onBack: () -> Unit, openConnected: () -> Unit) {
    val sleep by vm.sleep.collectAsStateWithLifecycle()
    val data by vm.healthData.collectAsStateWithLifecycle()
    val notes by vm.chartNotes.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<SleepEntity?>(null) }
    var adding by remember { mutableStateOf(false) }
    var range by rememberSaveable { mutableStateOf(TrendRange.MONTH) }
    var dialog by remember { mutableStateOf<String?>(null) }
    val today = LocalDate.now()
    val goal = s.sleepGoalMinutes
    val nights = remember(sleep) { SleepStats.nights(sleep) }
    val summary = remember(sleep, goal) { SleepStats.summary(sleep, goal, 30, today) }
    val week = remember(nights) { (6 downTo 0).map { today.minusDays(it.toLong()) } }
    val hue = Hue.FASTING

    Column(Modifier.fillMaxSize()) {
        PageTop("Sleep", onBack) { SanoIconWell(Icons.Rounded.Add, "Add a night", onClick = { adding = true }) }
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                val last = nights[today] ?: nights[today.minusDays(1)]
                SanoCard(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, color = hue.colors.fill) {
                    val fg = hue.colors.onFill
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Last night", style = MaterialTheme.typography.labelLarge, color = fg)
                            Text(last?.let { Analytics.minutes(it) } ?: "Not logged", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = fg)
                            Text("Goal ${Analytics.minutes(goal)}", style = MaterialTheme.typography.bodyMedium, color = fg)
                        }
                        VitaIcon("sleep", hue, size = 64.dp, onFill = true)
                    }
                    if (last == null) {
                        Spacer(Modifier.height(12.dp))
                        SanoTonalButton("Add last night", onClick = { adding = true }, icon = Icons.Rounded.Add, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            if (summary != null) item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(Icons.Rounded.NightsStay, Analytics.minutes(summary.averageMin), "Average, 30 days", hue.tint, Modifier.weight(1f))
                    StatTile(Icons.Rounded.Alarm, if (summary.debtMin == 0) "None" else Analytics.minutes(summary.debtMin), "Short of goal, 7 nights", Hue.FOOD.tint, Modifier.weight(1f))
                }
            }
            if (summary != null) item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(Icons.Rounded.Check, summary.consistency?.let { "$it / 100" } ?: "—", "Regular hours", Hue.STEPS.tint, Modifier.weight(1f))
                    StatTile(Icons.Rounded.NightsStay, listOfNotNull(summary.bedtime?.let(Format::minuteOfDay), summary.wake?.let(Format::minuteOfDay)).joinToString(" – ").ifEmpty { "—" }, "Usual bed and wake", hue.tint, Modifier.weight(1f))
                }
            }
            item {
                SanoCard(Modifier.fillMaxWidth()) {
                    Text("Last 7 nights", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(12.dp))
                    BarChart(
                        values = week.map { hours(nights[it] ?: 0) },
                        labels = week.map { it.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()) },
                        colors = listOf(hue.tint, Hue.WATER.tint),
                        goal = hours(goal),
                        valueLabel = { Analytics.minutes((it * 60).toInt()) },
                    )
                    summary?.consistency?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            when { it >= 80 -> "Your bed and wake times are very regular. Keep it up."; it >= 50 -> "Fairly regular hours. Going to bed at the same time helps most."; else -> "Your hours move around a lot. A steady bedtime, even at weekends, helps you sleep better." },
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (Insight.TREND_VIEW.on(s) && nights.size >= 2) item {
                val pts = remember(data, range) { Analytics.trend(Analytics.points(Metric.SLEEP, data), range, today) }
                val shownNotes = if (Insight.CHART_NOTES.on(s)) notes else emptyList()
                SanoCard(Modifier.fillMaxWidth()) {
                    Text("Trend", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(8.dp))
                    LineChart(
                        points = pts.map { ChartPoint(it.time, hours(it.value.toInt())) },
                        color = hue.tint,
                        valueLabel = { String.format(Locale.getDefault(), "%.1f h", it) },
                        dateLabel = { Format.shortDate(it) },
                        band = Analytics.healthyBand(Metric.SLEEP, sleepGoalMin = goal)?.let { (a, b) -> (a / 60).toFloat() to (b / 60).toFloat() },
                        bandLabel = "Around your goal",
                        average = pts.takeIf { it.isNotEmpty() }?.let { p -> (p.map { it.value }.average() / 60).toFloat() },
                        notes = shownNotes.map { it.time },
                        tooltip = { i -> "${Analytics.minutes(pts[i].value.toInt())}, ${Format.shortDate(pts[i].time)}" },
                    )
                    Spacer(Modifier.height(8.dp))
                    RangeChips(range) { range = it }
                    if (pts.isNotEmpty()) ChartNotesList(shownNotes.filter { it.time >= pts.first().time - 86_400_000L }) { vm.deleteChartNote(it) }
                }
            }
            summary?.stages?.let { st ->
                item {
                    SanoCard(Modifier.fillMaxWidth()) {
                        Text("Sleep stages", style = MaterialTheme.typography.titleLarge)
                        Text("Average of ${st.nights} nights your watch or band recorded", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        val total = (st.deep + st.rem + st.light + st.awake).coerceAtLeast(1)
                        val parts = listOf(Triple("Deep", st.deep, Hue.FASTING.tint), Triple("REM", st.rem, Hue.WOMEN.tint), Triple("Light", st.light, Hue.WATER.tint), Triple("Awake", st.awake, Hue.FOOD.tint))
                        androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(18.dp)) {
                            var x = 0f
                            parts.forEach { (_, m, c) ->
                                val w = size.width * m / total
                                drawRoundRect(c, androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Size(w, size.height), androidx.compose.ui.geometry.CornerRadius(size.height / 2))
                                x += w
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        parts.forEach { (name, m, c) ->
                            Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                Legend(name, c)
                                Spacer(Modifier.weight(1f))
                                Text("${Analytics.minutes(m)} · ${m * 100 / total}%", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("Most adults spend about 15–25% of the night in deep sleep and 20–25% in REM.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (summary?.best != null && summary.worst != null && summary.nights >= 3) item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(Icons.Rounded.NightsStay, Analytics.minutes(summary.best!!.second), "Best, ${Format.shortDate(Format.startOfDay(summary.best!!.first))}", Hue.STEPS.tint, Modifier.weight(1f))
                    StatTile(Icons.Rounded.NightsStay, Analytics.minutes(summary.worst!!.second), "Shortest, ${Format.shortDate(Format.startOfDay(summary.worst!!.first))}", Hue.FOOD.tint, Modifier.weight(1f))
                }
            }
            if (Insight.CONNECTIONS.on(s)) item {
                val links = remember(data) { Analytics.connections(data, com.sano.fasting.domain.Units.of(s)).filter { "sleep" in it.text || "nights" in it.text } }
                ConnectionsCard(links)
            }
            item {
                PieceGroup("Sleep settings") {
                    SettingPiece(Icons.Rounded.NightsStay, "Sleep goal", Analytics.minutes(goal)) { dialog = "goal" }
                    SwitchPiece(Icons.Rounded.Alarm, "Bedtime reminder", if (s.remindBedtime) "30 minutes before ${Format.minuteOfDay(s.bedtimeMinute)}" else "Off", s.remindBedtime) { on ->
                        vm.updateSettings { it.copy(remindBedtime = on) }
                    }
                    SettingPiece(Icons.Rounded.Alarm, "Bedtime", Format.minuteOfDay(s.bedtimeMinute)) { dialog = "bedtime" }
                    SettingPiece(Icons.Rounded.Sync, "Sleep from your watch or band", if (sleep.any { it.source != null }) "Coming in through Health Connect" else "Connect Health Connect, Samsung Health or Fitbit", onClick = openConnected)
                }
            }
            if (sleep.isNotEmpty()) item { SectionTitle("Nights") }
            items(sleep.sortedByDescending { it.end }.take(60), key = { it.id }) { n ->
                SanoCard(Modifier.fillMaxWidth(), onClick = { editing = n }, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(Analytics.minutes(n.minutes), style = MaterialTheme.typography.titleMedium)
                            Text(
                                listOfNotNull(
                                    "${Format.dayTime(n.start)} – ${Format.time(n.end)}",
                                    n.quality?.let { restedLabels.getOrNull(it - 1) },
                                    n.source?.let { WearableRegistry.resolvePackageLabel(it) ?: "Synced" },
                                    if (SleepStats.isNap(n)) "Nap" else null,
                                ).joinToString(", "),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
    if (adding) SleepSheet(null, s, onDismiss = { adding = false }, onSave = { vm.saveSleep(it); adding = false })
    editing?.let { e -> SleepSheet(e, s, onDismiss = { editing = null }, onSave = { vm.saveSleep(it); editing = null }, onDelete = { vm.deleteSleep(e); editing = null }) }
    when (dialog) {
        "goal" -> {
            val options = (6..10).flatMap { listOf(it * 60, it * 60 + 30) }.filter { it <= 600 }
            ChoiceDialog("Sleep goal", options.map { Analytics.minutes(it) }, options.indexOf(goal).coerceAtLeast(0), onDismiss = { dialog = null }) { i ->
                vm.updateSettings { it.copy(sleepGoalMinutes = options[i]) }; dialog = null
            }
        }
        "bedtime" -> TimeOfDayDialog(s.bedtimeMinute, "Bedtime", onDismiss = { dialog = null }) { m -> vm.updateSettings { it.copy(bedtimeMinute = m) }; dialog = null }
    }
}

/** Log or change one night. Times default to last night at the person's bedtime. */
@Composable
fun SleepSheet(initial: SleepEntity?, s: UserSettings, onDismiss: () -> Unit, onSave: (SleepEntity) -> Unit, onDelete: (() -> Unit)? = null) {
    val today = LocalDate.now()
    val defaultStart = Format.startOfDay(today.minusDays(1)) + s.bedtimeMinute * 60_000L
    var start by remember { mutableLongStateOf(initial?.start ?: defaultStart) }
    var end by remember { mutableLongStateOf(initial?.end ?: minOf(System.currentTimeMillis(), defaultStart + s.sleepGoalMinutes * 60_000L)) }
    var quality by remember { mutableStateOf(initial?.quality) }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var pick by remember { mutableStateOf<String?>(null) }
    val minutes = ((end - start) / 60_000L).toInt()
    val valid = minutes in 15..(16 * 60)

    SheetScaffold(if (initial == null) "Add a night" else "Edit night", onDismiss) {
        TimeButton("Went to sleep", start, { pick = "start" }, Modifier.fillMaxWidth())
        TimeButton("Woke up", end, { pick = "end" }, Modifier.fillMaxWidth())
        Text(
            if (valid) "Asleep for ${Analytics.minutes(minutes - (initial?.awakeMin ?: 0))}" else "Wake time must be after bedtime, and under 16 hours.",
            style = MaterialTheme.typography.titleMedium, color = if (valid) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
        )
        Text("How rested do you feel?", style = MaterialTheme.typography.titleSmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            restedLabels.forEachIndexed { i, l ->
                SanoChoicePill(text = l, selected = quality == i + 1, onClick = { quality = if (quality == i + 1) null else i + 1 }, modifier = Modifier.weight(1f))
            }
        }
        OutlinedTextField(note, { note = it }, label = { Text("Notes (optional)") }, placeholder = { Text("Late coffee, woke at 3am…") }, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, maxLines = 3)
        SanoPrimaryButton("Save night", icon = Icons.Rounded.Check, enabled = valid, modifier = Modifier.fillMaxWidth(), onClick = {
            onSave((initial ?: SleepEntity(start = start, end = end)).copy(start = start, end = end, quality = quality, note = note.trim().ifEmpty { null }))
        })
        if (onDelete != null) TextButton(onClick = onDelete, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Delete night", color = MaterialTheme.colorScheme.error) }
    }
    when (pick) {
        "start" -> DateTimePickerDialog(start, "Went to sleep", onDismiss = { pick = null }) { start = it; if (end <= it) end = it + s.sleepGoalMinutes * 60_000L; pick = null }
        "end" -> DateTimePickerDialog(end, "Woke up", onDismiss = { pick = null }) { end = it; pick = null }
    }
}
