package com.sano.fasting.data

import androidx.room.withTransaction
import com.sano.fasting.domain.Format
import com.sano.fasting.health.CleanupItem
import com.sano.fasting.health.RecordKind
import com.sano.fasting.health.withLegacySyncLabels
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.util.UUID

@Serializable
data class BackupData(
    val format: String = "sano-backup",
    val version: Int = 3,
    val exportedAt: Long = System.currentTimeMillis(),
    val appVersion: String = "",
    val settings: UserSettings? = null,
    val fasts: List<FastEntity> = emptyList(),
    val meals: List<MealEntity> = emptyList(),
    val weights: List<WeightEntity> = emptyList(),
    val measurements: List<MeasurementEntity> = emptyList(),
    val water: List<WaterEntity> = emptyList(),
    val vitals: List<VitalEntity> = emptyList(),
    val labResults: List<LabResultEntity> = emptyList(),
    val medications: List<MedicationEntity> = emptyList(),
    val medLogs: List<MedLogEntity> = emptyList(),
    val reports: List<ReportEntity> = emptyList(),
    val reportFiles: List<ReportFileEntity> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList(),
    val cycleEntries: List<CycleEntryEntity> = emptyList(),
    val emergencyCard: EmergencyCardEntity? = null,
    val profile: HealthProfileEntity? = null,
    val workouts: List<WorkoutEntity> = emptyList(),
    val sleep: List<SleepEntity> = emptyList(),
    val dailySteps: List<DailyStepsEntity> = emptyList(),
    val chartNotes: List<ChartNoteEntity> = emptyList(),
    /** Encrypted-at-rest report files, decrypted and Base64-encoded for portability (the backup itself can be password-protected). */
    val attachments: List<BackupAttachment> = emptyList(),
)

@Serializable
data class BackupAttachment(val fileId: String, val data: String)

/** Entries (id → source package) recognised as coming from another Health Connect app. */
class SyncSources(
    val weights: MutableMap<Long, String> = mutableMapOf(),
    val measurements: MutableMap<Long, String> = mutableMapOf(),
    val water: MutableMap<Long, String> = mutableMapOf(),
    val meals: MutableMap<Long, String> = mutableMapOf(),
    val vitals: MutableMap<Long, String> = mutableMapOf(),
)

class SanoRepository(private val db: SanoDatabase) {
    private val fastDao = db.fastDao()
    private val mealDao = db.mealDao()
    private val weightDao = db.weightDao()
    private val measurementDao = db.measurementDao()
    private val waterDao = db.waterDao()
    private val health = db.healthDao()

    val activeFast: Flow<FastEntity?> = fastDao.observeActive()
    val completedFasts: Flow<List<FastEntity>> = fastDao.observeCompleted()
    val lastCompletedFast: Flow<FastEntity?> = fastDao.observeLastCompleted()
    val meals: Flow<List<MealEntity>> = mealDao.observeAll()
    val weights: Flow<List<WeightEntity>> = weightDao.observeAll()
    val measurements: Flow<List<MeasurementEntity>> = measurementDao.observeAll()
    val water: Flow<List<WaterEntity>> = waterDao.observeAll()
    val vitals: Flow<List<VitalEntity>> = health.observeVitals()
    val labResults: Flow<List<LabResultEntity>> = health.observeLabs()
    val medications: Flow<List<MedicationEntity>> = health.observeMeds()
    val medLogs: Flow<List<MedLogEntity>> = health.observeMedLogs(LocalDate.now().minusDays(60).toEpochDay())
    val reports: Flow<List<ReportEntity>> = health.observeReports()
    val reportFiles: Flow<List<ReportFileEntity>> = health.observeReportFiles()
    val reminders: Flow<List<ReminderEntity>> = health.observeReminders()
    val cycleEntries: Flow<List<CycleEntryEntity>> = health.observeCycleEntries()

    fun waterOn(date: LocalDate): Flow<Int> =
        waterDao.observeTotal(Format.startOfDay(date), Format.startOfDay(date.plusDays(1)))

