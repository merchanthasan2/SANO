package com.sano.fasting.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bloodtype
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sano.fasting.data.FastEntity
import com.sano.fasting.data.MedicationEntity
import com.sano.fasting.data.ReminderEntity
import com.sano.fasting.data.UserSettings
import com.sano.fasting.data.durationMillis
import com.sano.fasting.data.reachedGoal
import com.sano.fasting.data.targetMillis
import com.sano.fasting.domain.CadenceSchedule
import com.sano.fasting.domain.CycleSummary
import com.sano.fasting.domain.DayBucket
import com.sano.fasting.domain.FastingStages
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.Health
import com.sano.fasting.domain.HealthArea
import com.sano.fasting.domain.HealthProfile
import com.sano.fasting.domain.ReminderCadence
import com.sano.fasting.domain.VitalType
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.body.WeightSheet
import com.sano.fasting.ui.components.IconBadge
import com.sano.fasting.ui.components.LinearMeter
import com.sano.fasting.ui.components.Pill
import com.sano.fasting.ui.components.SanoCard
import com.sano.fasting.ui.components.SectionTitle
import com.sano.fasting.ui.components.StatTile
import com.sano.fasting.ui.fast.rememberNow
import com.sano.fasting.ui.health.HealthVisuals
import com.sano.fasting.ui.health.MedicationSheet
import com.sano.fasting.ui.health.VitalSheet
import com.sano.fasting.ui.journal.MealSheet
import com.sano.fasting.ui.meds.DoseCircleButton
import com.sano.fasting.ui.meds.ReminderSheet
import com.sano.fasting.ui.theme.Brand
import com.sano.fasting.ui.theme.Sano
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private sealed interface HomeQuickSheet {
    data class Vital(val type: VitalType) : HomeQuickSheet
    data class Med(val med: MedicationEntity?) : HomeQuickSheet
    data class Reminder(val reminder: ReminderEntity?) : HomeQuickSheet
    data object Weight : HomeQuickSheet
    data object Meal : HomeQuickSheet
}

