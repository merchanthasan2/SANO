package com.sano.fasting.health

import com.sano.fasting.data.MealEntity
import com.sano.fasting.data.MeasurementEntity
import com.sano.fasting.data.VitalEntity
import com.sano.fasting.data.WaterEntity
import com.sano.fasting.data.WeightEntity
import com.sano.fasting.domain.HeartRateContext
import com.sano.fasting.domain.VitalType
import kotlin.math.abs

/** Kinds of record Kairo writes, with the prefix of the record ids used before entries had a permanent key. */
enum class RecordKind(val legacyPrefix: String, val vital: VitalType? = null) {
    WEIGHT("weight"),
    BODY_FAT("bf"),
    WATER("water"),
    MEAL("meal"),
    BLOOD_PRESSURE("bp", VitalType.BLOOD_PRESSURE),
    GLUCOSE("glucose", VitalType.GLUCOSE),
    HEART_RATE("hr", VitalType.HEART_RATE),
    SPO2("spo2", VitalType.SPO2),
    TEMPERATURE("temp", VitalType.TEMPERATURE);

    /**
     * Row numbers start again at 1 after a reinstall, so on their own they could name an older install's record.
     * New entries carry a random key; entries from before that keep the id they were first exported with.
     */
    fun clientRecordId(id: Long, recordKey: String?): String =
        if (recordKey != null) "kairo-$recordKey" else "sano-$legacyPrefix-$id"

    companion object {
        fun of(type: VitalType?): RecordKind? = type?.let { t -> entries.firstOrNull { it.vital == t } }
    }
}

/** One reading, reduced to what is needed to compare it across Kairo and Health Connect. */
data class CleanupItem(
    val kind: RecordKind,
    val time: Long,
    val value: Double,
    val value2: Double? = null,
    val text: String? = null,
    /** Health Connect record id, or null for an entry in Kairo. */
    val recordId: String? = null,
    val clientRecordId: String? = null,
    /** Row id, or 0 for a Health Connect record. */
    val rowId: Long = 0,
) {
    fun sameReading(o: CleanupItem): Boolean = kind == o.kind && abs(time - o.time) <= 60_000L &&
        abs(value - o.value) < tolerance && abs((value2 ?: 0.0) - (o.value2 ?: 0.0)) < tolerance &&
        (kind != RecordKind.MEAL || text.equals(o.text, ignoreCase = true))

    /** Health Connect stores whole beats and millilitres; the others survive the round trip almost exactly. */
    private val tolerance: Double get() = if (kind == RecordKind.HEART_RATE || kind == RecordKind.WATER) 0.6 else 0.1
}

class CleanupPlan(
    /** Kairo's Health Connect records that repeat another app's record. */
    val copies: List<CleanupItem> = emptyList(),
    /** Live or continuous heart rates Kairo wrote to Health Connect as resting heart rate. */
    val falseResting: List<CleanupItem> = emptyList(),
    /** Identical entries within Kairo; one of each stays. */
    val repeats: List<CleanupItem> = emptyList(),
    /** Health Connect records exported from [repeats]. */
    val repeatRecords: List<CleanupItem> = emptyList(),
) {
    val isEmpty: Boolean get() = copies.isEmpty() && falseResting.isEmpty() && repeats.isEmpty()
}

class KairoEntries(
    val weights: List<WeightEntity> = emptyList(),
    val measurements: List<MeasurementEntity> = emptyList(),
    val water: List<WaterEntity> = emptyList(),
    val meals: List<MealEntity> = emptyList(),
    val vitals: List<VitalEntity> = emptyList(),
)

/** Finds what older versions duplicated. Anything it can't explain is left alone. */
object CleanupPlanner {
    private class Row(val item: CleanupItem, val external: Boolean, val exportable: Boolean)

