package com.sano.fasting.domain

import com.sano.fasting.data.MedicationEntity
import com.sano.fasting.data.ReminderEntity
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Month
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

enum class ReminderCadence(val key: String, val label: String) {
    DAILY("daily", "Daily"),
    WEEKLY("weekly", "Weekly"),
    MONTHLY("monthly", "Monthly"),
    QUARTERLY("quarterly", "Every 3 months"),
    HALF_YEARLY("half_yearly", "Every 6 months"),
    YEARLY("yearly", "Yearly"),
    AS_NEEDED("as_needed", "As needed");

    /** Months between occurrences, for cadences counted in months. */
    val months: Int? get() = when (this) { MONTHLY -> 1; QUARTERLY -> 3; HALF_YEARLY -> 6; YEARLY -> 12; else -> null }

    companion object {
        val repeating: List<ReminderCadence> = entries - AS_NEEDED
        fun of(key: String?): ReminderCadence = entries.firstOrNull { it.key == key } ?: DAILY
    }
}

enum class ReminderKind(val key: String, val label: String) {
    TEST("test", "Lab test"),
    VITAL("vital", "Vital check"),
    MEDICATION("med", "Medicine"),
    HABIT("habit", "Health habit"),
    OTHER("other", "General");

    companion object {
        fun of(key: String?): ReminderKind = entries.firstOrNull { it.key == key } ?: OTHER
    }
}

enum class DayBucket(val title: String, val defaultMinute: Int) {
    MORNING("Morning", 8 * 60),
    AFTERNOON("Afternoon", 13 * 60),
    EVENING("Evening", 18 * 60 + 30),
    NIGHT("Night", 22 * 60);

    companion object {
        fun forMinute(minute: Int): DayBucket = when {
            minute in (5 * 60) until (12 * 60) -> MORNING
            minute in (12 * 60) until (17 * 60) -> AFTERNOON
            minute in (17 * 60) until (21 * 60) -> EVENING
            else -> NIGHT
        }
    }
}

data class ReminderPreset(
    val title: String,
    val kind: ReminderKind,
    val cadence: ReminderCadence,
    val minuteOfDay: Int = 9 * 60,
    val notes: String = "",
)

object ReminderPresets {
    val all = listOf(
        ReminderPreset("Blood pressure check", ReminderKind.VITAL, ReminderCadence.DAILY, 8 * 60 + 30, "Measure seated after 5 min rest"),
        ReminderPreset("Blood glucose check", ReminderKind.VITAL, ReminderCadence.DAILY, 7 * 60 + 30, "Fasting or 2h after meal"),
        ReminderPreset("Weigh-in", ReminderKind.HABIT, ReminderCadence.WEEKLY, 7 * 60 + 30, "Morning before breakfast"),
        ReminderPreset("Monthly health check", ReminderKind.TEST, ReminderCadence.MONTHLY, 9 * 60, "Review vitals, weight and medicines"),
        ReminderPreset("HbA1c blood test", ReminderKind.TEST, ReminderCadence.MONTHLY, 9 * 60, "Lab check for 3-month glucose average"),
        ReminderPreset("Thyroid panel (TSH)", ReminderKind.TEST, ReminderCadence.YEARLY, 9 * 60, "TSH, Free T4 / T3"),
        ReminderPreset("Cholesterol & lipid panel", ReminderKind.TEST, ReminderCadence.YEARLY, 9 * 60, "Fasting 10–12 hours before blood draw"),
        ReminderPreset("Period & cycle review", ReminderKind.HABIT, ReminderCadence.MONTHLY, 9 * 60, "Review cycle symptoms & predicted dates"),
        ReminderPreset("Annual full-body check-up", ReminderKind.TEST, ReminderCadence.YEARLY, 10 * 60, "Comprehensive blood work & doctor review"),
    )
}

