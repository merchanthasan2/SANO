package com.sano.fasting.ui.meds

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sano.fasting.data.MedLogEntity
import com.sano.fasting.data.MedicationEntity
import com.sano.fasting.data.ReminderEntity
import com.sano.fasting.data.UserSettings
import com.sano.fasting.domain.CadenceSchedule
import com.sano.fasting.domain.DayBucket
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.Health
import com.sano.fasting.domain.ReminderCadence
import com.sano.fasting.domain.ReminderKind
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.components.EmptyState
import com.sano.fasting.ui.components.GradientButton
import com.sano.fasting.ui.components.HeroCard
import com.sano.fasting.ui.components.IconBadge
import com.sano.fasting.ui.components.LinearMeter
import com.sano.fasting.ui.components.Pill
import com.sano.fasting.ui.components.ProgressRing
import com.sano.fasting.ui.components.SanoCard
import com.sano.fasting.ui.components.SectionTitle
import com.sano.fasting.ui.components.SegmentedChoice
import com.sano.fasting.ui.fast.rememberNow
import com.sano.fasting.ui.health.MedicationSheet
import com.sano.fasting.ui.theme.Brand
import java.time.LocalDate
import java.time.LocalTime

@Composable
fun MedsScreen(
    vm: SanoViewModel,
    s: UserSettings,
    openSettings: () -> Unit,
    initialSection: Int = 0,
    onSectionConsumed: () -> Unit = {},
) {
    val meds by vm.medications.collectAsStateWithLifecycle()
    val logs by vm.medLogs.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val dueItems by vm.dueItems.collectAsStateWithLifecycle()
    val nowMs by rememberNow(30_000L)

    var section by rememberSaveable { mutableIntStateOf(initialSection) }
    LaunchedEffect(initialSection) {
        if (initialSection != 0) {
            section = initialSection
            onSectionConsumed()
        }
    }

    var editMed by remember { mutableStateOf<MedicationEntity?>(null) }
    var newMed by remember { mutableStateOf(false) }
    var editReminder by remember { mutableStateOf<ReminderEntity?>(null) }
    var newReminder by remember { mutableStateOf<ReminderEntity?>(null) }

    val today = LocalDate.now()
    val nowMinute = LocalTime.now().let { it.hour * 60 + it.minute }
    val doses = remember(meds, logs, today) { Health.dosesOn(today, meds, logs) }
    val takenCount = doses.count { it.taken }
    val adherence = remember(meds, logs, today) { Health.adherence(meds, logs, 7, today) }
    val dueOrOverdue = remember(doses, nowMinute) {
        doses.filter {
            val st = Health.doseStatus(it, nowMinute)
            st == Health.DoseStatus.DUE_NOW || st == Health.DoseStatus.OVERDUE
        }
    }
    val nextDoseInfo = remember(meds, nowMs) {
        meds.mapNotNull { m ->
            CadenceSchedule.nextForMedication(m, nowMs)?.let { (at, slot) -> Triple(m, at, slot) }
        }.minByOrNull { it.second }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Meds & Reminders", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "Schedules, doses & daily to yearly alerts",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { vm.sendTestNotification() }) {
                        Icon(Icons.Rounded.NotificationsActive, "Test notification")
                    }
                    IconButton(onClick = openSettings) {
                        Icon(Icons.Rounded.Settings, "Settings")
                    }
                }
            }

            item {
                SegmentedChoice(
                    options = listOf(0, 1),
                    selected = section,
                    label = { if (it == 0) "Medications (${meds.count { m -> m.active }})" else "Reminders (${reminders.count { r -> r.enabled }})" },
                    onSelect = { section = it },
                )
            }

            if (section == 0) {
                item {
                    SanoCard(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBadge(Icons.Rounded.Medication, MaterialTheme.colorScheme.primary, size = 38.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("TODAY'S DOSES", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    if (doses.isEmpty()) "No doses due today" else "$takenCount of ${doses.size} taken",
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Text(
                                    when {
                                        dueOrOverdue.isNotEmpty() -> "${dueOrOverdue.size} dose${if (dueOrOverdue.size == 1) "" else "s"} due now"
                                        nextDoseInfo != null -> "Next: ${nextDoseInfo.first.name} (${CadenceSchedule.nextBadge(nextDoseInfo.second, nowMs)})"
                                        adherence != null -> "7-day adherence: ${(adherence * 100).toInt()}%"
                                        else -> "Schedule morning, afternoon, evening or night doses"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (doses.isNotEmpty()) {
                                Pill("${(takenCount * 100) / doses.size}%", MaterialTheme.colorScheme.primary)
                            }
                        }
                        if (doses.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            LinearMeter(takenCount.toFloat() / doses.size.coerceAtLeast(1), MaterialTheme.colorScheme.primary, height = 6.dp)
                        }
                        if (dueOrOverdue.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            androidx.compose.material3.Button(
                                onClick = { vm.takeAllDueMeds(dueOrOverdue) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.Check, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Mark ${dueOrOverdue.size} due dose${if (dueOrOverdue.size == 1) "" else "s"} taken")
                            }
                        }
                    }
                }

                if (doses.isNotEmpty()) {
                    val grouped = doses.groupBy { DayBucket.forMinute(it.slot) }
                    DayBucket.entries.filter { it in grouped }.forEach { bucket ->
                        val list = grouped.getValue(bucket)
                        item(key = "bucket_${bucket.name}") {
                            DoseBucketCard(bucket, list, nowMinute, onToggle = { d, next -> vm.setDose(d, next) }, onEdit = { editMed = it })
                        }
                    }
                } else if (meds.isEmpty()) {
                    item {
                        SanoCard(Modifier.fillMaxWidth()) {
                            EmptyState(
                                Icons.Rounded.Medication,
                                "Track your medications",
                                "Add medicines across morning, afternoon, evening or night — daily, weekly, monthly, yearly or as needed.",
                            )
                        }
                    }
                }

                item {
                    SectionTitle("All medications", action = "Add") { newMed = true }
                }
                if (meds.isEmpty()) {
                    item {
                        SanoCard(Modifier.fillMaxWidth()) {
                            Text(
                                "Tap Add medicine to set up your medication schedule and reminders.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    items(meds, key = { "med_${it.id}" }) { m ->
                        val times = Health.parseTimes(m.times)
                        val nextAt = remember(m, nowMs) { CadenceSchedule.nextForMedication(m, nowMs)?.first }
                        val timeText = if (times.isEmpty() || ReminderCadence.of(m.frequency) == ReminderCadence.AS_NEEDED) {
                            "As needed"
                        } else {
                            times.joinToString(", ") { Format.minuteOfDay(it) }
                        }
                        val cadenceText = CadenceSchedule.scheduleSummary(m.frequency, null, m.daysOfWeek, m.dayOfMonth, m.monthOfYear)
                        SanoCard(
                            Modifier.fillMaxWidth(),
                            onClick = { editMed = m },
                            contentPadding = PaddingValues(16.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconBadge(Icons.Rounded.Medication, if (m.active) Brand.Teal else MaterialTheme.colorScheme.outline, size = 40.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(m.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (m.dose.isNotBlank()) Pill(m.dose, Brand.Mint)
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        "$cadenceText · $timeText",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    val sub = listOfNotNull(
                                        if (!m.active) "Paused" else nextAt?.let { "Next: ${CadenceSchedule.nextBadge(it, nowMs)}" },
                                        m.instructions.takeIf { it.isNotBlank() },
                                    ).joinToString(" · ")
                                    if (sub.isNotBlank()) {
                                        Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    val activeReminders = reminders.filter { it.enabled }
                    val nextRem = activeReminders.mapNotNull { r -> CadenceSchedule.nextForReminder(r, nowMs)?.let { r to it } }
                        .minByOrNull { it.second }
                    SanoCard(Modifier.fillMaxWidth()) {
                        Text("REMINDERS & TESTS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (activeReminders.isEmpty()) "No active reminders" else "${activeReminders.size} active reminder${if (activeReminders.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            nextRem?.let { (r, at) -> "Next: ${r.title} (${CadenceSchedule.nextBadge(at, nowMs)})" }
                                ?: "Schedule daily, weekly, monthly or yearly alerts for lab tests, vitals & habits.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            androidx.compose.material3.Button(
                                onClick = { newReminder = ReminderEntity(title = "") },
                                modifier = Modifier.weight(1f),
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add reminder")
                            }
                            FilledTonalButton(
                                onClick = { vm.sendTestNotification() },
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.NotificationsActive, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Test")
                            }
                        }
                    }
                }

                item {
                    SectionTitle("Scheduled reminders", action = "Add") { newReminder = ReminderEntity(title = "") }
                }
                if (reminders.isEmpty()) {
                    item {
                        SanoCard(Modifier.fillMaxWidth()) {
                            EmptyState(
                                Icons.Rounded.NotificationsActive,
                                "No custom reminders yet",
                                "Create daily, weekly, monthly or yearly reminders for blood tests, blood pressure, glucose, weigh-ins or check-ups.",
                            )
                        }
                    }
                } else {
                    items(reminders, key = { "rem_${it.id}" }) { r ->
                        ReminderRowCard(
                            r = r,
                            nowMs = nowMs,
                            onEdit = { editReminder = r },
                            onToggle = { vm.toggleReminder(r, it) },
                            onDone = { vm.markReminderDone(r) },
                            onTest = { vm.testReminder(r) },
                        )
                    }
                }

                if (dueItems.isNotEmpty()) {
                    item { SectionTitle("Lab & check-up schedule") }
                    items(dueItems, key = { "due_${it.title}" }) { d ->
                        SanoCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconBadge(Icons.Rounded.EventAvailable, if (d.dueTime < nowMs) Brand.Coral else Brand.Lilac, size = 38.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(d.title, style = MaterialTheme.typography.titleSmall)
                                    Text("${Health.dueLabel(d.dueTime, nowMs)} · ${d.detail}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = {
                                    newReminder = ReminderEntity(
                                        title = d.title,
                                        kind = ReminderKind.TEST.key,
                                        frequency = ReminderCadence.YEARLY.key,
                                        minuteOfDay = 9 * 60,
                                        notes = d.detail,
                                    )
                                }) { Text("Remind") }
                            }
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = {
                if (section == 0) newMed = true else newReminder = ReminderEntity(title = "")
            },
            icon = { Icon(Icons.Rounded.Add, null) },
            text = { Text(if (section == 0) "Add medicine" else "Add reminder") },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
        )
    }

    if (newMed || editMed != null) {
        MedicationSheet(
            initial = editMed,
            onDismiss = { newMed = false; editMed = null },
            onSave = { vm.saveMed(it); newMed = false; editMed = null },
            onDelete = editMed?.let { m -> { vm.deleteMed(m); editMed = null } },
            onTestReminder = { med, slot -> vm.testMedicationReminder(med, slot) },
        )
    }

    val remToEdit = editReminder ?: newReminder
    if (remToEdit != null) {
        ReminderSheet(
            initial = remToEdit,
            onDismiss = { editReminder = null; newReminder = null },
            onSave = { vm.saveReminder(it); editReminder = null; newReminder = null },
            onDelete = editReminder?.let { r -> { vm.deleteReminder(r); editReminder = null } },
            onTest = { vm.testReminder(it) },
        )
    }
}

@Composable
private fun DoseBucketCard(
    bucket: DayBucket,
    doses: List<Health.Dose>,
    nowMinute: Int,
    onToggle: (Health.Dose, Boolean?) -> Unit,
    onEdit: (MedicationEntity) -> Unit,
) {
    val (icon, tint) = when (bucket) {
        DayBucket.MORNING -> Icons.Rounded.WbSunny to Brand.Amber
        DayBucket.AFTERNOON -> Icons.Rounded.LightMode to Brand.Mint
        DayBucket.EVENING -> Icons.Rounded.NightsStay to Brand.Sky
        DayBucket.NIGHT -> Icons.Rounded.Bedtime to Brand.Lilac
    }
    val taken = doses.count { it.taken }
    SanoCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 10.dp)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, tint, size = 34.dp)
            Spacer(Modifier.width(10.dp))
            Text(bucket.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text("$taken of ${doses.size}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LinearMeter(taken.toFloat() / doses.size.coerceAtLeast(1), tint, Modifier.padding(horizontal = 16.dp, vertical = 6.dp), height = 5.dp)
        doses.forEach { d ->
            val status = Health.doseStatus(d, nowMinute)
            val statusColor = when (status) {
                Health.DoseStatus.TAKEN -> Brand.Teal
                Health.DoseStatus.OVERDUE -> Brand.Coral
                Health.DoseStatus.DUE_NOW -> Brand.Mint
                Health.DoseStatus.SKIPPED -> MaterialTheme.colorScheme.onSurfaceVariant
                Health.DoseStatus.UPCOMING -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Row(
                Modifier.fillMaxWidth().clickable { onEdit(d.med) }.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.width(78.dp)) {
                    Text(Format.minuteOfDay(d.slot), style = MaterialTheme.typography.labelLarge, color = statusColor)
                    Text(Health.doseStatusLabel(d, nowMinute), style = MaterialTheme.typography.labelSmall, color = statusColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Column(Modifier.weight(1f)) {
                    Text(d.med.name, style = MaterialTheme.typography.titleSmall)
                    val detail = listOf(d.med.dose, d.med.instructions).filter { it.isNotBlank() }.joinToString(" · ")
                    if (detail.isNotBlank()) {
                        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                DoseCircleButton(d) { next -> onToggle(d, next) }
            }
        }
    }
}

@Composable
fun DoseCircleButton(d: Health.Dose, onChange: (Boolean?) -> Unit) {
    val bg: Color
    val fg: Color
    val icon: ImageVector?
    val desc: String
    when {
        d.taken -> {
            bg = Brand.Teal; fg = Color(0xFF0B201A); icon = Icons.Rounded.Check; desc = "Taken — tap to mark skipped"
        }
        d.skipped -> {
            bg = MaterialTheme.colorScheme.surfaceContainerHighest; fg = MaterialTheme.colorScheme.onSurfaceVariant; icon = Icons.Rounded.Close; desc = "Skipped — tap to clear"
        }
        else -> {
            bg = Color.Transparent; fg = MaterialTheme.colorScheme.outline; icon = null; desc = "Mark ${d.med.name} as taken"
        }
    }
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(bg)
            .border(2.dp, if (icon == null) MaterialTheme.colorScheme.outline else bg, CircleShape)
            .clickable { onChange(if (d.taken) false else if (d.skipped) null else true) }
            .semantics { contentDescription = desc },
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun ReminderRowCard(
    r: ReminderEntity,
    nowMs: Long,
    onEdit: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDone: () -> Unit,
    onTest: () -> Unit,
) {
    val kind = ReminderKind.of(r.kind)
    val cadence = ReminderCadence.of(r.frequency)
    val (icon, tint) = when (kind) {
        ReminderKind.TEST -> Icons.Rounded.Science to Brand.Lilac
        ReminderKind.VITAL -> Icons.Rounded.MonitorHeart to Brand.Rose
        ReminderKind.MEDICATION -> Icons.Rounded.Medication to Brand.Teal
        ReminderKind.HABIT -> Icons.Rounded.EventAvailable to Brand.Mint
        ReminderKind.OTHER -> Icons.Rounded.NotificationsActive to Brand.Sky
    }
    val nextAt = remember(r, nowMs) { CadenceSchedule.nextForReminder(r, nowMs) }
    val summary = CadenceSchedule.scheduleSummary(r.frequency, r.minuteOfDay, r.daysOfWeek, r.dayOfMonth, r.monthOfYear)

    SanoCard(Modifier.fillMaxWidth(), onClick = onEdit, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, tint, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(r.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Pill(cadence.label, tint)
                }
                Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val statusBits = buildList {
                    if (nextAt != null) add("Next: ${CadenceSchedule.nextBadge(nextAt, nowMs)}")
                    r.lastCompletedAt?.let { add("Done ${Format.dayTime(it)}") }
                }
                if (statusBits.isNotEmpty()) {
                    Text(statusBits.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            Switch(checked = r.enabled, onCheckedChange = onToggle)
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onTest) {
                Icon(Icons.Rounded.NotificationsActive, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Test")
            }
            TextButton(onClick = onDone) {
                Icon(Icons.Rounded.Check, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Mark done")
            }
        }
    }
}
