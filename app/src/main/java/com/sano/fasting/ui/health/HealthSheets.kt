package com.sano.fasting.ui.health

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sano.fasting.data.LabResultEntity
import com.sano.fasting.data.MedicationEntity
import com.sano.fasting.data.UnitSystem
import com.sano.fasting.data.VitalEntity
import com.sano.fasting.domain.Assessment
import com.sano.fasting.domain.CadenceSchedule
import com.sano.fasting.domain.DayBucket
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.GlucoseContext
import com.sano.fasting.domain.GlucoseUnit
import com.sano.fasting.domain.Health
import com.sano.fasting.domain.HeartRateContext
import com.sano.fasting.domain.LabCatalog
import com.sano.fasting.domain.LabGroup
import com.sano.fasting.domain.LabMarker
import com.sano.fasting.domain.ReminderCadence
import com.sano.fasting.domain.VitalType
import com.sano.fasting.ui.care.amount
import com.sano.fasting.ui.components.ChoiceChip
import com.sano.fasting.ui.components.DateTimePickerDialog
import com.sano.fasting.ui.components.DecimalField
import com.sano.fasting.ui.components.Pill
import com.sano.fasting.ui.components.SanoPrimaryButton
import com.sano.fasting.ui.components.SanoSwitch
import com.sano.fasting.ui.components.TimeOfDayDialog
import com.sano.fasting.ui.components.parseDecimal
import com.sano.fasting.ui.journal.SheetScaffold
import com.sano.fasting.ui.journal.TimeButton
import com.sano.fasting.ui.meds.CadenceControls
import java.time.LocalDate
import java.util.Locale

private fun plain(v: Double, decimals: Int) = when (decimals) {
    0 -> String.format(Locale.US, "%.0f", v)
    1 -> String.format(Locale.US, "%.1f", v)
    else -> String.format(Locale.US, "%.2f", v)
}

@Composable
fun AssessmentPill(a: Assessment?, modifier: Modifier = Modifier) {
    if (a != null) Pill(a.label, HealthVisuals.levelColor(a.level), modifier)
}

@Composable
fun DeleteButton(label: String, onClick: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    TextButton(onClick = { confirm = true }, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error)
        Spacer(Modifier.width(6.dp))
        Text(label, color = MaterialTheme.colorScheme.error)
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("$label?") },
        text = { Text("This can't be undone.") },
        confirmButton = { TextButton(onClick = { confirm = false; onClick() }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
    )
}

