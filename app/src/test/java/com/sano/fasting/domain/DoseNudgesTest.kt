package com.sano.fasting.domain

import com.sano.fasting.data.MedLogEntity
import com.sano.fasting.data.MedicationEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class DoseNudgesTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val today = LocalDate.of(2026, 3, 10)
    private val med = MedicationEntity(id = 1, name = "Metformin", times = "480", createdAt = 0) // 08:00
    private fun at(h: Int, m: Int, day: LocalDate = today) = day.atTime(h, m).atZone(zone).toInstant().toEpochMilli()
    private fun todays(n: List<DoseNudges.Nudge>) = n.filter { it.day == today.toEpochDay() }

    @Test
    fun repeatsEveryTenMinutesForAnHour() {
        val n = todays(DoseNudges.all(listOf(med), emptyList(), emptyMap(), today, zone))
        assertEquals((1..6).map { at(8, 0) + it * 600_000L }, n.map { it.at })
        assertEquals(listOf(false, false, false, false, false, true), n.map { it.last })
        assertEquals(at(8, 10), DoseNudges.nextTime(n, at(8, 0)))
        assertEquals(at(8, 20), DoseNudges.nextTime(n, at(8, 10)))
        assertNull(DoseNudges.nextTime(n, at(9, 0)))
    }

    @Test
    fun stopsOnceAnsweredEitherWay() {
        for (taken in listOf(true, false)) {
            val log = MedLogEntity(medId = 1, day = today.toEpochDay(), slot = 480, taken = taken, time = at(8, 5))
            assertTrue(todays(DoseNudges.all(listOf(med), listOf(log), emptyMap(), today, zone)).isEmpty())
        }
    }

    @Test
    fun laterStartsAFreshHour() {
        val later = mapOf(DoseNudges.key(1, today.toEpochDay(), 480) to at(8, 47))
        val n = todays(DoseNudges.all(listOf(med), emptyList(), later, today, zone))
        assertEquals(at(8, 47), n.first().at)
        assertEquals(at(9, 47), n.last().at)
    }

    @Test
    fun ignoresDosesBeforeTheMedicineWasAddedAndMedicinesWithoutReminders() {
        assertTrue(DoseNudges.all(listOf(med.copy(createdAt = at(8, 5))), emptyList(), emptyMap(), today, zone).isEmpty())
        assertTrue(DoseNudges.all(listOf(med.copy(remind = false)), emptyList(), emptyMap(), today, zone).isEmpty())
        assertTrue(DoseNudges.all(listOf(med.copy(active = false)), emptyList(), emptyMap(), today, zone).isEmpty())
    }

    @Test
    fun aLateDoseKeepsRemindingPastMidnight() {
        val n = DoseNudges.all(listOf(med.copy(times = "1430")), emptyList(), emptyMap(), today, zone) // 23:50
        assertEquals(at(0, 10), DoseNudges.nextTime(n, at(0, 0)))
    }
}
