package com.sano.fasting.ui.insights

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.health.connect.client.PermissionController
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.runtime.LaunchedEffect
import com.sano.fasting.domain.Analytics
import com.sano.fasting.domain.Insight
import com.sano.fasting.domain.Metric
import com.sano.fasting.domain.SleepStats
import com.sano.fasting.domain.Tone
import com.sano.fasting.domain.TrendRange
import com.sano.fasting.domain.Units
import com.sano.fasting.health.HealthConnectSync
import com.sano.fasting.ui.components.ChartPoint
import com.sano.fasting.ui.components.LineChart
import com.sano.fasting.ui.components.PieceGroup
import com.sano.fasting.ui.components.PieceRow
import com.sano.fasting.ui.components.InnerPiece
import com.sano.fasting.ui.components.SanoIconWell
import com.sano.fasting.ui.components.SanoTonalButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sano.fasting.data.UserSettings
import com.sano.fasting.domain.Achievement
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.Health
import com.sano.fasting.domain.HealthArea
import com.sano.fasting.domain.Stats
import com.sano.fasting.domain.VitalType
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.Visuals
import com.sano.fasting.ui.components.BarChart
import com.sano.fasting.ui.components.IconBadge
import com.sano.fasting.ui.components.ProgressRing
import com.sano.fasting.ui.components.ReadingTile
import com.sano.fasting.ui.components.SanoCard
import com.sano.fasting.ui.components.SectionTitle
import com.sano.fasting.ui.components.SegmentedChoice
import com.sano.fasting.ui.health.HealthVisuals
import com.sano.fasting.ui.home.DayTablet
import com.sano.fasting.ui.theme.Brand
import com.sano.fasting.ui.theme.Hue
import com.sano.fasting.ui.theme.Sano
import com.sano.fasting.ui.theme.Scene
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun InsightsScreen(
    vm: SanoViewModel,
    s: UserSettings,
    openVital: (VitalType) -> Unit,
    openSleep: () -> Unit = {},
    openLabs: () -> Unit = {},
    openSettings: () -> Unit = {},
    openWeight: () -> Unit = {},
) {
    val data by vm.healthData.collectAsStateWithLifecycle()
    val metrics by vm.metrics.collectAsStateWithLifecycle()
    val notes by vm.chartNotes.collectAsStateWithLifecycle()
    val u = remember(s) { Units.of(s) }
    var stepsRange by rememberSaveable { mutableStateOf(TrendRange.MONTH) }
    var addingNote by remember { mutableStateOf(false) }
    val askSteps = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { vm.refreshSteps() }
    LaunchedEffect(Unit) { if (Insight.STEPS.on(s)) vm.refreshSteps() }
    val completed by vm.completed.collectAsStateWithLifecycle()
    val active by vm.active.collectAsStateWithLifecycle()
    val stats by vm.stats.collectAsStateWithLifecycle()
    val achievements by vm.achievements.collectAsStateWithLifecycle()
    val tracked by vm.tracked.collectAsStateWithLifecycle()
    val meds by vm.medications.collectAsStateWithLifecycle()
    val logs by vm.medLogs.collectAsStateWithLifecycle()
    val vitals by vm.vitals.collectAsStateWithLifecycle()
    val water by vm.water.collectAsStateWithLifecycle()
    var period by rememberSaveable { mutableStateOf("Week") }
    var badge by remember { mutableStateOf<Achievement?>(null) }

    // Worked out once per change of data, not on every frame.
    val score = remember(data, tracked, u) { if (Insight.DAILY_SCORE.on(s)) Analytics.dayScore(data, tracked, u) else null }
    val weekCard = remember(data, metrics, u) { if (Insight.WEEKLY_CARD.on(s)) Analytics.weekCard(data, metrics, u) else null }
    val highlights = remember(data, metrics, u, s.insightSwitches) { if (Insight.HIGHLIGHTS.on(s)) Analytics.highlights(data, metrics, u, Insight.USUAL_RANGE.on(s)) else emptyList() }
    val effects = remember(data, u) { if (Insight.MEDS_VS_READINGS.on(s)) Analytics.medEffects(data, u) else emptyList() }
    val links = remember(data, u) { if (Insight.CONNECTIONS.on(s)) Analytics.connections(data, u) else emptyList() }
    val comparisons = remember(data, metrics, u) { if (Insight.COMPARE.on(s)) Analytics.compareMonths(data, metrics, u) else emptyList() }
    val streaks = remember(data, tracked, u) { Analytics.streaks(data, tracked, u) }
    val all = completed + listOfNotNull(active)
    val today = LocalDate.now()
    val days = remember(today) { (6 downTo 0).map { today.minusDays(it.toLong()) } }
    val waterPerDay = remember(water, days) {
        days.map { d -> water.filter { Format.localDate(it.time) == d }.sumOf { it.ml }.toFloat() }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("How things have been going", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                SanoIconWell(Icons.Rounded.Tune, "Choose insights", onClick = openSettings)
            }
        }
        if (Insight.DAILY_SCORE.on(s)) {
            item { if (score != null) ScoreCard(score) else EmptyInsight("Yesterday's score", "Log sleep, steps, medicines or readings and your score for the day appears here the next morning.") }
        }
        if (Insight.WEEKLY_CARD.on(s)) weekCard?.let { card -> item { WeekCardView(card) } }
        if (Insight.HIGHLIGHTS.on(s)) {
            if (highlights.isNotEmpty()) item { HighlightsCard(highlights) }
        }
        if (Insight.TIME_IN_RANGE.on(s)) {
            val bp = Analytics.bpAtTarget(data.vitals, 14)
            val sugar = Analytics.glucoseInRange(data.vitals, 14)
            if (bp.total > 0) item { InRangeCard("Blood pressure at target", bp, "below 130/80", 14) }
            if (sugar.total > 0) item { InRangeCard("Blood sugar in range", sugar, "in your target range", 14) }
        }
        if (Insight.MEDS_VS_READINGS.on(s) && meds.any { it.active }) {
            item {
                SanoCard(Modifier.fillMaxWidth()) {
                    Text("Medicines and readings", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(8.dp))
                    if (effects.isEmpty()) Text(
                        "Once there are at least 4 days with every dose taken and 4 with one missed, each with a reading, you'll see how they compare. Missing few doses is the best news.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        effects.forEach { e -> Sentence(e.text, if (e.takenAvg < e.missedAvg) Tone.GOOD else Tone.NEUTRAL) }
                    }
                    if (effects.isNotEmpty()) Text("Many things change readings. Never stop or change a medicine without your doctor.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                }
            }
        }
        if (meds.any { it.active }) item {
            val week = remember(meds, logs, days) { days.map { d -> Health.dosesOn(d, meds, logs).let { l -> l.count { it.taken } to l.size } } }
            val full = week.count { (taken, total) -> total > 0 && taken == total }
            val planned = week.count { it.second > 0 }
            val words = if (week.all { it.first == 0 }) "Mark doses as taken to see your week here" else "$full of $planned days complete"
            SanoCard(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, color = if (Sano.extras.isDark) Scene.DarkSill else Scene.Ink) {
                Text("Medicines, last 7 days", style = MaterialTheme.typography.titleLarge, color = Color.White)
                Row(Modifier.fillMaxWidth().padding(vertical = 14.dp).clearAndSetSemantics {}, horizontalArrangement = Arrangement.SpaceBetween) {
                    week.forEachIndexed { i, (taken, total) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            DayTablet(taken, total)
                            Text(days[i].dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()), style = MaterialTheme.typography.labelMedium, color = Color.White)
                        }
                    }
                }
                Text(words, style = MaterialTheme.typography.bodyLarge, color = Color.White)
            }
        }
        item {
            val bpList = vitals.filter { it.type == VitalType.BLOOD_PRESSURE.key }.takeLast(10)
            val latestBp = bpList.lastOrNull()
            val glList = vitals.filter { it.type == VitalType.GLUCOSE.key }.takeLast(10)
            val latestGl = glList.lastOrNull()
            val hrList = vitals.filter { it.type == VitalType.HEART_RATE.key && HealthVisuals.isComparable(it) }.takeLast(10)
            val latestHr = hrList.lastOrNull()
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ReadingTile(
                        "Blood pressure", "heart_pressure", Hue.HEART, latestBp?.let { HealthVisuals.value(it, s.unitSystem, s.glucoseUnit) }, "mmHg",
                        latestBp?.let { HealthVisuals.assess(it)?.label ?: "Latest" } ?: "Not logged", Modifier.weight(1f), bpList.map { it.value.toFloat() },
                    ) { openVital(VitalType.BLOOD_PRESSURE) }
                    val second = if (latestGl != null) VitalType.GLUCOSE else VitalType.HEART_RATE
                    val reading = latestGl ?: latestHr
                    ReadingTile(
                        second.short, HealthVisuals.vitalDrawing(second), HealthVisuals.vitalHue(second), reading?.let { HealthVisuals.value(it, s.unitSystem, s.glucoseUnit) },
                        HealthVisuals.unit(second, s.unitSystem, s.glucoseUnit), reading?.let { HealthVisuals.assess(it)?.label ?: "Latest" } ?: "Not logged",
                        Modifier.weight(1f), (if (latestGl != null) glList else hrList).map { it.value.toFloat() },
                    ) { openVital(second) }
                }
            }
        }
        if (HealthArea.SLEEP in tracked) item {
            val sum = SleepStats.summary(data.sleep, s.sleepGoalMinutes)
            ReadingTile(
                "Sleep", "sleep", Hue.FASTING, sum?.let { Analytics.minutes(it.averageMin) }, "", sum?.let { "Average of ${it.nights} nights" } ?: "Add a night or connect your watch",
                Modifier.fillMaxWidth(), SleepStats.nights(data.sleep).values.toList().takeLast(14).map { it.toFloat() },
            ) { openSleep() }
        }
        if (Insight.CONNECTIONS.on(s)) item { ConnectionsCard(links) }
        if (Insight.TIME_OF_DAY.on(s)) {
            val bpPts = Analytics.points(Metric.BLOOD_PRESSURE, data)
            val sugarPts = Analytics.points(Metric.GLUCOSE, data)
            if (bpPts.isNotEmpty()) item {
                HeatmapCard("Blood pressure by time of day", Analytics.heatmap(bpPts), Hue.HEART.tint, Analytics.dayPartText(Metric.BLOOD_PRESSURE, bpPts, u), { "${it.toInt()}" })
            }
            if (sugarPts.isNotEmpty()) item {
                HeatmapCard("Blood sugar by time of day", Analytics.heatmap(sugarPts), Hue.SUGAR.tint, Analytics.dayPartText(Metric.GLUCOSE, sugarPts, u), { Health.glucose(it, s.glucoseUnit, withUnit = false) })
            }
        }
        if (Insight.WEIGHT_TREND.on(s) && data.weights.size >= 3) item { WeightTrendCard(vm, s, openWeight) }
        if (Insight.STEPS.on(s)) item {
            val pts = Analytics.trend(Analytics.points(Metric.STEPS, data), stepsRange)
            SanoCard(Modifier.fillMaxWidth()) {
                Text("Steps", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                if (data.steps.isEmpty()) {
                    Text("Steps come from Health Connect, which gathers them from your phone, watch or band.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    SanoTonalButton("Allow steps", onClick = { askSteps.launch(setOf(HealthConnectSync.STEPS_PERMISSION)) }, modifier = Modifier.fillMaxWidth())
                } else {
                    LineChart(
                        points = pts.map { ChartPoint(it.time, it.value.toFloat()) },
                        color = Hue.STEPS.tint,
                        goal = s.stepGoal.toFloat(),
                        average = pts.takeIf { it.isNotEmpty() }?.let { p -> p.map { it.value }.average().toFloat() },
                        notes = if (Insight.CHART_NOTES.on(s)) notes.map { it.time } else emptyList(),
                        valueLabel = { String.format(Locale.getDefault(), "%,.0f", it) },
                        dateLabel = { Format.shortDate(it) },
                    )
                    Spacer(Modifier.height(8.dp))
                    RangeChips(stepsRange) { stepsRange = it }
                    if (pts.isNotEmpty()) Text(
                        "Average ${String.format(Locale.getDefault(), "%,.0f", pts.map { it.value }.average())} a day, goal ${String.format(Locale.getDefault(), "%,d", s.stepGoal)}",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
        if (Insight.COMPARE.on(s)) {
            if (comparisons.isNotEmpty()) item { CompareCard(comparisons) }
        }
        if (Insight.LAB_TIMELINE.on(s) && data.labs.isNotEmpty()) item {
            PieceGroup {
                PieceRow(InnerPiece, "Lab results over time", "${data.labs.map { it.marker }.distinct().size} tests, each with its trend", "lab", Hue.LABS, onClick = openLabs)
            }
        }
        if (Insight.BADGES.on(s)) {
            if (streaks.isNotEmpty()) item { StreaksCard(streaks) }
        }
        if (Insight.CHART_NOTES.on(s)) item {
            SanoCard(Modifier.fillMaxWidth()) {
                Text("Notes on charts", style = MaterialTheme.typography.titleLarge)
                Text("Mark things that may change your readings, such as a new medicine or an illness.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ChartNotesList(notes.sortedByDescending { it.time }) { vm.deleteChartNote(it) }
                Spacer(Modifier.height(8.dp))
                SanoTonalButton("Add a note", onClick = { addingNote = true }, icon = Icons.Rounded.Add, modifier = Modifier.fillMaxWidth())
            }
        }
        if (HealthArea.WATER in tracked || water.isNotEmpty()) {
            item {
                SanoCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Rounded.WaterDrop, Sano.extras.water, size = 36.dp)
                        Spacer(Modifier.size(10.dp))
                        Text("Water, last 7 days", style = MaterialTheme.typography.titleLarge)
                    }
                    Spacer(Modifier.height(14.dp))
                    BarChart(
                        values = waterPerDay,
                        labels = days.map { it.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()) },
                        colors = listOf(Sano.extras.water, Brand.Mint),
                        goal = s.waterGoalMl.toFloat(),
                        valueLabel = { Format.water(it.toInt(), s.unitSystem) },
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Daily average ${Format.water(waterPerDay.average().toInt(), s.unitSystem)}, goal ${Format.water(s.waterGoalMl, s.unitSystem)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (HealthArea.FASTING in tracked || completed.isNotEmpty()) {
            item {
                SanoCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Fasting hours", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp))
                    SegmentedChoice(listOf("Week", "12 weeks"), period, { it }, { period = it })
                    Spacer(Modifier.height(14.dp))
                    if (period == "Week") {
                        val hours = remember(all, today) { Stats.hoursPerDay(all, days) }
                        BarChart(
                            values = hours,
                            labels = days.map { it.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()) },
                            colors = Sano.extras.fastColors,
                            goal = s.plan.fastHours.toFloat().coerceAtMost(24f),
                            valueLabel = { String.format(Locale.getDefault(), "%.1fh", it) },
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Average ${String.format(Locale.getDefault(), "%.1f", hours.average())}h/day, ${stats.currentStreak} day streak",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        val weekStarts = (11 downTo 0).map { today.minusWeeks(it.toLong()).minusDays(6) }
                        val avg = remember(all, today) {
                            weekStarts.map { start -> Stats.hoursPerDay(all, (0..6).map { start.plusDays(it.toLong()) }).sum() / 7f }
                        }
                        BarChart(
                            values = avg,
                            labels = weekStarts.mapIndexed { i, d -> if (i % 3 == 2 || i == 11) Format.shortDate(Format.startOfDay(d.plusDays(6))) else "" },
                            colors = listOf(Brand.Teal, Brand.Sky),
                            valueLabel = { String.format(Locale.getDefault(), "%.1fh/day", it) },
                        )
                    }
                }
            }
        }
        // Only what was reached. A wall of locked badges helps nobody.
        val reached = achievements.filter { it.unlocked } + if (Insight.BADGES.on(s)) Analytics.badges(streaks).filter { it.unlocked } else emptyList()
        if (reached.isNotEmpty()) {
            item { SectionTitle("Reached so far") }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    reached.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { a -> Badge(a, Modifier.weight(1f)) { badge = a } }
                            repeat(3 - row.size) { Box(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }

    if (addingNote) ChartNoteDialog(onDismiss = { addingNote = false }) { t, text -> vm.addChartNote(t, text); addingNote = false }
    badge?.let { a ->
        AlertDialog(
            onDismissRequest = { badge = null },
            icon = { IconBadge(Visuals.badgeIcon(a.icon), if (a.unlocked) Visuals.badgeColor(a.icon) else MaterialTheme.colorScheme.outline, size = 56.dp) },
            title = { Text(a.title, textAlign = TextAlign.Center) },
            text = { Text("${a.description}\n\nProgress: ${a.label}", textAlign = TextAlign.Center) },
            confirmButton = { TextButton(onClick = { badge = null }) { Text("Nice") } },
        )
    }
}

@Composable
private fun Badge(a: Achievement, modifier: Modifier, onClick: () -> Unit) {
    val color = if (a.unlocked) Visuals.badgeColor(a.icon) else MaterialTheme.colorScheme.outline
    SanoCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = PaddingValues(vertical = 14.dp, horizontal = 8.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            ProgressRing(a.progress, listOf(color, color), Modifier.size(64.dp), strokeWidth = 5.dp) {
                IconBadge(Visuals.badgeIcon(a.icon), color, size = 42.dp)
                if (!a.unlocked) Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.align(Alignment.BottomEnd).size(14.dp))
                else Icon(Icons.Rounded.CheckCircle, null, tint = color, modifier = Modifier.align(Alignment.BottomEnd).size(16.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(a.title, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, maxLines = 1)
            Text(a.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
        }
    }
}


@Composable
private fun EmptyInsight(title: String, text: String) = SanoCard(Modifier.fillMaxWidth()) {
    Text(title, style = MaterialTheme.typography.titleLarge)
    Spacer(Modifier.height(6.dp))
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** 11. The smoothed weight line over the raw weigh-ins, with the weekly rate and the goal date. */
@Composable
fun WeightTrendCard(vm: SanoViewModel, s: UserSettings, onOpen: (() -> Unit)? = null) {
    val weights by vm.weights.collectAsStateWithLifecycle()
    val notes by vm.chartNotes.collectAsStateWithLifecycle()
    val trend = remember(weights, s.goalWeightKg) { Analytics.weightTrend(weights, s.goalWeightKg) } ?: return
    val recent = trend.line.takeLast(90)
    val from = recent.firstOrNull()?.time ?: 0L
    SanoCard(Modifier.fillMaxWidth(), onClick = onOpen) {
        Text("Weight trend", style = MaterialTheme.typography.titleLarge)
        Text("The line smooths out day-to-day swings from water and food.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        LineChart(
            points = recent.map { ChartPoint(it.time, Format.weightValue(it.value, s.unitSystem).toFloat()) },
            secondary = weights.filter { it.time >= from }.map { ChartPoint(it.time, Format.weightValue(it.kg, s.unitSystem).toFloat()) },
            secondaryColor = Hue.BODY.tint.copy(alpha = 0.45f),
            color = Hue.BODY.tint,
            goal = s.goalWeightKg?.let { Format.weightValue(it, s.unitSystem).toFloat() },
            notes = if (Insight.CHART_NOTES.on(s)) notes.map { it.time } else emptyList(),
            valueLabel = { String.format(Locale.getDefault(), "%.1f", it) },
            dateLabel = { Format.shortDate(it) },
        )
        Spacer(Modifier.height(8.dp))
        val rate = trend.perWeekKg
        Text(
            buildString {
                append("Trend ${Format.weight(trend.currentKg, s.unitSystem)}")
                if (rate != null) append(if (kotlin.math.abs(rate) < 0.05) ", steady" else ", ${if (rate < 0) "down" else "up"} ${Format.weight(kotlin.math.abs(rate), s.unitSystem)} a week")
                trend.goalDate?.let { append(". At this rate you may reach your goal around ${Format.date(Format.startOfDay(it))}.") }
            },
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}
