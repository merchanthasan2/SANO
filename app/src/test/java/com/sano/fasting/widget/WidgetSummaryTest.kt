package com.sano.fasting.widget

import com.sano.fasting.data.FastEntity
import com.sano.fasting.data.MedLogEntity
import com.sano.fasting.data.MedicationEntity
import com.sano.fasting.data.UnitSystem
import com.sano.fasting.data.UserSettings
import com.sano.fasting.domain.FastingStages
import com.sano.fasting.domain.Format
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WidgetSummaryTest {

    private val today: LocalDate = LocalDate.of(2026, 12, 17)
    private val nowMillis: Long = 1_797_500_000_000L

    @Test
    fun activeFastWithOverdueAndTakenMedsAndMetricWater() {
        val active = FastEntity(
            id = 1L,
            startTime = nowMillis - 8 * 3_600_000L,
            targetMinutes = 16 * 60,
            planId = "16_8",
        )
        val meds = listOf(
            MedicationEntity(id = 1L, name = "Levothyroxine", times = "420", frequency = "daily"),
            MedicationEntity(id = 2L, name = "Vitamin D", times = "540", frequency = "daily"),
            MedicationEntity(id = 3L, name = "Magnesium", times = "1200", frequency = "daily"),
        )
        val logs = listOf(
            MedLogEntity(id = 1L, medId = 1L, day = today.toEpochDay(), slot = 420, time = nowMillis - 60_000L, taken = true),
        )

        val summary = buildWidgetSummary(
            active = active,
            last = null,
            settings = UserSettings(unitSystem = UnitSystem.METRIC),
            meds = meds,
            medLogsToday = logs,
            waterMl = 750,
            nowMillis = nowMillis,
            today = today,
            nowMinuteOfDay = 600,
        )

        assertTrue(summary.fasting)
        assertEquals(0.5f, summary.progress, 0.001f)
        assertEquals("8h", summary.headline)
        assertEquals("Fasting · 16:8", summary.title)
        assertEquals("8h to go", summary.subtitle)
        assertEquals("End fast", summary.button)
        assertEquals("1/3 · 1 due", summary.medsLabel)
        assertEquals("Water 750 ml", summary.waterLabel)
    }

    @Test
    fun eatingWindowWithAllMedsDone() {
        val lastEnd = nowMillis - 2 * 3_600_000L
        val last = FastEntity(
            id = 2L,
            startTime = lastEnd - 16 * 3_600_000L,
            endTime = lastEnd,
            targetMinutes = 16 * 60,
            planId = "16_8",
        )
        val settings = UserSettings(planId = "16_8", unitSystem = UnitSystem.METRIC)
        val eatEnd = lastEnd + settings.plan.eatHours * 3_600_000L
        val meds = listOf(
            MedicationEntity(id = 1L, name = "Metformin", times = "480,1200", frequency = "daily"),
        )
        val logs = listOf(
            MedLogEntity(id = 1L, medId = 1L, day = today.toEpochDay(), slot = 480, time = nowMillis - 120_000L, taken = true),
            MedLogEntity(id = 2L, medId = 1L, day = today.toEpochDay(), slot = 1200, time = nowMillis - 60_000L, taken = true),
        )

        val summary = buildWidgetSummary(
            active = null,
            last = last,
            settings = settings,
            meds = meds,
            medLogsToday = logs,
            waterMl = 1500,
            nowMillis = nowMillis,
            today = today,
            nowMinuteOfDay = 1260,
        )

        assertFalse(summary.fasting)
        assertEquals(0.25f, summary.progress, 0.001f)
        assertEquals("6h", summary.headline)
        assertEquals("Eating window", summary.title)
        assertEquals("Fast at ${Format.time(eatEnd)}", summary.subtitle)
        assertEquals("Start fast", summary.button)
        assertEquals("Medicines 2/2 done", summary.medsLabel)
        assertEquals("Water ${Format.water(1500, UnitSystem.METRIC)}", summary.waterLabel)
    }

    @Test
    fun readyStateWithZeroMedsAndImperialWater() {
        val settings = UserSettings(planId = "18_6", unitSystem = UnitSystem.IMPERIAL)

        val summary = buildWidgetSummary(
            active = null,
            last = null,
            settings = settings,
            meds = emptyList(),
            medLogsToday = emptyList(),
            waterMl = 710,
            nowMillis = nowMillis,
            today = today,
            nowMinuteOfDay = 540,
        )

        assertFalse(summary.fasting)
        assertEquals(0f, summary.progress, 0.001f)
        assertEquals("18:6", summary.headline)
        assertEquals("Ready to fast", summary.title)
        assertEquals("Focused plan", summary.subtitle)
        assertEquals("Start fast", summary.button)
        assertEquals("No meds due", summary.medsLabel)
        assertEquals("Water 24 fl oz", summary.waterLabel)
    }

    @Test
    fun activeFastGoalReachedWithUpcomingPendingMed() {
        val elapsed = 18 * 3_600_000L
        val active = FastEntity(
            id = 3L,
            startTime = nowMillis - elapsed,
            targetMinutes = 16 * 60,
            planId = "16_8",
        )
        val meds = listOf(
            MedicationEntity(id = 1L, name = "Omega-3", times = "480,1200", frequency = "daily"),
        )
        val logs = listOf(
            MedLogEntity(id = 1L, medId = 1L, day = today.toEpochDay(), slot = 480, time = nowMillis - 60_000L, taken = true),
        )

        val summary = buildWidgetSummary(
            active = active,
            last = null,
            settings = UserSettings(unitSystem = UnitSystem.METRIC),
            meds = meds,
            medLogsToday = logs,
            waterMl = 0,
            nowMillis = nowMillis,
            today = today,
            nowMinuteOfDay = 600,
        )

        assertTrue(summary.fasting)
        assertEquals(1f, summary.progress, 0.001f)
        assertEquals("18h", summary.headline)
        assertEquals("Goal reached", summary.title)
        assertEquals(FastingStages.current(elapsed).title, summary.subtitle)
        assertEquals("End fast", summary.button)
        assertEquals("Medicines 1/2", summary.medsLabel)
        assertEquals("Water 0 ml", summary.waterLabel)
    }
}