    suspend fun waterTotalOn(date: LocalDate): Int =
        waterDao.total(Format.startOfDay(date), Format.startOfDay(date.plusDays(1)))

    suspend fun getActiveFast() = fastDao.getActive()
    suspend fun getLastCompletedFast() = fastDao.getLastCompleted()
    suspend fun latestWeight() = weightDao.getLatest()
    suspend fun getWeights() = weightDao.getAll()
    suspend fun getMeasurements() = measurementDao.getAll()
    suspend fun getWater() = waterDao.getAll()
    suspend fun getMeals() = mealDao.getAll()
    suspend fun getVitals() = health.getVitals()

    suspend fun startFast(start: Long, targetMinutes: Int, planId: String): Long =
        fastDao.upsert(FastEntity(startTime = start, targetMinutes = targetMinutes, planId = planId))

    suspend fun saveFast(fast: FastEntity) = fastDao.upsert(fast)
    suspend fun deleteFast(fast: FastEntity) = fastDao.delete(fast)

    // Saves return the entry as stored: with its id, a fresh modifiedAt, and the original sync source even if the
    // caller rebuilt the entry from form fields.
    suspend fun saveMeal(meal: MealEntity): MealEntity = db.withTransaction {
        val old = if (meal.id > 0L) mealDao.get(meal.id) else null
        val item = meal.copy(syncSource = old?.syncSource ?: meal.syncSource, modifiedAt = System.currentTimeMillis(), recordKey = if (old != null) old.recordKey else newRecordKey())
        val id = mealDao.upsert(item)
        if (item.id > 0L) item else item.copy(id = id)
    }
    suspend fun deleteMeal(meal: MealEntity) = mealDao.delete(meal)

    suspend fun saveWeight(weight: WeightEntity): WeightEntity = db.withTransaction {
        val old = if (weight.id > 0L) weightDao.get(weight.id) else null
        val item = weight.copy(syncSource = old?.syncSource ?: weight.syncSource, modifiedAt = System.currentTimeMillis(), recordKey = if (old != null) old.recordKey else newRecordKey())
        val id = weightDao.upsert(item)
        if (item.id > 0L) item else item.copy(id = id)
    }
    suspend fun deleteWeight(item: WeightEntity) = weightDao.delete(item)

    suspend fun saveMeasurement(measurement: MeasurementEntity): MeasurementEntity = db.withTransaction {
        val old = if (measurement.id > 0L) measurementDao.get(measurement.id) else null
        val item = measurement.copy(syncSource = old?.syncSource ?: measurement.syncSource, modifiedAt = System.currentTimeMillis(), recordKey = if (old != null) old.recordKey else newRecordKey())
        val id = measurementDao.upsert(item)
        if (item.id > 0L) item else item.copy(id = id)
    }
    suspend fun deleteMeasurement(item: MeasurementEntity) = measurementDao.delete(item)

    suspend fun addWater(ml: Int, time: Long = System.currentTimeMillis()): WaterEntity {
        val item = WaterEntity(time = time, ml = ml, modifiedAt = System.currentTimeMillis(), recordKey = newRecordKey())
        return item.copy(id = waterDao.insert(item))
    }

    suspend fun undoWater(date: LocalDate): Boolean = undoWaterEntity(date) != null

    suspend fun undoWaterEntity(date: LocalDate): WaterEntity? {
        val last = waterDao.lastBetween(Format.startOfDay(date), Format.startOfDay(date.plusDays(1))) ?: return null
        waterDao.delete(last); return last
    }

