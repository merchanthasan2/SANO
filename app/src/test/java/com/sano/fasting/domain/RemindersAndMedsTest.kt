package com.sano.fasting.domain

import com.sano.fasting.data.MedLogEntity
import com.sano.fasting.data.MedicationEntity
import com.sano.fasting.data.ReminderEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class RemindersAndMedsTest {

    @Test
    fun dailyWeeklyMonthlyYearlyCadencesComputeNextOccurrences() {
        val zone = ZoneOffset.UTC
        val now = LocalDate.of(2026, 2, 10).atTime(8, 0).atZone(zone).toInstant().toEpochMilli()

        // Daily at 09:00 -> same day 09:00
        val daily = CadenceSchedule.nextOccurrence("daily", 9 * 60, now = now, zone = zone)!!
        assertEquals(LocalDate.of(2026, 2, 10).atTime(9, 0).toInstant(zone).toEpochMilli(), daily)

        // Daily at 07:00 -> next day 07:00
        val dailyNext = CadenceSchedule.nextOccurrence("daily", 7 * 60, now = now, zone = zone)!!
        assertEquals(LocalDate.of(2026, 2, 11).atTime(7, 0).toInstant(zone).toEpochMilli(), dailyNext)

        // Weekly on Thursday (4) & Sunday (7): 2026-02-10 is Tuesday (2) -> Thursday Feb 12
        val weekly = CadenceSchedule.nextOccurrence("weekly", 10 * 60, daysOfWeek = "4,7", now = now, zone = zone)!!
        assertEquals(LocalDate.of(2026, 2, 12).atTime(10, 0).toInstant(zone).toEpochMilli(), weekly)

        // Monthly on 31st clamps cleanly in February (2026-02-28)
        val monthly = CadenceSchedule.nextOccurrence("monthly", 9 * 60, dayOfMonth = 31, now = now, zone = zone)!!
        assertEquals(LocalDate.of(2026, 2, 28).atTime(9, 0).toInstant(zone).toEpochMilli(), monthly)

        // Yearly on Jan 15 (already passed in Feb 2026) -> Jan 15, 2027
        val yearly = CadenceSchedule.nextOccurrence("yearly", 10 * 60, dayOfMonth = 15, monthOfYear = 1, now = now, zone = zone)!!
        assertEquals(LocalDate.of(2027, 1, 15).atTime(10, 0).toInstant(zone).toEpochMilli(), yearly)

        // As needed returns null
        assertNull(CadenceSchedule.nextOccurrence("as_needed", 9 * 60, now = now, zone = zone))
    }

    @Test
    fun fourMedicationsThroughDayWithMorningDoseAndWeeklyMed() {
        // 2026-12-17 is Thursday (dayOfWeek = 4)
        val thursday = LocalDate.of(2026, 12, 17)
        val friday = LocalDate.of(2026, 12, 18)

        val meds = listOf(
            MedicationEntity(id = 1, name = "Levothyroxine", times = "420", frequency = "daily"), // 7:00 AM (1 morning)
            MedicationEntity(id = 2, name = "Metformin", times = "780,1140", frequency = "daily"), // 1:00 PM & 7:00 PM
            MedicationEntity(id = 3, name = "Rosuvastatin", times = "1320", frequency = "daily"), // 10:00 PM
            MedicationEntity(id = 4, name = "Vitamin D3", times = "540", frequency = "weekly", daysOfWeek = "4"), // Thu 9:00 AM
        )
        val logs = listOf(
            MedLogEntity(id = 1, medId = 1, day = thursday.toEpochDay(), slot = 420, time = 1000L, taken = true),
        )

        val thuDoses = Health.dosesOn(thursday, meds, logs)
        assertEquals(5, thuDoses.size)
        assertEquals(DayBucket.MORNING, DayBucket.forMinute(thuDoses[0].slot))
        assertTrue(thuDoses[0].taken)
        assertEquals("Vitamin D3", thuDoses[1].med.name)
        assertEquals(DayBucket.AFTERNOON, DayBucket.forMinute(thuDoses[2].slot))
        assertEquals(DayBucket.EVENING, DayBucket.forMinute(thuDoses[3].slot))
        assertEquals(DayBucket.NIGHT, DayBucket.forMinute(thuDoses[4].slot))

        // On Friday, weekly Thursday Vitamin D3 is not scheduled (4 doses total: 1 morning + 3 later)
        val friDoses = Health.dosesOn(friday, meds, emptyList())
        assertEquals(4, friDoses.size)
        assertEquals(1, friDoses.count { DayBucket.forMinute(it.slot) == DayBucket.MORNING })
    }

    @Test
    fun reminderEnabledAndStatusChecksWorkCorrectly() {
        val disabled = ReminderEntity(id = 1, title = "Paused", enabled = false)
        assertNull(CadenceSchedule.nextForReminder(disabled))

        val enabled = ReminderEntity(id = 2, title = "HbA1c", kind = "test", frequency = "yearly", dayOfMonth = 1, monthOfYear = 6, enabled = true)
        val now = Instant.parse("2026-01-01T00:00:00Z").toEpochMilli()
        assertNotNull(CadenceSchedule.nextForReminder(enabled, now, ZoneOffset.UTC))

        val med = MedicationEntity(id = 1, name = "A", times = "480")
        assertEquals(Health.DoseStatus.OVERDUE, Health.doseStatus(Health.Dose(med, 480, null), 600))
        assertEquals(Health.DoseStatus.DUE_NOW, Health.doseStatus(Health.Dose(med, 480, null), 495))
        assertEquals(Health.DoseStatus.UPCOMING, Health.doseStatus(Health.Dose(med, 480, null), 300))
        assertFalse(CadenceSchedule.isScheduledOn(LocalDate.of(2026, 12, 17), "as_needed", "", 1, 1))
    }
}