@Composable
fun HomeScreen(
    vm: SanoViewModel,
    s: UserSettings,
    openSettings: () -> Unit,
    openMeds: (Int) -> Unit,
    openHealth: () -> Unit,
    openVital: (VitalType) -> Unit,
    openBody: () -> Unit,
    openJournal: () -> Unit,
    openConnectedHealth: () -> Unit,
    openSetup: () -> Unit,
    openFasting: () -> Unit,
    openCycle: () -> Unit = {},
) {
    val tracked by vm.tracked.collectAsStateWithLifecycle()
    val meds by vm.medications.collectAsStateWithLifecycle()
    val logs by vm.medLogs.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val dueItems by vm.dueItems.collectAsStateWithLifecycle()
    val vitals by vm.vitals.collectAsStateWithLifecycle()
    val weights by vm.weights.collectAsStateWithLifecycle()
    val waterToday by vm.waterToday.collectAsStateWithLifecycle()
    val activeFast by vm.active.collectAsStateWithLifecycle()
    val completedFasts by vm.completed.collectAsStateWithLifecycle()
    val cycleSummary by vm.cycleSummary.collectAsStateWithLifecycle()
    val nowMs by rememberNow(10_000L)

    var sheet by remember { mutableStateOf<HomeQuickSheet?>(null) }

    val today = LocalDate.now()
    val nowMinute = LocalTime.now().let { it.hour * 60 + it.minute }
    val doses = remember(meds, logs, today) { Health.dosesOn(today, meds, logs) }
    val takenDoses = doses.count { it.taken }
    val dueOrOverdue = remember(doses, nowMinute) {
        doses.filter {
            val st = Health.doseStatus(it, nowMinute)
            st == Health.DoseStatus.DUE_NOW || st == Health.DoseStatus.OVERDUE
        }
    }
    val nextDose = remember(meds, nowMs) {
        meds.mapNotNull { m -> CadenceSchedule.nextForMedication(m, nowMs)?.let { m to it.first } }
            .minByOrNull { it.second }
    }
    val upcomingReminders = remember(reminders, nowMs) {
        reminders.filter { it.enabled }
            .mapNotNull { r -> CadenceSchedule.nextForReminder(r, nowMs)?.let { r to it } }
            .sortedBy { it.second }
    }

    val waterDone = if (HealthArea.WATER in tracked) (waterToday.toFloat() / s.waterGoalMl.coerceAtLeast(1)).coerceAtMost(1f) else 1f
    val medProgress = if (doses.isNotEmpty()) takenDoses.toFloat() / doses.size else 1f
    val dailyProgress = when {
        doses.isNotEmpty() && HealthArea.WATER in tracked -> (medProgress * 0.7f + waterDone * 0.3f)
        doses.isNotEmpty() -> medProgress
        HealthArea.WATER in tracked -> waterDone
        else -> HealthProfile.score(tracked)
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()).format(today).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        Format.greeting() + if (s.name.isNotBlank()) ", ${s.name.trim()}" else "",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                }
                IconButton(onClick = openFasting) { Icon(Icons.Rounded.Timer, "Fasting timer") }
                IconButton(onClick = openJournal) { Icon(Icons.Rounded.CalendarMonth, "Journal") }
                IconButton(onClick = openConnectedHealth) { Icon(Icons.Rounded.Sync, "Connected health") }
                IconButton(onClick = openSettings) { Icon(Icons.Rounded.Settings, "Settings") }
            }
        }

        // Architectural Daily Summary Card
        item {
            SanoCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Rounded.HealthAndSafety, MaterialTheme.colorScheme.primary, size = 36.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "TODAY'S FOCUS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val headline = when {
                            dueOrOverdue.isNotEmpty() -> "${dueOrOverdue.size} dose${if (dueOrOverdue.size == 1) "" else "s"} due now"
                            doses.isNotEmpty() && takenDoses == doses.size -> "All doses completed"
                            nextDose != null -> "Next: ${nextDose.first.name}"
                            upcomingReminders.isNotEmpty() -> upcomingReminders.first().first.title
                            else -> "Personal Health Hub"
                        }
                        Text(headline, style = MaterialTheme.typography.titleLarge)
                    }
                    Pill(
                        "${(dailyProgress * 100).toInt()}%",
                        MaterialTheme.colorScheme.primary,
                    )
                }

                val subline = when {
                    dueOrOverdue.isNotEmpty() -> dueOrOverdue.take(2).joinToString(", ") { it.med.name } +
                        if (dueOrOverdue.size > 2) " +${dueOrOverdue.size - 2} more" else ""
                    nextDose != null -> CadenceSchedule.nextBadge(nextDose.second, nowMs)
                    upcomingReminders.isNotEmpty() -> "Reminder · ${CadenceSchedule.nextBadge(upcomingReminders.first().second, nowMs)}"
                    else -> "Track medications, fasting, cycle, vitals and labs"
                }
                Spacer(Modifier.height(6.dp))
                Text(subline, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                LinearMeter(dailyProgress, MaterialTheme.colorScheme.primary, height = 6.dp)

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SummaryStatPill(
                        label = "Medicines",
                        value = if (doses.isEmpty()) "${meds.count { it.active }} active" else "$takenDoses/${doses.size} taken",
                        modifier = Modifier.weight(1f),
                    ) { openMeds(0) }
                    val nextRem = upcomingReminders.firstOrNull()
                    val nextLab = dueItems.firstOrNull()
                    SummaryStatPill(
                        label = "Reminders",
                        value = when {
                            nextRem != null -> CadenceSchedule.nextBadge(nextRem.second, nowMs)
                            nextLab != null -> Health.dueLabel(nextLab.dueTime, nowMs)
                            else -> "Set up"
                        },
                        modifier = Modifier.weight(1f),
                    ) { openMeds(1) }
                    if (HealthArea.CYCLE in tracked || cycleSummary.spans.isNotEmpty()) {
                        SummaryStatPill(
                            label = "Cycle",
                            value = cycleSummary.currentCycleDay?.let { "Day $it" } ?: "Log",
                            modifier = Modifier.weight(1f),
                        ) { openCycle() }
                    }
                }

                if (dueOrOverdue.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { vm.takeAllDueMeds(dueOrOverdue) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.Check, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Mark ${dueOrOverdue.size} due dose${if (dueOrOverdue.size == 1) "" else "s"} taken")
                    }
                }
            }
        }

        // Dual Biometric Dial Card (Hybrid: Iteration A clinical cards + Iteration B Fasting & Cycle rings)
        val showFastingDial = HealthArea.FASTING in tracked || activeFast != null
        val showCycleDial = HealthArea.CYCLE in tracked || cycleSummary.spans.isNotEmpty()
        if (showFastingDial || showCycleDial) {
            item {
                val lastCompleted = completedFasts.firstOrNull()
                BiometricRhythmCard(
                    showFasting = showFastingDial,
                    fast = activeFast,
                    lastCompleted = lastCompleted,
                    showCycle = showCycleDial,
                    cycleSummary = cycleSummary,
                    medsProgress = medProgress,
                    medsTaken = takenDoses,
                    medsTotal = doses.size,
                    s = s,
                    nowMs = nowMs,
                    onOpenFasting = openFasting,
                    onToggleFast = { vm.toggleFast() },
                    onOpenCycle = openCycle,
                    onOpenMeds = { openMeds(0) },
                )
            }
        }

        // Quick actions strip
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { QuickChip(if (activeFast != null) "Fasting timer" else "Start fast", Icons.Rounded.Timer, Brand.Teal, openFasting) }
                item { QuickChip("Add medicine", Icons.Rounded.Medication, Brand.Teal) { sheet = HomeQuickSheet.Med(null) } }
                if (HealthArea.CYCLE in tracked || cycleSummary.spans.isNotEmpty()) {
                    item { QuickChip("Period log", Icons.Rounded.CalendarMonth, Sano.extras.cycle, openCycle) }
                }
                item { QuickChip("Add reminder", Icons.Rounded.NotificationsActive, Brand.Lilac) { sheet = HomeQuickSheet.Reminder(null) } }
                item { QuickChip("Blood pressure", Icons.Rounded.MonitorHeart, Brand.Rose) { sheet = HomeQuickSheet.Vital(VitalType.BLOOD_PRESSURE) } }
                item { QuickChip("Blood sugar", Icons.Rounded.Bloodtype, Brand.Coral) { sheet = HomeQuickSheet.Vital(VitalType.GLUCOSE) } }
                item { QuickChip("Weight", Icons.Rounded.MonitorWeight, Brand.Teal) { sheet = HomeQuickSheet.Weight } }
                item { QuickChip("Meal", Icons.Rounded.Restaurant, Brand.Amber) { sheet = HomeQuickSheet.Meal } }
            }
        }

        if (HealthArea.MEDICINES in tracked || meds.isNotEmpty()) {
            item { SectionTitle("Medications today", action = "Schedule") { openMeds(0) } }
            item {
                TodayMedsTimelineCard(
                    meds = meds,
                    doses = doses,
                    nowMinute = nowMinute,
                    onToggle = { d, next -> vm.setDose(d, next) },
                    onEdit = { sheet = HomeQuickSheet.Med(it) },
                    onAdd = { sheet = HomeQuickSheet.Med(null) },
                )
            }
        }

        if (HealthArea.CYCLE in tracked || cycleSummary.spans.isNotEmpty()) {
            item { SectionTitle("Period & Cycle", action = "Calendar") { openCycle() } }
            item { HomeCycleCard(cycleSummary, onClick = openCycle) }
        }

        item { SectionTitle("Reminders & upcoming tests", action = "Manage") { openMeds(1) } }
        item {
            UpcomingRemindersCard(
                reminders = upcomingReminders.take(3),
                dueItems = dueItems.take(2),
                nowMs = nowMs,
                onDone = { vm.markReminderDone(it) },
                onAddReminder = { sheet = HomeQuickSheet.Reminder(null) },
                onOpenAll = { openMeds(1) },
            )
        }

        item(key = "today") { TodayCard(vm, s, openHealth) }

        item { SectionTitle("Vitals & body", action = "All trackers") { openHealth() } }
        item {
            val latestBp = vitals.lastOrNull { it.type == VitalType.BLOOD_PRESSURE.key }
            val latestGlucose = vitals.lastOrNull { it.type == VitalType.GLUCOSE.key }
            val latestHr = vitals.lastOrNull { it.type == VitalType.HEART_RATE.key }
            val latestWeight = weights.lastOrNull()
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        Icons.Rounded.MonitorHeart,
                        latestBp?.let { HealthVisuals.value(it, s.unitSystem, s.glucoseUnit) } ?: "—",
                        latestBp?.let { (HealthVisuals.assess(it)?.label ?: "BP") + " · " + Health.ago(it.time) } ?: "Log blood pressure",
                        Brand.Rose,
                        Modifier.weight(1f),
                        onClick = { if (latestBp != null) openVital(VitalType.BLOOD_PRESSURE) else sheet = HomeQuickSheet.Vital(VitalType.BLOOD_PRESSURE) },
                    )
                    StatTile(
                        Icons.Rounded.Bloodtype,
                        latestGlucose?.let { "${HealthVisuals.value(it, s.unitSystem, s.glucoseUnit)} ${HealthVisuals.unit(VitalType.GLUCOSE, s.unitSystem, s.glucoseUnit)}" } ?: "—",
                        latestGlucose?.let { (HealthVisuals.assess(it)?.label ?: "Glucose") + " · " + Health.ago(it.time) } ?: "Log blood sugar",
                        Brand.Coral,
                        Modifier.weight(1f),
                        onClick = { if (latestGlucose != null) openVital(VitalType.GLUCOSE) else sheet = HomeQuickSheet.Vital(VitalType.GLUCOSE) },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        Icons.Rounded.Favorite,
                        latestHr?.let { "${it.value.toInt()} bpm" } ?: "—",
                        latestHr?.let { (HealthVisuals.assess(it)?.label ?: "Pulse") + " · " + Health.ago(it.time) } ?: "Log heart rate",
                        Brand.Teal,
                        Modifier.weight(1f),
                        onClick = { if (latestHr != null) openVital(VitalType.HEART_RATE) else sheet = HomeQuickSheet.Vital(VitalType.HEART_RATE) },
                    )
                    StatTile(
                        Icons.Rounded.MonitorWeight,
                        latestWeight?.let { Format.weight(it.kg, s.unitSystem) } ?: "—",
                        latestWeight?.let { "Logged ${Health.ago(it.time)}" } ?: "Log weight",
                        Brand.Mint,
                        Modifier.weight(1f),
                        onClick = openBody,
                    )
                }
            }
        }

        if (HealthArea.WATER in tracked) {
            item { HomeWaterCard(waterToday, s, onAdd = { vm.addWater() }, onUndo = { vm.undoWater() }) }
        }

        val percent = HealthProfile.percent(tracked)
        if (percent < 100) item(key = "profile") { ProfileCard(percent, tracked.size, openSetup) }

        item {
            Text(
                Health.DISCLAIMER,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }

    when (val sh = sheet) {
        is HomeQuickSheet.Vital -> VitalSheet(sh.type, s.unitSystem, s.glucoseUnit, null, onDismiss = { sheet = null }, onSave = {
            vm.saveVital(it); sheet = null
        })
        is HomeQuickSheet.Med -> MedicationSheet(
            initial = sh.med,
            onDismiss = { sheet = null },
            onSave = { vm.saveMed(it); sheet = null },
            onDelete = sh.med?.let { m -> { vm.deleteMed(m); sheet = null } },
            onTestReminder = { med, slot -> vm.testMedicationReminder(med, slot) },
        )
        is HomeQuickSheet.Reminder -> ReminderSheet(
            initial = sh.reminder,
            onDismiss = { sheet = null },
            onSave = { vm.saveReminder(it); sheet = null },
            onTest = { vm.testReminder(it) },
        )
        HomeQuickSheet.Weight -> WeightSheet(weights.lastOrNull()?.kg ?: s.startWeightKg, s.unitSystem, onDismiss = { sheet = null }) {
            vm.saveWeight(it); sheet = null
        }
        HomeQuickSheet.Meal -> MealSheet(null, System.currentTimeMillis(), onDismiss = { sheet = null }, onSave = {
            vm.saveMeal(it); sheet = null
        }, onDelete = {})
        null -> Unit
    }
}

