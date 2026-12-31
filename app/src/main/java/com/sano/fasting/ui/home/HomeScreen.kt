package com.sano.fasting.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sano.fasting.data.MedicationEntity
import com.sano.fasting.data.ReminderEntity
import com.sano.fasting.data.UserSettings
import com.sano.fasting.data.durationMillis
import com.sano.fasting.data.targetMillis
import com.sano.fasting.domain.CadenceSchedule
import com.sano.fasting.domain.Care
import com.sano.fasting.domain.CareTopic
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.Health
import com.sano.fasting.domain.HealthArea
import com.sano.fasting.domain.ProfilePlan
import com.sano.fasting.domain.Refills
import com.sano.fasting.domain.ReminderKind
import com.sano.fasting.domain.VitalType
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.body.WeightSheet
import com.sano.fasting.ui.care.RefillSheet
import com.sano.fasting.ui.care.WorkoutSheet
import com.sano.fasting.ui.care.hue
import com.sano.fasting.ui.components.ColourBlock
import com.sano.fasting.ui.components.LinearMeter
import com.sano.fasting.ui.components.PieceRow
import com.sano.fasting.ui.components.Pieces
import com.sano.fasting.ui.components.ReadingTile
import com.sano.fasting.ui.components.SanoCard
import com.sano.fasting.ui.components.SanoIconWell
import com.sano.fasting.ui.components.SanoPrimaryButton
import com.sano.fasting.ui.components.SanoTonalButton
import com.sano.fasting.ui.components.SectionTitle
import com.sano.fasting.ui.components.VitaIcon
import com.sano.fasting.ui.components.VitaPicture
import com.sano.fasting.ui.fast.rememberNow
import com.sano.fasting.ui.health.HealthVisuals
import com.sano.fasting.ui.health.MedicationSheet
import com.sano.fasting.ui.health.VitalSheet
import com.sano.fasting.ui.journal.MealSheet
import com.sano.fasting.ui.journal.SheetScaffold
import com.sano.fasting.ui.meds.DoseBlock
import com.sano.fasting.ui.meds.DosePiece
import com.sano.fasting.ui.theme.Hue
import com.sano.fasting.ui.theme.LocalSimpleMode
import com.sano.fasting.update.AppUpdater
import com.sano.fasting.update.UpdateState
import java.text.NumberFormat
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private sealed interface HomeSheet {
    data object PickReading : HomeSheet
    data class Vital(val type: VitalType) : HomeSheet
    data object Med : HomeSheet
    data object Weight : HomeSheet
    data object Meal : HomeSheet
    data object Workout : HomeSheet
    data class Refill(val med: MedicationEntity) : HomeSheet
}

