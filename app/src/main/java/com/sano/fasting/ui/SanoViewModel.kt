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
    val active: StateFlow<FastEntity?> = repo.activeFast.state(null)
    val completed: StateFlow<List<FastEntity>> = repo.completedFasts.state(emptyList())
    val meals: StateFlow<List<MealEntity>> = repo.meals.state(emptyList())
    val weights: StateFlow<List<WeightEntity>> = repo.weights.state(emptyList())
    val measurements: StateFlow<List<MeasurementEntity>> = repo.measurements.state(emptyList())
    val water: StateFlow<List<WaterEntity>> = repo.water.state(emptyList())

    val waterToday: StateFlow<Int> = repo.water.map { list ->
        val today = LocalDate.now()
        list.filter { Format.localDate(it.time) == today }.sumOf { it.ml }
    }.state(0)

    val stats: StateFlow<FastStats> = repo.completedFasts.map { Stats.compute(it) }.state(Stats.compute(emptyList()))

    val achievements: StateFlow<List<Achievement>> = combine(repo.completedFasts, repo.weights, repo.water, c.settings.settings) { f, w, wa, s ->
        Achievements.compute(f, w, wa, s)
    }.state(emptyList())

    private val messages = Channel<String>(Channel.BUFFERED)
    val events = messages.receiveAsFlow()
    fun toast(text: String) { messages.trySend(text) }

    // ---- Fasting ----
    fun startFast(at: Long = System.currentTimeMillis()) = viewModelScope.launch { c.controller.startFast(at) }
    fun endFast(at: Long, mood: Int?, note: String?) = viewModelScope.launch {
        val f = c.controller.endFast(at, mood, note)
        if (f != null) toast("Fast saved · ${Format.duration(f.endTime!! - f.startTime)}")
    }
    fun discardActive() = viewModelScope.launch { c.controller.cancelActive(); toast("Fast discarded") }
    fun toggleFast() = viewModelScope.launch { c.controller.toggleFast() }
    fun updateActiveStart(start: Long) = viewModelScope.launch {
        val a = repo.getActiveFast() ?: return@launch
        c.controller.updateActive(a.copy(startTime = start.coerceAtMost(System.currentTimeMillis())))
    }

    fun choosePlan(planId: String, customHours: Int) = viewModelScope.launch {
        c.settings.update { it.copy(planId = planId, customFastHours = customHours) }
        val plan = FastingPlans.resolve(planId, customHours)
        repo.getActiveFast()?.let { c.controller.updateActive(it.copy(targetMinutes = plan.targetMinutes, planId = plan.id)) }
    }

    fun saveFast(f: FastEntity) = viewModelScope.launch { repo.saveFast(f); c.controller.sync() }
    fun deleteFast(f: FastEntity) = viewModelScope.launch { repo.deleteFast(f); c.controller.sync(); toast("Fast deleted") }

    // ---- Meals / water ----
    fun saveMeal(m: MealEntity) = viewModelScope.launch { repo.saveMeal(m); toast("Meal saved") }
    fun deleteMeal(m: MealEntity) = viewModelScope.launch { repo.deleteMeal(m); toast("Meal deleted") }
    fun addWater(ml: Int? = null) = viewModelScope.launch { c.controller.addWater(ml) }
    fun undoWater() = viewModelScope.launch { c.controller.undoWater() }

    // ---- Body ----
    fun saveWeight(w: WeightEntity) = viewModelScope.launch {
        repo.saveWeight(w)
        c.settings.update { s -> if (s.startWeightKg == null) s.copy(startWeightKg = w.kg) else s }
        toast("Weight saved")
    }
    fun deleteWeight(w: WeightEntity) = viewModelScope.launch { repo.deleteWeight(w); toast("Entry deleted") }
    fun saveMeasurement(m: MeasurementEntity) = viewModelScope.launch { repo.saveMeasurement(m); toast("Measurements saved") }
    fun deleteMeasurement(m: MeasurementEntity) = viewModelScope.launch { repo.deleteMeasurement(m); toast("Entry deleted") }

    // ---- Settings ----
    fun updateSettings(transform: (UserSettings) -> UserSettings) = viewModelScope.launch { c.settings.update(transform) }

    fun completeOnboarding(s: UserSettings, currentWeightKg: Double?) = viewModelScope.launch {
        c.settings.update { s.copy(onboardingDone = true, startWeightKg = currentWeightKg ?: s.startWeightKg) }
        if (currentWeightKg != null) repo.saveWeight(WeightEntity(time = System.currentTimeMillis(), kg = currentWeightKg))
    }

    // ---- Backup ----
    val backups get() = c.backups

    fun exportBackup(uri: Uri) = viewModelScope.launch {
        c.backups.exportTo(uri).fold({ toast("Backup saved") }, { toast("Backup failed: ${it.message}") })
    }
    fun exportCsv(uri: Uri) = viewModelScope.launch {
        c.backups.exportCsv(uri).fold({ toast("CSV export saved") }, { toast("Export failed: ${it.message}") })
    }
    suspend fun readBackup(uri: Uri): BackupFile = c.backups.read(uri)
    fun decryptBackup(file: BackupFile.Encrypted, password: String): BackupData? = c.backups.decrypt(file, password)
    fun restore(data: BackupData) = viewModelScope.launch {
        runCatching { c.backups.restore(data) }
            .onSuccess { c.controller.sync(); toast("Restored ${data.fasts.size} fasts, ${data.meals.size} meals, ${data.weights.size} weigh-ins") }
            .onFailure { toast("Restore failed: ${it.message}") }
    }
    fun runAutoBackupNow() = viewModelScope.launch {
        c.backups.runAutoBackup().fold({ toast("Backed up to $it") }, { toast(it.message ?: "Backup failed") })
    }
    fun setBackupPassword(pw: String?) { c.backups.backupPassword = pw; toast(if (pw.isNullOrEmpty()) "Backups will not be encrypted" else "Backups will be encrypted") }

    fun deleteAllData() = viewModelScope.launch {
        c.repository.clearAll(); c.controller.sync(); toast("All entries deleted")
    }

    fun syncReminders() = viewModelScope.launch { c.controller.sync() }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as SanoApp
                SanoViewModel(app.container)
            }
        }
    }
}
