package com.sano.fasting.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/** A single vital-sign reading. Blood pressure uses value = systolic, value2 = diastolic, value3 = pulse. Glucose is stored in mg/dL, temperature in °C.
 * [context] is a GlucoseContext key for glucose and a HeartRateContext key for heart rate. */
@Serializable
@Entity(tableName = "vitals", indices = [Index("time"), Index("type")])
data class VitalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val time: Long,
    val type: String,
    val value: Double,
    val value2: Double? = null,
    val value3: Double? = null,
    val context: String? = null,
    val note: String? = null,
    /** Package that wrote this entry to Health Connect; null when it was logged in Kairo. Such entries are never exported back. */
    val syncSource: String? = null,
    /** Last time the entry was saved in Kairo; used as the Health Connect record version so edits win. */
    @ColumnInfo(defaultValue = "0") val modifiedAt: Long = 0L,
    /** Permanent identity in Health Connect; null for entries from before keys existed. See RecordKind.clientRecordId. */
    val recordKey: String? = null,
)

/** One lab marker result, optionally linked to the report it came from. */
@Serializable
@Entity(tableName = "lab_results", indices = [Index("time"), Index("marker"), Index("reportId")])
data class LabResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val time: Long,
    val marker: String,
    val name: String,
    val value: Double,
    val unit: String,
    val refLow: Double? = null,
    val refHigh: Double? = null,
    val reportId: Long? = null,
    val note: String? = null,
)

@Serializable
@Entity(tableName = "medications")
data class MedicationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val dose: String = "",
    val purpose: String = "",
    /** Comma-separated minutes of the day, e.g. "480,1200". */
    val times: String = "",
    val instructions: String = "",
    val remind: Boolean = true,
    val active: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    /** "daily", "weekly", "monthly", "yearly", or "as_needed". */
    @ColumnInfo(defaultValue = "'daily'") val frequency: String = "daily",
    /** Comma-separated ISO weekdays 1..7 (Mon..Sun) when frequency is "weekly". */
    @ColumnInfo(defaultValue = "''") val daysOfWeek: String = "",
    /** Day of month (1..31) when frequency is "monthly" or "yearly". */
    @ColumnInfo(defaultValue = "1") val dayOfMonth: Int = 1,
    /** Month of year (1..12) when frequency is "yearly". */
    @ColumnInfo(defaultValue = "1") val monthOfYear: Int = 1,
    /** Tablets (or ml, puffs…) left at home; null when not counted. */
    val stock: Double? = null,
    /** How much of the stock one dose uses. */
    @ColumnInfo(defaultValue = "1") val perDose: Double = 1.0,
    /** How much a new pack holds, remembered from the last refill. */
    val packSize: Double? = null,
)

@Serializable
@Entity(tableName = "med_logs", indices = [Index("medId"), Index("day")])
data class MedLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val medId: Long,
    /** Epoch day of the scheduled dose. */
    val day: Long,
    /** Scheduled minute of the day. */
    val slot: Int,
    val time: Long,
    val taken: Boolean = true,
)

/** A medical report or document (check-up, scan, prescription...). Files live encrypted on disk. */
@Serializable
@Entity(tableName = "reports", indices = [Index("time")])
data class ReportEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val time: Long,
    val title: String,
    val category: String,
    val provider: String? = null,
    val note: String? = null,
)

@Serializable
@Entity(tableName = "report_files", indices = [Index("reportId")])
data class ReportFileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val reportId: Long,
    val fileId: String,
    val name: String,
    val mime: String,
    val size: Long,
)

/** Flexible health reminder (lab test, vital check, check-up, habit) supporting daily/weekly/monthly/yearly schedules. */
@Serializable
@Entity(tableName = "reminders", indices = [Index("enabled")])
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    /** "test", "vital", "med", "habit", or "other". */
    val kind: String = "test",
    /** "daily", "weekly", "monthly", or "yearly". */
    val frequency: String = "daily",
    val minuteOfDay: Int = 9 * 60,
    /** Comma-separated ISO weekdays 1..7 when frequency is "weekly". */
    val daysOfWeek: String = "1",
    val dayOfMonth: Int = 1,
    val monthOfYear: Int = 1,
    val enabled: Boolean = true,
    val notes: String = "",
    val lastCompletedAt: Long? = null,
    val lastNotifiedAt: Long? = null,
)