    // ---- Health ----
    suspend fun saveVital(v: VitalEntity): VitalEntity = db.withTransaction {
        val old = if (v.id > 0L) health.getVital(v.id) else null
        val item = v.copy(syncSource = old?.syncSource ?: v.syncSource, modifiedAt = System.currentTimeMillis(), recordKey = if (old != null) old.recordKey else newRecordKey())
        val id = health.upsertVital(item)
        if (item.id > 0L) item else item.copy(id = id)
    }
    suspend fun deleteVital(v: VitalEntity) = health.deleteVital(v)
    suspend fun saveLab(r: LabResultEntity) = health.upsertLab(r)
    suspend fun deleteLab(r: LabResultEntity) = health.deleteLab(r)
    suspend fun getLabs() = health.getLabs()
    suspend fun saveMed(m: MedicationEntity) = health.upsertMed(m)
    suspend fun getMeds() = health.getMeds()
    suspend fun getMed(id: Long) = health.getMed(id)
    suspend fun deleteMed(m: MedicationEntity) = db.withTransaction { health.deleteLogsForMed(m.id); health.deleteMed(m) }
    suspend fun getReports() = health.getReports()
    suspend fun medLogsFor(day: Long) = health.getMedLogs().filter { it.day == day }
    suspend fun filesForReport(reportId: Long) = health.getFilesForReport(reportId)
    suspend fun allReportFiles() = health.getReportFiles()
    suspend fun getReminders() = health.getReminders()
    suspend fun getReminder(id: Long) = health.getReminder(id)
    suspend fun saveReminder(r: ReminderEntity) = health.upsertReminder(r)
    suspend fun deleteReminder(r: ReminderEntity) = health.deleteReminder(r)
    suspend fun markReminderDone(id: Long, at: Long = System.currentTimeMillis()) = db.withTransaction {
        health.getReminder(id)?.let { health.upsertReminder(it.copy(lastCompletedAt = at)) }
    }
    suspend fun markReminderNotified(id: Long, at: Long = System.currentTimeMillis()) = db.withTransaction {
        health.getReminder(id)?.let { health.upsertReminder(it.copy(lastNotifiedAt = at)) }
    }

    /** Adds [amount] to what is left of a medicine and remembers it as the pack size. */
    suspend fun refill(medId: Long, amount: Double) = db.withTransaction {
        health.getMed(medId)?.let { health.upsertMed(it.copy(stock = (it.stock ?: 0.0) + amount, packSize = amount)) }
    }

    // ---- Profile and exercise ----
    val profile get() = health.observeProfile()
    suspend fun getProfile() = health.getProfile()
    suspend fun saveProfile(p: HealthProfileEntity) = health.upsertProfile(p.copy(id = 1))
    val workouts get() = health.observeWorkouts()
    suspend fun addWorkout(w: WorkoutEntity) = health.insertWorkout(w)
    suspend fun deleteWorkout(id: Long) = health.deleteWorkout(id)

    val sleep get() = health.observeSleep()
    suspend fun getSleep() = health.getSleep()
    suspend fun saveSleep(item: SleepEntity) = health.upsertSleep(item)
    suspend fun deleteSleep(id: Long) = health.deleteSleep(id)
    /** Adds nights from Health Connect that are not stored yet (matched by record id, or by start and end time). */
    suspend fun importSleep(items: List<SleepEntity>): Int = db.withTransaction {
        val existing = health.getSleep()
        val keys = existing.mapNotNull { it.recordKey }.toSet()
        val fresh = items.filter { n ->
            (n.recordKey == null || n.recordKey !in keys) &&
                existing.none { kotlin.math.abs(it.start - n.start) < 5 * 60_000L && kotlin.math.abs(it.end - n.end) < 5 * 60_000L }
        }
        if (fresh.isNotEmpty()) health.insertSleep(fresh)
        fresh.size
    }
    val dailySteps get() = health.observeDailySteps()
    suspend fun getDailySteps() = health.getDailySteps()
    suspend fun saveDailySteps(items: List<DailyStepsEntity>) = health.upsertDailySteps(items)
    val chartNotes get() = health.observeChartNotes()
    suspend fun saveChartNote(item: ChartNoteEntity) = health.upsertChartNote(item)
    suspend fun deleteChartNote(id: Long) = health.deleteChartNote(id)

    // ---- Emergency card ----
    val emergencyCard get() = health.observeEmergencyCard()
    suspend fun saveEmergencyCard(card: EmergencyCardEntity) = health.upsertEmergencyCard(card.copy(id = 1))

