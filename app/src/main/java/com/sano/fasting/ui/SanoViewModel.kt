package com.sano.fasting.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sano.fasting.AppContainer
import com.sano.fasting.SanoApp
import com.sano.fasting.backup.BackupFile
import com.sano.fasting.data.BackupData
import com.sano.fasting.data.FastEntity
import com.sano.fasting.data.MealEntity
import com.sano.fasting.data.MeasurementEntity
import com.sano.fasting.data.UnitSystem
import com.sano.fasting.data.UserSettings
import com.sano.fasting.data.WaterEntity
import com.sano.fasting.data.WeightEntity
import com.sano.fasting.domain.Achievement
import com.sano.fasting.domain.Achievements
import com.sano.fasting.domain.FastStats
import com.sano.fasting.domain.FastingPlans
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.Stats
import com.sano.fasting.domain.Health
import com.sano.fasting.domain.HealthArea
import com.sano.fasting.domain.CycleAccess
import com.sano.fasting.domain.HealthProfile
import com.sano.fasting.domain.LabCatalog
import com.sano.fasting.domain.LabGroup
import com.sano.fasting.domain.HeartRateContext
import com.sano.fasting.domain.VitalType
import com.sano.fasting.data.CycleEntryEntity
import com.sano.fasting.data.LabResultEntity
import com.sano.fasting.data.MedLogEntity
import com.sano.fasting.data.MedicationEntity
import com.sano.fasting.data.ReminderEntity
import com.sano.fasting.data.ReportEntity
import com.sano.fasting.data.ReportFileEntity
import com.sano.fasting.data.VitalEntity
import com.sano.fasting.domain.CycleSummary
import com.sano.fasting.domain.CycleTracker
import com.sano.fasting.data.EmergencyCardEntity
import com.sano.fasting.data.HealthProfileEntity
import com.sano.fasting.data.WorkoutEntity
import com.sano.fasting.data.SleepEntity
import com.sano.fasting.data.DailyStepsEntity
import com.sano.fasting.data.ChartNoteEntity
import com.sano.fasting.domain.Analytics
import com.sano.fasting.domain.HealthData
import com.sano.fasting.domain.Insight
import com.sano.fasting.domain.Metric
import com.sano.fasting.domain.ProfilePlan
import com.sano.fasting.notify.DoseSnoozes
import com.sano.fasting.notify.NotificationHelper
import com.sano.fasting.health.BleMonitorState
import com.sano.fasting.health.CleanupItem
import com.sano.fasting.health.CleanupPlan
import com.sano.fasting.health.HealthConnectSync
import com.sano.fasting.health.HealthSyncCategory
import com.sano.fasting.health.HealthSyncReport
import com.sano.fasting.health.ReportStore
import com.sano.fasting.health.SamsungHealthImporter
import com.sano.fasting.health.SamsungParsedData
import com.sano.fasting.update.AppUpdater
import com.sano.fasting.update.ReleaseInfo
import com.sano.fasting.update.UpdateCheckResult
import com.sano.fasting.update.UpdateState
import com.sano.fasting.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import android.net.Uri

/** Single activity-scoped ViewModel shared by every screen. */
/** A short message; with [undo] it offers an Undo button. */
class UiMessage(val text: String, val undo: (() -> Unit)? = null)

/** Everything the setup questions collected. [settings] carries the plain preferences (units, name, height, simple mode…). */
data class ProfileAnswers(
    val profile: HealthProfileEntity,
    val settings: UserSettings,
    val emergency: EmergencyCardEntity,
    val weightKg: Double? = null,
    val lastPeriodStart: LocalDate? = null,
)

sealed interface CleanupState {
    data object Searching : CleanupState
    data class Found(val plan: CleanupPlan) : CleanupState
    data object Deleting : CleanupState
    data class Done(val count: Int) : CleanupState
    data class Failed(val reason: String) : CleanupState
}

/** Note on cycle entries made by [SanoViewModel.fillSampleCycles]. */
const val SAMPLE_NOTE = "Sample"