    fun plan(
        entries: KairoEntries,
        /** Records Kairo wrote to Health Connect. */
        own: List<CleanupItem>,
        /** Records other apps wrote to Health Connect. */
        external: List<CleanupItem>,
        /** Continuous heart rate samples from other apps: time to beats per minute. */
        heartRateSamples: Map<Long, Double>,
    ): CleanupPlan {
        val repeats = repeats(entries)
        val repeatIds = repeats.mapTo(HashSet()) { it.clientRecordId }
        val rows = rows(entries).associateBy { it.item.clientRecordId }
        val externalByMinute = external.groupBy { it.kind to Math.floorDiv(it.time, 60_000L) }

        val copies = mutableListOf<CleanupItem>()
        val falseResting = mutableListOf<CleanupItem>()
        val repeatRecords = mutableListOf<CleanupItem>()
        for (record in own) {
            // The same id can also belong to a record of an earlier install; only trust it if the reading agrees.
            val row = rows[record.clientRecordId]?.takeIf { it.item.sameReading(record) }
            val minute = Math.floorDiv(record.time, 60_000L)
            when {
                row != null && record.clientRecordId in repeatIds -> repeatRecords += record
                row != null && row.external -> copies += record
                row != null && record.kind == RecordKind.HEART_RATE && !row.exportable -> falseResting += record
                row != null -> Unit
                (minute - 1..minute + 1).any { m -> externalByMinute[record.kind to m].orEmpty().any(record::sameReading) } -> copies += record
                record.kind == RecordKind.HEART_RATE && heartRateSamples[record.time]?.let { abs(it - record.value) < 0.6 } == true ->
                    falseResting += record
            }
        }
        return CleanupPlan(copies, falseResting, repeats, repeatRecords)
    }

    private fun rows(e: KairoEntries): List<Row> = buildList {
        e.weights.forEach { add(Row(it.item(), it.syncSource != null, true)) }
        e.measurements.forEach { m -> m.item()?.let { add(Row(it, m.syncSource != null, true)) } }
        e.water.forEach { add(Row(it.item(), it.syncSource != null, true)) }
        e.meals.forEach { add(Row(it.item(), it.syncSource != null, true)) }
        e.vitals.forEach { v -> v.item()?.let { add(Row(it, v.syncSource != null, HealthExportRules.acceptsVital(v))) } }
    }

    private fun repeats(e: KairoEntries): List<CleanupItem> =
        extras(e.weights, { it.id }, { it.modifiedAt }) { it.copy(id = 0, syncSource = null, modifiedAt = 0, recordKey = null) }.map { it.item() } +
            extras(e.measurements, { it.id }, { it.modifiedAt }) { it.copy(id = 0, syncSource = null, modifiedAt = 0, recordKey = null) }.mapNotNull { it.item() } +
            extras(e.water, { it.id }, { it.modifiedAt }) { it.copy(id = 0, syncSource = null, modifiedAt = 0, recordKey = null) }.map { it.item() } +
            extras(e.meals, { it.id }, { it.modifiedAt }) { it.copy(id = 0, syncSource = null, modifiedAt = 0, recordKey = null) }.map { it.item() } +
            // Derived heart rates are kept in order by HeartRateReconciler.
            extras(e.vitals.filterNot { it.type == VitalType.HEART_RATE.key && HeartRateContext.isDerived(it.context) }, { it.id }, { it.modifiedAt }) {
                it.copy(id = 0, syncSource = null, modifiedAt = 0, recordKey = null)
            }.mapNotNull { it.item() }

    /** All but one of each set of entries equal down to the millisecond. Entries saved by hand are never extras. */
    private fun <T> extras(list: List<T>, id: (T) -> Long, modifiedAt: (T) -> Long, content: (T) -> T): List<T> =
        list.groupBy(content).values.filter { it.size > 1 }.flatMap { same ->
            same.sortedWith(compareByDescending<T> { modifiedAt(it) > 0L }.thenBy(id)).drop(1).filter { modifiedAt(it) == 0L }
        }

    private fun WeightEntity.item() =
        CleanupItem(RecordKind.WEIGHT, time, kg, rowId = id, clientRecordId = RecordKind.WEIGHT.clientRecordId(id, recordKey))

    private fun MeasurementEntity.item() = bodyFatPct?.let {
        CleanupItem(RecordKind.BODY_FAT, time, it, rowId = id, clientRecordId = RecordKind.BODY_FAT.clientRecordId(id, recordKey))
    }

    private fun WaterEntity.item() =
        CleanupItem(RecordKind.WATER, time, ml.toDouble(), rowId = id, clientRecordId = RecordKind.WATER.clientRecordId(id, recordKey))

    private fun MealEntity.item() = CleanupItem(
        RecordKind.MEAL, time, calories?.toDouble() ?: 0.0, text = description, rowId = id,
        clientRecordId = RecordKind.MEAL.clientRecordId(id, recordKey),
    )

    private fun VitalEntity.item() = RecordKind.of(VitalType.of(type))?.let {
        CleanupItem(it, time, value, value2, rowId = id, clientRecordId = it.clientRecordId(id, recordKey))
    }
}