// ---------------------------------------------------------------------------------------------------------------------
// Vitals

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VitalSheet(
    type: VitalType,
    units: UnitSystem,
    glucoseUnit: GlucoseUnit,
    initial: VitalEntity?,
    onDismiss: () -> Unit,
    onSave: (VitalEntity) -> Unit,
    onDelete: ((VitalEntity) -> Unit)? = null,
) {
    fun initText(v: Double?): String = when {
        v == null -> ""
        type == VitalType.GLUCOSE -> plain(Health.glucoseValue(v, glucoseUnit), if (glucoseUnit == GlucoseUnit.MMOL_L) 1 else 0)
        type == VitalType.TEMPERATURE -> plain(Health.tempValue(v, units), 1)
        type == VitalType.KETONES -> plain(v, 1)
        else -> plain(v, 0)
    }
    var main by remember { mutableStateOf(initText(initial?.value)) }
    var second by remember { mutableStateOf(initial?.value2?.let { plain(it, 0) } ?: "") }
    var pulse by remember { mutableStateOf(initial?.value3?.let { plain(it, 0) } ?: "") }
    var context by remember { mutableStateOf(GlucoseContext.of(initial?.context ?: guessGlucoseContext())) }
    var time by remember { mutableLongStateOf(initial?.time ?: System.currentTimeMillis()) }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var pick by remember { mutableStateOf(false) }

    val a = parseDecimal(main)
    val b = parseDecimal(second)
    val stored: Double? = a?.let {
        when (type) {
            VitalType.GLUCOSE -> Health.glucoseToMgdl(it, glucoseUnit)
            VitalType.TEMPERATURE -> Health.tempToC(it, units)
            else -> it
        }
    }
    val valid = when (type) {
        VitalType.BLOOD_PRESSURE -> a != null && b != null && a in 50.0..300.0 && b in 30.0..200.0 && a > b
        VitalType.GLUCOSE -> stored != null && stored in 10.0..900.0
        VitalType.HEART_RATE -> a != null && a in 20.0..250.0
        VitalType.SPO2 -> a != null && a in 50.0..100.0
        VitalType.KETONES -> a != null && a in 0.0..15.0
        VitalType.TEMPERATURE -> stored != null && stored in 30.0..45.0
    }
    val draft = if (valid && stored != null) VitalEntity(
        id = initial?.id ?: 0, time = time, type = type.key, value = stored,
        value2 = if (type == VitalType.BLOOD_PRESSURE) b else null,
        value3 = if (type == VitalType.BLOOD_PRESSURE) parseDecimal(pulse)?.takeIf { it in 20.0..250.0 } else null,
        context = when (type) {
            VitalType.GLUCOSE -> context.key
            VitalType.HEART_RATE -> HeartRateContext.afterEdit(initial?.context).key
            else -> null
        },
        note = note.trim().ifEmpty { null },
    ) else null

    SheetScaffold(if (initial == null) "Log ${type.title.lowercase()}" else "Edit ${type.title.lowercase()}", onDismiss) {
        HealthVisuals.vitalHints[type]?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val unit = HealthVisuals.unit(type, units, glucoseUnit)
        when (type) {
            VitalType.BLOOD_PRESSURE -> {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DecimalField(main, { main = it }, "Systolic", Modifier.weight(1f), "mmHg", integer = true)
                    DecimalField(second, { second = it }, "Diastolic", Modifier.weight(1f), "mmHg", integer = true)
                }
                DecimalField(pulse, { pulse = it }, "Pulse (optional)", Modifier.fillMaxWidth(), "bpm", integer = true)
            }
            VitalType.GLUCOSE -> {
                DecimalField(main, { main = it }, "Glucose", Modifier.fillMaxWidth(), unit, integer = glucoseUnit == GlucoseUnit.MG_DL)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlucoseContext.entries.forEach { c ->
                        ChoiceChip(
                            selected = context == c, onClick = { context = c }, label = { Text(c.label) },
                        )
                    }
                }
            }
            else -> DecimalField(
                main, { main = it }, type.short, Modifier.fillMaxWidth(), unit,
                integer = type == VitalType.HEART_RATE || type == VitalType.SPO2,
            )
        }
        if (draft != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Reading: ", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                AssessmentPill(HealthVisuals.assess(draft))
            }
        }
        TimeButton("Time", time, { pick = true }, Modifier.fillMaxWidth())
        OutlinedTextField(
            value = note, onValueChange = { note = it }, label = { Text("Note (optional)") },
            placeholder = { Text(if (type == VitalType.BLOOD_PRESSURE) "e.g. left arm, after coffee" else "e.g. after a walk") },
            modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, singleLine = true,
        )
        SanoPrimaryButton("Save reading", icon = Icons.Rounded.Check, enabled = draft != null, modifier = Modifier.fillMaxWidth(), onClick = { draft?.let(onSave) })
        if (initial != null && onDelete != null) DeleteButton("Delete reading") { onDelete(initial) }
    }
    if (pick) DateTimePickerDialog(time, "Reading time", onDismiss = { pick = false }) { time = it; pick = false }
}

private fun guessGlucoseContext(): String {
    val h = java.time.LocalTime.now().hour
    return if (h < 9) GlucoseContext.FASTING.key else GlucoseContext.RANDOM.key
}

// ---------------------------------------------------------------------------------------------------------------------
// Lab results

/** A catalog marker, or a custom test identified by its name. */
data class MarkerChoice(val marker: LabMarker?, val customName: String) {
    val key get() = marker?.key ?: CUSTOM
    val name get() = marker?.name ?: customName

    companion object {
        const val CUSTOM = "custom"
    }
}

