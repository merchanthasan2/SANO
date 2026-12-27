package com.sano.fasting.ui.meds

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.sano.fasting.data.ReminderEntity
import com.sano.fasting.domain.CadenceSchedule
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.ReminderCadence
import com.sano.fasting.domain.ReminderKind
import com.sano.fasting.domain.ReminderPresets
import com.sano.fasting.ui.components.GradientButton
import com.sano.fasting.ui.components.TimeOfDayDialog
import com.sano.fasting.ui.health.DeleteButton
import com.sano.fasting.ui.journal.SheetScaffold
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CadenceControls(
    cadence: ReminderCadence,
    onCadenceChange: (ReminderCadence) -> Unit,
    daysOfWeek: Set<Int>,
    onDaysChange: (Set<Int>) -> Unit,
    dayOfMonth: Int,
    onDayOfMonthChange: (Int) -> Unit,
    monthOfYear: Int,
    onMonthChange: (Int) -> Unit,
    allowAsNeeded: Boolean = false,
) {
    val options = if (allowAsNeeded) ReminderCadence.entries else ReminderCadence.repeating
    Text("Repeat", style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { c ->
            FilterChip(
                selected = cadence == c,
                onClick = { onCadenceChange(c) },
                label = { Text(c.label) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
            )
        }
    }

    when (cadence) {
        ReminderCadence.WEEKLY -> {
            Text("On days", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DayOfWeek.entries.forEach { dow ->
                    val iso = dow.value
                    val selected = iso in daysOfWeek
                    FilterChip(
                        selected = selected,
                        onClick = {
                            val next = if (selected && daysOfWeek.size > 1) daysOfWeek - iso else daysOfWeek + iso
                            onDaysChange(next)
                        },
                        label = { Text(dow.getDisplayName(TextStyle.SHORT, Locale.getDefault())) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                    )
                }
            }
        }
        ReminderCadence.MONTHLY -> {
            DayOfMonthStepper(dayOfMonth, onDayOfMonthChange)
        }
        ReminderCadence.QUARTERLY, ReminderCadence.HALF_YEARLY, ReminderCadence.YEARLY -> {
            Text(if (cadence == ReminderCadence.YEARLY) "Month" else "Starting month", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Month.entries.forEach { m ->
                    FilterChip(
                        selected = monthOfYear == m.value,
                        onClick = { onMonthChange(m.value) },
                        label = { Text(m.getDisplayName(TextStyle.SHORT, Locale.getDefault())) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                    )
                }
            }
            DayOfMonthStepper(dayOfMonth, onDayOfMonthChange)
        }
        else -> Unit
    }
}

@Composable
private fun DayOfMonthStepper(day: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Day of month", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
        FilledTonalIconButton(onClick = { onChange((day - 1).coerceAtLeast(1)) }, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.Remove, "Previous day")
        }
        Text(
            day.toString(),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 14.dp),
        )
        FilledTonalIconButton(onClick = { onChange((day + 1).coerceAtMost(31)) }, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.Add, "Next day")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReminderSheet(
    initial: ReminderEntity?,
    onDismiss: () -> Unit,
    onSave: (ReminderEntity) -> Unit,
    onDelete: ((ReminderEntity) -> Unit)? = null,
    onTest: ((ReminderEntity) -> Unit)? = null,
) {
    val today = remember { LocalDate.now() }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var kind by remember { mutableStateOf(ReminderKind.of(initial?.kind ?: ReminderKind.TEST.key)) }
    var cadence by remember { mutableStateOf(ReminderCadence.of(initial?.frequency ?: ReminderCadence.DAILY.key)) }
    var minuteOfDay by remember { mutableIntStateOf(initial?.minuteOfDay ?: 9 * 60) }
    var daysOfWeek by remember {
        mutableStateOf(
            initial?.let { CadenceSchedule.parseDaysOfWeek(it.daysOfWeek) }?.ifEmpty { setOf(today.dayOfWeek.value) }
                ?: setOf(today.dayOfWeek.value)
        )
    }
    var dayOfMonth by remember { mutableIntStateOf(initial?.dayOfMonth ?: today.dayOfMonth) }
    var monthOfYear by remember { mutableIntStateOf(initial?.monthOfYear ?: today.monthValue) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var enabled by remember { mutableStateOf(initial?.enabled ?: true) }
    var pickTime by remember { mutableStateOf(false) }

    fun buildDraft(): ReminderEntity = (initial ?: ReminderEntity(title = "")).copy(
        title = title.trim().ifEmpty { kind.label },
        kind = kind.key,
        frequency = cadence.key,
        minuteOfDay = minuteOfDay,
        daysOfWeek = CadenceSchedule.daysOfWeekCsv(daysOfWeek),
        dayOfMonth = dayOfMonth,
        monthOfYear = monthOfYear,
        enabled = enabled,
        notes = notes.trim(),
    )

    SheetScaffold(if (initial == null) "Add reminder" else "Edit reminder", onDismiss) {
        if (initial == null) {
            Text("Quick templates", style = MaterialTheme.typography.labelLarge)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReminderPresets.all.forEach { p ->
                    FilterChip(
                        selected = title == p.title,
                        onClick = {
                            title = p.title
                            kind = p.kind
                            cadence = p.cadence
                            minuteOfDay = p.minuteOfDay
                            notes = p.notes
                        },
                        label = { Text("${p.title} · ${p.cadence.label}") },
                    )
                }
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it.take(80) },
            label = { Text("Reminder title") },
            placeholder = { Text("e.g. HbA1c blood test or Blood pressure") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )

        Text("Category", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ReminderKind.entries.forEach { k ->
                FilterChip(
                    selected = kind == k,
                    onClick = { kind = k },
                    label = { Text(k.label) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                )
            }
        }

        CadenceControls(
            cadence = cadence,
            onCadenceChange = { cadence = it },
            daysOfWeek = daysOfWeek,
            onDaysChange = { daysOfWeek = it },
            dayOfMonth = dayOfMonth,
            onDayOfMonthChange = { dayOfMonth = it },
            monthOfYear = monthOfYear,
            onMonthChange = { monthOfYear = it },
            allowAsNeeded = false,
        )

        OutlinedButton(
            onClick = { pickTime = true },
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
        ) {
            Icon(Icons.Rounded.Schedule, null)
            Spacer(Modifier.width(8.dp))
            Text("Time · ${Format.minuteOfDay(minuteOfDay)}", modifier = Modifier.weight(1f))
            Text("Change")
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it.take(140) },
            label = { Text("Notes (optional)") },
            placeholder = { Text("e.g. Fast 10h before lab draw") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
        )

        if (onTest != null) {
            TextButton(
                onClick = { onTest(buildDraft()) },
                modifier = Modifier.align(Alignment.End),
            ) {
                Icon(Icons.Rounded.NotificationsActive, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Test notification now")
            }
        }

        GradientButton(
            "Save reminder",
            icon = Icons.Rounded.Check,
            enabled = title.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            onClick = { onSave(buildDraft()) },
        )
        if (initial != null && onDelete != null) {
            DeleteButton("Delete reminder") { onDelete(initial) }
        }
    }

    if (pickTime) {
        TimeOfDayDialog(minuteOfDay, "Reminder time", onDismiss = { pickTime = false }) { m ->
            minuteOfDay = m
            pickTime = false
        }
    }
}
