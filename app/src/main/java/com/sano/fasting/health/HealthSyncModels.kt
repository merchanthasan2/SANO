package com.sano.fasting.health

import com.sano.fasting.data.MealEntity
import com.sano.fasting.data.MeasurementEntity
import com.sano.fasting.data.VitalEntity
import com.sano.fasting.data.WaterEntity
import com.sano.fasting.data.WeightEntity
import com.sano.fasting.domain.VitalType
import kotlin.math.abs

/** Health data categories that can sync with Health Connect (and Samsung Health). */
enum class HealthSyncCategory(val key: String, val title: String, val subtitle: String) {
    WEIGHT("weight", "Weight & body fat", "Weight, body fat % and height"),
    WATER("water", "Water", "Each drink you log"),
    MEALS("meals", "Meals", "Meal times, names and calories"),
    BLOOD_PRESSURE("bp", "Blood pressure", "Systolic and diastolic readings"),
    GLUCOSE("glucose", "Blood sugar", "Readings and meal timing"),
    HEART_RATE("heart_rate", "Heart rate", "From your watch or band, and resting rate"),
    VITALS("vitals", "Oxygen and temperature", "Blood oxygen and body temperature"),
    SLEEP("sleep", "Sleep", "Nights and sleep stages from your watch or band (read only)"),
    STEPS("steps", "Steps", "Daily step totals, kept for your trends (read only)");

    companion object {
        val DEFAULT_KEYS: List<String> = entries.map { it.key }
        fun of(key: String?): HealthSyncCategory? = entries.firstOrNull { it.key == key }
        fun fromKeys(keys: List<String>?): Set<HealthSyncCategory> =
            (keys ?: DEFAULT_KEYS).mapNotNullTo(linkedSetOf()) { of(it) }
    }
}

/** Result summary of a Health Connect sync or Samsung Health import. */
data class HealthSyncReport(
    val weightsImported: Int = 0,
    val bodyFatImported: Int = 0,
    val waterImported: Int = 0,
    val mealsImported: Int = 0,
    val vitalsImported: Int = 0,
    val sleepImported: Int = 0,
    val exportedCount: Int = 0,
    val skippedDuplicates: Int = 0,
    val updatedHeightCm: Double? = null,
    /** Own readings Health Connect does not accept, such as a systolic pressure above 200. */
    val exportRejected: Int = 0,
) {
    val totalImported: Int get() = weightsImported + bodyFatImported + waterImported + mealsImported + vitalsImported + sleepImported

    fun summaryText(): String {
        val parts = buildList {
            if (weightsImported > 0) add("$weightsImported weigh-in${s(weightsImported)}")
            if (bodyFatImported > 0) add("$bodyFatImported body fat")
            if (waterImported > 0) add("$waterImported water log${s(waterImported)}")
            if (mealsImported > 0) add("$mealsImported meal${s(mealsImported)}")
            if (vitalsImported > 0) add("$vitalsImported vital${s(vitalsImported)}")
            if (sleepImported > 0) add("$sleepImported night${s(sleepImported)} of sleep")
            if (updatedHeightCm != null) add("height")
        }
        val importedStr = if (parts.isEmpty()) "No new entries" else "Imported ${parts.joinToString(", ")}"
        val exportedStr = if (exportedCount > 0) " · pushed $exportedCount" else ""
        val skippedStr = if (skippedDuplicates > 0) " ($skippedDuplicates duplicate${s(skippedDuplicates)} skipped)" else ""
        val rejectedStr = if (exportRejected > 0) " · $exportRejected reading${s(exportRejected)} outside Health Connect's limits kept only in VitaSync" else ""
        return "$importedStr$exportedStr$skippedStr$rejectedStr"
    }

    private fun s(n: Int) = if (n == 1) "" else "s"
}

/** Content-based deduplication so syncing both Health Connect and Samsung Health exports never creates duplicates. */
object HealthDedupe {
    private const val TIME_WINDOW_MS = 60_000L

    fun hasWeight(existing: List<WeightEntity>, time: Long, kg: Double): Boolean =
        existing.any { abs(it.time - time) <= TIME_WINDOW_MS && abs(it.kg - kg) < 0.05 }

    fun hasBodyFat(existing: List<MeasurementEntity>, time: Long, pct: Double): Boolean =
        existing.any { it.bodyFatPct != null && abs(it.time - time) <= TIME_WINDOW_MS && abs(it.bodyFatPct - pct) < 0.1 }

    fun hasWater(existing: List<WaterEntity>, time: Long, ml: Int): Boolean =
        existing.any { abs(it.time - time) <= TIME_WINDOW_MS && it.ml == ml }

    fun hasMeal(existing: List<MealEntity>, time: Long, type: String, description: String, calories: Int?): Boolean =
        existing.any {
            abs(it.time - time) <= TIME_WINDOW_MS &&
                it.type == type &&
                it.description.equals(description, ignoreCase = true) &&
                it.calories == calories
        }

    fun hasVital(existing: List<VitalEntity>, type: VitalType, time: Long, value: Double, value2: Double?): Boolean =
        existing.any {
            it.type == type.key &&
                abs(it.time - time) <= TIME_WINDOW_MS &&
                abs(it.value - value) < 0.05 &&
                ((it.value2 == null && value2 == null) || (it.value2 != null && value2 != null && abs(it.value2 - value2) < 0.05))
        }
}