    // ---- Period & cycle ----
    suspend fun getCycleEntries() = health.getCycleEntries()
    suspend fun saveCycleEntry(entry: CycleEntryEntity) = db.withTransaction {
        val isEmpty = entry.flow == null && entry.symptoms.isBlank() && entry.mood == null &&
            entry.ovulationTest == null && entry.basalTempC == null && entry.note.isNullOrBlank()
        val existing = health.getCycleEntry(entry.epochDay)
        if (isEmpty) {
            if (existing != null) health.deleteCycleEntry(existing)
        } else {
            health.upsertCycleEntry(entry.copy(id = existing?.id ?: entry.id))
        }
    }
    suspend fun deleteCycleEntry(entry: CycleEntryEntity) = health.deleteCycleEntry(entry)
    suspend fun deleteCycleDay(epochDay: Long) = health.deleteCycleEntryByDay(epochDay)

    /** Records (or clears, when [taken] is null) a dose. */
    suspend fun setDose(medId: Long, day: Long, slot: Int, taken: Boolean?) = db.withTransaction {
        val existing = health.findMedLog(medId, day, slot)
        when {
            taken == null -> existing?.let { health.deleteMedLog(it) }
            existing != null -> health.upsertMedLog(existing.copy(taken = taken, time = System.currentTimeMillis()))
            else -> health.upsertMedLog(MedLogEntity(medId = medId, day = day, slot = slot, time = System.currentTimeMillis(), taken = taken))
        }
        // Keep the count of what is left at home in step with doses marked taken or undone.
        val change = (if (existing?.taken == true) 1 else 0) - (if (taken == true) 1 else 0)
        if (change != 0) health.getMed(medId)?.let { m ->
            m.stock?.let { health.upsertMed(m.copy(stock = (it + change * m.perDose).coerceAtLeast(0.0))) }
        }
        Unit
    }

    /** Saves a report together with its files and the lab results read from it, replacing previously linked results. */
    suspend fun saveReport(report: ReportEntity, files: List<ReportFileEntity>, results: List<LabResultEntity>): Long = db.withTransaction {
        val id = if (report.id == 0L) health.upsertReport(report) else { health.upsertReport(report); report.id }
        health.deleteFilesForReport(id)
        health.insertReportFiles(files.map { it.copy(id = 0, reportId = id) })
        health.deleteLabsForReport(id)
        health.insertLabs(results.map { it.copy(id = 0, reportId = id, time = report.time) })
        id
    }

    /** Deletes a report and its linked results; returns the file ids whose encrypted files can now be removed. */
    suspend fun deleteReport(report: ReportEntity): List<String> = db.withTransaction {
        val files = health.getFilesForReport(report.id).map { it.fileId }
        health.deleteFilesForReport(report.id)
        health.deleteLabsForReport(report.id)
        health.deleteReport(report)
        files
    }

    suspend fun snapshot(settings: UserSettings?, appVersion: String) = BackupData(
        appVersion = appVersion,
        settings = settings,
        fasts = fastDao.getAll(),
        meals = mealDao.getAll(),
        weights = weightDao.getAll(),
        measurements = measurementDao.getAll(),
        water = waterDao.getAll(),
        vitals = health.getVitals(),
        labResults = health.getLabs(),
        medications = health.getMeds(),
        medLogs = health.getMedLogs(),
        reports = health.getReports(),
        reportFiles = health.getReportFiles(),
        reminders = health.getReminders(),
        cycleEntries = health.getCycleEntries(),
        emergencyCard = health.getEmergencyCard(),
        profile = health.getProfile(),
        workouts = health.getWorkouts(),
        sleep = health.getSleep(),
        dailySteps = health.getDailySteps(),
        chartNotes = health.getChartNotes(),
    )

