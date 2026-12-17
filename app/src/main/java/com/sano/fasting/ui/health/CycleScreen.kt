package com.sano.fasting.ui.health

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sano.fasting.data.CycleEntryEntity
import com.sano.fasting.data.UserSettings
import com.sano.fasting.domain.CycleMood
import com.sano.fasting.domain.CyclePhase
import com.sano.fasting.domain.CycleSymptom
import com.sano.fasting.domain.FlowLevel
import com.sano.fasting.domain.Health
import com.sano.fasting.domain.OvulationResult
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.components.EmptyState
import com.sano.fasting.ui.components.GradientButton
import com.sano.fasting.ui.components.IconBadge
import com.sano.fasting.ui.components.Pill
import com.sano.fasting.ui.components.SanoCard
import com.sano.fasting.ui.components.SectionTitle
import com.sano.fasting.ui.components.SheetScaffold
import com.sano.fasting.ui.theme.Brand
import com.sano.fasting.ui.theme.Sano
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun CycleScreen(
    vm: SanoViewModel,
    s: UserSettings,
    onBack: () -> Unit,
) {
    val entries by vm.cycleEntries.collectAsStateWithLifecycle()
    val summary by vm.cycleSummary.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    val byDay = remember(entries) { entries.associateBy { LocalDate.ofEpochDay(it.epochDay) } }

    var monthOffset by remember { mutableIntStateOf(0) }
    val displayMonth = YearMonth.from(today).plusMonths(monthOffset.toLong())
    var editingDay by remember { mutableStateOf<LocalDate?>(null) }
    var showCycleSettings by remember { mutableStateOf(false) }

    val cycleColor = Sano.extras.cycle

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Period & Cycle", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "Flow, symptoms & cycle predictions",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showCycleSettings = true }) {
                        Icon(Icons.Rounded.Tune, "Cycle settings")
                    }
                },
                windowInsets = WindowInsets(0),
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                SanoCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Rounded.CalendarMonth, cycleColor, size = 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    summary.currentCycleDay != null && summary.currentPhase != null ->
                                        "Cycle day ${summary.currentCycleDay} · ${summary.currentPhase!!.label}"
                                    else -> "Cycle overview"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = cycleColor,
                            )
                            Spacer(Modifier.height(2.dp))
                            val headline = when {
                                summary.isOnPeriodToday -> "Period active"
                                summary.daysUntilNextPeriod == null -> "Log your last period"
                                summary.daysUntilNextPeriod == 0 -> "Period expected today"
                                summary.daysUntilNextPeriod == 1 -> "Period expected tomorrow"
                                summary.daysUntilNextPeriod!! < 0 -> "Late by ${-summary.daysUntilNextPeriod!!} days"
                                else -> "Next period in ${summary.daysUntilNextPeriod} days"
                            }
                            Text(headline, style = MaterialTheme.typography.headlineSmall)
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    val subline = when {
                        summary.nextPeriodStart != null -> {
                            val fmt = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
                            buildString {
                                append("Estimated start ${fmt.format(summary.nextPeriodStart)}")
                                summary.ovulationDay?.let {
                                    if (!it.isBefore(today.minusDays(2))) append(" · Ovulation est. ${fmt.format(it)}")
                                }
                            }
                        }
                        else -> "Tap any date below or Log Today to start automatic cycle tracking and predictions."
                    }
                    Text(subline, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CycleStatPill("Avg cycle", "${summary.averageCycleLength} days", Modifier.weight(1f))
                        CycleStatPill("Avg period", "${summary.averagePeriodLength} days", Modifier.weight(1f))
                        CycleStatPill("Cycles logged", "${summary.spans.size}", Modifier.weight(1f))
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { editingDay = today },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = cycleColor, contentColor = Color.White),
                        ) {
                            Text(if (byDay[today] != null) "Edit today" else "Log today")
                        }
                        if (!summary.isOnPeriodToday) {
                            OutlinedButton(
                                onClick = {
                                    val cur = byDay[today]
                                    vm.saveCycleEntry(
                                        (cur ?: CycleEntryEntity(epochDay = today.toEpochDay()))
                                            .copy(flow = FlowLevel.MEDIUM.key)
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text("Period started")
                            }
                        }
                    }
                }
            }

            item {
                SanoCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            displayMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault()) + " ${displayMonth.year}",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        if (monthOffset != 0) {
                            TextButton(onClick = { monthOffset = 0 }) { Text("Today") }
                        }
                        IconButton(onClick = { monthOffset-- }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Previous month")
                        }
                        IconButton(onClick = { monthOffset++ }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next month")
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth()) {
                        listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                            Text(
                                d,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))

                    val firstOfMonth = displayMonth.atDay(1)
                    val leadingEmpty = firstOfMonth.dayOfWeek.value - 1
                    val daysInMonth = displayMonth.lengthOfMonth()
                    val totalCells = ((leadingEmpty + daysInMonth + 6) / 7) * 7

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (weekStart in 0 until totalCells step 7) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                for (col in 0 until 7) {
                                    val cellIdx = weekStart + col
                                    val dayNum = cellIdx - leadingEmpty + 1
                                    if (dayNum < 1 || dayNum > daysInMonth) {
                                        Spacer(Modifier.weight(1f).aspectRatio(1f))
                                    } else {
                                        val date = displayMonth.atDay(dayNum)
                                        val entry = byDay[date]
                                        val flow = FlowLevel.of(entry?.flow)
                                        val isPredicted = date in summary.predictedPeriodDays && flow == null
                                        val isFertile = date in summary.fertileDays && flow == null && !isPredicted
                                        val isOvulation = date == summary.ovulationDay
                                        val isToday = date == today
                                        val hasNotes = entry != null && (
                                            entry.symptoms.isNotBlank() ||
                                                entry.mood != null ||
                                                entry.ovulationTest != null ||
                                                !entry.note.isNullOrBlank()
                                            )

                                        CycleCalendarCell(
                                            dayNum = dayNum,
                                            flow = flow,
                                            isPredicted = isPredicted,
                                            isFertile = isFertile,
                                            isOvulation = isOvulation,
                                            isToday = isToday,
                                            hasDetails = hasNotes,
                                            cycleColor = cycleColor,
                                            modifier = Modifier.weight(1f),
                                            onClick = { if (!date.isAfter(today)) editingDay = date },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        CalendarLegend("Period", cycleColor, filled = true)
                        CalendarLegend("Predicted", cycleColor, filled = false)
                        CalendarLegend("Fertile", MaterialTheme.colorScheme.primary, filled = false)
                        CalendarLegend("Symptoms", MaterialTheme.colorScheme.onSurfaceVariant, filled = true)
                    }
                }
            }

            item { SectionTitle("Cycle history") }

            if (summary.spans.isEmpty()) {
                item {
                    SanoCard(Modifier.fillMaxWidth()) {
                        EmptyState(
                            Icons.Rounded.CalendarMonth,
                            "No cycles logged yet",
                            "Tap any date on the calendar to log your flow and symptoms. Your data stays encrypted on this phone.",
                        )
                    }
                }
            } else {
                summary.spans.reversed().forEach { span ->
                    item(key = "span_${span.start.toEpochDay()}") {
                        val fmt = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())
                        val shortFmt = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
                        SanoCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp), onClick = { editingDay = span.start }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "${fmt.format(span.start)} – ${shortFmt.format(span.end)}",
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        "Period ${span.lengthDays} day${if (span.lengthDays == 1) "" else "s"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                span.cycleLengthAfter?.let { len ->
                                    val normal = len in 21..35
                                    Pill(
                                        "$len-day cycle",
                                        if (normal) MaterialTheme.colorScheme.primary else Brand.Amber,
                                    )
                                } ?: Pill("Current", cycleColor)
                            }
                        }
                    }
                }
            }

            val recentSymptomLogs = entries.filter {
                it.symptoms.isNotBlank() || it.mood != null || it.ovulationTest != null || !it.note.isNullOrBlank()
            }.sortedByDescending { it.epochDay }.take(8)
            if (recentSymptomLogs.isNotEmpty()) {
                item { SectionTitle("Recent logs & symptoms") }
                recentSymptomLogs.forEach { entry ->
                    val d = LocalDate.ofEpochDay(entry.epochDay)
                    val symLabels = CycleSymptom.parse(entry.symptoms).map { it.label }
                    val moodLabel = CycleMood.of(entry.mood)?.label
                    val ovuLabel = OvulationResult.of(entry.ovulationTest)?.let { "LH: ${it.label}" }
                    val flowLabel = FlowLevel.of(entry.flow)?.label
                    val details = listOfNotNull(flowLabel, moodLabel, ovuLabel) + symLabels
                    item(key = "clog_${entry.epochDay}") {
                        SanoCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp), onClick = { editingDay = d }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()).format(d),
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        details.joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    entry.note?.takeIf { it.isNotBlank() }?.let {
                                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    Health.DISCLAIMER,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(4.dp),
                )
            }
        }
    }

    editingDay?.let { day ->
        CycleDaySheet(
            date = day,
            initial = byDay[day],
            cycleColor = cycleColor,
            onDismiss = { editingDay = null },
            onSave = { entry -> vm.saveCycleEntry(entry); editingDay = null },
            onDelete = if (byDay[day] != null) {
                { vm.deleteCycleDay(day.toEpochDay()); editingDay = null }
            } else null,
        )
    }

    if (showCycleSettings) {
        CycleSettingsDialog(
            s = s,
            onDismiss = { showCycleSettings = false },
            onSave = { cycleLen, periodLen, remind ->
                vm.updateSettings {
                    it.copy(cycleLengthDays = cycleLen, periodLengthDays = periodLen, remindPeriod = remind)
                }
                showCycleSettings = false
            },
        )
    }
}

