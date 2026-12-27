package com.sano.fasting.health

import com.sano.fasting.data.VitalEntity
import com.sano.fasting.data.WaterEntity
import com.sano.fasting.domain.HeartRateContext
import com.sano.fasting.domain.VitalType
import com.sano.fasting.health.HeartRateSyncAggregator.HrSample
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class HealthSyncRulesTest {
    private val zone = ZoneOffset.UTC
    private val day = LocalDate.of(2026, 12, 20)
    private val watch = "com.sec.android.app.shealth"

    private fun at(hour: Int, d: LocalDate = day) = d.atTime(hour, 0).toInstant(zone).toEpochMilli()
    private fun hr(time: Long, bpm: Double, id: Long = 0, context: String? = null, note: String? = null, source: String? = watch) =
        VitalEntity(id = id, time = time, type = VitalType.HEART_RATE.key, value = bpm, context = context, note = note, syncSource = source)

    /** Applies syncs to an in-memory store the way HealthConnectSync applies them to the database. */
    private inner class Store(var rows: List<VitalEntity> = emptyList()) {
        var known = emptyMap<LocalDate, String>()
        private var nextId = 100L

        fun sync(samples: List<HrSample>, hour: Int, restingTimes: Set<Long> = emptySet()): HeartRateReconciler.Plan {
            val restingDays = if (restingTimes.isEmpty()) emptySet() else setOf(day)
            val changed = HeartRateReconciler.fingerprints(samples, restingDays, zone).filter { known[it.key] != it.value }
            val plan = HeartRateReconciler.plan(rows, samples, changed.keys, restingDays, restingTimes, zone, at(hour))
            rows = rows.filter { it.id !in plan.obsoleteIds } + plan.insert.map { it.copy(id = nextId++) }
            known = known + changed
            return plan
        }

        fun minimums() = rows.filter { it.context == HeartRateContext.RESTING_MIN.key }.map { it.value }
    }

    private val samples = listOf(3 to 54.0, 7 to 68.0, 8 to 75.0, 11 to 82.0, 12 to 79.0, 15 to 95.0, 16 to 88.0, 18 to 142.0, 21 to 80.0)
        .map { (h, bpm) -> HrSample(at(h), bpm, watch) }

    private fun until(hour: Int) = samples.filter { it.timeMillis <= at(hour) }

    @Test
    fun severalSyncsInADayKeepOneRestingMinimum() {
        val store = Store()
        for (hour in listOf(9, 13, 17, 22)) store.sync(until(hour), hour)
        assertEquals(listOf(54.0), store.minimums())
        assertEquals(1, store.rows.count { it.context == HeartRateContext.LATEST.key })
        assertTrue(store.rows.all { it.syncSource == watch })
    }

    @Test
    fun aLowerSampleArrivingLateReplacesTheMinimum() {
        val store = Store()
        store.sync(until(13).drop(1), 13)
        assertEquals(listOf(68.0), store.minimums())
        store.sync(until(13), 14)
        assertEquals(listOf(54.0), store.minimums())
    }

    @Test
    fun unchangedSamplesDoNothingSoDeletedReadingsStayDeleted() {
        val store = Store()
        store.sync(samples, 22)
        store.rows = emptyList()
        val plan = store.sync(samples.reversed(), 22)
        assertTrue(plan.insert.isEmpty() && plan.obsoleteIds.isEmpty())
    }

    @Test
    fun aRealRestingReadingReplacesTheDerivedMinimum() {
        val store = Store()
        store.sync(samples, 22)
        store.rows += hr(at(6), 52.0, id = 1, context = HeartRateContext.RESTING.key)
        store.sync(samples, 22, restingTimes = setOf(at(6)))
        assertTrue(store.minimums().isEmpty())
        assertTrue(store.rows.any { it.id == 1L })
    }

    @Test
    fun falseMinimumsFromOlderVersionsAreReplacedButOwnReadingsAreNot() {
        val own = hr(at(12), 71.0, id = 5, source = null)
        val realResting = hr(at(10), 60.0, id = 6, note = "Synced · Samsung Health")
        val store = Store(
            listOf(
                hr(at(12), 79.0, id = 1, context = HeartRateContext.RESTING_MIN.key),
                hr(at(16), 88.0, id = 2, context = HeartRateContext.RESTING_MIN.key),
                hr(at(21), 80.0, id = 3, note = "Synced · Samsung Health"),
                own, realResting,
            )
        )
        val plan = store.sync(samples, 22)
        assertEquals(setOf(1L, 2L, 3L), plan.obsoleteIds.toSet())
        assertEquals(listOf(54.0), store.minimums())
        assertTrue(own in store.rows && realResting in store.rows)
    }

    @Test
    fun onlyEntriesLoggedInKairoAreExported() {
        assertTrue(HealthExportRules.isOwnEntry(4, null))
        assertFalse(HealthExportRules.isOwnEntry(4, watch))
        assertFalse(HealthExportRules.isOwnEntry(0, null))
    }

    @Test
    fun olderSyncedEntriesAreRecognisedOnceEach() {
        val t = at(8)
        val old = UnlabelledEntries(
            listOf(WaterEntity(1, t, 250), WaterEntity(2, t + 30_000, 250), WaterEntity(3, t + 200_000, 250)),
        ) { it.time }
        assertNull(old.claim(t) { it.ml == 300 })
        val claimed = listOfNotNull(old.claim(t) { it.ml == 250 }, old.claim(t) { it.ml == 250 }, old.claim(t) { it.ml == 250 })
        assertEquals(setOf(1L, 2L), claimed.map { it.id }.toSet())
    }

    @Test
    fun nonRestingHeartRateIsNeverExportedAsResting() {
        fun ok(c: HeartRateContext?) = HealthExportRules.acceptsVital(hr(at(9), 150.0, context = c?.key))
        assertFalse(ok(HeartRateContext.LIVE))
        assertFalse(ok(HeartRateContext.LATEST))
        assertTrue(ok(HeartRateContext.RESTING))
        assertTrue(ok(null))
        assertEquals(HeartRateContext.LIVE, HeartRateContext.afterEdit("live"))
        assertEquals(HeartRateContext.RESTING, HeartRateContext.afterEdit("resting_min"))
    }

    @Test
    fun bloodPressureOutsideHealthConnectLimitsIsHeldBack() {
        fun bp(s: Double, d: Double?) = VitalEntity(id = 1, time = 0, type = VitalType.BLOOD_PRESSURE.key, value = s, value2 = d)
        assertTrue(HealthExportRules.acceptsVital(bp(200.0, 120.0)))
        assertFalse(HealthExportRules.acceptsVital(bp(205.0, 120.0)))
        assertFalse(HealthExportRules.acceptsVital(bp(195.0, 181.0)))
        assertFalse(HealthExportRules.acceptsVital(bp(120.0, null)))
        assertTrue("limits" in HealthSyncReport(exportRejected = 1).summaryText())
    }

    @Test
    fun editsAlwaysRaiseTheRecordVersion() {
        val untouched = HealthExportRules.recordVersion(0)
        assertTrue(untouched > 1) // what older versions wrote
        assertTrue(HealthExportRules.recordVersion(at(9)) > untouched)
        assertTrue(HealthExportRules.recordVersion(at(10)) > HealthExportRules.recordVersion(at(9)))
    }

    @Test
    fun syncsRunOneAtATime() = runBlocking {
        var stored = 0
        List(8) {
            async(Dispatchers.Default) {
                HealthConnectSync.exclusively { if (stored == 0) { delay(5); stored++ } }
            }
        }.awaitAll()
        assertEquals(1, stored)
    }

    @Test
    fun olderBackupsGetTheSameLabelsAsTheMigration() {
        fun label(note: String) = hr(0, 60.0, note = note, source = null).withLegacySyncLabels().let { it.syncSource to it.context }
        assertEquals(LEGACY_SYNC_SOURCE to null, label("Synced · WHOOP"))
        assertEquals(LEGACY_SYNC_SOURCE to "resting_min", label("Resting min (3) · WHOOP"))
        assertEquals(LEGACY_SYNC_SOURCE to "latest", label("Latest · WHOOP"))
        assertEquals(null to "live", label("BLE · Polar H10"))
        assertEquals(null to null, label("felt fine"))
    }

    @Test
    fun lostBluetoothSignalClearsTheLiveValueButKeepsSessionStats() {
        fun packet(bpm: Int) = BleHeartRatePacket(bpm, true, emptyList(), null)
        val s = BleMonitorState().withReading(packet(70), 70, null, 1_000).withReading(packet(80), 150, null, 2_000)
        assertEquals(80, s.liveBpm); assertEquals(75, s.avgBpm); assertEquals(70, s.minBpm)
        val lost = s.withoutSignal(contact = false)
        assertNull(lost.liveBpm)
        assertEquals(false, lost.sensorContact)
        assertEquals(75, lost.avgBpm)
        assertEquals(2_000L, lost.lastSampleAt) // a saved average is dated when it was measured
        assertNotEquals(false, lost.withReading(packet(72), 222, null, 3_000).sensorContact)
    }
}