    /** Replaces every record with the contents of [data] in a single transaction. */
    suspend fun restore(data: BackupData) = db.withTransaction {
        clearAllInternal()
        fastDao.insertAll(data.fasts)
        mealDao.insertAll(data.meals)
        weightDao.insertAll(data.weights)
        measurementDao.insertAll(data.measurements)
        waterDao.insertAll(data.water)
        health.insertVitals(data.vitals.map { it.withLegacySyncLabels() })
        health.insertLabs(data.labResults)
        health.insertMeds(data.medications)
        health.insertMedLogs(data.medLogs)
        health.insertReports(data.reports)
        health.insertReportFiles(data.reportFiles)
        health.insertReminders(data.reminders)
        health.insertCycleEntries(data.cycleEntries)
        data.emergencyCard?.let { health.upsertEmergencyCard(it) }
        data.profile?.let { health.upsertProfile(it) }
        health.insertWorkouts(data.workouts)
        health.insertSleep(data.sleep)
        health.upsertDailySteps(data.dailySteps)
        health.insertChartNotes(data.chartNotes)
    }

    suspend fun clearAll() = db.withTransaction { clearAllInternal() }

    /** Inserts externally synced or imported entries in a single transaction. */
    suspend fun importHealthBatch(
        weights: List<WeightEntity>,
        measurements: List<MeasurementEntity>,
        water: List<WaterEntity>,
        meals: List<MealEntity>,
        vitals: List<VitalEntity>,
        obsoleteVitalIds: Collection<Long> = emptyList(),
        sources: SyncSources = SyncSources(),
    ) = db.withTransaction {
        sources.weights.forEach { (id, src) -> weightDao.setSyncSource(id, src) }
        sources.measurements.forEach { (id, src) -> measurementDao.setSyncSource(id, src) }
        sources.water.forEach { (id, src) -> waterDao.setSyncSource(id, src) }
        sources.meals.forEach { (id, src) -> mealDao.setSyncSource(id, src) }
        sources.vitals.forEach { (id, src) -> health.setVitalSyncSource(id, src) }
        obsoleteVitalIds.forEach { health.deleteVitalById(it) }
        if (weights.isNotEmpty()) weightDao.insertAll(weights.map { it.copy(recordKey = it.recordKey ?: newRecordKey()) })
        if (measurements.isNotEmpty()) measurementDao.insertAll(measurements.map { it.copy(recordKey = it.recordKey ?: newRecordKey()) })
        if (water.isNotEmpty()) waterDao.insertAll(water.map { it.copy(recordKey = it.recordKey ?: newRecordKey()) })
        if (meals.isNotEmpty()) mealDao.insertAll(meals.map { it.copy(recordKey = it.recordKey ?: newRecordKey()) })
        if (vitals.isNotEmpty()) health.insertVitals(vitals.map { it.copy(recordKey = it.recordKey ?: newRecordKey()) })
    }

    /** Removes repeated entries the person chose to clean up. */
    suspend fun deleteEntries(items: List<CleanupItem>) = db.withTransaction {
        items.forEach {
            when (it.kind) {
                RecordKind.WEIGHT -> weightDao.deleteById(it.rowId)
                RecordKind.BODY_FAT -> measurementDao.deleteById(it.rowId)
                RecordKind.WATER -> waterDao.deleteById(it.rowId)
                RecordKind.MEAL -> mealDao.deleteById(it.rowId)
                else -> health.deleteVitalById(it.rowId)
            }
        }
    }

    private fun newRecordKey(): String = UUID.randomUUID().toString()

    private suspend fun clearAllInternal() {
        fastDao.deleteAll(); mealDao.deleteAll(); weightDao.deleteAll(); measurementDao.deleteAll(); waterDao.deleteAll()
        health.deleteAllVitals(); health.deleteAllLabs(); health.deleteAllMeds(); health.deleteAllMedLogs()
        health.deleteAllReports(); health.deleteAllReportFiles(); health.deleteAllReminders(); health.deleteAllCycleEntries()
        health.deleteEmergencyCard(); health.deleteProfile(); health.deleteAllWorkouts()
        health.deleteAllSleep(); health.deleteAllDailySteps(); health.deleteAllChartNotes()
    }
}
