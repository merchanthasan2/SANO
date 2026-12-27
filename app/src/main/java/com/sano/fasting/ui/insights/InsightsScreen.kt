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
import androidx.compose.material.icons.rounded.Bloodtype
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.sano.fasting.ui.components.KairoRollingText
import com.sano.fasting.ui.components.ProgressRing
import com.sano.fasting.ui.components.SanoCard
import com.sano.fasting.ui.components.SanoIconWell
import com.sano.fasting.ui.components.SectionTitle
import com.sano.fasting.ui.components.SegmentedChoice
import com.sano.fasting.ui.components.StatTile
import com.sano.fasting.ui.components.VitalSparkCard
import com.sano.fasting.ui.components.kairoEntrance
import com.sano.fasting.ui.components.kairoSpecularSweep
import com.sano.fasting.ui.health.HealthVisuals
import com.sano.fasting.ui.theme.Brand
import com.sano.fasting.ui.theme.Sano
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun InsightsScreen(vm: SanoViewModel, s: UserSettings, openSettings: () -> Unit) {
    val completed by vm.completed.collectAsStateWithLifecycle()
    val active by vm.active.collectAsStateWithLifecycle()
    val stats by vm.stats.collectAsStateWithLifecycle()
    val achievements by vm.achievements.collectAsStateWithLifecycle()
    val tracked by vm.tracked.collectAsStateWithLifecycle()
    val meds by vm.medications.collectAsStateWithLifecycle()
    val logs by vm.medLogs.collectAsStateWithLifecycle()
    val vitals by vm.vitals.collectAsStateWithLifecycle()
    val water by vm.water.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val dueItems by vm.dueItems.collectAsStateWithLifecycle()
    var period by rememberSaveable { mutableStateOf("Week") }
    var badge by remember { mutableStateOf<Achievement?>(null) }

    val all = completed + listOfNotNull(active)
    val today = LocalDate.now()
    val adherence7 = remember(meds, logs, today) { Health.adherence(meds, logs, 7, today) }
    val adherence30 = remember(meds, logs, today) { Health.adherence(meds, logs, 30, today) }
    val activeMeds = meds.count { it.active }
    val days = remember(today) { (6 downTo 0).map { today.minusDays(it.toLong()) } }
    val waterPerDay = remember(water, days) {
        days.map { d -> water.filter { Format.localDate(it.time) == d }.sumOf { it.ml }.toFloat() }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.kairoEntrance(0)) {
                Column(Modifier.weight(1f)) {
                    Text("Insights", style = MaterialTheme.typography.headlineMedium)
                    Text("Your health trends & consistency", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                SanoIconWell(Icons.Rounded.Settings, "Settings", onClick = openSettings)
            }
        }
        item {
            val pct = adherence7 ?: 1f
            SanoCard(Modifier.fillMaxWidth().kairoEntrance(1), accent = MaterialTheme.colorScheme.primary) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("HEALTH SUMMARY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        KairoRollingText(
                            text = if (adherence7 != null) "${(adherence7 * 100).toInt()}% adherence" else "${vitals.size} vitals logged",
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        Text(
                            listOfNotNull(
                                if (activeMeds > 0) "$activeMeds active medicine${if (activeMeds == 1) "" else "s"}" else null,
                                "${reminders.count { it.enabled }} active reminders",
                                if (dueItems.any { it.dueTime < System.currentTimeMillis() }) "${dueItems.count { it.dueTime < System.currentTimeMillis() }} checks overdue" else "Checks up to date",
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    ProgressRing(
                        progress = pct,
                        colors = Sano.extras.fastColors,
                        modifier = Modifier.size(80.dp),
                        strokeWidth = 8.dp,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                if (adherence7 != null) "${(adherence7 * 100).toInt()}%" else "${tracked.size}",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                if (adherence7 != null) "7-day meds" else "areas",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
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
                    StatTile(
                        Icons.Rounded.Medication,
                        adherence30?.let { "${(it * 100).toInt()}%" } ?: "$activeMeds",
                        if (adherence30 != null) "30-day med adherence" else "Active medicines",
                        Brand.Teal,
                        Modifier.weight(1f).kairoEntrance(2),
                    )
                    StatTile(
                        Icons.Rounded.NotificationsActive,
                        "${reminders.count { it.enabled }}",
                        "Scheduled reminders",
                        Brand.Lilac,
                        Modifier.weight(1f).kairoEntrance(3),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    VitalSparkCard(
                        title = "Blood pressure",
                        value = latestBp?.let { HealthVisuals.value(it, s.unitSystem, s.glucoseUnit) } ?: "—",
                        unit = if (latestBp != null) "mmHg" else "",
                        series = bpList.map { it.value.toFloat() },
                        accent = Brand.Rose,
                        statusLabel = latestBp?.let { HealthVisuals.assess(it)?.label ?: "Latest BP" } ?: "Not logged",
                        modifier = Modifier.weight(1f).kairoEntrance(4),
                    )
                    VitalSparkCard(
                        title = if (latestGl != null) "Glucose" else "Heart rate",
                        value = latestGl?.let { HealthVisuals.value(it, s.unitSystem, s.glucoseUnit) } ?: (latestHr?.let { "${it.value.toInt()}" } ?: "—"),
                        unit = if (latestGl != null) HealthVisuals.unit(VitalType.GLUCOSE, s.unitSystem, s.glucoseUnit) else if (latestHr != null) "bpm" else "",
                        series = if (latestGl != null) glList.map { it.value.toFloat() } else hrList.map { it.value.toFloat() },
                        accent = Brand.Coral,
                        statusLabel = latestGl?.let { HealthVisuals.assess(it)?.label } ?: latestHr?.let { HealthVisuals.assess(it)?.label } ?: "Not logged",
                        modifier = Modifier.weight(1f).kairoEntrance(5),
                    )
                }
            }
        }
        if (HealthArea.WATER in tracked || water.isNotEmpty()) {
            item {
                SanoCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Rounded.WaterDrop, Sano.extras.water, size = 36.dp)
                        Spacer(Modifier.size(10.dp))
                        Text("Hydration · last 7 days", style = MaterialTheme.typography.titleLarge)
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
                        "Daily average ${Format.water(waterPerDay.average().toInt(), s.unitSystem)} · goal ${Format.water(s.waterGoalMl, s.unitSystem)}",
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
                            "Average ${String.format(Locale.getDefault(), "%.1f", hours.average())}h/day · ${stats.currentStreak} day streak",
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
        item {
            val unlocked = achievements.count { it.unlocked }
            SectionTitle("Achievements · $unlocked/${achievements.size}")
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                achievements.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { a -> Badge(a, Modifier.weight(1f)) { badge = a } }
                        repeat(3 - row.size) { Box(Modifier.weight(1f)) }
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
            text = { Text("${a.description}\n\nProgress: ${a.label}" + if (a.unlocked) " — unlocked!" else "", textAlign = TextAlign.Center) },
            confirmButton = { TextButton(onClick = { badge = null }) { Text("Nice") } },
        )
    }
}

@Composable
private fun Badge(a: Achievement, modifier: Modifier, onClick: () -> Unit) {
    val color = if (a.unlocked) Visuals.badgeColor(a.icon) else MaterialTheme.colorScheme.outline
    SanoCard(
        modifier = modifier.kairoSpecularSweep(enabled = a.unlocked, periodMs = 5200, sheenColor = color),
        onClick = onClick,
        contentPadding = PaddingValues(vertical = 14.dp, horizontal = 8.dp),
        accent = if (a.unlocked) color else null,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            ProgressRing(a.progress, listOf(color, color), Modifier.size(64.dp), strokeWidth = 5.dp, tickColor = Color.Transparent) {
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

