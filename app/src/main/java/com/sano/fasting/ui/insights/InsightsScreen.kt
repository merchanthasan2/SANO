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
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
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
import com.sano.fasting.domain.Stats
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.Visuals
import com.sano.fasting.ui.components.BarChart
import com.sano.fasting.ui.components.HeroCard
import com.sano.fasting.ui.components.IconBadge
import com.sano.fasting.ui.components.ProgressRing
import com.sano.fasting.ui.components.SanoCard
import com.sano.fasting.ui.components.SectionTitle
import com.sano.fasting.ui.components.SegmentedChoice
import com.sano.fasting.ui.components.StatTile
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
    var period by rememberSaveable { mutableStateOf("Week") }
    var badge by remember { mutableStateOf<Achievement?>(null) }

    val all = completed + listOfNotNull(active)
    val today = LocalDate.now()

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Insights", style = MaterialTheme.typography.headlineMedium)
                    Text("Your rhythm, in numbers", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = openSettings) { Icon(Icons.Rounded.Settings, "Settings") }
            }
        }
        item {
            HeroCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("TOTAL TIME FASTED", style = MaterialTheme.typography.labelMedium, color = Brand.MintSoft)
                        Text(String.format(Locale.getDefault(), "%,.0f h", stats.totalMillis / 3_600_000.0), style = MaterialTheme.typography.displaySmall, color = Color.White)
                        Text("across ${stats.totalFasts} completed fasts", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.75f))
                    }
                    ProgressRing(stats.successRate / 100f, Sano.extras.fastColors, Modifier.size(96.dp), strokeWidth = 10.dp,
                        trackColor = Color.White.copy(alpha = 0.12f), tickColor = Color.Transparent) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${stats.successRate}%", style = MaterialTheme.typography.titleLarge, color = Color.White)
                            Text("on goal", style = MaterialTheme.typography.labelSmall, color = Brand.MintSoft)
                        }
                    }
                }
            }
        }
        item {
            SanoCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Fasting hours", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                SegmentedChoice(listOf("Week", "12 weeks"), period, { it }, { period = it })
                Spacer(Modifier.height(14.dp))
                if (period == "Week") {
                    val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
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
                        "Average ${String.format(Locale.getDefault(), "%.1f", hours.average())}h a day this week · dashed line is your ${s.plan.title} goal",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    Spacer(Modifier.height(8.dp))
                    Text("Average fasting hours per day, by week", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(Icons.Rounded.Timer, Format.duration(stats.averageMillis), "Average fast", Brand.Mint, Modifier.weight(1f))
                    StatTile(Icons.AutoMirrored.Rounded.TrendingUp, Format.duration(stats.longestMillis), "Longest fast", Brand.Lilac, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(Icons.Rounded.LocalFireDepartment, "${stats.currentStreak} days", "Current streak", Brand.Coral, Modifier.weight(1f))
                    StatTile(Icons.Rounded.EmojiEvents, "${stats.bestStreak} days", "Best streak", Brand.Amber, Modifier.weight(1f))
                }
            }
        }
        val moods = completed.mapNotNull { it.mood }
        if (moods.isNotEmpty()) item {
            SanoCard(Modifier.fillMaxWidth()) {
                Text("How fasting feels", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Average mood: ${Visuals.moods[moods.average().toInt().coerceIn(0, 4)]} ${Visuals.moodLabels[moods.average().toInt().coerceIn(0, 4)]}",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Visuals.moods.forEachIndexed { i, e ->
                        val n = moods.count { it == i }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(e, fontSize = 26.sp)
                            Text("$n", style = MaterialTheme.typography.titleMedium)
                        }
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
    SanoCard(modifier, onClick = onClick, contentPadding = PaddingValues(vertical = 14.dp, horizontal = 8.dp)) {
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