/** Three blocks: what to do now, the rest of today, and the latest readings. Simple mode leaves out all but the essentials. */
@Composable
fun HomeScreen(
    vm: SanoViewModel,
    s: UserSettings,
    openMeds: (Int) -> Unit,
    openVital: (VitalType) -> Unit,
    openBody: () -> Unit,
    openFasting: () -> Unit,
    openCycle: () -> Unit,
    openShare: () -> Unit,
    openEmergency: () -> Unit,
    openProfile: () -> Unit,
    openSleep: () -> Unit = {},
    openInsights: () -> Unit = {},
) {
    val tracked by vm.tracked.collectAsStateWithLifecycle()
    val healthData by vm.healthData.collectAsStateWithLifecycle()
    val metrics by vm.metrics.collectAsStateWithLifecycle()
    val meds by vm.medications.collectAsStateWithLifecycle()
    val logs by vm.medLogs.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val dueItems by vm.dueItems.collectAsStateWithLifecycle()
    val vitals by vm.vitals.collectAsStateWithLifecycle()
    val weights by vm.weights.collectAsStateWithLifecycle()
    val waterToday by vm.waterToday.collectAsStateWithLifecycle()
    val activeFast by vm.active.collectAsStateWithLifecycle()
    val cycle by vm.cycleSummary.collectAsStateWithLifecycle()
    val steps by vm.steps.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val workouts by vm.workouts.collectAsStateWithLifecycle()
    val nowMs by rememberNow(10_000L)
    val simple = s.simpleMode
    var sheet by remember { mutableStateOf<HomeSheet?>(null) }

    val today = Format.localDate(nowMs)
    val nowMinute = remember(nowMs) { LocalTime.now().let { it.hour * 60 + it.minute } }
    val doses = remember(meds, logs, today) { Health.dosesOn(today, meds, logs) }
    val due = doses.filter { Health.doseStatus(it, nowMinute).let { st -> st == Health.DoseStatus.DUE_NOW || st == Health.DoseStatus.OVERDUE } }
    val rest = doses - due.toSet()
    val nextDose = remember(meds, nowMs) {
        meds.filter { it.active }.mapNotNull { m -> CadenceSchedule.nextForMedication(m, nowMs)?.let { m to it.first } }.minByOrNull { it.second }
    }
    val remindersToday = remember(reminders, nowMs) {
        reminders.filter { it.enabled }.mapNotNull { r -> CadenceSchedule.nextForReminder(r, nowMs)?.let { r to it } }
            .filter { Format.localDate(it.second) == today }.sortedBy { it.second }
    }
    val testsDue = dueItems.filter { it.dueTime <= nowMs + 7 * 86_400_000L }.take(2)

    val low = meds.filter(Refills::isLow)
    val workoutGoal = profile?.workoutsPerWeek ?: 0
    val weekStart = Format.startOfDay(today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)))
    val workoutsDone = workouts.count { it.time >= weekStart }
    val units = remember(s) { com.sano.fasting.domain.Units.of(s) }
    val score = remember(healthData, tracked, units, today) { if (com.sano.fasting.domain.Insight.DAILY_SCORE.on(s)) com.sano.fasting.domain.Analytics.dayScore(healthData, tracked, units, today.minusDays(1)) else null }
    // The weekly card shows on Monday and Tuesday until it is closed.
    val monday = today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
    val showWeek = com.sano.fasting.domain.Insight.WEEKLY_CARD.on(s) && today.toEpochDay() - monday.toEpochDay() <= 1 && s.weekCardClosed != monday.toEpochDay()
    val weekCard = remember(healthData, metrics, units, showWeek) { if (showWeek) com.sano.fasting.domain.Analytics.weekCard(healthData, metrics, units, today) else null }

    val profileCard: LazyListScope.() -> Unit = {
        if (profile == null && !s.profileCardDismissed) block("profile") {
            SanoCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("Tell us about you", style = MaterialTheme.typography.headlineSmall)
                        Text("A few quick questions set up the right reminders and check-ups.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    VitaPicture("person_care", Modifier.size(96.dp))
                }
                Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SanoPrimaryButton("Start", onClick = openProfile, modifier = Modifier.weight(1f))
                    SanoTonalButton("Not now", onClick = { vm.updateSettings { it.copy(profileCardDismissed = true) } }, modifier = Modifier.weight(1f), height = 56.dp)
                }
            }
        }
    }

    LazyColumn(contentPadding = PaddingValues(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item(key = "header") {
            HomeHeader(
                DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault()).format(today),
                Format.greeting() + if (s.name.isNotBlank() && profile?.forWhom != "other") ",\n${s.name.trim()}" else "", nowMinute, doses,
            ) { openMeds(0) }
        }
        block("update") { UpdateBanner(vm, s) }
        block("add_reading") { AddReadingButton(onClick = { sheet = HomeSheet.PickReading }) }
        weekCard?.let { card ->
            block("week_card") {
                com.sano.fasting.ui.insights.WeekCardView(card, Modifier.clickable(onClick = openInsights)) {
                    vm.updateSettings { it.copy(weekCardClosed = monday.toEpochDay()) }
                }
            }
        }

        // ---- Now
        block("now_title") { SectionTitle("Now") }
        if (due.isNotEmpty()) {
            due.forEach { d -> block("due_${d.med.id}_${d.slot}") { DoseBlock(d, nowMinute, onChange = { vm.setDose(d, it) }, onLater = { vm.remindLater(d) }) } }
            if (due.size > 1) block("all") {
                SanoTonalButton("All ${due.size} taken", onClick = { vm.takeAllDueMeds(due) }, icon = Icons.Rounded.DoneAll, modifier = Modifier.fillMaxWidth(), height = 56.dp)
            }
        } else block("nothing_due") {
            SanoCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(if (meds.isEmpty()) "Add your first medicine" else "Nothing due now", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            when {
                                meds.isEmpty() -> "You'll get a reminder at each time, repeated until you answer."
                                nextDose != null -> "Next: ${nextDose.first.name}, ${CadenceSchedule.nextBadge(nextDose.second, nowMs)}"
                                else -> "No more doses are planned."
                            },
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    VitaPicture(if (meds.isEmpty()) "empty_medicines" else "all_done", Modifier.size(96.dp))
                }
                if (meds.isEmpty()) SanoPrimaryButton("Add medicine", onClick = { sheet = HomeSheet.Med }, icon = Icons.Rounded.Add, modifier = Modifier.fillMaxWidth().padding(top = 14.dp))
            }
        }
        if (low.isNotEmpty()) block("refills") {
            Pieces(rows = low.map { m ->
                { shape -> PieceRow(shape, "Refill ${m.name}", Refills.label(m), "refill", Hue.MEDICINES) { SanoTonalButton("Refilled", onClick = { sheet = HomeSheet.Refill(m) }) } }
            })
        }
        // While a dose is waiting, the question can wait too.
        if (due.isEmpty()) profileCard()

        // ---- The rest of today
        val showFasting = activeFast != null || (HealthArea.FASTING in tracked && !simple)
        val rows = buildList<@Composable (Shape) -> Unit> {
            rest.forEach { d -> add { shape -> DosePiece(shape, d, nowMinute) { vm.setDose(d, it) } } }
            remindersToday.forEach { (r, at) ->
                val (icon, hue) = reminderLook(r)
                add { shape -> PieceRow(shape, r.title, Format.time(at), icon, hue, onClick = { openMeds(1) }) { SanoTonalButton("Done", onClick = { vm.markReminderDone(r) }) } }
            }
            testsDue.forEach { t -> add { shape -> PieceRow(shape, t.title, Health.dueLabel(t.dueTime, nowMs), "checkup", Hue.LABS, onClick = { openMeds(1) }) } }
            if (s.periodCareChangedAt > 0L) add { shape ->
                PieceRow(shape, "Change by ${Format.time(s.periodCareChangedAt + s.periodCareHours * 3_600_000L)}", "Pad and tampon timer", "pad", Hue.WOMEN) {
                    SanoTonalButton("Changed", onClick = { vm.updateSettings { it.copy(periodCareChangedAt = System.currentTimeMillis()) } })
                }
            }
            if (workoutGoal > 0) add { shape ->
                PieceRow(shape, "Exercise", "$workoutsDone of $workoutGoal this week", "workout", Hue.STEPS) { SanoTonalButton("Add", onClick = { sheet = HomeSheet.Workout }) }
            }
            if (HealthArea.WATER in tracked && !simple) add { shape ->
                PieceRow(shape, "Water", "${Format.water(waterToday, s.unitSystem)} of ${Format.water(s.waterGoalMl, s.unitSystem)}", "water", Hue.WATER) { SanoTonalButton("Add glass", onClick = { vm.addWater() }) }
            }
            if (showFasting) add { shape ->
                val f = activeFast
                PieceRow(shape, "Fasting", if (f == null) "Not fasting now" else "${Format.duration(f.durationMillis(nowMs))} of ${Format.duration(f.targetMillis)}", "fasting", Hue.FASTING, onClick = openFasting)
            }
            if (HealthArea.CYCLE in tracked && !simple) add { shape ->
                PieceRow(shape, "Period and cycle", cycle.currentCycleDay?.let { "Day $it" } ?: "Add your dates", "cycle", Hue.WOMEN, onClick = openCycle)
            }
        }
        if (rows.isNotEmpty()) {
            block("today_title") { SectionTitle("Later today", action = "See all", onAction = { openMeds(0) }) }
            block("today") { Pieces(rows = rows) }
        }

        // ---- Latest readings
        val types = listOf(VitalType.BLOOD_PRESSURE, VitalType.GLUCOSE, VitalType.HEART_RATE, VitalType.SPO2, VitalType.TEMPERATURE)
        val latest = types.mapNotNull { t -> vitals.lastOrNull { it.type == t.key && HealthVisuals.isComparable(it) }?.let { t to it } }
            .sortedByDescending { it.second.time }.take(if (simple) 2 else 4).sortedBy { types.indexOf(it.first) }
        val tiles = buildList<@Composable (Modifier) -> Unit> {
            latest.forEach { (t, v) -> add { m ->
                ReadingTile(t.short, HealthVisuals.vitalDrawing(t), HealthVisuals.vitalHue(t), HealthVisuals.value(v, s.unitSystem, s.glucoseUnit), HealthVisuals.unit(t, s.unitSystem, s.glucoseUnit),
                    listOfNotNull(HealthVisuals.assess(v)?.label, Health.ago(v.time)).joinToString(", "), m) { openVital(t) }
            } }
            weights.lastOrNull()?.takeIf { !simple }?.let { w -> add { m ->
                val (value, unit) = Format.weight(w.kg, s.unitSystem).let { it.substringBeforeLast(' ') to it.substringAfterLast(' ') }
                ReadingTile("Weight", "weight", Hue.BODY, value, unit, Health.ago(w.time), m, onClick = openBody)
            } }
            steps?.lastOrNull()?.let { (_, n) -> add { m -> ReadingTile("Steps", "steps", Hue.STEPS, NumberFormat.getIntegerInstance().format(n), "", "Today", m, onClick = openShare) } }
            com.sano.fasting.domain.SleepStats.nights(healthData.sleep)[today]?.takeIf { HealthArea.SLEEP in tracked }?.let { min -> add { m ->
                ReadingTile("Sleep", "sleep", Hue.FASTING, com.sano.fasting.domain.Analytics.minutes(min), "", "Last night", m, onClick = openSleep)
            } }
        }
        block("readings_title") { SectionTitle("Latest readings") }
        if (tiles.isNotEmpty()) block("readings") { TwoUp(tiles) }
        score?.let { sc -> block("score") { Box(Modifier.clickable(onClick = openInsights)) { com.sano.fasting.ui.insights.ScoreCard(sc) } } }
        if (due.isNotEmpty()) profileCard()
        block("emergency") {
            Pieces(rows = listOf { shape -> PieceRow(shape, "Emergency card", "Allergies, medicines and who to call", "emergency", Hue.EMERGENCY, onClick = openEmergency) })
        }
        block("note") { Text(Health.DISCLAIMER, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }

    val close = { sheet = null }
    when (val sh = sheet) {
        HomeSheet.PickReading -> AddReadingFlow(vm, s, onClose = close)
        is HomeSheet.Vital -> VitalSheet(sh.type, s.unitSystem, s.glucoseUnit, null, onDismiss = close, onSave = { vm.saveVital(it); close() })
        HomeSheet.Med -> MedicationSheet(initial = null, onDismiss = close, onSave = { vm.saveMed(it); close() },
            onTestReminder = { med, slot -> vm.testMedicationReminder(med, slot) })
        HomeSheet.Weight -> WeightSheet(weights.lastOrNull()?.kg ?: s.startWeightKg, s.unitSystem, onDismiss = close) { vm.saveWeight(it); close() }
        HomeSheet.Meal -> MealSheet(null, System.currentTimeMillis(), onDismiss = close, onSave = { vm.saveMeal(it); close() }, onDelete = {})
        HomeSheet.Workout -> WorkoutSheet(close) { kind, min -> vm.addWorkout(kind, min); close() }
        is HomeSheet.Refill -> RefillSheet(sh.med, close) { vm.refill(sh.med, it); close() }
        null -> Unit
    }
}

