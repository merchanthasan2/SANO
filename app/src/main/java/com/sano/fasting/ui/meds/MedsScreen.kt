package com.sano.fasting.ui.meds

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sano.fasting.data.MedicationEntity
import com.sano.fasting.data.ReminderEntity
import com.sano.fasting.data.UserSettings
import com.sano.fasting.domain.CadenceSchedule
import com.sano.fasting.domain.DayBucket
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.Health
import com.sano.fasting.domain.Refills
import com.sano.fasting.domain.ReminderCadence
import com.sano.fasting.domain.ReminderKind
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.care.RefillSheet
import com.sano.fasting.ui.components.EmptyState
import com.sano.fasting.ui.components.IconBadge
import com.sano.fasting.ui.components.KairoEmptyScene
import com.sano.fasting.ui.components.PieceRow
import com.sano.fasting.ui.components.Pieces
import com.sano.fasting.ui.components.SanoCard
import com.sano.fasting.ui.components.SanoSwitch
import com.sano.fasting.ui.components.SanoTonalButton
import com.sano.fasting.ui.components.SectionTitle
import com.sano.fasting.ui.components.SegmentedChoice
import com.sano.fasting.ui.fast.rememberNow
import com.sano.fasting.ui.health.MedicationSheet
import com.sano.fasting.ui.home.Tablet
import com.sano.fasting.ui.home.reminderLook
import com.sano.fasting.ui.theme.Brand
import com.sano.fasting.ui.theme.Hue
import com.sano.fasting.ui.theme.Sano
import com.sano.fasting.ui.theme.Scene
import java.time.LocalDate
import java.time.LocalTime

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MedsScreen(
    vm: SanoViewModel,
    s: UserSettings,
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
    var refill by remember { mutableStateOf<MedicationEntity?>(null) }
    var newMed by remember { mutableStateOf(false) }
    var editReminder by remember { mutableStateOf<ReminderEntity?>(null) }
    var newReminder by remember { mutableStateOf<ReminderEntity?>(null) }

    val today = LocalDate.now()
    val nowMinute = LocalTime.now().let { it.hour * 60 + it.minute }
    val doses = remember(meds, logs, today) { Health.dosesOn(today, meds, logs) }
    val takenCount = doses.count { it.taken }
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
                        Text("Medicines", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "Your schedule and reminders",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                SegmentedChoice(
                    options = listOf(0, 1),
                    selected = section,
                    label = { if (s.simpleMode) (if (it == 0) "Medicines" else "Reminders") else if (it == 0) "Medicines (${meds.count { m -> m.active }})" else "Reminders (${reminders.count { r -> r.enabled }})" },
                    onSelect = { section = it },
                )
            }

            if (section == 0) {
                if (doses.isNotEmpty()) item {
                    // Only a dose that needs an answer is marigold, so the day's tally is a dark sill like the one on Today.
                    SanoCard(Modifier.fillMaxWidth(), color = if (Sano.extras.isDark) Scene.DarkSill else Scene.Ink) {
                        Text("$takenCount of ${doses.size} taken", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                        Text(
                            when {
                                dueOrOverdue.isNotEmpty() -> "${dueOrOverdue.size} waiting for you"
                                nextDoseInfo != null -> "Next: ${nextDoseInfo.first.name}, ${CadenceSchedule.nextBadge(nextDoseInfo.second, nowMs)}"
                                else -> "Nothing more today"
                            },
                            style = MaterialTheme.typography.bodyLarge, color = Color.White,
                        )
                        FlowRow(Modifier.padding(top = 14.dp).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { doses.forEach { Tablet(it, nowMinute) } }
                    }
                }

                if (doses.isNotEmpty()) {
                    val grouped = doses.groupBy { DayBucket.forMinute(it.slot) }
                    DayBucket.entries.filter { it in grouped }.forEach { bucket ->
                        val list = grouped.getValue(bucket)
                        item(key = "bucket_${bucket.name}") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SectionTitle(bucket.title)
                                val (waiting, others) = list.partition { Health.doseStatus(it, nowMinute).needsAnswer() }
                                waiting.forEach { d -> DoseBlock(d, nowMinute, onChange = { vm.setDose(d, it) }, onLater = { vm.remindLater(d) }) }
                                if (others.isNotEmpty()) Pieces(rows = others.map { d -> { shape -> DosePiece(shape, d, nowMinute) { vm.setDose(d, it) } } })
                            }
                        }
                    }
                } else if (meds.isEmpty()) {
                    item {
                        SanoCard(Modifier.fillMaxWidth()) {
                            EmptyState(
                                Icons.Rounded.Medication,
                                "Track your medicines",
                                "Add medicines across morning, afternoon, evening or night, on any schedule.",
                                scene = KairoEmptyScene.NO_MEDS,
                            )
                        }
                    }
                }

                if (meds.isNotEmpty()) {
                    item { SectionTitle("All medicines", action = "Add") { newMed = true } }
                    item {
                        Pieces(rows = meds.map { m ->
                            { shape ->
                                val times = Health.parseTimes(m.times)
                                val schedule = if (times.isEmpty() || ReminderCadence.of(m.frequency) == ReminderCadence.AS_NEEDED) "As needed"
                                else CadenceSchedule.scheduleSummary(m.frequency, null, m.daysOfWeek, m.dayOfMonth, m.monthOfYear) + ", " + times.joinToString(", ") { Format.minuteOfDay(it) }
                                PieceRow(
                                    shape, listOf(m.name, m.dose).filter { it.isNotBlank() }.joinToString(", "),
                                    listOfNotNull(if (m.active) schedule else "Paused", Refills.label(m)).joinToString("\n"),
                                    if (Refills.isLow(m)) "refill" else "pill", if (m.active) Hue.MEDICINES else Hue.LABS, onClick = { editMed = m },
                                    trailing = if (m.stock != null) ({ SanoTonalButton("Refill", onClick = { refill = m }) }) else null,
                                )
                            }
                        })
                    }
                }
            } else {
                item {
                    SectionTitle("Reminders", action = "Add") { newReminder = ReminderEntity(title = "") }
                }
                if (reminders.isEmpty()) {
                    item {
                        SanoCard(Modifier.fillMaxWidth()) {
                            EmptyState(
                                Icons.Rounded.NotificationsActive,
                                "No custom reminders yet",
                                "Create daily, weekly, monthly or yearly reminders for blood tests, blood pressure, blood sugar, weigh-ins or check-ups.",
                                scene = KairoEmptyScene.NO_REMINDERS,
                            )
                        }
                    }
                } else {
                    item {
                        Pieces(rows = reminders.map { r ->
                            { shape ->
                                val (icon, hue) = reminderLook(r)
                                val next = CadenceSchedule.nextForReminder(r, nowMs)
                                PieceRow(
                                    shape, r.title,
                                    listOfNotNull(
                                        CadenceSchedule.scheduleSummary(r.frequency, r.minuteOfDay, r.daysOfWeek, r.dayOfMonth, r.monthOfYear),
                                        next?.let { "Next: ${CadenceSchedule.nextBadge(it, nowMs)}" }, r.lastCompletedAt?.let { "Done ${Format.dayTime(it)}" },
                                    ).joinToString("\n"), icon, hue, onClick = { editReminder = r },
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        SanoTonalButton("Done", onClick = { vm.markReminderDone(r) })
                                        SanoSwitch(r.enabled, { vm.toggleReminder(r, it) }, Modifier.semantics { contentDescription = "Remind me: ${r.title}" })
                                    }
                                }
                            }
                        })
                    }
                }

                if (dueItems.isNotEmpty()) {
                    item { SectionTitle("Tests and check-ups") }
                    items(dueItems, key = { "due_${it.title}" }) { d ->
                        SanoCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconBadge(Icons.Rounded.EventAvailable, if (d.dueTime < nowMs) Brand.Coral else Brand.Lilac, size = 38.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(d.title, style = MaterialTheme.typography.titleSmall)
                                    Text("${Health.dueLabel(d.dueTime, nowMs)}, ${d.detail}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            shape = CircleShape,
            elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }

    refill?.let { m -> RefillSheet(m, onDismiss = { refill = null }) { vm.refill(m, it); refill = null } }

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

