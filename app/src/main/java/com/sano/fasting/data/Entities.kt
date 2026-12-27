package com.sano.fasting.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "fasts", indices = [Index("startTime")])
data class FastEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startTime: Long,
    val endTime: Long? = null,
    val targetMinutes: Int,
    val planId: String,
    val mood: Int? = null,
    val note: String? = null,
)

val FastEntity.isActive: Boolean get() = endTime == null
fun FastEntity.durationMillis(now: Long = System.currentTimeMillis()): Long = ((endTime ?: now) - startTime).coerceAtLeast(0)
val FastEntity.targetMillis: Long get() = targetMinutes * 60_000L
fun FastEntity.reachedGoal(now: Long = System.currentTimeMillis()): Boolean = durationMillis(now) >= targetMillis

@Serializable
@Entity(tableName = "meals", indices = [Index("time")])
data class MealEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val time: Long,
    val type: String,
    val description: String,
    val calories: Int? = null,
    /** 1 = nourishing, 2 = balanced, 3 = indulgent */
    val quality: Int? = null,
    val note: String? = null,
    /** Package that wrote this entry to Health Connect; null when it was logged in Kairo. Such entries are never exported back. */
    val syncSource: String? = null,
    /** Last time the entry was saved in Kairo; used as the Health Connect record version so edits win. */
    @ColumnInfo(defaultValue = "0") val modifiedAt: Long = 0L,
    /** Permanent identity in Health Connect; null for entries from before keys existed. See RecordKind.clientRecordId. */
    val recordKey: String? = null,
)

@Serializable
@Entity(tableName = "weights", indices = [Index("time")])
data class WeightEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val time: Long,
    val kg: Double,
    val note: String? = null,
    /** Package that wrote this entry to Health Connect; null when it was logged in Kairo. Such entries are never exported back. */
    val syncSource: String? = null,
    /** Last time the entry was saved in Kairo; used as the Health Connect record version so edits win. */
    @ColumnInfo(defaultValue = "0") val modifiedAt: Long = 0L,
    /** Permanent identity in Health Connect; null for entries from before keys existed. See RecordKind.clientRecordId. */
    val recordKey: String? = null,
)

@Serializable
@Entity(tableName = "measurements", indices = [Index("time")])
data class MeasurementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val time: Long,
    val waistCm: Double? = null,
    val hipsCm: Double? = null,
    val chestCm: Double? = null,
    val armCm: Double? = null,
    val thighCm: Double? = null,
    val neckCm: Double? = null,
    val bodyFatPct: Double? = null,
    /** Package that wrote this entry to Health Connect; null when it was logged in Kairo. Such entries are never exported back. */
    val syncSource: String? = null,
    /** Last time the entry was saved in Kairo; used as the Health Connect record version so edits win. */
    @ColumnInfo(defaultValue = "0") val modifiedAt: Long = 0L,
    /** Permanent identity in Health Connect; null for entries from before keys existed. See RecordKind.clientRecordId. */
    val recordKey: String? = null,
)

@Serializable
@Entity(tableName = "water", indices = [Index("time")])
data class WaterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val time: Long,
    val ml: Int,
    /** Package that wrote this entry to Health Connect; null when it was logged in Kairo. Such entries are never exported back. */
    val syncSource: String? = null,
    /** Last time the entry was saved in Kairo; used as the Health Connect record version so edits win. */
    @ColumnInfo(defaultValue = "0") val modifiedAt: Long = 0L,
    /** Permanent identity in Health Connect; null for entries from before keys existed. See RecordKind.clientRecordId. */
    val recordKey: String? = null,
)
