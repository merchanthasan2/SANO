package com.sano.fasting.ui.journal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sano.fasting.data.FastEntity
import com.sano.fasting.data.MealEntity
import com.sano.fasting.data.UserSettings
import com.sano.fasting.data.WeightEntity
import com.sano.fasting.data.durationMillis
import com.sano.fasting.data.reachedGoal
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.Stats
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.SheetRequest
import com.sano.fasting.ui.Visuals
import com.sano.fasting.ui.components.MealQualityVectorMark
import com.sano.fasting.ui.components.MoodVectorMark
import com.sano.fasting.ui.components.EmptyState
import com.sano.fasting.ui.components.IconBadge
import com.sano.fasting.ui.components.SanoCard
import com.sano.fasting.ui.theme.Brand
import com.sano.fasting.ui.theme.Sano
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private sealed interface DayEntry { val time: Long }
private data class FastItem(val fast: FastEntity) : DayEntry { override val time get() = fast.endTime ?: fast.startTime }
private data class MealItem(val meal: MealEntity) : DayEntry { override val time get() = meal.time }
private data class WeightItem(val weight: WeightEntity) : DayEntry { override val time get() = weight.time }

@Composable
fun JournalScreen(
    vm: SanoViewModel,
    s: UserSettings,
    sheetRequest: SheetRequest?,
    onSheetHandled: () -> Unit,
    openSettings: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val completed by vm.completed.collectAsStateWithLifecycle()
    val active by vm.active.collectAsStateWithLifecycle()
    val meals by vm.meals.collectAsStateWithLifecycle()
    val weights by vm.weights.collectAsStateWithLifecycle()
    val water by vm.water.collectAsStateWithLifecycle()
    val stats by vm.stats.collectAsStateWithLifecycle()

    var month by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    var selected by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    val ym = YearMonth.parse(month)
    val day = LocalDate.parse(selected)

    var editMeal by remember { mutableStateOf<MealEntity?>(null) }
    var newMeal by rememberSaveable { mutableStateOf(false) }
    var editFast by remember { mutableStateOf<FastEntity?>(null) }
    var newFast by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(sheetRequest) {
        if (sheetRequest == SheetRequest.MEAL) { newMeal = true; onSheetHandled() }
    }

    val mealDays = remember(meals) { meals.map { Format.localDate(it.time) }.toSet() }
    val from = Format.startOfDay(day); val to = Format.startOfDay(day.plusDays(1))
    val allFasts = completed + listOfNotNull(active)
    val entries: List<DayEntry> = remember(day, completed, active, meals, weights) {
        (allFasts.filter { f -> f.endTime?.let { Format.localDate(it) == day } ?: (day == LocalDate.now()) }.map { FastItem(it) } +
            meals.filter { it.time in from until to }.map { MealItem(it) } +
            weights.filter { it.time in from until to }.map { WeightItem(it) }).sortedByDescending { it.time }
    }
    val fastedHours = remember(day, allFasts) { Stats.hoursPerDay(allFasts, listOf(day)).first() }
    val waterMl = remember(day, water) { water.filter { it.time in from until to }.sumOf { it.ml } }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onBack != null) {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Journal", style = MaterialTheme.typography.headlineMedium)
                        Text("Daily meals, weight & activity log", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = openSettings) { Icon(Icons.Rounded.Settings, "Settings") }
                }
            }
            item {
                CalendarCard(ym, day, stats.goalDays, stats.partialDays, mealDays,
                    onMonth = { month = it.toString() }, onSelect = { selected = it.toString() })
            }
            item {
                Text(
                    if (day == LocalDate.now()) "Today" else DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()).format(day),
                    style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 4.dp),
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MiniStat(Icons.Rounded.Timer, String.format(Locale.getDefault(), "%.1fh", fastedHours), "fasted", Brand.Mint, Modifier.weight(1f))
                    MiniStat(Icons.Rounded.Restaurant, "${entries.count { it is MealItem }}", "meals", Brand.Amber, Modifier.weight(1f))
                    MiniStat(Icons.Rounded.WaterDrop, Format.water(waterMl, s.unitSystem), "water", Sano.extras.water, Modifier.weight(1f))
                }
            }
            if (entries.isEmpty()) item {
                SanoCard(Modifier.fillMaxWidth()) {
                    EmptyState(Icons.Rounded.EventNote, "Nothing logged", "Fasts, meals and weigh-ins for this day will appear here.")
                }
            }
            items(entries, key = { e ->
                when (e) { is FastItem -> "f${e.fast.id}"; is MealItem -> "m${e.meal.id}"; is WeightItem -> "w${e.weight.id}" }
            }) { e ->
                when (e) {
                    is FastItem -> FastEntryCard(e.fast) { if (e.fast.endTime != null) editFast = e.fast }
                    is MealItem -> MealEntryCard(e.meal) { editMeal = e.meal }
                    is WeightItem -> WeightEntryCard(e.weight, s)
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { newMeal = true },
            icon = { Icon(Icons.Rounded.Restaurant, null) },
            text = { Text("Log meal") },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
        )
    }

    if (newMeal || editMeal != null) {
        val nowOnDay = if (day == LocalDate.now()) System.currentTimeMillis() else Format.startOfDay(day) + 12 * 3_600_000L
        MealSheet(
            initial = editMeal,
            defaultTime = nowOnDay,
            onDismiss = { newMeal = false; editMeal = null },
            onSave = { vm.saveMeal(it); newMeal = false; editMeal = null },
            onDelete = { vm.deleteMeal(it); editMeal = null },
        )
    }
    if (newFast || editFast != null) {
        FastEditSheet(
            initial = editFast,
            defaultGoalHours = s.plan.fastHours,
            planId = s.planId,
            day = day,
            onDismiss = { newFast = false; editFast = null },
            onSave = { vm.saveFast(it); newFast = false; editFast = null },
            onDelete = { vm.deleteFast(it); editFast = null },
        )
    }
}