@Composable
private fun SummaryStatPill(label: String, value: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun BiometricRhythmCard(
    showFasting: Boolean,
    fast: FastEntity?,
    lastCompleted: FastEntity?,
    showCycle: Boolean,
    cycleSummary: CycleSummary,
    medsProgress: Float,
    medsTaken: Int,
    medsTotal: Int,
    s: UserSettings,
    nowMs: Long,
    onOpenFasting: () -> Unit,
    onToggleFast: () -> Unit,
    onOpenCycle: () -> Unit,
    onOpenMeds: () -> Unit,
) {
    SanoCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showFasting) {
                val eatEnd = lastCompleted?.endTime?.plus(s.plan.eatHours * 3_600_000L)
                val inEatWindow = fast == null && eatEnd != null && nowMs < eatEnd
                val ringPct = when {
                    fast != null -> (fast.durationMillis(nowMs).toFloat() / fast.targetMillis.coerceAtLeast(1)).coerceIn(0f, 1f)
                    inEatWindow -> {
                        val eatTotal = (s.plan.eatHours * 3_600_000L).coerceAtLeast(1L)
                        (1f - (eatEnd!! - nowMs).toFloat() / eatTotal).coerceIn(0f, 1f)
                    }
                    else -> 0f
                }
                val centerLabel = when {
                    fast != null -> "${fast.durationMillis(nowMs) / 3_600_000L}h"
                    inEatWindow -> "Eat"
                    else -> s.plan.title
                }
                val ringColor = if (fast != null) MaterialTheme.colorScheme.primary else Brand.Amber
                Row(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(onClick = onOpenFasting).padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CompactBiometricRing(progress = ringPct, color = ringColor, centerText = centerLabel)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Fasting", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            when {
                                fast != null -> Format.duration(fast.durationMillis(nowMs))
                                inEatWindow -> "Eating window"
                                else -> "Ready (${s.plan.title})"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            when {
                                fast != null -> FastingStages.current(fast.durationMillis(nowMs)).title
                                inEatWindow -> "Fast in ${Format.duration(eatEnd!! - nowMs)}"
                                else -> "Tap to start"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (fast != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (showCycle) {
                val cycleColor = Sano.extras.cycle
                val len = cycleSummary.averageCycleLength.coerceAtLeast(1)
                val day = cycleSummary.currentCycleDay
                val pct = if (day != null) (day.toFloat() / len).coerceIn(0f, 1f) else 0f
                val centerLabel = day?.let { "D$it" } ?: "Cycle"
                Row(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(onClick = onOpenCycle).padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CompactBiometricRing(progress = pct, color = cycleColor, centerText = centerLabel)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Period & Cycle", style = MaterialTheme.typography.labelSmall, color = cycleColor)
                        Text(
                            when {
                                cycleSummary.isOnPeriodToday -> "Period active"
                                cycleSummary.currentPhase != null -> cycleSummary.currentPhase!!.label
                                else -> "Set cycle dates"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            cycleSummary.daysUntilNextPeriod?.let { d ->
                                when {
                                    d == 0 -> "Expected today"
                                    d == 1 -> "Expected tomorrow"
                                    d < 0 -> "Late by ${-d}d"
                                    else -> "Next in ${d}d"
                                }
                            } ?: "Tap calendar",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else {
                Row(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(onClick = onOpenMeds).padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CompactBiometricRing(
                        progress = if (medsTotal > 0) medsProgress else 0f,
                        color = MaterialTheme.colorScheme.primary,
                        centerText = if (medsTotal > 0) "${(medsProgress * 100).toInt()}%" else "Meds",
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Medications", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            if (medsTotal > 0) "$medsTaken of $medsTotal" else "No doses due",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                        )
                        Text("Tap schedule", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        if (showFasting) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (fast == null) {
                    Button(
                        onClick = onToggleFast,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(11.dp),
                        contentPadding = PaddingValues(vertical = 8.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Start ${s.plan.title} fast")
                    }
                } else {
                    OutlinedButton(
                        onClick = onOpenFasting,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(11.dp),
                        contentPadding = PaddingValues(vertical = 8.dp),
                    ) {
                        Icon(Icons.Rounded.Timer, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open fasting timer")
                    }
                    Button(
                        onClick = onToggleFast,
                        shape = RoundedCornerShape(11.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Icon(Icons.Rounded.Stop, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("End")
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactBiometricRing(progress: Float, color: Color, centerText: String) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(56.dp)) {
            val stroke = 5.5.dp.toPx()
            val inset = stroke / 2f
            val arcSize = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
            val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            if (progress > 0f) {
                drawArc(color, -90f, 360f * progress.coerceIn(0f, 1f), false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
        Text(
            centerText,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

@Composable
private fun HomeCycleCard(summary: CycleSummary, onClick: () -> Unit) {
    val cycleColor = Sano.extras.cycle
    SanoCard(Modifier.fillMaxWidth(), onClick = onClick, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.CalendarMonth, cycleColor, size = 36.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        summary.isOnPeriodToday -> "Period active · Day ${summary.currentCycleDay ?: 1}"
                        summary.currentCycleDay != null -> "Cycle day ${summary.currentCycleDay} · ${summary.currentPhase?.label ?: ""}"
                        else -> "Period & cycle calendar"
                    },
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    summary.daysUntilNextPeriod?.let { d ->
                        when {
                            d == 0 -> "Next period expected today"
                            d == 1 -> "Next period expected tomorrow"
                            d < 0 -> "Late by ${-d} days · tap to log"
                            else -> "Next period expected in $d days"
                        }
                    } ?: "Tap to log period dates, flow and symptoms",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
private fun QuickChip(label: String, icon: ImageVector, tint: Color, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(12.dp), color = tint.copy(alpha = 0.11f)) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun TodayMedsTimelineCard(
    meds: List<MedicationEntity>,
    doses: List<Health.Dose>,
    nowMinute: Int,
    onToggle: (Health.Dose, Boolean?) -> Unit,
    onEdit: (MedicationEntity) -> Unit,
    onAdd: () -> Unit,
) {
    if (meds.isEmpty()) {
        SanoCard(Modifier.fillMaxWidth(), onClick = onAdd) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Rounded.Medication, Brand.Teal, size = 38.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Add your medications", style = MaterialTheme.typography.titleSmall)
                    Text("Schedule morning, afternoon, evening or night doses so nothing is missed.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.primary)
            }
        }
        return
    }
    if (doses.isEmpty()) {
        SanoCard(Modifier.fillMaxWidth()) {
            Text(
                "No scheduled doses today (${meds.count { it.active }} active medicine${if (meds.count { it.active } == 1) "" else "s"}).",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    val taken = doses.count { it.taken }
    val byBucket = doses.groupBy { DayBucket.forMinute(it.slot) }
    SanoCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 10.dp)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("$taken of ${doses.size} doses taken", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            TextButton(onClick = onAdd) {
                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add")
            }
        }
        LinearMeter(taken.toFloat() / doses.size.coerceAtLeast(1), MaterialTheme.colorScheme.primary, Modifier.padding(horizontal = 16.dp), height = 6.dp)
        Spacer(Modifier.height(6.dp))
        DayBucket.entries.filter { it in byBucket }.forEach { bucket ->
            val list = byBucket.getValue(bucket)
            Text(
                "${bucket.title.uppercase()} (${list.count { it.taken }}/${list.size})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 2.dp),
            )
            list.forEach { d ->
                val status = Health.doseStatus(d, nowMinute)
                val statusColor = when (status) {
                    Health.DoseStatus.TAKEN -> MaterialTheme.colorScheme.primary
                    Health.DoseStatus.OVERDUE -> Brand.Coral
                    Health.DoseStatus.DUE_NOW -> Brand.Teal
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Row(
                    Modifier.fillMaxWidth().clickable { onEdit(d.med) }.padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.width(80.dp)) {
                        Text(Format.minuteOfDay(d.slot), style = MaterialTheme.typography.labelLarge, color = statusColor)
                        Text(Health.doseStatusLabel(d, nowMinute), style = MaterialTheme.typography.labelSmall, color = statusColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(d.med.name, style = MaterialTheme.typography.titleSmall)
                        val info = listOf(d.med.dose, d.med.instructions).filter { it.isNotBlank() }.joinToString(" · ")
                        if (info.isNotBlank()) {
                            Text(info, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    DoseCircleButton(d) { next -> onToggle(d, next) }
                }
            }
        }
    }
}

@Composable
private fun UpcomingRemindersCard(
    reminders: List<Pair<ReminderEntity, Long>>,
    dueItems: List<Health.DueItem>,
    nowMs: Long,
    onDone: (ReminderEntity) -> Unit,
    onAddReminder: () -> Unit,
    onOpenAll: () -> Unit,
) {
    if (reminders.isEmpty() && dueItems.isEmpty()) {
        SanoCard(Modifier.fillMaxWidth(), onClick = onAddReminder) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Rounded.NotificationsActive, Brand.Lilac, size = 38.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Set daily, weekly, monthly or yearly reminders", style = MaterialTheme.typography.titleSmall)
                    Text("For lab tests, blood pressure checks, weigh-ins and check-ups.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.primary)
            }
        }
        return
    }
    SanoCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 8.dp)) {
        reminders.forEach { (r, nextAt) ->
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onOpenAll).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconBadge(Icons.Rounded.NotificationsActive, Brand.Lilac, size = 34.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${ReminderCadence.of(r.frequency).label} · ${CadenceSchedule.nextBadge(nextAt, nowMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = { onDone(r) }) { Text("Done") }
            }
        }
        dueItems.forEach { d ->
            val late = d.dueTime < nowMs
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onOpenAll).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconBadge(Icons.Rounded.EventAvailable, if (late) Brand.Coral else Brand.Amber, size = 34.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(d.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(d.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Pill(Health.dueLabel(d.dueTime, nowMs), if (late) Brand.Coral else Brand.Amber)
            }
        }
    }
}

@Composable
private fun HomeWaterCard(ml: Int, s: UserSettings, onAdd: () -> Unit, onUndo: () -> Unit) {
    val pct = (ml.toFloat() / s.waterGoalMl.coerceAtLeast(1)).coerceIn(0f, 1f)
    SanoCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.WaterDrop, Sano.extras.water)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Hydration", style = MaterialTheme.typography.titleMedium)
                Text("${Format.water(ml, s.unitSystem)} of ${Format.water(s.waterGoalMl, s.unitSystem)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledTonalIconButton(onClick = onUndo, enabled = ml > 0) { Icon(Icons.Rounded.Remove, "Undo water") }
            Spacer(Modifier.width(4.dp))
            FilledIconButton(
                onClick = onAdd,
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Sano.extras.water, contentColor = Color.White),
            ) { Icon(Icons.Rounded.Add, "Add water") }
        }
        Spacer(Modifier.height(10.dp))
        LinearMeter(pct, Sano.extras.water, height = 6.dp)
    }
}