class SanoViewModel(private val c: AppContainer) : ViewModel() {
    private val repo get() = c.repository
    private fun <T> kotlinx.coroutines.flow.Flow<T>.state(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    val settings: StateFlow<UserSettings?> = c.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val active: StateFlow<FastEntity?> = c.fromDb { activeFast }.state(null)
    val completed: StateFlow<List<FastEntity>> = c.fromDb { completedFasts }.state(emptyList())
    val meals: StateFlow<List<MealEntity>> = c.fromDb { meals }.state(emptyList())
    val weights: StateFlow<List<WeightEntity>> = c.fromDb { weights }.state(emptyList())
    val measurements: StateFlow<List<MeasurementEntity>> = c.fromDb { measurements }.state(emptyList())
    val water: StateFlow<List<WaterEntity>> = c.fromDb { water }.state(emptyList())

    val waterToday: StateFlow<Int> = c.fromDb { water }.map { list ->
        val today = LocalDate.now()
        list.filter { Format.localDate(it.time) == today }.sumOf { it.ml }
    }.state(0)

    val stats: StateFlow<FastStats> = c.fromDb { completedFasts }.map { Stats.compute(it) }.state(Stats.compute(emptyList()))

    val achievements: StateFlow<List<Achievement>> = combine(c.fromDb { completedFasts }, c.fromDb { weights }, c.fromDb { water }, c.settings.settings) { f, w, wa, s ->
        Achievements.compute(f, w, wa, s)
    }.state(emptyList())

    // ---- Health ----
    val vitals: StateFlow<List<VitalEntity>> = c.fromDb { vitals }.state(emptyList())
    val labResults: StateFlow<List<LabResultEntity>> = c.fromDb { labResults }.state(emptyList())
    val medications: StateFlow<List<MedicationEntity>> = c.fromDb { medications }.state(emptyList())
    val medLogs: StateFlow<List<MedLogEntity>> = c.fromDb { medLogs }.state(emptyList())
    val reports: StateFlow<List<ReportEntity>> = c.fromDb { reports }.state(emptyList())
    val reportFiles: StateFlow<List<ReportFileEntity>> = c.fromDb { reportFiles }.state(emptyList())
    val reminders: StateFlow<List<ReminderEntity>> = c.fromDb { reminders }.state(emptyList())
    val cycleEntries: StateFlow<List<CycleEntryEntity>> = c.fromDb { cycleEntries }.state(emptyList())

    val cycleSummary: StateFlow<CycleSummary> = combine(cycleEntries, c.settings.settings) { entries, s ->
        CycleTracker.summarize(entries, s.cycleLengthDays, s.periodLengthDays)
    }.state(CycleTracker.summarize(emptyList()))

    /** Areas that already hold data — kept visible for people who have not chosen their areas yet. */
    private val areasWithData = combine(
        combine(vitals, labResults, medications, reports, measurements) { v, l, m, r, me -> listOf(v, l, m, r, me) },
        completed, active, cycleEntries,
    ) { lists, f, a, cyc ->
        @Suppress("UNCHECKED_CAST")
        val v = lists[0] as List<VitalEntity>
        @Suppress("UNCHECKED_CAST")
        val l = lists[1] as List<LabResultEntity>
        @Suppress("UNCHECKED_CAST")
        val m = lists[2] as List<MedicationEntity>
        @Suppress("UNCHECKED_CAST")
        val r = lists[3] as List<ReportEntity>
        @Suppress("UNCHECKED_CAST")
        val me = lists[4] as List<MeasurementEntity>
        buildSet<HealthArea> {
            v.mapNotNullTo(this) { VitalType.of(it.type)?.let(HealthArea::forVital) }
            l.mapTo(this) { HealthArea.forLabGroup(LabCatalog.of(it.marker)?.group ?: LabGroup.OTHER) }
            if (m.isNotEmpty()) add(HealthArea.MEDICINES)
            if (r.isNotEmpty()) add(HealthArea.CHECKUPS)
            if (me.isNotEmpty()) add(HealthArea.MEASUREMENTS)
            if (f.isNotEmpty() || a != null) add(HealthArea.FASTING)
            if (cyc.isNotEmpty()) add(HealthArea.CYCLE)
        }
    }

    /** False when the profile says male and the cycle tracker has not been switched on for someone else. */
    val cycleAllowed: StateFlow<Boolean> = combine(c.settings.settings, c.fromDb { profile }) { s, p -> CycleAccess.allowed(p?.sex, s) }
        .state(true)

    /** What the person tracks; drives the Health screen, the Today card and the profile score. */
    val tracked: StateFlow<Set<HealthArea>> = combine(c.settings.settings, areasWithData, c.fromDb { profile }) { s, data, p ->
        val areas = HealthProfile.tracked(s) { it in data }
        if (CycleAccess.allowed(p?.sex, s)) areas else areas - HealthArea.CYCLE
    }.state(HealthArea.CORE)

    val dueItems: StateFlow<List<Health.DueItem>> = combine(labResults, reports, c.settings.settings, tracked) { l, r, s, t ->
        Health.dueItems(l, r, s.lastTested, t)
    }.state(emptyList())

    private val messages = Channel<UiMessage>(Channel.BUFFERED)
    val events = messages.receiveAsFlow()
    fun toast(text: String) { messages.trySend(UiMessage(text)) }

    private val _healthSyncing = MutableStateFlow(false)
    val healthSyncing: StateFlow<Boolean> = _healthSyncing.asStateFlow()
    private val _lastSyncReport = MutableStateFlow<HealthSyncReport?>(null)
    val lastSyncReport: StateFlow<HealthSyncReport?> = _lastSyncReport.asStateFlow()

    // ---- Fasting ----
    /** The action waiting for the "check before you fast" answer, if the question is on screen. */
    private val _fastingCheck = MutableStateFlow<(() -> Unit)?>(null)
    val fastingCheck: StateFlow<(() -> Unit)?> = _fastingCheck.asStateFlow()

    /** Runs [action] at once if fasting was cleared before, otherwise after the safety question. */
    fun withFastingCheck(action: () -> Unit) {
        viewModelScope.launch {
            if (kotlinx.coroutines.withContext(Dispatchers.IO) { c.controller.mayFast() }) action() else _fastingCheck.value = action
        }
    }
    fun answerFastingCheck(ok: Boolean) {
        val action = _fastingCheck.value
        _fastingCheck.value = null
        if (!ok) return
        viewModelScope.launch {
            c.settings.update { it.copy(fastingCheckedAt = System.currentTimeMillis()) }
            action?.invoke()
        }
    }

    fun startFast(at: Long = System.currentTimeMillis()) = withFastingCheck { viewModelScope.launch(Dispatchers.IO) { c.controller.startFast(at) } }
    fun endFast(at: Long, mood: Int?, note: String?) = viewModelScope.launch(Dispatchers.IO) {
        val f = c.controller.endFast(at, mood, note)
        if (f != null) toast("Fast saved · ${Format.duration(f.endTime!! - f.startTime)}")
    }
    fun discardActive() = viewModelScope.launch(Dispatchers.IO) { c.controller.cancelActive(); toast("Fast discarded") }
    fun toggleFast() = withFastingCheck { viewModelScope.launch(Dispatchers.IO) { c.controller.toggleFast() } }
    fun updateActiveStart(start: Long) = viewModelScope.launch(Dispatchers.IO) {
        val a = repo.getActiveFast() ?: return@launch
        c.controller.updateActive(a.copy(startTime = start.coerceAtMost(System.currentTimeMillis())))
    }

    fun choosePlan(planId: String, customHours: Int) = viewModelScope.launch(Dispatchers.IO) {
        c.settings.update { it.copy(planId = planId, customFastHours = customHours) }
        val plan = FastingPlans.resolve(planId, customHours)
        repo.getActiveFast()?.let { c.controller.updateActive(it.copy(targetMinutes = plan.targetMinutes, planId = plan.id)) }
    }

    fun saveFast(f: FastEntity) = viewModelScope.launch(Dispatchers.IO) { repo.saveFast(f); c.controller.sync() }
    fun deleteFast(f: FastEntity) = viewModelScope.launch(Dispatchers.IO) { repo.deleteFast(f); c.controller.sync(); toast("Fast deleted") }

    // ---- Meals / water ----
    fun saveMeal(m: MealEntity) = viewModelScope.launch(Dispatchers.IO) {
        val saved = repo.saveMeal(m)
        toast("Meal saved")
        HealthConnectSync.pushMeal(c.appContextForUi, c.settings, saved)
    }
    fun deleteMeal(m: MealEntity) = viewModelScope.launch(Dispatchers.IO) {
        repo.deleteMeal(m); toast("Meal deleted")
        HealthConnectSync.deleteMeal(c.appContextForUi, c.settings, m)
    }
    fun addWater(ml: Int? = null) = viewModelScope.launch(Dispatchers.IO) { c.controller.addWater(ml) }
    fun undoWater() = viewModelScope.launch(Dispatchers.IO) { c.controller.undoWater() }

    // ---- Body ----
    fun saveWeight(w: WeightEntity) = viewModelScope.launch(Dispatchers.IO) {
        val saved = repo.saveWeight(w)
        c.settings.update { s -> if (s.startWeightKg == null) s.copy(startWeightKg = w.kg) else s }
        toast("Weight saved")
        c.controller.refreshWidget()
        HealthConnectSync.pushWeight(c.appContextForUi, c.settings, saved)
    }
    fun deleteWeight(w: WeightEntity) = viewModelScope.launch(Dispatchers.IO) {
        repo.deleteWeight(w); toast("Entry deleted")
        HealthConnectSync.deleteWeight(c.appContextForUi, c.settings, w)
    }
    fun saveMeasurement(m: MeasurementEntity) = viewModelScope.launch(Dispatchers.IO) {
        val saved = repo.saveMeasurement(m)
        toast("Measurements saved")
        HealthConnectSync.pushMeasurement(c.appContextForUi, c.settings, saved)
    }
    fun deleteMeasurement(m: MeasurementEntity) = viewModelScope.launch(Dispatchers.IO) {
        repo.deleteMeasurement(m); toast("Entry deleted")
        HealthConnectSync.deleteMeasurement(c.appContextForUi, c.settings, m)
    }

    // ---- Health ----
    fun saveVital(v: VitalEntity) = viewModelScope.launch(Dispatchers.IO) {
        val saved = repo.saveVital(v)
        toast("Reading saved")
        c.controller.refreshWidget()
        HealthConnectSync.pushVital(c.appContextForUi, c.settings, saved)
    }
    fun deleteVital(v: VitalEntity) = viewModelScope.launch(Dispatchers.IO) {
        repo.deleteVital(v); toast("Reading deleted")
        HealthConnectSync.deleteVital(c.appContextForUi, c.settings, v)
    }
    fun saveLab(r: LabResultEntity) = viewModelScope.launch(Dispatchers.IO) { repo.saveLab(r); toast("Result saved") }
    fun deleteLab(r: LabResultEntity) = viewModelScope.launch(Dispatchers.IO) { repo.deleteLab(r); toast("Result deleted") }
    fun saveMed(m: MedicationEntity) = viewModelScope.launch(Dispatchers.IO) {
        repo.saveMed(m)
        c.controller.refreshWidget()
        toast("${m.name} saved")
    }
    fun deleteMed(m: MedicationEntity) = viewModelScope.launch(Dispatchers.IO) {
        repo.deleteMed(m)
        c.controller.refreshWidget()
        toast("${m.name} removed")
    }
    fun setDose(dose: Health.Dose, taken: Boolean?) = viewModelScope.launch(Dispatchers.IO) {
        repo.setDose(dose.med.id, LocalDate.now().toEpochDay(), dose.slot, taken)
        NotificationHelper.cancel(c.appContextForUi, NotificationHelper.medId(dose.med.id, dose.slot))
        c.controller.refreshWidget()
    }
    fun takeAllDueMeds(doses: List<Health.Dose>) = viewModelScope.launch(Dispatchers.IO) {
        val day = LocalDate.now().toEpochDay()
        val open = doses.filter { !it.taken && !it.skipped }
        open.forEach { d ->
            repo.setDose(d.med.id, day, d.slot, true)
            NotificationHelper.cancel(c.appContextForUi, NotificationHelper.medId(d.med.id, d.slot))
        }
        c.controller.refreshWidget()
        if (open.isNotEmpty()) messages.trySend(UiMessage(if (open.size == 1) "1 medicine marked taken" else "${open.size} medicines marked taken") {
            viewModelScope.launch(Dispatchers.IO) {
                open.forEach { repo.setDose(it.med.id, day, it.slot, null) }
                c.controller.refreshWidget()
            }
        })
    }
    fun remindLater(dose: Health.Dose) = viewModelScope.launch(Dispatchers.IO) {
        DoseSnoozes(c.appContextForUi).later(dose.med.id, LocalDate.now().toEpochDay(), dose.slot)
        NotificationHelper.cancel(c.appContextForUi, NotificationHelper.medId(dose.med.id, dose.slot))
        c.controller.sync()
        toast(if (dose.med.remind && c.settings.current().remindMeds) "I'll remind you in 10 minutes" else "Reminders are off for ${dose.med.name}")
    }

    // ---- Refills, exercise, profile ----
    fun refill(med: MedicationEntity, amount: Double) = viewModelScope.launch(Dispatchers.IO) { repo.refill(med.id, amount); toast("${med.name} refilled") }

    val workouts: StateFlow<List<WorkoutEntity>> = c.fromDb { workouts }.state(emptyList())
    fun addWorkout(kind: String, minutes: Int) = viewModelScope.launch(Dispatchers.IO) {
        val id = repo.addWorkout(WorkoutEntity(time = System.currentTimeMillis(), kind = kind, minutes = minutes))
        messages.trySend(UiMessage("$kind added, $minutes min") { viewModelScope.launch(Dispatchers.IO) { repo.deleteWorkout(id) } })
    }

    val profile: StateFlow<HealthProfileEntity?> = c.fromDb { profile }.state(null)

    // ---- Sleep, stored steps, chart notes and insights ----
    val sleep: StateFlow<List<SleepEntity>> = c.fromDb { sleep }.state(emptyList())
    val storedSteps: StateFlow<List<DailyStepsEntity>> = c.fromDb { dailySteps }.state(emptyList())
    val chartNotes: StateFlow<List<ChartNoteEntity>> = c.fromDb { chartNotes }.state(emptyList())

    private data class Habits(val fasts: List<FastEntity>, val sleep: List<SleepEntity>, val steps: List<DailyStepsEntity>, val workouts: List<WorkoutEntity>, val cycle: List<CycleEntryEntity>)

    /** Everything the analytics read, in one value. */
    val healthData: StateFlow<HealthData> = combine(
        combine(vitals, weights, labResults, medications, medLogs) { v, w, l, m, ml -> HealthData(vitals = v, weights = w, labs = l, meds = m, medLogs = ml) },
        combine(completed, sleep, storedSteps, workouts, cycleEntries) { f, sl, st, wo, cy -> Habits(f, sl, st, wo, cy) },
    ) { d, h -> d.copy(fasts = h.fasts, sleep = h.sleep, steps = h.steps, workouts = h.workouts, cycle = h.cycle) }.state(HealthData())

    /** The measures the analytics talk about: what the person tracks, plus steps once that insight is on. */
    val metrics: StateFlow<List<Metric>> = combine(tracked, c.settings.settings, storedSteps) { t, s, st -> Analytics.metricsFor(t, s, st.isNotEmpty()) }
        .state(emptyList())

    fun setWidgetMetric(m: Metric) = viewModelScope.launch(Dispatchers.IO) {
        c.settings.update { it.copy(widgetMetric = m.key) }
        c.controller.refreshWidget()
    }
    fun setInsight(i: Insight, on: Boolean) = updateSettings { it.copy(insightSwitches = it.insightSwitches + (i.key to on)) }

    fun saveSleep(night: SleepEntity) = viewModelScope.launch(Dispatchers.IO) {
        val id = repo.saveSleep(night)
        c.controller.refreshWidget()
        val text = "Sleep saved, ${Analytics.minutes(night.minutes)}"
        if (night.id == 0L) messages.trySend(UiMessage(text) { viewModelScope.launch(Dispatchers.IO) { repo.deleteSleep(id) } }) else toast(text)
    }
    fun deleteSleep(night: SleepEntity) = viewModelScope.launch(Dispatchers.IO) {
        repo.deleteSleep(night.id)
        messages.trySend(UiMessage("Night removed") { viewModelScope.launch(Dispatchers.IO) { repo.saveSleep(night) } })
    }

    fun addChartNote(time: Long, text: String) = viewModelScope.launch(Dispatchers.IO) {
        if (text.isBlank()) return@launch
        repo.saveChartNote(ChartNoteEntity(time = time, text = text.trim()))
        toast("Note added to your charts")
    }
    fun deleteChartNote(note: ChartNoteEntity) = viewModelScope.launch(Dispatchers.IO) {
        repo.deleteChartNote(note.id)
        messages.trySend(UiMessage("Note removed") { viewModelScope.launch(Dispatchers.IO) { repo.saveChartNote(note) } })
    }

    /** Saves the setup answers and creates the reminders they ask for. */
    fun saveProfile(answers: ProfileAnswers) = viewModelScope.launch(Dispatchers.IO) {
        val p = answers.profile.copy(completedAt = System.currentTimeMillis())
        val (save, delete) = ProfilePlan.changes(repo.getProfile(), p, repo.getReminders())
        save.forEach { repo.saveReminder(it) }
        delete.forEach { repo.deleteReminder(it) }
        repo.saveProfile(p)
        val card = answers.emergency.let { e -> if (e.conditions.isBlank()) e.copy(conditions = ProfilePlan.conditionNames(p)) else e }
        if (card != EmergencyCardEntity(name = card.name)) repo.saveEmergencyCard(card)
        answers.weightKg?.let { kg ->
            if (repo.getWeights().maxByOrNull { it.time }?.kg != kg) repo.saveWeight(WeightEntity(time = System.currentTimeMillis(), kg = kg))
        }
        answers.lastPeriodStart?.let { savePeriod(it, answers.settings.periodLengthDays) }
        val hasMeds = repo.getMeds().isNotEmpty()
        c.settings.update { now ->
            val first = !now.onboardingDone
            val areas = ProfilePlan.areas(p, hasMeds || first, now.fastingCheckedAt > 0 && now.trackedAreas?.contains(HealthArea.FASTING.key) == true)
            val a = answers.settings
            now.copy(
                onboardingDone = true, healthSetupDone = true, name = a.name.trim(), unitSystem = a.unitSystem, heightCm = a.heightCm, simpleMode = a.simpleMode,
                glucoseUnit = a.glucoseUnit, cycleLengthDays = a.cycleLengthDays, periodLengthDays = a.periodLengthDays, lastTested = a.lastTested,
                startWeightKg = now.startWeightKg ?: answers.weightKg,
                waterGoalMl = if (first && a.unitSystem == UnitSystem.IMPERIAL) 2366 else now.waterGoalMl,
                glassSizeMl = if (first && a.unitSystem == UnitSystem.IMPERIAL) 237 else now.glassSizeMl,
                remindPeriod = now.remindPeriod || (first && HealthArea.CYCLE in areas),
                // Later runs only add what the answers call for; they never hide something already tracked.
                trackedAreas = HealthArea.entries.filter { it in areas || (!first && it.key in now.trackedAreas.orEmpty()) }.map { it.key },
            )
        }
    }

    // ---- Emergency card, steps ----
    val emergencyCard: StateFlow<EmergencyCardEntity?> = c.fromDb { emergencyCard }.state(null)
    fun saveEmergencyCard(card: EmergencyCardEntity) = viewModelScope.launch(Dispatchers.IO) { repo.saveEmergencyCard(card); toast("Emergency card saved") }

    private val _steps = MutableStateFlow<List<Pair<LocalDate, Long>>?>(null)
    /** The last seven days, today last; null until Health Connect allows reading steps. */
    val steps: StateFlow<List<Pair<LocalDate, Long>>?> = _steps.asStateFlow()
    fun refreshSteps() = viewModelScope.launch {
        val days = HealthConnectSync.dailySteps(c.appContextForUi)
        _steps.value = days
        // Kept, so trends can show months of steps.
        days?.filter { it.second > 0 }?.takeIf { it.isNotEmpty() }?.let { d ->
            kotlinx.coroutines.withContext(Dispatchers.IO) { repo.saveDailySteps(d.map { DailyStepsEntity(it.first.toEpochDay(), it.second) }) }
        }
    }
    fun testMedicationReminder(med: MedicationEntity, slot: Int) {
        if (!NotificationHelper.canNotify(c.appContextForUi)) {
            toast("Enable notifications in Settings first")
            return
        }
        NotificationHelper.medication(c.appContextForUi, med, LocalDate.now().toEpochDay(), slot)
        toast("Test reminder sent")
    }

    // ---- Flexible Reminders (Daily / Weekly / Monthly / Yearly) ----
    fun saveReminder(r: ReminderEntity) = viewModelScope.launch(Dispatchers.IO) { repo.saveReminder(r); toast("Reminder saved") }
    fun deleteReminder(r: ReminderEntity) = viewModelScope.launch(Dispatchers.IO) { repo.deleteReminder(r); toast("Reminder deleted") }
    fun toggleReminder(r: ReminderEntity, enabled: Boolean) = viewModelScope.launch(Dispatchers.IO) { repo.saveReminder(r.copy(enabled = enabled)) }
    fun markReminderDone(r: ReminderEntity) = viewModelScope.launch(Dispatchers.IO) {
        repo.markReminderDone(r.id)
        toast("${r.title} marked done")
    }
    fun testReminder(r: ReminderEntity) {
        if (!NotificationHelper.canNotify(c.appContextForUi)) {
            toast("Enable notifications in Settings first")
            return
        }
        NotificationHelper.customReminder(c.appContextForUi, r, isTest = true)
        toast("Test reminder sent")
    }
    fun sendTestNotification() {
        if (!NotificationHelper.canNotify(c.appContextForUi)) {
            toast("Enable notifications in Settings first")
            return
        }
        NotificationHelper.sendTestNotification(c.appContextForUi)
        toast("Test notification sent")
    }

    val reportStore get() = c.reportStore
    suspend fun importAttachment(uri: Uri): Result<ReportStore.Imported> = runCatching { c.reportStore.import(uri) }
    fun discardAttachments(ids: Collection<String>) = viewModelScope.launch(Dispatchers.IO) { c.reportStore.delete(ids) }

    fun saveReport(report: ReportEntity, files: List<ReportFileEntity>, results: List<LabResultEntity>, removedFileIds: Collection<String>) =
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repo.saveReport(report, files, results) }
                .onSuccess {
                    c.reportStore.delete(removedFileIds)
                    toast(if (results.isEmpty()) "Report saved" else "Report saved with ${results.size} results")
                }
                .onFailure { toast("Could not save: ${it.message}") }
        }
    fun deleteReport(r: ReportEntity) = viewModelScope.launch(Dispatchers.IO) {
        val ids = repo.deleteReport(r); c.reportStore.delete(ids); toast("Report deleted")
    }

    // ---- Period & cycle ----
    fun saveCycleEntry(entry: CycleEntryEntity) = viewModelScope.launch(Dispatchers.IO) {
        repo.saveCycleEntry(entry)
        toast("Cycle log saved")
    }
    fun deleteCycleDay(epochDay: Long) = viewModelScope.launch(Dispatchers.IO) {
        repo.deleteCycleDay(epochDay)
        toast("Cycle entry cleared")
    }

    /** Shows the cycle tracker to someone whose profile says male, for a partner or for trying it out. */
    fun setCycleForOther(on: Boolean) = viewModelScope.launch(Dispatchers.IO) {
        val current = tracked.value.map { it.key }
        c.settings.update { s ->
            val keys = s.trackedAreas ?: current
            s.copy(
                cycleForOther = on,
                trackedAreas = if (on) (keys + HealthArea.CYCLE.key).distinct() else keys - HealthArea.CYCLE.key,
                remindPeriod = on && s.remindPeriod,
            )
        }
        toast(if (on) "Period tracker switched on" else "Period tracker hidden")
    }

    /** Fills four made-up periods, one cycle apart, so predictions can be tried without real data. Marked "Sample". */
    fun fillSampleCycles() = viewModelScope.launch(Dispatchers.IO) {
        val s = c.settings.current()
        val len = s.cycleLengthDays.coerceIn(21, 40)
        val period = s.periodLengthDays.coerceIn(3, 7)
        val today = LocalDate.now()
        val logged = repo.getCycleEntries().map { it.epochDay }.toSet()
        // The latest period started about a third of a cycle ago; earlier ones vary by a day or two, as real cycles do.
        var start = today.minusDays((len / 3).toLong())
        val wobble = listOf(0, 1, -1, 2)
        for (i in 0 until 4) {
            (0 until period).map { start.plusDays(it.toLong()) }.filter { !it.isAfter(today) && it.toEpochDay() !in logged }.forEachIndexed { d, day ->
                val flow = when (d) { 0 -> "medium"; 1 -> "heavy"; period - 1 -> "light"; else -> "medium" }
                repo.saveCycleEntry(CycleEntryEntity(epochDay = day.toEpochDay(), flow = flow, note = SAMPLE_NOTE))
            }
            start = start.minusDays((len + wobble[i]).toLong())
        }
        toast("Added 4 sample periods")
    }

    /** Removes the entries [fillSampleCycles] added, leaving anything logged by hand. */
    fun clearSampleCycles() = viewModelScope.launch(Dispatchers.IO) {
        repo.getCycleEntries().filter { it.note == SAMPLE_NOTE }.forEach { repo.deleteCycleDay(it.epochDay) }
        toast("Sample periods removed")
    }

    // ---- Health profile ----
    fun setTracked(areas: Set<HealthArea>) = updateSettings { s ->
        s.copy(trackedAreas = HealthArea.entries.filter { it in areas }.map { it.key })
    }
    fun setLastTested(area: HealthArea, time: Long?) = updateSettings { s ->
        s.copy(lastTested = if (time == null) s.lastTested - area.key else s.lastTested + (area.key to time))
    }
    fun finishHealthSetup(areas: Set<HealthArea>?) = updateSettings { s ->
        s.copy(
            healthSetupDone = true,
            trackedAreas = areas?.let { a -> HealthArea.entries.filter { it in a }.map { it.key } } ?: s.trackedAreas,
        )
    }

    // ---- Settings ----
    fun updateSettings(transform: (UserSettings) -> UserSettings) = viewModelScope.launch(Dispatchers.IO) { c.settings.update(transform) }

    /** Marks the days of a period, leaving days that already have an entry alone. */
    private suspend fun savePeriod(start: LocalDate, length: Int) {
        val today = LocalDate.now()
        val logged = repo.getCycleEntries().map { it.epochDay }.toSet()
        (0 until length.coerceIn(2, 10)).map { start.plusDays(it.toLong()) }.filter { !it.isAfter(today) && it.toEpochDay() !in logged }
            .forEach { repo.saveCycleEntry(CycleEntryEntity(epochDay = it.toEpochDay(), flow = "medium")) }
    }

    // ---- Backup ----
    val backups get() = c.backups

    fun exportBackup(uri: Uri) = viewModelScope.launch(Dispatchers.IO) {
        c.backups.exportTo(uri).fold({ toast("Backup saved") }, { toast("Backup failed: ${it.message}") })
    }
    fun exportCsv(uri: Uri) = viewModelScope.launch(Dispatchers.IO) {
        c.backups.exportCsv(uri).fold({ toast("CSV export saved") }, { toast("Export failed: ${it.message}") })
    }
    suspend fun readBackup(uri: Uri): BackupFile = c.backups.read(uri)
    suspend fun decryptBackup(file: BackupFile.Encrypted, password: String): BackupData? = c.backups.decrypt(file, password)
    fun restore(data: BackupData) = viewModelScope.launch(Dispatchers.IO) {
        runCatching { c.backups.restore(data) }
            .onSuccess { c.controller.sync(); toast("Restored ${data.fasts.size} fasts, ${data.meals.size} meals, ${data.weights.size} weigh-ins") }
            .onFailure { toast("Restore failed: ${it.message}") }
    }
    fun undoRestore() = viewModelScope.launch(Dispatchers.IO) {
        c.backups.undoRestore()
            .onSuccess { c.controller.sync(); toast("Your data from before the restore is back") }
            .onFailure { toast("Could not undo the restore: ${it.message}") }
    }
    fun runAutoBackupNow() = viewModelScope.launch(Dispatchers.IO) {
        c.backups.runAutoBackup().fold({ toast("Backed up to $it") }, { toast(it.message ?: "Backup failed") })
    }
    fun setBackupPassword(pw: String?) { c.backups.backupPassword = pw; toast(if (pw.isNullOrEmpty()) "Backups will not be encrypted" else "Backups will be encrypted") }

    // ---- Connected Health (Health Connect, BLE & Wearable Exports) ----
    val appContext get() = c.appContextForUi
    val bleState: StateFlow<BleMonitorState> get() = c.bleHeartRate.state

    fun bleRequiredPermissions(): Array<String> = c.bleHeartRate.requiredPermissions()

    fun hasBlePermissions(): Boolean = c.bleHeartRate.hasPermissions()

    fun refreshBleCapabilities() = c.bleHeartRate.refreshCapabilities()

    fun startBleScan() = c.bleHeartRate.startScan()

    fun stopBleScan() = c.bleHeartRate.stopScan()

    fun connectBleDevice(address: String) = c.bleHeartRate.connect(address)

    fun disconnectBle() = c.bleHeartRate.disconnect()

    fun saveBleHeartRate(useAverage: Boolean = false) {
        val st = bleState.value
        val bpm = if (useAverage) st.avgBpm else st.liveBpm
        val measuredAt = st.lastSampleAt
        if (bpm == null || measuredAt == null) {
            toast("No heart rate signal right now")
            return
        }
        val band = st.connectedName?.takeIf { it.isNotBlank() } ?: "Bluetooth band"
        val note = buildList {
            add("BLE · $band")
            st.hrvRmssdMs?.let { add("HRV $it ms") }
        }.joinToString(" · ")
        saveVital(
            VitalEntity(
                time = measuredAt,
                type = VitalType.HEART_RATE.key,
                value = bpm.toDouble(),
                context = HeartRateContext.LIVE.key,
                note = note,
            )
        )
    }

    fun syncHealthConnectNow(silent: Boolean = false) {
        if (!_healthSyncing.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                HealthConnectSync.syncNow(c.appContextForUi, repo, c.settings, c.healthSyncStore, automatic = silent)
                    .onSuccess { report ->
                        _lastSyncReport.value = report
                        if (!silent) toast(report.summaryText())
                    }
                    .onFailure { err ->
                        if (!silent) toast("Sync failed: ${err.message ?: "unknown error"}")
                    }
            } finally {
                _healthSyncing.value = false
            }
        }
    }

    private val _cleanup = MutableStateFlow<CleanupState>(CleanupState.Searching)
    val cleanup: StateFlow<CleanupState> = _cleanup.asStateFlow()

    fun findDuplicates() {
        _cleanup.value = CleanupState.Searching
        viewModelScope.launch(Dispatchers.IO) {
            _cleanup.value = HealthConnectSync.findDuplicates(c.appContextForUi, repo)
                .fold({ CleanupState.Found(it) }, { CleanupState.Failed(it.message ?: "unknown error") })
        }
    }

    fun deleteDuplicates(records: List<CleanupItem>, entries: List<CleanupItem>) {
        _cleanup.value = CleanupState.Deleting
        viewModelScope.launch(Dispatchers.IO) {
            _cleanup.value = HealthConnectSync.deleteDuplicates(c.appContextForUi, repo, records, entries)
                .fold({ CleanupState.Done(it) }, { CleanupState.Failed(it.message ?: "unknown error") })
        }
    }

    fun autoSyncOnResumeIfNeeded() {
        val s = settings.value ?: return
        if (!s.healthConnectEnabled || !s.healthConnectAutoSync) return
        if (System.currentTimeMillis() - s.lastHealthSyncAt < HealthConnectSync.AUTO_SYNC_INTERVAL_MS) return
        syncHealthConnectNow(silent = true)
    }

    fun toggleHealthSyncCategory(category: HealthSyncCategory) = updateSettings { s ->
        val set = HealthSyncCategory.fromKeys(s.healthConnectTypes).toMutableSet()
        if (!set.add(category)) set.remove(category)
        s.copy(healthConnectTypes = HealthSyncCategory.entries.filter { it in set }.map { it.key })
    }

    suspend fun parseSamsungExport(uri: Uri): Result<SamsungParsedData> =
        SamsungHealthImporter.parseUri(c.appContextForUi, uri)

    fun commitSamsungImport(data: SamsungParsedData) = viewModelScope.launch(Dispatchers.IO) {
        SamsungHealthImporter.commit(data, repo, c.settings)
            .onSuccess { report ->
                _lastSyncReport.value = report
                toast(report.summaryText())
            }
            .onFailure { err ->
                toast("Import failed: ${err.message ?: "unknown error"}")
            }
    }

    // ---- In-app updates ----
    private val _updateState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val updateState: StateFlow<UpdateState> = _updateState.asStateFlow()
    @Volatile private var pendingInstallOnResume = false

    private fun setUpdateState(state: UpdateState) {
        if (state !is UpdateState.ReadyToInstall) {
            pendingInstallOnResume = false
        }
        _updateState.value = state
    }

    private fun launchReadyInstaller(st: UpdateState.ReadyToInstall) {
        pendingInstallOnResume = false
        if (!AppUpdater.launchInstaller(c.appContextForUi, st.apkFile)) {
            AppUpdater.openExternalUrl(c.appContextForUi, st.info.pageUrl)
        }
    }

    fun checkForUpdates(manual: Boolean = true) {
        val current = _updateState.value
        if (current is UpdateState.Checking || current is UpdateState.Downloading) return
        viewModelScope.launch(Dispatchers.IO) {
            val s = settings.value ?: c.settings.current()
            if (!manual) {
                if (!s.autoCheckUpdates) return@launch
                if (System.currentTimeMillis() - s.lastUpdateCheckAt < 12 * 3_600_000L) return@launch
            }
            setUpdateState(UpdateState.Checking)
            when (val res = AppUpdater.checkForUpdate(s.updateSourceUrl, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)) {
                is UpdateCheckResult.UpdateFound -> {
                    setUpdateState(UpdateState.Available(res.info))
                    updateSettings { it.copy(lastUpdateCheckAt = System.currentTimeMillis()) }
                    if (manual) toast("VitaSync ${res.info.version} is available")
                }
                is UpdateCheckResult.UpToDate -> {
                    setUpdateState(UpdateState.UpToDate(res.version))
                    updateSettings { it.copy(lastUpdateCheckAt = System.currentTimeMillis()) }
                    if (manual) toast("VitaSync ${AppUpdater.cleanVersion(BuildConfig.VERSION_NAME)} is up to date")
                }
                is UpdateCheckResult.Failed -> {
                    setUpdateState(
                        if (manual) UpdateState.Error(res.message, res.fallbackUrl) else UpdateState.Idle,
                    )
                    if (manual) toast("Update check failed: ${res.message}")
                }
            }
        }
    }

    fun downloadAndInstallUpdate(info: ReleaseInfo) {
        val cur = _updateState.value
        if (cur is UpdateState.Downloading) return
        val apkUrl = info.apkUrl
        if (apkUrl.isNullOrBlank()) {
            AppUpdater.openExternalUrl(c.appContextForUi, info.pageUrl)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            setUpdateState(UpdateState.Downloading(info, 0f, 0L, info.sizeBytes ?: -1L))
            AppUpdater.downloadApk(
                context = c.appContextForUi,
                info = info,
                currentVersion = BuildConfig.VERSION_NAME,
                onProgress = { frac, read, total ->
                    setUpdateState(UpdateState.Downloading(info, frac, read, total))
                },
            ).onSuccess { file ->
                val ready = UpdateState.ReadyToInstall(info, file)
                setUpdateState(ready)
                if (AppUpdater.canRequestPackageInstalls(c.appContextForUi)) {
                    launchReadyInstaller(ready)
                } else {
                    pendingInstallOnResume = true
                    toast("Allow VitaSync to install app updates in Android settings")
                }
            }.onFailure { err ->
                setUpdateState(UpdateState.Error(err.message ?: "Download failed", info.pageUrl))
                toast("Download failed: ${err.message ?: "error"}")
            }
        }
    }

    fun installDownloadedUpdate() {
        val st = _updateState.value as? UpdateState.ReadyToInstall ?: return
        if (!AppUpdater.canRequestPackageInstalls(c.appContextForUi)) {
            pendingInstallOnResume = true
            AppUpdater.openInstallPermissionSettings(c.appContextForUi)
        } else {
            launchReadyInstaller(st)
        }
    }

    fun resumeUpdateInstallIfPermitted() {
        if (!pendingInstallOnResume) return
        val st = _updateState.value as? UpdateState.ReadyToInstall ?: return
        if (!AppUpdater.canRequestPackageInstalls(c.appContextForUi)) return
        launchReadyInstaller(st)
    }

    fun dismissUpdateBanner(version: String) = updateSettings { it.copy(dismissedUpdateTag = version) }

    fun setUpdateSourceUrl(rawUrl: String) {
        val clean = rawUrl.trim().ifBlank { AppUpdater.DEFAULT_SOURCE_URL }
        updateSettings { it.copy(updateSourceUrl = clean, dismissedUpdateTag = null) }
        setUpdateState(UpdateState.Idle)
        checkForUpdates(manual = true)
    }

    fun deleteAllData() = viewModelScope.launch(Dispatchers.IO) {
        val files = c.repository.allReportFiles().map { it.fileId }
        c.repository.clearAll(); c.reportStore.delete(files); c.healthSyncStore.clear(); c.backups.discardUndo(); c.controller.sync(); toast("All entries deleted")
    }

    fun syncReminders() = viewModelScope.launch(Dispatchers.IO) { c.controller.sync() }

    override fun onCleared() {
        super.onCleared()
        c.bleHeartRate.disconnect()
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as SanoApp
                SanoViewModel(app.container)
            }
        }
    }
}