@Composable
private fun MiniStat(icon: androidx.compose.ui.graphics.vector.ImageVector, value: String, label: String, tint: Color, modifier: Modifier) {
    SanoCard(modifier, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(value, style = MaterialTheme.typography.titleSmall, maxLines = 1)
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CalendarCard(
    month: YearMonth,
    selected: LocalDate,
    goalDays: Set<LocalDate>,
    partialDays: Set<LocalDate>,
    mealDays: Set<LocalDate>,
    onMonth: (YearMonth) -> Unit,
    onSelect: (LocalDate) -> Unit,
) {
    val today = LocalDate.now()
    val fast = Sano.extras.fastColors
    val partial = Sano.extras.warning
    SanoCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onMonth(month.minusMonths(1)) }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Previous month") }
            Text(
                month.month.getDisplayName(TextStyle.FULL, Locale.getDefault()) + " " + month.year,
                style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { onMonth(month.plusMonths(1)) }, enabled = month < YearMonth.now()) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next month")
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            DayOfWeek.values().forEach { d ->
                Text(
                    d.getDisplayName(TextStyle.NARROW, Locale.getDefault()), modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        val first = month.atDay(1)
        val lead = first.dayOfWeek.value - 1
        val cells = lead + month.lengthOfMonth()
        val rows = (cells + 6) / 7
        for (r in 0 until rows) {
            Row(Modifier.fillMaxWidth()) {
                for (c in 0 until 7) {
                    val idx = r * 7 + c - lead
                    Box(Modifier.weight(1f).aspectRatio(1f).padding(3.dp), contentAlignment = Alignment.Center) {
                        if (idx in 0 until month.lengthOfMonth()) {
                            val date = month.atDay(idx + 1)
                            val isGoal = date in goalDays
                            val isPartial = date in partialDays
                            val isSel = date == selected
                            val future = date.isAfter(today)
                            Box(
                                Modifier.fillMaxSize().clip(CircleShape)
                                    .then(if (isGoal) Modifier.background(Brush.linearGradient(fast)) else Modifier)
                                    .then(if (isPartial) Modifier.border(2.dp, partial, CircleShape) else Modifier)
                                    .then(if (isSel) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                    .clickable(enabled = !future) { onSelect(date) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "${idx + 1}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (date == today) FontWeight.ExtraBold else FontWeight.Medium,
                                    color = when {
                                        isGoal -> Color(0xFF0B201A)
                                        future -> MaterialTheme.colorScheme.outline
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                )
                                if (date in mealDays) Box(
                                    Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp).size(4.dp).clip(CircleShape)
                                        .background(if (isGoal) Color(0xFF0B201A) else Brand.Amber)
                                )
                            }
                        }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(top = 8.dp, start = 6.dp)) {
            Legend(Brush.linearGradient(fast), "Goal met")
            LegendRing(partial, "Partial")
            Legend(Brush.linearGradient(listOf(Brand.Amber, Brand.Amber)), "Meal logged", dot = true)
        }
    }
}

@Composable
private fun Legend(brush: Brush, label: String, dot: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(if (dot) 6.dp else 12.dp).clip(CircleShape).background(brush))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LegendRing(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).border(2.dp, color, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun FastEntryCard(f: FastEntity, onClick: () -> Unit) {
    val reached = f.reachedGoal()
    val color = if (f.endTime == null) Brand.Mint else if (reached) Sano.extras.success else Sano.extras.warning
    SanoCard(Modifier.fillMaxWidth(), onClick = onClick, contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.Timer, color, size = 44.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (f.endTime == null) "Fasting now · ${Format.duration(f.durationMillis())}" else "Fast · ${Format.duration(f.durationMillis())}",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    "${Format.time(f.startTime)} → ${f.endTime?.let { Format.dayTime(it) } ?: "now"} · goal ${f.targetMinutes / 60}h",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                f.note?.let { Text("“$it”", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2) }
            }
            f.mood?.let { MoodVectorMark(index = it, accent = Visuals.moodColor(it), size = 26.dp, selected = true) }
        }
    }
}

@Composable
private fun MealEntryCard(m: MealEntity, onClick: () -> Unit) {
    val color = Visuals.mealColor(m.type)
    SanoCard(Modifier.fillMaxWidth(), onClick = onClick, contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Visuals.mealIcon(m.type), color, size = 44.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(m.description.ifBlank { m.type }, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                Text(
                    listOfNotNull(m.type, Format.time(m.time), m.calories?.let { "$it kcal" }).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            m.quality?.let { q -> MealQualityVectorMark(index = q - 1, accent = Visuals.qualityColor(q), size = 24.dp) }
        }
    }
}

@Composable
private fun WeightEntryCard(w: WeightEntity, s: UserSettings) {
    SanoCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.MonitorWeight, Brand.Teal, size = 44.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Weigh-in · ${Format.weight(w.kg, s.unitSystem)}", style = MaterialTheme.typography.titleMedium)
                Text(Format.time(w.time), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

