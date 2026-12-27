package com.sano.fasting.health

import com.sano.fasting.data.VitalEntity
import com.sano.fasting.domain.HeartRateContext
import com.sano.fasting.domain.VitalType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

/** What Kairo may write to Health Connect, and with which record version. */
object HealthExportRules {
    /** Records written before edits were tracked used version 1, so untouched entries start above it. */
    private const val BASE_VERSION = 2L

    /** Health Connect keeps the record with the highest version, so a later edit always has to raise it. */
    fun recordVersion(modifiedAt: Long): Long = maxOf(BASE_VERSION, modifiedAt)

    /** Entries that came from another app are already in Health Connect; writing them again would duplicate them. */
    fun isOwnEntry(id: Long, syncSource: String?): Boolean = id > 0L && syncSource == null

    /** Health Connect rejects readings outside these limits. They stay in Kairo unchanged rather than being altered to fit. */
    fun acceptsBloodPressure(systolic: Double, diastolic: Double): Boolean =
        systolic in 20.0..200.0 && diastolic in 10.0..180.0

    /** Health Connect only offers Kairo a *resting* heart rate record, so live and latest readings are not exported. */
    fun acceptsVital(v: VitalEntity): Boolean = when (VitalType.of(v.type)) {
        VitalType.BLOOD_PRESSURE -> v.value2 != null && acceptsBloodPressure(v.value, v.value2)
        VitalType.HEART_RATE -> HeartRateContext.isResting(v.context)
        else -> true
    }
}

/**
 * Entries synced by older versions carry no source. This finds the one matching an external record so it can be
 * labelled; each entry is handed out at most once.
 */
class UnlabelledEntries<T>(items: List<T>, private val time: (T) -> Long) {
    private val buckets = HashMap<Long, MutableList<T>>()

    init {
        items.forEach { buckets.getOrPut(Math.floorDiv(time(it), WINDOW_MS)) { mutableListOf() } += it }
    }

    fun claim(at: Long, matches: (T) -> Boolean): T? {
        val center = Math.floorDiv(at, WINDOW_MS)
        for (key in center - 1..center + 1) {
            val bucket = buckets[key] ?: continue
            val i = bucket.indexOfFirst { abs(time(it) - at) <= WINDOW_MS && matches(it) }
            if (i >= 0) return bucket.removeAt(i)
        }
        return null
    }

    private companion object {
        const val WINDOW_MS = 60_000L
    }
}

/**
 * Keeps the readings Kairo derives from continuous heart rate (one resting minimum per day, plus the latest value)
 * in line with all of that day's samples, however many syncs the samples arrived in.
 */
object HeartRateReconciler {
    class Plan(val insert: List<VitalEntity>, val obsoleteIds: List<Long>)

    private fun day(time: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(time).atZone(zone).toLocalDate()

    /** One value per day that changes whenever that day's samples, or whether it has a real resting reading, change. */
    fun fingerprints(
        samples: List<HeartRateSyncAggregator.HrSample>,
        restingDays: Set<LocalDate>,
        zone: ZoneId,
    ): Map<LocalDate, String> = samples.groupBy { day(it.timeMillis, zone) }.mapValues { (day, list) ->
        // Order-independent, because Health Connect does not promise a stable order between apps.
        val sum = list.fold(0L) { acc, s -> acc + (s.timeMillis * 31 + s.bpm.toLong()) * -7046029254386353131L }
        "${list.size}:$sum:${day in restingDays}"
    }

    fun plan(
        existing: List<VitalEntity>,
        samples: List<HeartRateSyncAggregator.HrSample>,
        changedDays: Set<LocalDate>,
        restingDays: Set<LocalDate>,
        restingTimes: Set<Long>,
        zone: ZoneId,
        nowMillis: Long,
    ): Plan {
        if (changedDays.isEmpty()) return Plan(emptyList(), emptyList())
        val daySamples = samples.filter { day(it.timeMillis, zone) in changedDays }
        val sampleTimes = daySamples.mapTo(HashSet()) { it.timeMillis }

        val (derived, others) = existing
            .filter { it.type == VitalType.HEART_RATE.key }
            .partition { v ->
                v.id > 0L && v.syncSource != null && day(v.time, zone) in changedDays &&
                    (HeartRateContext.isDerived(v.context) || isUnlabelledMinimum(v, restingTimes, sampleTimes))
            }

        val obsolete = derived.toMutableList()
        val insert = mutableListOf<VitalEntity>()
        HeartRateSyncAggregator.aggregateDailyContinuousHr(daySamples, restingDays, zone, nowMillis).forEach { wanted ->
            val same = obsolete.firstOrNull {
                it.time == wanted.time && it.value == wanted.value && it.context == wanted.context
            }
            when {
                same != null -> obsolete.remove(same)
                HealthDedupe.hasVital(others, VitalType.HEART_RATE, wanted.time, wanted.value, null) -> Unit
                else -> insert += wanted
            }
        }
        return Plan(insert, obsolete.map { it.id })
    }

    /** Older versions stored a lone sample as if it were a real resting reading, with nothing but "Synced" in the note. */
    private fun isUnlabelledMinimum(v: VitalEntity, restingTimes: Set<Long>, sampleTimes: Set<Long>): Boolean =
        v.context == null && v.note?.startsWith("Synced · ") == true && v.time !in restingTimes && v.time in sampleTimes
}

/** Adds the sync labels that database version 5 introduced to vitals from an older backup. Mirrors MIGRATION_4_5. */
fun VitalEntity.withLegacySyncLabels(): VitalEntity {
    val n = note ?: return this
    if (syncSource != null) return this
    val heartRate = type == VitalType.HEART_RATE.key
    return when {
        n.startsWith("Synced · ") -> copy(syncSource = LEGACY_SYNC_SOURCE)
        heartRate && n.startsWith("Resting min (") -> copy(syncSource = LEGACY_SYNC_SOURCE, context = HeartRateContext.RESTING_MIN.key)
        heartRate && n.startsWith("Latest · ") -> copy(syncSource = LEGACY_SYNC_SOURCE, context = HeartRateContext.LATEST.key)
        heartRate && context == null && n.startsWith("BLE · ") -> copy(context = HeartRateContext.LIVE.key)
        else -> this
    }
}

const val LEGACY_SYNC_SOURCE = "health_connect"
