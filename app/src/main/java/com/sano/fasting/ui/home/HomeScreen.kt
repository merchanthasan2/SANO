package com.sano.fasting.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContactPhone
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sano.fasting.data.UserSettings
import com.sano.fasting.data.durationMillis
import com.sano.fasting.data.targetMillis
import com.sano.fasting.domain.CadenceSchedule
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.Health
import com.sano.fasting.domain.HealthArea
import com.sano.fasting.domain.VitalType
import com.sano.fasting.ui.SanoViewModel
import com.sano.fasting.ui.body.WeightSheet
import com.sano.fasting.ui.components.LinearMeter
import com.sano.fasting.ui.components.SanoCard
import com.sano.fasting.ui.components.SanoIconWell
import com.sano.fasting.ui.components.SanoPrimaryButton
import com.sano.fasting.ui.components.SanoTonalButton
import com.sano.fasting.ui.components.SectionTitle
import com.sano.fasting.ui.fast.rememberNow
import com.sano.fasting.ui.health.HealthVisuals
import com.sano.fasting.ui.health.MedicationSheet
import com.sano.fasting.ui.health.VitalSheet
import com.sano.fasting.ui.journal.MealSheet
import com.sano.fasting.ui.journal.SheetScaffold
import com.sano.fasting.ui.meds.DoseRow
import com.sano.fasting.ui.theme.Brand
import com.sano.fasting.ui.theme.legible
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
    val cycle by vm.cycleSummary.collectAsStateWithLifecycle()
    val steps by vm.steps.collectAsStateWithLifecycle()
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

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text(
                    DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()).format(today),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(Format.greeting() + if (s.name.isNotBlank()) ", ${s.name.trim()}" else "", style = MaterialTheme.typography.headlineMedium)
            }
        }
        item(key = "update") { UpdateBanner(vm, s) }

        // ---- Now
        item { SectionTitle("Now") }
        item {
            SanoCard(Modifier.fillMaxWidth(), accent = MaterialTheme.colorScheme.primary) {
                when {
                    due.isNotEmpty() -> {
                        due.forEachIndexed { i, d ->
                            if (i > 0) HorizontalDivider()
                            DoseRow(d, nowMinute, onChange = { vm.setDose(d, it) }, onLater = { vm.remindLater(d) })
                        }
                        if (due.size > 1) {
                            Spacer(Modifier.height(8.dp))
                            SanoTonalButton("All ${due.size} taken", onClick = { vm.takeAllDueMeds(due) }, icon = Icons.Rounded.DoneAll, modifier = Modifier.fillMaxWidth(), height = 56.dp)
                        }
                    }
                    meds.isEmpty() -> {
                        Text("Add your first medicine", style = MaterialTheme.typography.titleLarge)
                        Text("You'll get a reminder at each time, repeated until you answer.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        SanoPrimaryButton("Add medicine", onClick = { sheet = HomeSheet.Med }, icon = Icons.Rounded.Add, modifier = Modifier.fillMaxWidth(), height = 56.dp)
                    }
                    else -> {
                        Text("No medicine due now", style = MaterialTheme.typography.titleLarge)
                        if (nextDose != null) Text(
                            "Next: ${nextDose.first.name}, ${CadenceSchedule.nextBadge(nextDose.second, nowMs)}",
                            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // ---- Today
        val showWater = HealthArea.WATER in tracked && !simple
        val showFasting = activeFast != null || (HealthArea.FASTING in tracked && !simple)
        val showCycle = HealthArea.CYCLE in tracked && !simple
        if (rest.isNotEmpty() || remindersToday.isNotEmpty() || testsDue.isNotEmpty() || showWater || showFasting || showCycle) {
            item {
                SectionTitle(
                    if (doses.isEmpty()) "Today" else "Today · ${doses.count { it.taken }} of ${doses.size} taken",
                    action = "See all", onAction = { openMeds(0) },
                )
            }
            item {
                SanoCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
                    var first = true
                    @Composable fun line(content: @Composable () -> Unit) { if (!first) HorizontalDivider(); first = false; content() }
                    rest.forEach { d -> line { DoseRow(d, nowMinute, onChange = { vm.setDose(d, it) }) } }
                    remindersToday.forEach { (r, at) ->
                        line { HomeRow(r.title, Format.time(at), action = "Done", onAction = { vm.markReminderDone(r) }) { openMeds(1) } }
                    }
                    testsDue.forEach { t -> line { HomeRow(t.title, Health.dueLabel(t.dueTime, nowMs)) { openMeds(1) } } }
                    if (showWater) line {
                        HomeRow("Water", "${Format.water(waterToday, s.unitSystem)} of ${Format.water(s.waterGoalMl, s.unitSystem)}",
                            action = "Add ${Format.water(s.glassSizeMl, s.unitSystem)}", onAction = { vm.addWater() })
                    }
                    if (showFasting) line {
                        val f = activeFast
                        HomeRow("Fasting", if (f == null) "Not fasting now" else "${Format.duration(f.durationMillis(nowMs))} of ${Format.duration(f.targetMillis)}", onClick = openFasting)
                    }
                    if (showCycle) line {
                        HomeRow("Period and cycle", cycle.currentCycleDay?.let { "Day $it" } ?: "Add your dates", onClick = openCycle)
                    }
                }
            }
        }

        // ---- Latest readings
        item { SectionTitle("Latest readings") }
        val types = listOf(VitalType.BLOOD_PRESSURE, VitalType.GLUCOSE, VitalType.HEART_RATE, VitalType.SPO2, VitalType.TEMPERATURE)
        val latest = types.mapNotNull { t -> vitals.lastOrNull { it.type == t.key && HealthVisuals.isComparable(it) }?.let { t to it } }
            .sortedByDescending { it.second.time }.take(if (simple) 2 else 4).sortedBy { types.indexOf(it.first) }
        val weight = weights.lastOrNull()?.takeIf { !simple }
        val stepsToday = steps?.last()?.second
        if (latest.isNotEmpty() || weight != null || stepsToday != null) item {
            SanoCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
                var first = true
                @Composable fun line(content: @Composable () -> Unit) { if (!first) HorizontalDivider(); first = false; content() }
                latest.forEach { (t, v) ->
                    line {
                        val a = HealthVisuals.assess(v)
                        ReadingRow(t.title, "${HealthVisuals.value(v, s.unitSystem, s.glucoseUnit)} ${HealthVisuals.unit(t, s.unitSystem, s.glucoseUnit)}",
                            listOfNotNull(a?.label, Health.ago(v.time)).joinToString(" · "), a?.let { HealthVisuals.levelColor(it.level).legible() }) { openVital(t) }
                    }
                }
                if (weight != null) line { ReadingRow("Weight", Format.weight(weight.kg, s.unitSystem), Health.ago(weight.time), null, openBody) }
                if (stepsToday != null) line { ReadingRow("Steps", NumberFormat.getIntegerInstance().format(stepsToday), "today", null, openShare) }
            }
        }
        item {
            SanoTonalButton("Add a reading", onClick = { sheet = HomeSheet.PickReading }, icon = Icons.Rounded.Add, modifier = Modifier.fillMaxWidth(), height = 56.dp)
        }
        item {
            SanoTonalButton("Emergency card", onClick = openEmergency, icon = Icons.Rounded.ContactPhone, accent = MaterialTheme.colorScheme.error, modifier = Modifier.fillMaxWidth(), height = 56.dp)
        }
        item { Text(Health.DISCLAIMER, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }

    val close = { sheet = null }
    when (val sh = sheet) {
        HomeSheet.PickReading -> PickReadingSheet(close) { sheet = it }
        is HomeSheet.Vital -> VitalSheet(sh.type, s.unitSystem, s.glucoseUnit, null, onDismiss = close, onSave = { vm.saveVital(it); close() })
        HomeSheet.Med -> MedicationSheet(initial = null, onDismiss = close, onSave = { vm.saveMed(it); close() },
            onTestReminder = { med, slot -> vm.testMedicationReminder(med, slot) })
        HomeSheet.Weight -> WeightSheet(weights.lastOrNull()?.kg ?: s.startWeightKg, s.unitSystem, onDismiss = close) { vm.saveWeight(it); close() }
        HomeSheet.Meal -> MealSheet(null, System.currentTimeMillis(), onDismiss = close, onSave = { vm.saveMeal(it); close() }, onDelete = {})
        null -> Unit
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PickReadingSheet(onDismiss: () -> Unit, onPick: (HomeSheet) -> Unit) = SheetScaffold("Add a reading", onDismiss) {
    listOf(
        "Blood pressure" to HomeSheet.Vital(VitalType.BLOOD_PRESSURE), "Blood sugar" to HomeSheet.Vital(VitalType.GLUCOSE),
        "Heart rate" to HomeSheet.Vital(VitalType.HEART_RATE), "Blood oxygen" to HomeSheet.Vital(VitalType.SPO2),
        "Temperature" to HomeSheet.Vital(VitalType.TEMPERATURE), "Weight" to HomeSheet.Weight, "Meal" to HomeSheet.Meal,
    ).forEach { (label, target) -> SanoTonalButton(label, onClick = { onPick(target) }, modifier = Modifier.fillMaxWidth(), height = 56.dp) }
}

/** A line in the Today block. The button wraps below the text when the font is large. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeRow(title: String, detail: String, action: String? = null, onAction: () -> Unit = {}, onClick: (() -> Unit)? = null) = FlowRow(
    Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier).heightIn(min = 60.dp).padding(vertical = 8.dp),
    horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(6.dp),
) {
    Column(Modifier.align(Alignment.CenterVertically)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (action != null) SanoTonalButton(action, onClick = onAction, modifier = Modifier.align(Alignment.CenterVertically))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReadingRow(title: String, value: String, detail: String, detailColor: Color?, onClick: () -> Unit) = FlowRow(
    Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 60.dp).padding(vertical = 8.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
) {
    Column(Modifier.align(Alignment.CenterVertically)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = detailColor ?: MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Text(value, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.align(Alignment.CenterVertically))
}

@Composable
private fun UpdateBanner(vm: SanoViewModel, s: UserSettings) {
    val state by vm.updateState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    @Composable fun card(content: @Composable ColumnScope.() -> Unit) = SanoCard(Modifier.fillMaxWidth(), accent = Brand.Mint, content = content)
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
            LinearMeter(st.progress, Brand.Mint, height = 6.dp)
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
