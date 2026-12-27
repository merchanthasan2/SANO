package com.sano.fasting.domain

import com.sano.fasting.data.BackupData
import com.sano.fasting.data.CycleEntryEntity
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CycleTrackerTest {

    @Test
    fun groupsPeriodsComputesCycleLengthAndIgnoresMidCycleSpotting() {
        val p1Start = LocalDate.of(2026, 10, 1)
        val p2Start = LocalDate.of(2026, 10, 30) // 29-day cycle
        val p3Start = LocalDate.of(2026, 11, 27) // 28-day cycle

        val entries = buildList {
            for (d in 0L..4L) add(CycleEntryEntity(epochDay = p1Start.plusDays(d).toEpochDay(), flow = FlowLevel.MEDIUM.key))
            // Mid-cycle 1-day spotting on Oct 15 should not split or count as a new cycle
            add(CycleEntryEntity(epochDay = LocalDate.of(2026, 10, 15).toEpochDay(), flow = FlowLevel.SPOTTING.key))
            for (d in 0L..4L) add(CycleEntryEntity(epochDay = p2Start.plusDays(d).toEpochDay(), flow = FlowLevel.HEAVY.key))
            for (d in 0L..3L) add(CycleEntryEntity(epochDay = p3Start.plusDays(d).toEpochDay(), flow = FlowLevel.LIGHT.key))
        }

        // Day 13 of cycle (Nov 27 + 12 days = Dec 9)
        val today = p3Start.plusDays(12)
        val summary = CycleTracker.summarize(entries, configuredCycleLength = 28, configuredPeriodLength = 5, today = today)

        assertEquals(3, summary.spans.size)
        assertEquals(29, summary.spans[0].cycleLengthAfter)
        assertEquals(28, summary.spans[1].cycleLengthAfter)
        assertEquals(29, summary.averageCycleLength) // round((29+28)/2) = 29
        assertEquals(5, summary.averagePeriodLength) // round((5+5+4)/3) = 5
        assertEquals(13, summary.currentCycleDay)
        assertEquals(p3Start.plusDays(29), summary.nextPeriodStart)
        assertEquals(17, summary.daysUntilNextPeriod)
        assertFalse(summary.isOnPeriodToday)
        assertNotNull(summary.ovulationDay)
        assertTrue(summary.fertileDays.contains(summary.ovulationDay))
        assertEquals(CyclePhase.FERTILE, summary.currentPhase)
    }

    @Test
    fun activePeriodDaySetsMenstrualPhaseAndTomorrowCountdownWhenConfigured() {
        val start = LocalDate.of(2026, 12, 16)
        val entries = listOf(
            CycleEntryEntity(epochDay = start.toEpochDay(), flow = FlowLevel.MEDIUM.key, symptoms = "cramps,fatigue"),
            CycleEntryEntity(epochDay = start.plusDays(1).toEpochDay(), flow = FlowLevel.HEAVY.key),
        )
        val summary = CycleTracker.summarize(entries, configuredCycleLength = 28, configuredPeriodLength = 5, today = start.plusDays(1))

        assertTrue(summary.isOnPeriodToday)
        assertEquals(2, summary.currentCycleDay)
        assertEquals(CyclePhase.MENSTRUAL, summary.currentPhase)
        assertEquals(start.plusDays(28), summary.nextPeriodStart)
        assertEquals(setOf(CycleSymptom.CRAMPS, CycleSymptom.FATIGUE), CycleSymptom.parse(entries.first().symptoms))
    }

    @Test
    fun backupRoundTripPreservesCycleEntriesAndHealthAreaIncludesCycleAndFasting() {
        assertFalse("fasting is only ever added by choice", HealthArea.FASTING in HealthArea.CORE)
        assertNotNull(HealthArea.of("cycle"))

        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val backup = BackupData(
            cycleEntries = listOf(
                CycleEntryEntity(id = 1, epochDay = 20_440L, flow = "medium", symptoms = "cramps", mood = "calm", note = "Day 1"),
            )
        )
        val encoded = json.encodeToString(BackupData.serializer(), backup)
        val decoded = json.decodeFromString(BackupData.serializer(), encoded)
        assertEquals(1, decoded.cycleEntries.size)
        assertEquals("cramps", decoded.cycleEntries.first().symptoms)
    }
}
