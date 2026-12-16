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
import com.sano.fasting.domain.HealthProfile
import com.sano.fasting.domain.LabCatalog
import com.sano.fasting.domain.LabGroup
import com.sano.fasting.domain.VitalType
import com.sano.fasting.data.LabResultEntity
import com.sano.fasting.data.MedLogEntity
import com.sano.fasting.data.MedicationEntity
import com.sano.fasting.data.ReportEntity
import com.sano.fasting.data.ReportFileEntity
import com.sano.fasting.data.VitalEntity
import com.sano.fasting.health.ReportStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import android.net.Uri

/** Single activity-scoped ViewModel shared by every screen. */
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

    /** Areas that already hold data — kept visible for people who have not chosen their areas yet. */
    private val areasWithData = combine(vitals, labResults, medications, reports, measurements) { v, l, m, r, me ->
        buildSet<HealthArea> {
            v.mapNotNullTo(this) { VitalType.of(it.type)?.let(HealthArea::forVital) }
            l.mapTo(this) { HealthArea.forLabGroup(LabCatalog.of(it.marker)?.group ?: LabGroup.OTHER) }
            if (m.isNotEmpty()) add(HealthArea.MEDICINES)
            if (r.isNotEmpty()) add(HealthArea.CHECKUPS)
            if (me.isNotEmpty()) add(HealthArea.MEASUREMENTS)
        }
    }

    /** What the person tracks; drives the Health screen, the Today card and the profile score. */
    val tracked: StateFlow<Set<HealthArea>> = combine(c.settings.settings, areasWithData) { s, data -> HealthProfile.tracked(s) { it in data } }
        .state(HealthArea.CORE)

    val dueItems: StateFlow<List<Health.DueItem>> = combine(labResults, reports, c.settings.settings, tracked) { l, r, s, t ->
        Health.dueItems(l, r, s.lastTested, t)
    }.state(emptyList())

    private val messages = Channel<String>(Channel.BUFFERED)
    val events = messages.receiveAsFlow()
    fun toast(text: String) { messages.trySend(text) }

    // ---- Fasting ----
    fun startFast(at: Long = System.currentTimeMillis()) = viewModelScope.launch(Dispatchers.IO) { c.controller.startFast(at) }
    fun endFast(at: Long, mood: Int?, note: String?) = viewModelScope.launch(Dispatchers.IO) {
        val f = c.controller.endFast(at, mood, note)
        if (f != null) toast("Fast saved · ${Format.duration(f.endTime!! - f.startTime)}")
    }
    fun discardActive() = viewModelScope.launch(Dispatchers.IO) { c.controller.cancelActive(); toast("Fast discarded") }
    fun toggleFast() = viewModelScope.launch(Dispatchers.IO) { c.controller.toggleFast() }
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
    fun saveMeal(m: MealEntity) = viewModelScope.launch(Dispatchers.IO) { repo.saveMeal(m); toast("Meal saved") }
    fun deleteMeal(m: MealEntity) = viewModelScope.launch(Dispatchers.IO) { repo.deleteMeal(m); toast("Meal deleted") }
    fun addWater(ml: Int? = null) = viewModelScope.launch(Dispatchers.IO) { c.controller.addWater(ml) }
    fun undoWater() = viewModelScope.launch(Dispatchers.IO) { c.controller.undoWater() }

    // ---- Body ----
    fun saveWeight(w: WeightEntity) = viewModelScope.launch(Dispatchers.IO) {
        repo.saveWeight(w)
        c.settings.update { s -> if (s.startWeightKg == null) s.copy(startWeightKg = w.kg) else s }
        toast("Weight saved")
    }
    fun deleteWeight(w: WeightEntity) = viewModelScope.launch(Dispatchers.IO) { repo.deleteWeight(w); toast("Entry deleted") }
    fun saveMeasurement(m: MeasurementEntity) = viewModelScope.launch(Dispatchers.IO) { repo.saveMeasurement(m); toast("Measurements saved") }
    fun deleteMeasurement(m: MeasurementEntity) = viewModelScope.launch(Dispatchers.IO) { repo.deleteMeasurement(m); toast("Entry deleted") }

    // ---- Health ----
    fun saveVital(v: VitalEntity) = viewModelScope.launch(Dispatchers.IO) { repo.saveVital(v); toast("Reading saved") }
    fun deleteVital(v: VitalEntity) = viewModelScope.launch(Dispatchers.IO) { repo.deleteVital(v); toast("Reading deleted") }
    fun saveLab(r: LabResultEntity) = viewModelScope.launch(Dispatchers.IO) { repo.saveLab(r); toast("Result saved") }
    fun deleteLab(r: LabResultEntity) = viewModelScope.launch(Dispatchers.IO) { repo.deleteLab(r); toast("Result deleted") }
    fun saveMed(m: MedicationEntity) = viewModelScope.launch(Dispatchers.IO) { repo.saveMed(m); toast("${m.name} saved") }
    fun deleteMed(m: MedicationEntity) = viewModelScope.launch(Dispatchers.IO) { repo.deleteMed(m); toast("${m.name} removed") }
    fun setDose(dose: Health.Dose, taken: Boolean?) = viewModelScope.launch(Dispatchers.IO) {
        repo.setDose(dose.med.id, LocalDate.now().toEpochDay(), dose.slot, taken)
        com.sano.fasting.notify.NotificationHelper.cancel(c.appContextForUi, com.sano.fasting.notify.NotificationHelper.medId(dose.med.id, dose.slot))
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

    fun completeOnboarding(s: UserSettings, currentWeightKg: Double?) = viewModelScope.launch(Dispatchers.IO) {
        c.settings.update { s.copy(onboardingDone = true, startWeightKg = currentWeightKg ?: s.startWeightKg) }
        if (currentWeightKg != null) repo.saveWeight(WeightEntity(time = System.currentTimeMillis(), kg = currentWeightKg))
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
    fun runAutoBackupNow() = viewModelScope.launch(Dispatchers.IO) {
        c.backups.runAutoBackup().fold({ toast("Backed up to $it") }, { toast(it.message ?: "Backup failed") })
    }
    fun setBackupPassword(pw: String?) { c.backups.backupPassword = pw; toast(if (pw.isNullOrEmpty()) "Backups will not be encrypted" else "Backups will be encrypted") }

    fun deleteAllData() = viewModelScope.launch(Dispatchers.IO) {
        val files = c.repository.allReportFiles().map { it.fileId }
        c.repository.clearAll(); c.reportStore.delete(files); c.controller.sync(); toast("All entries deleted")
    }

    fun syncReminders() = viewModelScope.launch(Dispatchers.IO) { c.controller.sync() }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as SanoApp
                SanoViewModel(app.container)
            }
        }
    }
}