@Composable
fun LabResultSheet(
    initialMarker: String?,
    initial: LabResultEntity?,
    onDismiss: () -> Unit,
    onSave: (LabResultEntity) -> Unit,
    onDelete: ((LabResultEntity) -> Unit)? = null,
) {
    val startMarker = (initial?.marker ?: initialMarker)?.let { LabCatalog.of(it) }
    var choice by remember {
        mutableStateOf(
            when {
                startMarker != null -> MarkerChoice(startMarker, "")
                initial != null -> MarkerChoice(null, initial.name)
                else -> null
            }
        )
    }
    var picking by remember { mutableStateOf(initial == null && initialMarker == null) }
    var value by remember { mutableStateOf(initial?.value?.let { plain(it, startMarker?.decimals ?: 2) } ?: "") }
    var unit by remember { mutableStateOf(initial?.unit ?: "") }
    var low by remember { mutableStateOf(initial?.refLow?.let { plain(it, 2).trimEnd('0').trimEnd('.') } ?: "") }
    var high by remember { mutableStateOf(initial?.refHigh?.let { plain(it, 2).trimEnd('0').trimEnd('.') } ?: "") }
    var time by remember { mutableLongStateOf(initial?.time ?: System.currentTimeMillis()) }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var pickTime by remember { mutableStateOf(false) }

    val c = choice
    val v = parseDecimal(value)
    val draft = if (c != null && v != null && v >= 0 && c.name.isNotBlank()) LabResultEntity(
        id = initial?.id ?: 0,
        time = time,
        marker = c.key,
        name = c.name.trim(),
        value = v,
        unit = c.marker?.unit ?: unit.trim(),
        refLow = parseDecimal(low),
        refHigh = parseDecimal(high),
        reportId = initial?.reportId,
        note = note.trim().ifEmpty { null },
    ) else null

    SheetScaffold(if (initial == null) "Add lab result" else "Edit lab result", onDismiss) {
        OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
            Column(Modifier.weight(1f)) {
                Text("Test", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(c?.name ?: "Choose a test", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            }
            Icon(Icons.Rounded.Edit, null)
        }
        c?.marker?.let { m ->
            Text(m.about, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (c != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DecimalField(value, { value = it }, "Result", Modifier.weight(1f), c.marker?.unit)
                if (c.marker == null) OutlinedTextField(
                    value = unit, onValueChange = { unit = it.take(16) }, label = { Text("Unit") }, singleLine = true,
                    modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium,
                )
            }
            Text(
                "Reference range on your report (optional)" + (c.marker?.let { " · typical ${Health.range(it.low, it.high, it.decimals)}" } ?: ""),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DecimalField(low, { low = it }, "Low", Modifier.weight(1f))
                DecimalField(high, { high = it }, "High", Modifier.weight(1f))
            }
            if (draft != null) Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Result: ", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                AssessmentPill(Health.lab(draft))
            }
        }
        TimeButton("Test date", time, { pickTime = true }, Modifier.fillMaxWidth())
        OutlinedTextField(
            value = note, onValueChange = { note = it }, label = { Text("Note (optional)") },
            modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, singleLine = true,
        )
        SanoPrimaryButton("Save result", icon = Icons.Rounded.Check, enabled = draft != null, modifier = Modifier.fillMaxWidth(), onClick = { draft?.let(onSave) })
        if (initial != null && onDelete != null) DeleteButton("Delete result") { onDelete(initial) }
    }
    if (picking) MarkerPickerDialog(onDismiss = { picking = false; if (choice == null) onDismiss() }) { picked ->
        if (picked.marker?.key != choice?.marker?.key) { low = ""; high = "" }
        choice = picked; picking = false
    }
    if (pickTime) DateTimePickerDialog(time, "Test date", onDismiss = { pickTime = false }) { time = it; pickTime = false }
}

@Composable
fun MarkerPickerDialog(onDismiss: () -> Unit, onPick: (MarkerChoice) -> Unit) {
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()
    val filtered = LabCatalog.markers.filter { q.isEmpty() || it.name.lowercase().contains(q) || it.group.title.lowercase().contains(q) || it.key.contains(q) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose a test") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true, leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    placeholder = { Text("Search, e.g. TSH or HbA1c") }, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
                )
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    if (q.isNotEmpty()) item {
                        PickerRow("Add “${query.trim()}” as a custom test", "Any test not in the list", Icons.Rounded.Add) {
                            onPick(MarkerChoice(null, query.trim()))
                        }
                    }
                    LabGroup.entries.filter { g -> filtered.any { it.group == g } }.forEach { g ->
                        item(key = "h_${g.name}") {
                            Text(g.title, style = MaterialTheme.typography.labelLarge, color = HealthVisuals.groupColor(g), modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))
                        }
                        items(filtered.filter { it.group == g }, key = { it.key }) { m ->
                            PickerRow(m.name, "${Health.range(m.low, m.high, m.decimals)} ${m.unit}", null) { onPick(MarkerChoice(m, "")) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun PickerRow(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(8.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Medications

private val purposes = listOf("Diabetes", "Thyroid", "Blood pressure", "Cholesterol", "Heart", "Vitamin / supplement", "Pain", "Other")
private val instructionChips = listOf("Empty stomach", "Before food", "With food", "After food", "With water", "At bedtime")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MedicationSheet(
    initial: MedicationEntity?,
    onDismiss: () -> Unit,
    onSave: (MedicationEntity) -> Unit,
    onDelete: ((MedicationEntity) -> Unit)? = null,
    onTestReminder: ((MedicationEntity, Int) -> Unit)? = null,
) {
    val today = remember { LocalDate.now() }
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var dose by remember { mutableStateOf(initial?.dose ?: "") }
    var purpose by remember { mutableStateOf(initial?.purpose ?: "") }
    var cadence by remember { mutableStateOf(ReminderCadence.of(initial?.frequency ?: ReminderCadence.DAILY.key)) }
    var daysOfWeek by remember {
        mutableStateOf(
            initial?.let { CadenceSchedule.parseDaysOfWeek(it.daysOfWeek) }?.ifEmpty { setOf(today.dayOfWeek.value) }
                ?: setOf(today.dayOfWeek.value)
        )
    }
    var dayOfMonth by remember { mutableIntStateOf(initial?.dayOfMonth ?: today.dayOfMonth) }
    var monthOfYear by remember { mutableIntStateOf(initial?.monthOfYear ?: today.monthValue) }
    val times = remember { mutableStateListOf<Int>().apply { addAll(initial?.let { Health.parseTimes(it.times) } ?: listOf(8 * 60)) } }
    var instructions by remember { mutableStateOf(initial?.instructions ?: "") }
    var remind by remember { mutableStateOf(initial?.remind ?: true) }
    var active by remember { mutableStateOf(initial?.active ?: true) }
    var addTime by remember { mutableStateOf(false) }
    var stock by remember { mutableStateOf(initial?.stock?.let(::amount).orEmpty()) }
    var perDose by remember { mutableStateOf(initial?.perDose?.let(::amount) ?: "1") }

    fun buildDraft(): MedicationEntity {
        val cleanTimes = if (cadence == ReminderCadence.AS_NEEDED) emptyList() else times.toList()
        return (initial ?: MedicationEntity(name = "")).copy(
            name = name.trim(),
            dose = dose.trim(),
            purpose = purpose,
            times = Health.timesCsv(cleanTimes),
            instructions = instructions.trim(),
            remind = remind,
            active = active,
            frequency = cadence.key,
            daysOfWeek = CadenceSchedule.daysOfWeekCsv(daysOfWeek),
            dayOfMonth = dayOfMonth,
            monthOfYear = monthOfYear,
            stock = parseDecimal(stock)?.coerceAtLeast(0.0),
            perDose = parseDecimal(perDose)?.takeIf { it > 0 } ?: 1.0,
        )
    }

    SheetScaffold(if (initial == null) "Add medicine" else "Edit medicine", onDismiss) {
        OutlinedTextField(
            value = name, onValueChange = { name = it.take(60) }, label = { Text("Name") }, placeholder = { Text("e.g. Metformin") },
            singleLine = true, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(capitalization = KeyboardCapitalization.Words),
        )
        OutlinedTextField(
            value = dose, onValueChange = { dose = it.take(40) }, label = { Text("Dose") }, placeholder = { Text("e.g. 500 mg, 1 tablet") },
            singleLine = true, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
        )
        Text("For", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            purposes.forEach { p ->
                ChoiceChip(
                    selected = purpose == p, onClick = { purpose = if (purpose == p) "" else p }, label = { Text(p) },
                )
            }
        }
        CadenceControls(
            cadence = cadence,
            onCadenceChange = {
                cadence = it
                if (it != ReminderCadence.AS_NEEDED && times.isEmpty()) times.add(8 * 60)
            },
            daysOfWeek = daysOfWeek,
            onDaysChange = { daysOfWeek = it },
            dayOfMonth = dayOfMonth,
            onDayOfMonthChange = { dayOfMonth = it },
            monthOfYear = monthOfYear,
            onMonthChange = { monthOfYear = it },
            allowAsNeeded = true,
        )
        if (cadence != ReminderCadence.AS_NEEDED) {
            Text("Times of day", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DayBucket.entries.forEach { bucket ->
                    val hasSlot = times.any { DayBucket.forMinute(it) == bucket }
                    ChoiceChip(
                        selected = hasSlot,
                        onClick = {
                            if (hasSlot) times.removeAll { DayBucket.forMinute(it) == bucket }
                            else if (bucket.defaultMinute !in times) times.add(bucket.defaultMinute)
                        },
                        label = { Text("${bucket.title} (${Format.minuteOfDay(bucket.defaultMinute)})") },
                    )
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                times.sorted().forEach { t ->
                    InputChip(
                        selected = true, onClick = { times.remove(t) }, label = { Text(Format.minuteOfDay(t)) },
                        trailingIcon = { Icon(Icons.Rounded.Close, "Remove", Modifier.padding(0.dp)) },
                    )
                }
                TextButton(onClick = { addTime = true }) { Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(4.dp)); Text("Custom time") }
            }
            if (times.isEmpty()) Text("Pick at least one time of day, or switch Repeat to As needed.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text("As needed — log it whenever you take a dose.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("Instructions", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            instructionChips.forEach { i ->
                ChoiceChip(selected = instructions == i, onClick = { instructions = if (instructions == i) "" else i }, label = { Text(i) })
            }
        }
        Text("Warn me before it runs out", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(stock, { stock = it.take(6) }, Modifier.weight(1f), label = { Text("Left at home") }, singleLine = true, shape = MaterialTheme.shapes.medium,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal))
            OutlinedTextField(perDose, { perDose = it.take(5) }, Modifier.weight(1f), label = { Text("Used each time") }, singleLine = true, shape = MaterialTheme.shapes.medium,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal))
        }
        Text("Count tablets, ml or puffs. Leave it empty if you don't want to count.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SwitchLine("Remind me", "At each dose time, repeated until you answer", remind) { remind = it }
        if (initial != null) SwitchLine("Currently taking", "Turn off to keep the history but stop scheduling doses", active) { active = it }
        if (onTestReminder != null && name.isNotBlank() && times.isNotEmpty()) {
            TextButton(
                onClick = { onTestReminder(buildDraft(), times.minOrNull() ?: 8 * 60) },
                modifier = Modifier.align(Alignment.End),
            ) {
                Icon(Icons.Rounded.NotificationsActive, null, modifier = Modifier.padding(end = 4.dp))
                Text("Send a test reminder")
            }
        }
        SanoPrimaryButton(
            "Save medicine",
            icon = Icons.Rounded.Check,
            enabled = name.isNotBlank() && (cadence == ReminderCadence.AS_NEEDED || times.isNotEmpty()),
            modifier = Modifier.fillMaxWidth(),
            onClick = { onSave(buildDraft()) },
        )
        if (initial != null && onDelete != null) DeleteButton("Delete medicine") { onDelete(initial) }
    }
    if (addTime) TimeOfDayDialog(times.maxOrNull()?.let { (it + 4 * 60) % 1440 } ?: 8 * 60, "Dose time", onDismiss = { addTime = false }) {
        if (it !in times) times.add(it); addTime = false
    }
}

@Composable
fun SwitchLine(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SanoSwitch(checked, null)
    }
}
