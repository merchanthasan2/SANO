package com.sano.fasting.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface HealthDao {
    // Vitals
    @Query("SELECT * FROM vitals ORDER BY time") fun observeVitals(): Flow<List<VitalEntity>>
    @Query("SELECT * FROM vitals ORDER BY time") suspend fun getVitals(): List<VitalEntity>
    @Upsert suspend fun upsertVital(item: VitalEntity): Long
    @Insert suspend fun insertVitals(items: List<VitalEntity>)
    @Delete suspend fun deleteVital(item: VitalEntity)
    @Query("SELECT * FROM vitals WHERE id = :id") suspend fun getVital(id: Long): VitalEntity?
    @Query("DELETE FROM vitals WHERE id = :id") suspend fun deleteVitalById(id: Long)
    @Query("UPDATE vitals SET syncSource = :source WHERE id = :id") suspend fun setVitalSyncSource(id: Long, source: String)
    @Query("DELETE FROM vitals") suspend fun deleteAllVitals()

    // Lab results
    @Query("SELECT * FROM lab_results ORDER BY time") fun observeLabs(): Flow<List<LabResultEntity>>
    @Query("SELECT * FROM lab_results ORDER BY time") suspend fun getLabs(): List<LabResultEntity>
    @Upsert suspend fun upsertLab(item: LabResultEntity): Long
    @Insert suspend fun insertLabs(items: List<LabResultEntity>)
    @Delete suspend fun deleteLab(item: LabResultEntity)
    @Query("DELETE FROM lab_results WHERE reportId = :reportId") suspend fun deleteLabsForReport(reportId: Long)
    @Query("DELETE FROM lab_results") suspend fun deleteAllLabs()

    // Medications
    @Query("SELECT * FROM medications ORDER BY name COLLATE NOCASE") fun observeMeds(): Flow<List<MedicationEntity>>
    @Query("SELECT * FROM medications ORDER BY name COLLATE NOCASE") suspend fun getMeds(): List<MedicationEntity>
    @Query("SELECT * FROM medications WHERE id = :id") suspend fun getMed(id: Long): MedicationEntity?
    @Upsert suspend fun upsertMed(item: MedicationEntity): Long
    @Insert suspend fun insertMeds(items: List<MedicationEntity>)
    @Delete suspend fun deleteMed(item: MedicationEntity)
    @Query("DELETE FROM medications") suspend fun deleteAllMeds()

    @Query("SELECT * FROM med_logs WHERE day >= :fromDay ORDER BY time") fun observeMedLogs(fromDay: Long): Flow<List<MedLogEntity>>
    @Query("SELECT * FROM med_logs ORDER BY time") suspend fun getMedLogs(): List<MedLogEntity>
    @Query("SELECT * FROM med_logs WHERE medId = :medId AND day = :day AND slot = :slot LIMIT 1") suspend fun findMedLog(medId: Long, day: Long, slot: Int): MedLogEntity?
    @Upsert suspend fun upsertMedLog(item: MedLogEntity): Long
    @Insert suspend fun insertMedLogs(items: List<MedLogEntity>)
    @Delete suspend fun deleteMedLog(item: MedLogEntity)
    @Query("DELETE FROM med_logs WHERE medId = :medId") suspend fun deleteLogsForMed(medId: Long)
    @Query("DELETE FROM med_logs") suspend fun deleteAllMedLogs()

    // Reports
    @Query("SELECT * FROM reports ORDER BY time DESC") fun observeReports(): Flow<List<ReportEntity>>
    @Query("SELECT * FROM reports ORDER BY time") suspend fun getReports(): List<ReportEntity>
    @Upsert suspend fun upsertReport(item: ReportEntity): Long
    @Insert suspend fun insertReports(items: List<ReportEntity>)
    @Delete suspend fun deleteReport(item: ReportEntity)
    @Query("DELETE FROM reports") suspend fun deleteAllReports()

    @Query("SELECT * FROM report_files ORDER BY id") fun observeReportFiles(): Flow<List<ReportFileEntity>>
    @Query("SELECT * FROM report_files ORDER BY id") suspend fun getReportFiles(): List<ReportFileEntity>
    @Query("SELECT * FROM report_files WHERE reportId = :reportId ORDER BY id") suspend fun getFilesForReport(reportId: Long): List<ReportFileEntity>
    @Insert suspend fun insertReportFiles(items: List<ReportFileEntity>)
    @Query("DELETE FROM report_files WHERE reportId = :reportId") suspend fun deleteFilesForReport(reportId: Long)
    @Query("DELETE FROM report_files") suspend fun deleteAllReportFiles()

    // Reminders
    @Query("SELECT * FROM reminders ORDER BY enabled DESC, minuteOfDay, id") fun observeReminders(): Flow<List<ReminderEntity>>
    @Query("SELECT * FROM reminders ORDER BY minuteOfDay, id") suspend fun getReminders(): List<ReminderEntity>
    @Query("SELECT * FROM reminders WHERE id = :id") suspend fun getReminder(id: Long): ReminderEntity?
    @Upsert suspend fun upsertReminder(item: ReminderEntity): Long
    @Insert suspend fun insertReminders(items: List<ReminderEntity>)
    @Delete suspend fun deleteReminder(item: ReminderEntity)
    @Query("DELETE FROM reminders") suspend fun deleteAllReminders()

    // Period & cycle
    @Query("SELECT * FROM cycle_entries ORDER BY epochDay ASC") fun observeCycleEntries(): Flow<List<CycleEntryEntity>>
    @Query("SELECT * FROM cycle_entries ORDER BY epochDay ASC") suspend fun getCycleEntries(): List<CycleEntryEntity>
    @Query("SELECT * FROM cycle_entries WHERE epochDay = :epochDay LIMIT 1") suspend fun getCycleEntry(epochDay: Long): CycleEntryEntity?
    @Upsert suspend fun upsertCycleEntry(item: CycleEntryEntity): Long
    @Insert suspend fun insertCycleEntries(items: List<CycleEntryEntity>)
    @Delete suspend fun deleteCycleEntry(item: CycleEntryEntity)
    @Query("DELETE FROM cycle_entries WHERE epochDay = :epochDay") suspend fun deleteCycleEntryByDay(epochDay: Long)
    @Query("DELETE FROM cycle_entries") suspend fun deleteAllCycleEntries()

    // ---- Emergency card ----
    @Query("SELECT * FROM emergency_card WHERE id = 1") fun observeEmergencyCard(): Flow<EmergencyCardEntity?>
    @Query("SELECT * FROM emergency_card WHERE id = 1") suspend fun getEmergencyCard(): EmergencyCardEntity?
    @Upsert suspend fun upsertEmergencyCard(item: EmergencyCardEntity)
    @Query("DELETE FROM emergency_card") suspend fun deleteEmergencyCard()

    // ---- Profile and exercise ----
    @Query("SELECT * FROM health_profile WHERE id = 1") fun observeProfile(): Flow<HealthProfileEntity?>
    @Query("SELECT * FROM health_profile WHERE id = 1") suspend fun getProfile(): HealthProfileEntity?
    @Upsert suspend fun upsertProfile(item: HealthProfileEntity)
    @Query("DELETE FROM health_profile") suspend fun deleteProfile()
    @Query("SELECT * FROM workouts ORDER BY time") fun observeWorkouts(): Flow<List<WorkoutEntity>>
    @Query("SELECT * FROM workouts ORDER BY time") suspend fun getWorkouts(): List<WorkoutEntity>
    @Insert suspend fun insertWorkout(item: WorkoutEntity): Long
    @Insert suspend fun insertWorkouts(items: List<WorkoutEntity>)
    @Query("DELETE FROM workouts WHERE id = :id") suspend fun deleteWorkout(id: Long)
    @Query("DELETE FROM workouts") suspend fun deleteAllWorkouts()

    // ---- Sleep, steps and chart notes ----
    @Query("SELECT * FROM sleep ORDER BY start") fun observeSleep(): Flow<List<SleepEntity>>
    @Query("SELECT * FROM sleep ORDER BY start") suspend fun getSleep(): List<SleepEntity>
    @Upsert suspend fun upsertSleep(item: SleepEntity): Long
    @Insert suspend fun insertSleep(items: List<SleepEntity>)
    @Query("DELETE FROM sleep WHERE id = :id") suspend fun deleteSleep(id: Long)
    @Query("DELETE FROM sleep") suspend fun deleteAllSleep()
    @Query("SELECT * FROM daily_steps ORDER BY epochDay") fun observeDailySteps(): Flow<List<DailyStepsEntity>>
    @Query("SELECT * FROM daily_steps ORDER BY epochDay") suspend fun getDailySteps(): List<DailyStepsEntity>
    @Upsert suspend fun upsertDailySteps(items: List<DailyStepsEntity>)
    @Query("DELETE FROM daily_steps") suspend fun deleteAllDailySteps()
    @Query("SELECT * FROM chart_notes ORDER BY time") fun observeChartNotes(): Flow<List<ChartNoteEntity>>
    @Query("SELECT * FROM chart_notes ORDER BY time") suspend fun getChartNotes(): List<ChartNoteEntity>
    @Upsert suspend fun upsertChartNote(item: ChartNoteEntity): Long
    @Insert suspend fun insertChartNotes(items: List<ChartNoteEntity>)
    @Query("DELETE FROM chart_notes WHERE id = :id") suspend fun deleteChartNote(id: Long)
    @Query("DELETE FROM chart_notes") suspend fun deleteAllChartNotes()
}
