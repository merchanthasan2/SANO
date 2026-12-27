package com.sano.fasting.domain

import com.sano.fasting.data.HealthProfileEntity
import com.sano.fasting.data.MedLogEntity
import com.sano.fasting.data.MedicationEntity
import com.sano.fasting.data.ReminderEntity
import com.sano.fasting.data.UserSettings
import com.sano.fasting.data.VitalEntity
import com.sano.fasting.data.WorkoutEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class CareTest {
    private val med = MedicationEntity(id = 1, name = "Metformin", times = "480,1200", createdAt = 0, stock = 20.0)
    private val today = LocalDate.of(2026, 3, 10)

    @Test
    fun refillWarningsFollowTheSchedule() {
        assertEquals(10, Refills.daysLeft(med)); assertFalse(Refills.isLow(med)); assertNull(Refills.step(med))
        assertEquals(7, Refills.step(med.copy(stock = 14.0)))
        assertEquals(3, Refills.step(med.copy(stock = 5.0)))
        assertEquals(0, Refills.step(med.copy(stock = 0.0)))
        assertEquals("half tablets", 5, Refills.daysLeft(med.copy(stock = 5.0, perDose = 0.5)))
        assertEquals("one pill each Monday and Thursday", 14, Refills.daysLeft(med.copy(times = "480", frequency = "weekly", daysOfWeek = "1,4", stock = 4.0)))
        assertNull("not counted", Refills.daysLeft(med.copy(stock = null)))
        assertFalse(Refills.isLow(med.copy(stock = 0.0, active = false)))
        assertTrue(Refills.isLow(med.copy(frequency = "as_needed", times = "", stock = 4.0)))
        assertEquals("14 left · about 7 days", Refills.label(med.copy(stock = 14.0)))
    }

    @Test
    fun everyThreeAndSixMonths() {
        val zone = ZoneId.of("Asia/Kolkata")
        fun next(f: String, day: Int, from: LocalDate) = CadenceSchedule.nextOccurrence(f, 600, dayOfMonth = day, monthOfYear = 11, now = from.atTime(12, 0).atZone(zone).toInstant().toEpochMilli(), zone = zone)
            .let { java.time.Instant.ofEpochMilli(it!!).atZone(zone).toLocalDate() }
        assertEquals(LocalDate.of(2026, 5, 31), next("quarterly", 31, today))
        assertEquals(LocalDate.of(2027, 2, 28), next("quarterly", 31, LocalDate.of(2026, 11, 30)))
        assertEquals(LocalDate.of(2026, 11, 10), next("half_yearly", 10, LocalDate.of(2026, 5, 10)))
        assertEquals(LocalDate.of(2026, 11, 10), next("yearly", 10, today))
        assertTrue(CadenceSchedule.isScheduledOn(LocalDate.of(2027, 2, 28), "quarterly", "", 31, 11))
        assertFalse(CadenceSchedule.isScheduledOn(LocalDate.of(2027, 1, 31), "quarterly", "", 31, 11))
    }

    @Test
    fun answersBecomeRemindersAndLaterChangesLeaveTheRestAlone() {
        val first = HealthProfileEntity(bpPerWeek = 3, sugarPerWeek = 0, workoutsPerWeek = 7, doctorVisits = "quarterly")
        val (save, _) = ProfilePlan.changes(null, first, emptyList(), today)
        assertEquals(listOf(ProfilePlan.BP, ProfilePlan.EXERCISE, ProfilePlan.DOCTOR), save.map { it.title })
        assertEquals("1,3,5", save[0].daysOfWeek); assertEquals("daily", save[1].frequency)

        val stored = save.mapIndexed { i, r -> r.copy(id = i + 1L, minuteOfDay = 555) }
        val (save2, delete2) = ProfilePlan.changes(first, first.copy(bpPerWeek = ProfilePlan.TWICE_DAILY, workoutsPerWeek = 0), stored, today)
        assertEquals(listOf(ProfilePlan.BP to 1L, ProfilePlan.BP_EVENING to 0L), save2.map { it.title to it.id })
        assertEquals("keeps the time the person chose", 555, save2[0].minuteOfDay)
        assertEquals(listOf(ProfilePlan.EXERCISE), delete2.map { it.title })
        assertEquals(emptyList<ReminderEntity>() to emptyList<ReminderEntity>(), ProfilePlan.changes(first, first, stored, today))
    }

    @Test
    fun careTopicsFollowTheProfileButFastingIsNeverAdded() {
        val p = HealthProfileEntity(birthYear = 1950, sex = "female", lifeStages = "menopause", conditions = "diabetes,bp")
        assertEquals(listOf(CareTopic.SENIOR, CareTopic.WOMEN), Care.relevant(p, 2026))
        assertEquals(emptyList<CareTopic>(), Care.relevant(HealthProfileEntity(), 2026))
        val titles = Care.items(CareTopic.WOMEN, p.stages).map { it.title }
        assertTrue("Bone strength" in titles); assertFalse("Check pad and tampon supplies" in titles)
        val areas = ProfilePlan.areas(p, takesMedicines = true, tracksFasting = false)
        assertTrue(HealthArea.GLUCOSE in areas && HealthArea.BLOOD_PRESSURE in areas && HealthArea.MEDICINES in areas)
        assertFalse(HealthArea.FASTING in areas || HealthArea.CYCLE in areas)
    }

    @Test
    fun weeklySummaryReportsTheSevenDaysBeforeToday() {
        fun day(back: Long) = today.minusDays(back).toEpochDay()
        val logs = (1L..7L).flatMap { d -> listOf(480, 1200).map { MedLogEntity(medId = 1, day = day(d), slot = it, time = 1, taken = true) } }
            .filterNot { it.day == day(2) && it.slot == 1200 }.map { if (it.day == day(3) && it.slot == 480) it.copy(taken = false) else it }
        val at = Format.startOfDay(today.minusDays(1)) + 1000
        val data = WeeklySummary.Data(
            meds = listOf(med.copy(stock = 4.0)), logs = logs,
            vitals = listOf(VitalEntity(time = at, type = "bp", value = 130.0, value2 = 80.0), VitalEntity(time = at, type = "bp", value = 140.0, value2 = 90.0),
                VitalEntity(time = Format.startOfDay(today) + 1, type = "bp", value = 200.0, value2 = 120.0)),
            workouts = listOf(WorkoutEntity(time = at, minutes = 25)), steps = listOf(today.minusDays(1) to 4000L, today to 9000L),
        )
        val text = WeeklySummary.text("Asha", WeeklySummary.sections(data, UserSettings(), today), today)
        assertTrue(text, "12 of 14 doses marked taken" in text)
        assertTrue(text, "Metformin: 1 skipped, 1 not marked" in text)
        assertTrue(text, "average 135/85 from 2 readings" in text)
        assertTrue(text, "Exercised 1 time, 25 minutes" in text)
        assertTrue(text, "steps a day" in text && "9,000" !in text)
        assertTrue(text, "Metformin: 4 left" in text)
        assertTrue(text, text.startsWith("Asha's week"))
    }
}
