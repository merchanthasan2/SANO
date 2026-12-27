package com.sano.fasting.health

import com.sano.fasting.data.VitalEntity
import com.sano.fasting.data.WeightEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthCleanupTest {
    private val t = 1_700_000_000_000L
    private fun hc(kind: RecordKind, value: Double, client: String? = null, time: Long = t, id: String = "$client@$time") =
        CleanupItem(kind, time, value, recordId = id, clientRecordId = client)
    private fun plan(e: KairoEntries = KairoEntries(), own: List<CleanupItem> = emptyList(), ext: List<CleanupItem> = emptyList(), hr: Map<Long, Double> = emptyMap()) =
        CleanupPlanner.plan(e, own, ext, hr)

    @Test
    fun reEchoedRecordIsACopyButTheOriginalIsNeverListed() {
        val other = hc(RecordKind.WEIGHT, 80.0, id = "scale")
        val p = plan(KairoEntries(weights = listOf(WeightEntity(id = 1, time = t, kg = 80.0, syncSource = "a.b"))), listOf(hc(RecordKind.WEIGHT, 80.0, "sano-weight-1")), listOf(other))
        assertEquals(listOf("sano-weight-1"), p.copies.map { it.clientRecordId })
        assertTrue(p.repeats.isEmpty())
    }

    @Test
    fun ownEntriesAndUnexplainedRecordsAreLeftAlone() {
        val e = KairoEntries(weights = listOf(WeightEntity(id = 1, time = t, kg = 80.0)))
        assertTrue(plan(e, listOf(hc(RecordKind.WEIGHT, 80.0, "sano-weight-1"), hc(RecordKind.WEIGHT, 70.0, "sano-weight-9", t + 9_000_000))).isEmpty)
    }

    @Test
    fun recordOfAnEarlierInstallWithTheSameNumberIsNotMistakenForTheEntry() {
        val e = KairoEntries(weights = listOf(WeightEntity(id = 1, time = t, kg = 80.0, syncSource = "a.b")))
        assertTrue(plan(e, listOf(hc(RecordKind.WEIGHT, 65.0, "sano-weight-1", t - 99_000_000))).isEmpty)
    }

    @Test
    fun ordinaryHeartRateSavedAsRestingIsFound() {
        val own = listOf(hc(RecordKind.HEART_RATE, 121.0, "sano-hr-5"), hc(RecordKind.HEART_RATE, 58.0, "sano-hr-6", t + 600_000))
        assertEquals(listOf("sano-hr-5"), plan(own = own, hr = mapOf(t to 121.0, t + 600_000 to 90.0)).falseResting.map { it.clientRecordId })
    }

    @Test
    fun repeatedEntriesKeepOneAndNeverAHandEditedOne() {
        val w = WeightEntity(time = t, kg = 80.0)
        val p = plan(KairoEntries(weights = listOf(w.copy(id = 1), w.copy(id = 2), w.copy(id = 3, modifiedAt = 7), w.copy(id = 4, kg = 80.1))),
            listOf(hc(RecordKind.WEIGHT, 80.0, "sano-weight-2")))
        assertEquals(setOf(1L, 2L), p.repeats.map { it.rowId }.toSet())
        assertEquals(listOf("sano-weight-2"), p.repeatRecords.map { it.clientRecordId })
        assertTrue(plan(KairoEntries(weights = listOf(w.copy(id = 1, modifiedAt = 5), w.copy(id = 2, modifiedAt = 6)))).isEmpty)
    }

    @Test
    fun differentBloodPressuresAreNotTheSame() {
        val v = VitalEntity(id = 1, time = t, type = "bp", value = 120.0, value2 = 80.0)
        assertTrue(plan(KairoEntries(vitals = listOf(v, v.copy(id = 2, value2 = 82.0)))).isEmpty)
    }

    @Test
    fun keyedEntriesNeverReuseAnOldId() {
        assertEquals("sano-weight-1", RecordKind.WEIGHT.clientRecordId(1, null))
        assertEquals("kairo-k", RecordKind.WEIGHT.clientRecordId(1, "k"))
    }
}