@Composable
private fun CycleStatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Text(value, style = MaterialTheme.typography.titleSmall, maxLines = 1)
    }
}

@Composable
private fun CycleCalendarCell(
    dayNum: Int,
    flow: FlowLevel?,
    isPredicted: Boolean,
    isFertile: Boolean,
    isOvulation: Boolean,
    isToday: Boolean,
    hasDetails: Boolean,
    cycleColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bg = when {
        flow != null -> cycleColor.copy(alpha = if (flow == FlowLevel.SPOTTING) 0.45f else 0.92f)
        isPredicted -> cycleColor.copy(alpha = 0.12f)
        isFertile -> MaterialTheme.colorScheme.primary.copy(alpha = if (isOvulation) 0.22f else 0.11f)
        else -> Color.Transparent
    }
    val textColor = when {
        flow != null -> Color.White
        isToday -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val border = when {
        isToday -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        isPredicted -> BorderStroke(1.dp, cycleColor.copy(alpha = 0.55f))
        else -> null
    }
    Box(
        modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .then(if (border != null) Modifier.border(border, RoundedCornerShape(10.dp)) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                dayNum.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = textColor,
                fontWeight = if (isToday || flow != null) FontWeight.Bold else FontWeight.Medium,
            )
            if (hasDetails) {
                Box(
                    Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(if (flow != null) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                )
            }
        }
    }
}

@Composable
private fun CalendarLegend(label: String, color: Color, filled: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            Modifier
                .size(10.dp)
                .clip(CircleShape)
                .then(
                    if (filled) Modifier.background(color)
                    else Modifier.background(color.copy(alpha = 0.18f)).border(1.dp, color, CircleShape)
                )
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CycleDaySheet(
    date: LocalDate,
    initial: CycleEntryEntity?,
    cycleColor: Color,
    onDismiss: () -> Unit,
    onSave: (CycleEntryEntity) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var flow by remember { mutableStateOf(FlowLevel.of(initial?.flow)) }
    var symptoms by remember { mutableStateOf(CycleSymptom.parse(initial?.symptoms ?: "")) }
    var mood by remember { mutableStateOf(CycleMood.of(initial?.mood)) }
    var ovulation by remember { mutableStateOf(OvulationResult.of(initial?.ovulationTest)) }
    var note by remember { mutableStateOf(initial?.note ?: "") }

    val fmt = DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault())

    SheetScaffold(
        title = fmt.format(date),
        subtitle = "Record menstrual flow, symptoms and mood",
        onDismiss = onDismiss,
        trailing = onDelete?.let { del ->
            {
                IconButton(onClick = del) {
                    Icon(Icons.Rounded.Delete, "Clear day", tint = MaterialTheme.colorScheme.error)
                }
            }
        },
    ) {
        Text("Flow", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = flow == null, onClick = { flow = null }, label = { Text("None") })
            FlowLevel.entries.forEach { level ->
                FilterChip(
                    selected = flow == level,
                    onClick = { flow = if (flow == level) null else level },
                    label = { Text(level.label) },
                )
            }
        }

        Text("Symptoms", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            CycleSymptom.entries.forEach { s ->
                FilterChip(
                    selected = s in symptoms,
                    onClick = { symptoms = if (s in symptoms) symptoms - s else symptoms + s },
                    label = { Text(s.label) },
                )
            }
        }

        Text("Mood", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            CycleMood.entries.forEach { m ->
                FilterChip(
                    selected = mood == m,
                    onClick = { mood = if (mood == m) null else m },
                    label = { Text(m.label) },
                )
            }
        }

        Text("Ovulation test (optional)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OvulationResult.entries.forEach { o ->
                FilterChip(
                    selected = ovulation == o,
                    onClick = { ovulation = if (ovulation == o) null else o },
                    label = { Text(o.label) },
                )
            }
        }

        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Notes (optional)") },
            singleLine = false,
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )

        GradientButton(
            text = "Save day",
            icon = Icons.Rounded.Check,
            colors = listOf(cycleColor, cycleColor),
            contentColor = Color.White,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                onSave(
                    CycleEntryEntity(
                        id = initial?.id ?: 0L,
                        epochDay = date.toEpochDay(),
                        flow = flow?.key,
                        symptoms = CycleSymptom.csv(symptoms),
                        mood = mood?.key,
                        ovulationTest = ovulation?.key,
                        note = note.trim().ifEmpty { null },
                    )
                )
            },
        )
    }
}