/** Everything under the header shares the same side margins. */
private fun LazyListScope.block(key: String, content: @Composable () -> Unit) = item(key = key) { Box(Modifier.padding(horizontal = 16.dp)) { content() } }

/** Tiles two across with equal heights, or one across when the text is large. */
@Composable
fun TwoUp(tiles: List<@Composable (Modifier) -> Unit>) {
    val columns = if (LocalDensity.current.fontScale >= 1.3f || LocalSimpleMode.current) 1 else 2
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tiles.chunked(columns).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { it(Modifier.weight(1f).fillMaxHeight()) }
                if (row.size < columns) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** Icon and colour for a reminder, from what it is about. */
fun reminderLook(r: ReminderEntity): Pair<String, Hue> = when (r.title) {
    ProfilePlan.BP, ProfilePlan.BP_EVENING -> "heart_pressure" to Hue.HEART
    ProfilePlan.SUGAR, ProfilePlan.SUGAR_EVENING -> "blood_sugar" to Hue.SUGAR
    ProfilePlan.EXERCISE -> "workout" to Hue.STEPS
    ProfilePlan.DOCTOR -> "doctor" to Hue.LABS
    else -> CareTopic.entries.firstNotNullOfOrNull { t -> Care.items(t).firstOrNull { it.title == r.title }?.let { it.icon to t.hue } } ?: when (ReminderKind.of(r.kind)) {
        ReminderKind.TEST -> "lab" to Hue.LABS
        ReminderKind.VITAL -> "heart_pressure" to Hue.HEART
        ReminderKind.MEDICATION -> "medicines" to Hue.MEDICINES
        else -> "reminder" to Hue.MEDICINES
    }
}

@Composable
private fun UpdateBanner(vm: SanoViewModel, s: UserSettings) {
    val state by vm.updateState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    @Composable fun card(content: @Composable ColumnScope.() -> Unit) = SanoCard(Modifier.fillMaxWidth(), content = content)
    when (val st = state) {
        is UpdateState.Available -> if (st.info.version != s.dismissedUpdateTag) card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Version ${st.info.version} is available", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                SanoIconWell(Icons.Rounded.Close, "Dismiss update", onClick = { vm.dismissUpdateBanner(st.info.version) })
            }
            SanoTonalButton("Update", onClick = { vm.downloadAndInstallUpdate(st.info) }, icon = Icons.Rounded.Download)
        }
        is UpdateState.Downloading -> card {
            Text("Downloading version ${st.info.version} (${(st.progress * 100).toInt()}%)", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            LinearMeter(st.progress, MaterialTheme.colorScheme.primary)
        }
        is UpdateState.ReadyToInstall -> card {
            val allowed = AppUpdater.canRequestPackageInstalls(context)
            Text("Version ${st.info.version} is ready", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            SanoPrimaryButton(if (allowed) "Install" else "Allow installing", onClick = { vm.installDownloadedUpdate() })
        }
        else -> Unit
    }
}
