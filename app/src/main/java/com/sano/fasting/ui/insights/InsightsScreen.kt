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
fun InsightsScreen(vm: SanoViewModel, s: UserSettings, openVital: (VitalType) -> Unit) {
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
        item { Text("How things have been going", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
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
        val reached = achievements.filter { it.unlocked }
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

