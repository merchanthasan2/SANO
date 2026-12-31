package com.sano.fasting.domain

import com.sano.fasting.data.SleepEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SleepStatsTest {
    private val today = LocalDate.of(2026, 3, 18)
    private fun at(date: LocalDate, hour: Int, minute: Int = 0) = Format.startOfDay(date) + hour * 3_600_000L + minute * 60_000L
    private fun night(wake: LocalDate, bedHour: Int, bedMinute: Int, minutes: Int, awake: Int? = null, deep: Int? = null) =
        SleepEntity(start = at(wake.minusDays(1), bedHour, bedMinute), end = at(wake.minusDays(1), bedHour, bedMinute) + minutes * 60_000L, awakeMin = awake, deepMin = deep, remMin = deep?.let { 90 }, lightMin = deep?.let { 200 })

    @Test
    fun nightsBelongToTheDayYouWakeAndSkipNaps() {
        val nap = SleepEntity(start = at(today, 14), end = at(today, 14, 40))
        val n = SleepStats.nights(listOf(night(today, 23, 0, 450, awake = 30), nap))
        assertEquals(mapOf(today to 420), n)
    }

    @Test
    fun bedtimeAverageWrapsAroundMidnight() {
        assertEquals(0, SleepStats.circularMean(listOf(23 * 60 + 30, 30)))
        assertEquals(23 * 60, SleepStats.circularMean(listOf(22 * 60 + 30, 23 * 60 + 30)))
    }

    @Test
    fun regularHoursScoreHigh() {
        val regular = (0 until 10).map { night(today.minusDays(it.toLong()), 23, 0, 480) }
        assertEquals(100, SleepStats.consistency(regular, 14, today))
        val messy = (0 until 10).map { night(today.minusDays(it.toLong()), if (it % 2 == 0) 21 else 1, 0, 420) }
        assertTrue(SleepStats.consistency(messy, 14, today)!! < 20)
        assertNull(SleepStats.consistency(regular.take(4), 14, today))
    }

    @Test
    fun debtCountsOnlyShortNights() {
        val sleep = listOf(night(today, 23, 0, 420), night(today.minusDays(1), 23, 0, 540), night(today.minusDays(2), 23, 0, 360))
        assertEquals(60 + 120, SleepStats.debt(sleep, 480, today))
    }

    @Test
    fun summaryHasStagesBestAndWorst() {
        val sleep = listOf(night(today, 23, 0, 480, deep = 80), night(today.minusDays(1), 23, 0, 400, deep = 60))
        val s = SleepStats.summary(sleep, 480, 30, today)!!
        assertEquals(440, s.averageMin)
        assertEquals(70, s.stages!!.deep)
        assertEquals(today to 480, s.best)
        assertEquals(today.minusDays(1) to 400, s.worst)
        assertEquals(23 * 60, s.bedtime)
    }
}