@Composable
private fun CycleSettingsDialog(
    s: UserSettings,
    onDismiss: () -> Unit,
    onSave: (Int, Int, Boolean) -> Unit,
) {
    var cycleLen by remember { mutableIntStateOf(s.cycleLengthDays.coerceIn(18, 45)) }
    var periodLen by remember { mutableIntStateOf(s.periodLengthDays.coerceIn(2, 10)) }
    var remind by remember { mutableStateOf(s.remindPeriod) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cycle preferences") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    Text("Typical cycle length: $cycleLen days", style = MaterialTheme.typography.titleSmall)
                    Slider(
                        value = cycleLen.toFloat(),
                        onValueChange = { cycleLen = it.roundToInt() },
                        valueRange = 21f..45f,
                        steps = 23,
                    )
                }
                Column {
                    Text("Typical period length: $periodLen days", style = MaterialTheme.typography.titleSmall)
                    Slider(
                        value = periodLen.toFloat(),
                        onValueChange = { periodLen = it.roundToInt() },
                        valueRange = 2f..10f,
                        steps = 7,
                    )
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.NotificationsActive, null, tint = Sano.extras.cycle, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Period reminder", style = MaterialTheme.typography.titleSmall)
                        Text("${s.periodReminderDaysBefore} days before estimated start", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = remind, onCheckedChange = { remind = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(cycleLen, periodLen, remind) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