/** Daily menstrual cycle log keyed by local epoch day. */
@Serializable
@Entity(tableName = "cycle_entries", indices = [Index(value = ["epochDay"], unique = true)])
data class CycleEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    /** "spotting", "light", "medium", "heavy", or null when logging symptoms only. */
    val flow: String? = null,
    /** Comma-separated [com.sano.fasting.domain.CycleSymptom] keys. */
    val symptoms: String = "",
    /** [com.sano.fasting.domain.CycleMood] key or null. */
    val mood: String? = null,
    /** "negative", "high", "peak", or null. */
    val ovulationTest: String? = null,
    val basalTempC: Double? = null,
    val note: String? = null,
)

/** What someone helping in an emergency should know. There is only ever one row. */
@Serializable
@Entity(tableName = "emergency_card")
data class EmergencyCardEntity(
    @PrimaryKey val id: Int = 1,
    val name: String = "",
    val bloodGroup: String = "",
    val allergies: String = "",
    val conditions: String = "",
    val notes: String = "",
    val contactName: String = "",
    val contactPhone: String = "",
    val contact2Name: String = "",
    val contact2Phone: String = "",
)

/** Answers from the setup questions. There is only ever one row; it lives in the encrypted database because it is health data. */
@Serializable
@Entity(tableName = "health_profile")
data class HealthProfileEntity(
    @PrimaryKey val id: Int = 1,
    /** "me" or "other" (someone the person cares for). */
    val forWhom: String = "me",
    val birthYear: Int? = null,
    /** "female", "male", "other" or "" when not answered. */
    val sex: String = "",
    /** Comma-separated [com.sano.fasting.domain.LifeStage] keys. */
    val lifeStages: String = "",
    /** Comma-separated keys from [com.sano.fasting.domain.ProfilePlan.conditions]. */
    val conditions: String = "",
    val workoutsPerWeek: Int? = null,
    /** 14 means twice a day. */
    val bpPerWeek: Int? = null,
    val sugarPerWeek: Int? = null,
    /** A [com.sano.fasting.domain.ReminderCadence] key, or "" for no regular visits. */
    val doctorVisits: String = "",
    val completedAt: Long = 0,
) {
    val stages: Set<String> get() = lifeStages.split(',').filter { it.isNotBlank() }.toSet()
    val conditionSet: Set<String> get() = conditions.split(',').filter { it.isNotBlank() }.toSet()
    fun age(year: Int = java.time.LocalDate.now().year): Int? = birthYear?.let { year - it }
    fun isSenior(year: Int = java.time.LocalDate.now().year): Boolean = (age(year) ?: 0) >= 60
}

/** One exercise session. */
@Serializable
@Entity(tableName = "workouts", indices = [Index("time")])
data class WorkoutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val time: Long,
    val kind: String = "Walk",
    val minutes: Int = 30,
)

/** One night (or nap). Stage minutes are filled when a watch or band recorded them. */
@Serializable
@Entity(tableName = "sleep", indices = [Index("start")])
data class SleepEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val start: Long,
    val end: Long,
    val deepMin: Int? = null,
    val remMin: Int? = null,
    val lightMin: Int? = null,
    val awakeMin: Int? = null,
    /** How rested the person felt, 1–5, or null when not answered. */
    val quality: Int? = null,
    val note: String? = null,
    /** Package of the app it came from through Health Connect, or null when logged in VitaSync. */
    val source: String? = null,
    /** Health Connect record id, so a night is never imported twice. */
    val recordKey: String? = null,
) {
    val minutes: Int get() = ((end - start) / 60_000L).toInt() - (awakeMin ?: 0)
}

/** Steps for one day, kept so they can be charted over months. */
@Serializable
@Entity(tableName = "daily_steps")
data class DailyStepsEntity(
    @PrimaryKey val epochDay: Long,
    val steps: Long,
)

/** A note pinned to a date, such as "started new medicine", shown on every chart. */
@Serializable
@Entity(tableName = "chart_notes", indices = [Index("time")])
data class ChartNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val time: Long,
    val text: String,
)
