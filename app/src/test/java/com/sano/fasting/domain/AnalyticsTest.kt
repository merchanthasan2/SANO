package com.sano.fasting.domain

import com.sano.fasting.data.CycleEntryEntity
import com.sano.fasting.data.DailyStepsEntity
import com.sano.fasting.data.LabResultEntity
import com.sano.fasting.data.MedLogEntity
import com.sano.fasting.data.MedicationEntity
import com.sano.fasting.data.SleepEntity
import com.sano.fasting.data.VitalEntity
import com.sano.fasting.data.WeightEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AnalyticsTest {
    private val today = LocalDate.of(2026, 3, 18)
    private val u = Units()
    private fun at(date: LocalDate, hour: Int, minute: Int = 0) = Format.startOfDay(date) + hour * 3_600_000L + minute * 60_000L
    private fun bp(date: LocalDate, sys: Double, dia: Double, hour: Int = 8) = VitalEntity(time = at(date, hour), type = "bp", value = sys, value2 = dia)
    private fun sugar(date: LocalDate, v: Double, ctx: String = "fasting", hour: Int = 7) = VitalEntity(time = at(date, hour), type = "glucose", value = v, context = ctx)
    private fun night(wake: LocalDate, minutes: Int, bedHour: Int = 23) =
        SleepEntity(start = at(wake.minusDays(1), bedHour), end = at(wake.minusDays(1), bedHour) + minutes * 60_000L)

    @Test
    fun highlightsCompareThisWeekWithLast() {
        val vitals = (0..6).map { bp(today.minusDays(it.toLong()), 126.0, 80.0) } + (7..13).map { bp(today.minusDays(it.toLong()), 134.0, 84.0) }
        val h = Analytics.highlights(HealthData(vitals = vitals), listOf(Metric.BLOOD_PRESSURE), u, usual = false, today = today)
        assertEquals("Blood pressure averaged 126/80 this week, 8 lower than last week.", h.single().text)
        assertEquals(Tone.GOOD, h.single().tone)
    }

    @Test
    fun smallChangesAreCalledSteady() {
        val vitals = (0..13).map { bp(today.minusDays(it.toLong()), if (it < 7) 121.0 else 120.0, 78.0) }
        val h = Analytics.highlights(HealthData(vitals = vitals), listOf(Metric.BLOOD_PRESSURE), u, usual = false, today = today).single()
        assertTrue(h.text, h.text.endsWith("about the same as last week."))
    }

    @Test
    fun latestReadingOutsideTheUsualRangeLeadsTheHighlights() {
        val calm = (1..20).map { VitalEntity(time = at(today.minusDays(it.toLong()), 7), type = "heart_rate", value = 62.0 + it % 5, context = "resting") }
        val spike = VitalEntity(time = at(today, 7), type = "heart_rate", value = 88.0, context = "resting")
        val h = Analytics.highlights(HealthData(vitals = calm + spike), listOf(Metric.HEART_RATE), u, usual = true, today = today)
        assertTrue(h.first().text, h.first().text.startsWith("Your latest resting heart rate, 88 bpm, was higher than your usual"))
        assertEquals(Tone.WATCH, h.first().tone)
    }

    @Test
    fun usualRangeNeedsSevenReadings() {
        val ps = (1..6).map { Point(at(today.minusDays(it.toLong()), 8), 70.0) }
        assertNull(Analytics.usualRange(Metric.HEART_RATE, ps))
        val more = ps + (7..12).map { Point(at(today.minusDays(it.toLong()), 8), 72.0) }
        val r = Analytics.usualRange(Metric.HEART_RATE, more)!!
        assertTrue(r.high - r.low >= 6.0)
        assertEquals(Versus.ABOVE, Analytics.versus(r, 90.0))
        assertEquals(Versus.WITHIN, Analytics.versus(r, 71.0))
    }

    @Test
    fun timeInRangeUsesTheTargetForWhenSugarWasMeasured() {
        val vitals = listOf(sugar(today, 120.0), sugar(today, 140.0), sugar(today, 170.0, "after_meal"), sugar(today, 60.0, "random"), sugar(today.minusDays(30), 300.0))
        val r = Analytics.glucoseInRange(vitals, 14, today)
        assertEquals(InRange(1, 2, 1), r)
        assertEquals(50, r.pct)
        val b = Analytics.bpAtTarget(listOf(bp(today, 118.0, 76.0), bp(today, 132.0, 78.0), bp(today, 85.0, 55.0), bp(today, 125.0, 79.0)), 7, today)
        assertEquals(InRange(1, 2, 1), b)
    }

    @Test
    fun medicineEffectComparesTakenAndMissedDays() {
        val created = at(today.minusDays(60), 6)
        val med = MedicationEntity(id = 1, name = "Amlodipine", purpose = "Blood pressure", times = "480", createdAt = created)
        val logs = mutableListOf<MedLogEntity>(); val vitals = mutableListOf<VitalEntity>()
        for (i in 1..30) {
            val date = today.minusDays(i.toLong())
            val took = i % 3 != 0
            if (took) logs += MedLogEntity(medId = 1, day = date.toEpochDay(), slot = 480, time = at(date, 8))
            vitals += bp(date, if (took) 126.0 else 136.0, 82.0, 20)
        }
        val e = Analytics.medEffects(HealthData(vitals = vitals, meds = listOf(med), medLogs = logs), u, today).single()
        assertEquals(Metric.BLOOD_PRESSURE, e.metric)
        assertEquals(10.0, e.missedAvg - e.takenAvg, 0.01)
        assertTrue(e.text, e.text.startsWith("On days you took every dose of Amlodipine, your blood pressure was 10 lower"))
    }

    @Test
    fun noEffectWithoutEnoughMissedDays() {
        val med = MedicationEntity(id = 1, name = "Metformin", purpose = "Diabetes", times = "480", createdAt = at(today.minusDays(40), 6))
        val logs = (1..30).map { MedLogEntity(medId = 1, day = today.minusDays(it.toLong()).toEpochDay(), slot = 480, time = 0) }
        val vitals = (1..30).map { sugar(today.minusDays(it.toLong()), 110.0) }
        assertTrue(Analytics.medEffects(HealthData(vitals = vitals, meds = listOf(med), medLogs = logs), u, today).isEmpty())
    }

    @Test
    fun labTrendsGroupByTestWithTheChange() {
        val labs = listOf(
            LabResultEntity(time = at(today.minusDays(200), 9), marker = "tsh", name = "TSH", value = 3.2, unit = "mIU/L"),
            LabResultEntity(time = at(today.minusDays(20), 9), marker = "tsh", name = "TSH", value = 2.1, unit = "mIU/L"),
            LabResultEntity(time = at(today.minusDays(20), 9), marker = "hba1c", name = "HbA1c", value = 6.1, unit = "%"),
        )
        val t = Analytics.labTrends(labs)
        assertEquals(2, t.size)
        val tsh = t.first { it.marker == "tsh" }
        assertEquals(-1.1, tsh.change!!, 0.001)
        assertEquals(2, tsh.points.size)
        assertNull(t.first { it.marker == "hba1c" }.change)
    }

    @Test
    fun shortSleepLinkedWithHigherMorningPressure() {
        val sleep = mutableListOf<SleepEntity>(); val vitals = mutableListOf<VitalEntity>()
        for (i in 0 until 30) {
            val date = today.minusDays(i.toLong())
            val short = i % 2 == 0
            sleep += night(date, if (short) 330 else 480)
            vitals += bp(date, if (short) 134.0 + i % 3 else 124.0 + i % 3, 80.0, 8)
        }
        val c = Analytics.connections(HealthData(vitals = vitals, sleep = sleep), u, today)
        val bpLink = c.first { "blood pressure" in it.text }
        assertTrue(bpLink.text, bpLink.text.startsWith("After nights under"))
        assertTrue(bpLink.text, bpLink.text.endsWith("your morning blood pressure tends to be 10 higher."))
        assertEquals(30, bpLink.days)
    }

    @Test
    fun noConnectionFromTooFewDays() {
        val sleep = (0 until 10).map { night(today.minusDays(it.toLong()), if (it % 2 == 0) 330 else 480) }
        val vitals = (0 until 10).map { bp(today.minusDays(it.toLong()), if (it % 2 == 0) 140.0 else 120.0, 80.0) }
        assertTrue(Analytics.connections(HealthData(vitals = vitals, sleep = sleep), u, today).isEmpty())
    }

    @Test
    fun weeklyCardHasWinsAndSomethingToWatch() {
        val vitals = (0..6).map { bp(today.minusDays(it.toLong()), 118.0, 76.0) } + (7..13).map { bp(today.minusDays(it.toLong()), 128.0, 80.0) } +
            (0..6).map { sugar(today.minusDays(it.toLong()), 150.0) } + (7..13).map { sugar(today.minusDays(it.toLong()), 120.0) }
        val card = Analytics.weekCard(HealthData(vitals = vitals), listOf(Metric.BLOOD_PRESSURE, Metric.GLUCOSE), u, today)!!
        assertTrue(card.wins.toString(), card.wins.any { "Blood pressure" in it })
        assertTrue(card.watch!!, "sugar" in card.watch!!.lowercase())
        assertTrue(card.wins.size <= 3)
    }

    @Test
    fun heatmapAndDayParts() {
        val ps = (0 until 14).flatMap { listOf(Point(at(today.minusDays(it.toLong()), 7), 138.0), Point(at(today.minusDays(it.toLong()), 19), 126.0)) }
        val cells = Analytics.heatmap(ps, 90, today)
        assertEquals(28, cells.size)
        assertEquals(138.0, cells.first { it.part == DayPart.MORNING && it.count > 0 }.average!!, 0.01)
        assertEquals("Morning blood pressure is 12 higher than evening, on average.", Analytics.dayPartText(Metric.BLOOD_PRESSURE, ps, u, today))
        assertEquals(DayPart.NIGHT, DayPart.of(2))
        assertEquals(DayPart.NIGHT, DayPart.of(23))
    }

    @Test
    fun weightTrendSmoothsAndFindsTheGoalDate() {
        val weights = (0 until 40).map { WeightEntity(time = at(today.minusDays(39L - it), 7), kg = 80.0 - it * 0.07 + (if (it % 2 == 0) 0.6 else -0.6)) }
        val t = Analytics.weightTrend(weights, 75.0, today)!!
        assertTrue("${t.perWeekKg}", t.perWeekKg!! < -0.3 && t.perWeekKg!! > -0.7)
        assertNotNull(t.goalDate)
        assertTrue(t.goalDate!!.isAfter(today))
        val spread = t.line.zipWithNext { a, b -> kotlin.math.abs(a.value - b.value) }.max()
        assertTrue("smoothed $spread", spread < 0.3)
        assertNull(Analytics.weightTrend(weights, 90.0, today)!!.goalDate)
    }

    @Test
    fun phasesFollowTheLoggedPeriods() {
        val starts = listOf(today.minusDays(56), today.minusDays(28), today)
        assertEquals(CyclePhase.MENSTRUAL, Analytics.phaseOf(today.minusDays(27), starts, 28, 5))
        assertEquals(CyclePhase.FOLLICULAR, Analytics.phaseOf(today.minusDays(20), starts, 28, 5))
        assertEquals(CyclePhase.FERTILE, Analytics.phaseOf(today.minusDays(15), starts, 28, 5))
        assertEquals(CyclePhase.LUTEAL, Analytics.phaseOf(today.minusDays(5), starts, 28, 5))
        assertNull(Analytics.phaseOf(today.minusDays(80), starts, 28, 5))

        val entries = starts.flatMap { s -> (0..3).map { CycleEntryEntity(epochDay = s.plusDays(it.toLong()).toEpochDay(), flow = "medium", symptoms = "cramps") } } +
            CycleEntryEntity(epochDay = today.minusDays(5).toEpochDay(), symptoms = "bloating", mood = "irritable")
        val p = Analytics.cyclePatterns(HealthData(cycle = entries), 28, 5, today)
        assertEquals(CycleSymptom.CRAMPS, p.first { it.phase == CyclePhase.MENSTRUAL }.symptoms.first().first)
        assertEquals(CycleMood.IRRITABLE, p.first { it.phase == CyclePhase.LUTEAL }.moods.single().first)
    }

    @Test
    fun scoreUsesOnlyWhatIsTrackedWithReasons() {
        val y = today.minusDays(1)
        val med = MedicationEntity(id = 1, name = "A", times = "480,1200", createdAt = at(today.minusDays(10), 6))
        val d = HealthData(
            sleep = listOf(night(y, 420)),
            steps = listOf(DailyStepsEntity(y.toEpochDay(), 4000)),
            meds = listOf(med),
            medLogs = listOf(MedLogEntity(medId = 1, day = y.toEpochDay(), slot = 480, time = 0)),
            vitals = listOf(bp(y, 118.0, 75.0)),
        )
        val all = Analytics.dayScore(d, setOf(HealthArea.SLEEP, HealthArea.MEDICINES, HealthArea.BLOOD_PRESSURE), u, y)!!
        assertEquals(listOf("Sleep", "Activity", "Medicines", "Readings"), all.parts.map { it.label })
        assertEquals(listOf(22, 13, 13, 25), all.parts.map { it.points })
        assertEquals(73, all.score)
        assertEquals("took 1 of 2 doses", all.parts[2].reason)
        val noMeds = Analytics.dayScore(d, setOf(HealthArea.SLEEP), u, y)!!
        assertEquals(listOf("Sleep", "Activity"), noMeds.parts.map { it.label })
        assertEquals(50, noMeds.parts.first().max)
        assertNull(Analytics.dayScore(HealthData(), HealthArea.entries.toSet(), u, y))
    }

    @Test
    fun streaksCountRunsEndingTodayOrYesterday() {
        val vitals = (1..5).map { bp(today.minusDays(it.toLong()), 120.0, 80.0) } + (10..19).map { bp(today.minusDays(it.toLong()), 120.0, 80.0) }
        val s = Analytics.streaks(HealthData(vitals = vitals), setOf(HealthArea.BLOOD_PRESSURE), u, today).single()
        assertEquals(5, s.current); assertEquals(10, s.best)
        val b = Analytics.badges(listOf(s))
        assertTrue(b.first { it.id == "bp_7" }.unlocked)
        assertFalse(b.first { it.id == "bp_30" }.unlocked)
    }

    @Test
    fun monthsCompareAverages() {
        val vitals = listOf(bp(today.withDayOfMonth(2), 120.0, 78.0), bp(today.withDayOfMonth(1).minusDays(3), 132.0, 85.0))
        val c = Analytics.compareMonths(HealthData(vitals = vitals), listOf(Metric.BLOOD_PRESSURE), u, today).single()
        assertEquals("120/78", c.now); assertEquals("132/85", c.before); assertEquals(Tone.GOOD, c.tone)
    }

    @Test
    fun trendViewAveragesDaysOrWeeks() {
        val ps = (0 until 200).map { Point(at(today.minusDays(it.toLong()), 9), 70.0 + it % 2) } + (0 until 200).map { Point(at(today.minusDays(it.toLong()), 18), 72.0) }
        assertEquals(7, Analytics.trend(ps, TrendRange.WEEK, today).size)
        assertEquals(71.5, Analytics.trend(ps, TrendRange.WEEK, today).first().value, 0.5)
        val year = Analytics.trend(ps, TrendRange.YEAR, today)
        assertTrue("${year.size}", year.size in 28..30)
    }

    @Test
    fun switchesFallBackToDefaults() {
        val s = com.sano.fasting.data.UserSettings(insightSwitches = mapOf("score" to true, "highlights" to false))
        assertTrue(Insight.DAILY_SCORE.on(s)); assertFalse(Insight.HIGHLIGHTS.on(s))
        assertTrue(Insight.USUAL_RANGE.on(s)); assertFalse(Insight.CONNECTIONS.on(s))
    }
}
