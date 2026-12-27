package com.sano.fasting.domain

import com.sano.fasting.data.MedLogEntity
import com.sano.fasting.data.MedicationEntity
import java.time.LocalDate
import java.time.ZoneId

/**
 * Repeats a medicine reminder until the dose is marked Taken or Skipped, for up to an hour.
 * "Later" starts a fresh hour, beginning ten minutes after it was pressed.
 */
object DoseNudges {
    const val INTERVAL_MS = 10 * 60_000L
    const val REPEATS = 6

    data class Nudge(val med: MedicationEntity, val day: Long, val slot: Int, val at: Long, val last: Boolean)

    fun key(medId: Long, day: Long, slot: Int) = "$medId/$day/$slot"

    /** When reminders after the first one are given. */
    private fun times(doseAt: Long, laterAt: Long?): List<Long> =
        if (laterAt != null) (0..REPEATS).map { laterAt + it * INTERVAL_MS } else (1..REPEATS).map { doseAt + it * INTERVAL_MS }

    /** Repeats of every unanswered dose of [today] and the day before (a late dose can run past midnight). */
    fun all(meds: List<MedicationEntity>, logs: List<MedLogEntity>, later: Map<String, Long>, today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): List<Nudge> =
        listOf(today.minusDays(1), today).flatMap { date ->
            val day = date.toEpochDay()
            Health.dosesOn(date, meds.filter { it.remind }, logs).filter { it.log == null }.flatMap { dose ->
                val doseAt = date.atTime(dose.slot / 60, dose.slot % 60).atZone(zone).toInstant().toEpochMilli()
                if (doseAt < dose.med.createdAt) return@flatMap emptyList()
                val times = times(doseAt, later[key(dose.med.id, day, dose.slot)])
                times.mapIndexed { i, at -> Nudge(dose.med, day, dose.slot, at, last = i == times.lastIndex) }
            }
        }

    fun nextTime(nudges: List<Nudge>, now: Long): Long? = nudges.filter { it.at > now }.minOfOrNull { it.at }
}