object CadenceSchedule {
    fun parseDaysOfWeek(csv: String): Set<Int> =
        csv.split(',').mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..7 }.toSortedSet()

    fun daysOfWeekCsv(days: Collection<Int>): String =
        days.filter { it in 1..7 }.distinct().sorted().joinToString(",")

    fun isScheduledOn(
        date: LocalDate,
        frequency: String,
        daysOfWeek: String,
        dayOfMonth: Int,
        monthOfYear: Int,
    ): Boolean = when (ReminderCadence.of(frequency)) {
        ReminderCadence.DAILY -> true
        ReminderCadence.WEEKLY -> {
            val days = parseDaysOfWeek(daysOfWeek).ifEmpty { setOf(1) }
            date.dayOfWeek.value in days
        }
        ReminderCadence.MONTHLY -> date.dayOfMonth == dayOfMonth.coerceIn(1, date.lengthOfMonth())
        ReminderCadence.QUARTERLY, ReminderCadence.HALF_YEARLY, ReminderCadence.YEARLY ->
            Math.floorMod(date.monthValue - monthOfYear.coerceIn(1, 12), ReminderCadence.of(frequency).months!!) == 0 &&
                date.dayOfMonth == dayOfMonth.coerceIn(1, date.lengthOfMonth())
        ReminderCadence.AS_NEEDED -> false
    }

    fun nextOccurrence(
        frequency: String,
        minuteOfDay: Int,
        daysOfWeek: String = "1",
        dayOfMonth: Int = 1,
        monthOfYear: Int = 1,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): Long? {
        val m = minuteOfDay.coerceIn(0, 1439)
        val time = LocalTime.of(m / 60, m % 60)
        val nowDt = LocalDateTime.ofInstant(Instant.ofEpochMilli(now), zone)
        return when (ReminderCadence.of(frequency)) {
            ReminderCadence.AS_NEEDED -> null
            ReminderCadence.DAILY -> {
                var dt = nowDt.toLocalDate().atTime(time)
                if (!dt.isAfter(nowDt)) dt = dt.plusDays(1)
                dt.atZone(zone).toInstant().toEpochMilli()
            }
            ReminderCadence.WEEKLY -> {
                val days = parseDaysOfWeek(daysOfWeek).ifEmpty { setOf(1) }
                for (offset in 0..7) {
                    val d = nowDt.toLocalDate().plusDays(offset.toLong())
                    if (d.dayOfWeek.value in days) {
                        val dt = d.atTime(time)
                        if (dt.isAfter(nowDt)) return dt.atZone(zone).toInstant().toEpochMilli()
                    }
                }
                null
            }
            ReminderCadence.MONTHLY -> {
                var ym = YearMonth.from(nowDt)
                repeat(13) {
                    val d = ym.atDay(dayOfMonth.coerceIn(1, ym.lengthOfMonth()))
                    val dt = d.atTime(time)
                    if (dt.isAfter(nowDt)) return dt.atZone(zone).toInstant().toEpochMilli()
                    ym = ym.plusMonths(1)
                }
                null
            }
            ReminderCadence.QUARTERLY, ReminderCadence.HALF_YEARLY, ReminderCadence.YEARLY -> {
                val step = ReminderCadence.of(frequency).months!!
                var ym = YearMonth.from(nowDt)
                while (Math.floorMod(ym.monthValue - monthOfYear.coerceIn(1, 12), step) != 0) ym = ym.plusMonths(1)
                repeat(3) {
                    val dt = ym.atDay(dayOfMonth.coerceIn(1, ym.lengthOfMonth())).atTime(time)
                    if (dt.isAfter(nowDt)) return dt.atZone(zone).toInstant().toEpochMilli()
                    ym = ym.plusMonths(step.toLong())
                }
                null
            }
        }
    }

    fun nextOccurrenceForTimes(
        times: List<Int>,
        frequency: String,
        daysOfWeek: String,
        dayOfMonth: Int,
        monthOfYear: Int,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): Pair<Long, Int>? {
        if (times.isEmpty() || ReminderCadence.of(frequency) == ReminderCadence.AS_NEEDED) return null
        return times.distinct().sorted().mapNotNull { slot ->
            nextOccurrence(frequency, slot, daysOfWeek, dayOfMonth, monthOfYear, now, zone)?.let { it to slot }
        }.minByOrNull { it.first }
    }

    fun nextForReminder(r: ReminderEntity, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): Long? =
        if (!r.enabled) null else nextOccurrence(r.frequency, r.minuteOfDay, r.daysOfWeek, r.dayOfMonth, r.monthOfYear, now, zone)

    fun nextForMedication(m: MedicationEntity, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): Pair<Long, Int>? {
        if (!m.active || !m.remind) return null
        val times = Health.parseTimes(m.times)
        return nextOccurrenceForTimes(times, m.frequency, m.daysOfWeek, m.dayOfMonth, m.monthOfYear, now, zone)
    }

    fun scheduleSummary(
        frequency: String,
        minuteOfDay: Int?,
        daysOfWeek: String,
        dayOfMonth: Int,
        monthOfYear: Int,
    ): String {
        val cadence = ReminderCadence.of(frequency)
        val timePart = minuteOfDay?.let { " · ${Format.minuteOfDay(it)}" } ?: ""
        return when (cadence) {
            ReminderCadence.AS_NEEDED -> "As needed"
            ReminderCadence.DAILY -> "Daily$timePart"
            ReminderCadence.WEEKLY -> {
                val days = parseDaysOfWeek(daysOfWeek).ifEmpty { setOf(1) }
                val names = if (days.size == 7) "Every day"
                else days.joinToString(", ") { DayOfWeek.of(it).getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
                "Weekly ($names)$timePart"
            }
            ReminderCadence.MONTHLY -> "Monthly (${ordinal(dayOfMonth.coerceIn(1, 31))})$timePart"
            ReminderCadence.QUARTERLY, ReminderCadence.HALF_YEARLY -> "${cadence.label} (${ordinal(dayOfMonth.coerceIn(1, 31))})$timePart"
            ReminderCadence.YEARLY -> {
                val mName = Month.of(monthOfYear.coerceIn(1, 12)).getDisplayName(TextStyle.SHORT, Locale.getDefault())
                "Yearly ($mName ${dayOfMonth.coerceIn(1, 31)})$timePart"
            }
        }
    }

    fun nextBadge(nextMillis: Long?, now: Long = System.currentTimeMillis()): String {
        if (nextMillis == null) return "As needed"
        val today = Format.localDate(now)
        val target = Format.localDate(nextMillis)
        val days = ChronoUnit.DAYS.between(today, target)
        val t = Format.time(nextMillis)
        return when {
            days <= 0L -> "Today · $t"
            days == 1L -> "Tomorrow · $t"
            days < 7L -> "${target.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())} · $t"
            else -> Format.shortDate(nextMillis)
        }
    }

    private fun ordinal(n: Int): String = when {
        n in 11..13 -> "${n}th"
        n % 10 == 1 -> "${n}st"
        n % 10 == 2 -> "${n}nd"
        n % 10 == 3 -> "${n}rd"
        else -> "${n}th"
    }
}
