package com.sano.fasting.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/** A single vital-sign reading. Blood pressure uses value = systolic, value2 = diastolic, value3 = pulse. Glucose is stored in mg/dL, temperature in °C. */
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
