package com.sano.fasting.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.sano.fasting.data.CycleEntryEntity
import com.sano.fasting.data.FastEntity
import com.sano.fasting.data.UserSettings
import com.sano.fasting.data.targetMillis
import com.sano.fasting.data.LabResultEntity
import com.sano.fasting.data.MedLogEntity
import com.sano.fasting.data.MedicationEntity
import com.sano.fasting.data.ReminderEntity
import com.sano.fasting.data.ReportEntity
import com.sano.fasting.domain.CadenceSchedule
import com.sano.fasting.domain.CycleTracker
import com.sano.fasting.domain.DoseNudges
import com.sano.fasting.domain.FastingStages
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.Health
import com.sano.fasting.domain.HealthProfile
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** Health data the scheduler needs for medication, test, cycle and custom health reminders. */
data class HealthSchedule(
    val medications: List<MedicationEntity> = emptyList(),
    val medLogs: List<MedLogEntity> = emptyList(),
    val labResults: List<LabResultEntity> = emptyList(),
    val reports: List<ReportEntity> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList(),
    val cycleEntries: List<CycleEntryEntity> = emptyList(),
)

/** Computes and (re)schedules every alarm from the current state. Safe to call as often as needed. */
object AlarmScheduler {
    const val EXTRA_TYPE = "type"
    const val EXTRA_STAGE = "stage"
    const val EXTRA_SLOT = "slot"
    const val EXTRA_DAY = "day"
    const val EXTRA_AT = "at"
    const val EXTRA_REMINDER_ID = "reminder_id"

    const val TYPE_FAST_END_SOON = "fast_end_soon"
    const val TYPE_FAST_END = "fast_end"
    const val TYPE_STAGE = "stage"
    const val TYPE_EATING_CLOSING = "eating_closing"
    const val TYPE_FAST_START = "fast_start"
    const val TYPE_FIRST_MEAL = "first_meal"
    const val TYPE_LAST_MEAL = "last_meal"
    const val TYPE_WEIGH_IN = "weigh_in"
    const val TYPE_WATER = "water"
    const val TYPE_MEDS = "meds"
    const val TYPE_MED_REPEAT = "med_repeat"
    const val TYPE_REFILL = "refill"
    const val TYPE_FAMILY_SUMMARY = "family_summary"
    const val TYPE_PERIOD_CARE = "period_care"
    const val TYPE_CHECKUP = "checkup"
    const val TYPE_CUSTOM_REMINDER = "custom_reminder"
    const val TYPE_PERIOD = "period"
    const val TYPE_BEDTIME = "bedtime"

    private val fixedCodes = mapOf(
        TYPE_FAST_END_SOON to 101, TYPE_FAST_END to 102, TYPE_EATING_CLOSING to 103, TYPE_FAST_START to 104,
        TYPE_FIRST_MEAL to 105, TYPE_LAST_MEAL to 106, TYPE_WEIGH_IN to 107, TYPE_WATER to 108,
        TYPE_MEDS to 109, TYPE_CHECKUP to 110, TYPE_CUSTOM_REMINDER to 111, TYPE_PERIOD to 112, TYPE_MED_REPEAT to 113,
        TYPE_REFILL to 114, TYPE_FAMILY_SUMMARY to 115, TYPE_PERIOD_CARE to 116, TYPE_BEDTIME to 117,
    )
    private fun stageCode(i: Int) = 120 + i

    private const val HOUR = 3_600_000L
    private const val WATER_DAY_START = 8
    private const val WATER_DAY_END = 21

    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        return context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    }

    fun schedule(
        context: Context,
        s: UserSettings,
        active: FastEntity?,
        lastCompleted: FastEntity?,
        health: HealthSchedule = HealthSchedule(),
        now: Long = System.currentTimeMillis(),
    ) {
        val wanted = mutableMapOf<Int, Pair<Long, Intent>>()
        fun want(type: String, code: Int, at: Long, stage: Int = -1, extras: Intent.() -> Unit = {}) {
            if (at <= now) return
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                putExtra(EXTRA_TYPE, type)
                if (stage >= 0) putExtra(EXTRA_STAGE, stage)
                extras()
            }
            wanted[code] = at to intent
        }

        if (active != null) {
            val end = active.startTime + active.targetMillis
            // Always scheduled: also refreshes the live notification and widget when the goal is reached.
            want(TYPE_FAST_END, fixedCodes.getValue(TYPE_FAST_END), end)
            if (s.remindFastEnd) want(TYPE_FAST_END_SOON, fixedCodes.getValue(TYPE_FAST_END_SOON), end - 30 * 60_000L)
            FastingStages.all.forEachIndexed { i, stage ->
                if (i == 0) return@forEachIndexed
                val at = active.startTime + stage.startHour * HOUR
                // Stage changes refresh the live notification even if stage alerts are off.
                if (stage.startHour <= active.targetMinutes / 60 || s.remindStages) want(TYPE_STAGE, stageCode(i), at, i)
            }
        } else {
            if (s.remindEatingClosing && lastCompleted?.endTime != null) {
                val closes = lastCompleted.endTime + s.plan.eatHours * HOUR
                if (closes - lastCompleted.endTime >= HOUR) want(TYPE_EATING_CLOSING, fixedCodes.getValue(TYPE_EATING_CLOSING), closes - 30 * 60_000L)
            }
            if (s.remindFastStart) want(TYPE_FAST_START, fixedCodes.getValue(TYPE_FAST_START), nextDaily(s.fastStartMinuteOfDay, now))
        }
        if (s.remindMeals) {
            CadenceSchedule.nextOccurrence(s.mealCadence, s.firstMealMinuteOfDay, s.mealDayOfWeek.toString(), s.mealDayOfMonth, s.mealMonthOfYear, now)
                ?.let { want(TYPE_FIRST_MEAL, fixedCodes.getValue(TYPE_FIRST_MEAL), it) }
            CadenceSchedule.nextOccurrence(s.mealCadence, s.lastMealMinuteOfDay, s.mealDayOfWeek.toString(), s.mealDayOfMonth, s.mealMonthOfYear, now)
                ?.let { want(TYPE_LAST_MEAL, fixedCodes.getValue(TYPE_LAST_MEAL), it) }
        }
        if (s.remindWeighIn) {
            val cadence = if (s.weighInWeekly && s.weighInCadence == "daily") "weekly" else s.weighInCadence
            CadenceSchedule.nextOccurrence(cadence, s.weighInMinuteOfDay, s.weighInDayOfWeek.toString(), s.weighInDayOfMonth, s.weighInMonthOfYear, now)
                ?.let { want(TYPE_WEIGH_IN, fixedCodes.getValue(TYPE_WEIGH_IN), it) }
        }
        if (s.remindWater) {
            val at = if (s.waterCadence == "daily") nextWater(s.waterIntervalHours, now)
            else CadenceSchedule.nextOccurrence(s.waterCadence, s.waterReminderMinuteOfDay, s.waterDayOfWeek.toString(), s.waterDayOfMonth, s.waterMonthOfYear, now)
            if (at != null) want(TYPE_WATER, fixedCodes.getValue(TYPE_WATER), at)
        }
        if (s.remindMeds) Health.nextDose(health.medications, now)?.let { (at, slot) ->
            want(TYPE_MEDS, fixedCodes.getValue(TYPE_MEDS), at) {
                putExtra(EXTRA_SLOT, slot)
                putExtra(EXTRA_DAY, Format.localDate(at).toEpochDay())
            }
        }
        if (s.remindMeds) {
            // A dose put off with "Later" is always brought back, even if repeats are switched off.
            val later = DoseSnoozes(context).all()
            val nudges = medNudges(s, health.medications, health.medLogs, later, now)
            DoseNudges.nextTime(nudges, now)?.let { at ->
                want(TYPE_MED_REPEAT, fixedCodes.getValue(TYPE_MED_REPEAT), at) { putExtra(EXTRA_AT, at) }
            }
        }
        if (s.remindRefills && health.medications.any { it.active && it.stock != null }) want(TYPE_REFILL, fixedCodes.getValue(TYPE_REFILL), nextDaily(10 * 60, now))
        if (s.remindBedtime) want(TYPE_BEDTIME, fixedCodes.getValue(TYPE_BEDTIME), nextDaily((s.bedtimeMinute - 30 + 1440) % 1440, now))
        if (s.remindFamilySummary) want(TYPE_FAMILY_SUMMARY, fixedCodes.getValue(TYPE_FAMILY_SUMMARY), nextWeekly(s.familySummaryDay, s.familySummaryMinute, now))
        if (s.periodCareChangedAt > 0L) want(TYPE_PERIOD_CARE, fixedCodes.getValue(TYPE_PERIOD_CARE), s.periodCareChangedAt + s.periodCareHours * HOUR)
        if (s.remindCheckups) nextCheckupReminder(s, health, now)?.let { want(TYPE_CHECKUP, fixedCodes.getValue(TYPE_CHECKUP), it) }
        if (s.remindPeriod) {
            val summary = CycleTracker.summarize(health.cycleEntries, s.cycleLengthDays, s.periodLengthDays, Format.localDate(now))
            summary.nextPeriodStart?.let { nextStart ->
                val remindDate = nextStart.minusDays(s.periodReminderDaysBefore.coerceIn(0, 7).toLong())
                val at = remindDate.atTime(9, 0).atZone(zone()).toInstant().toEpochMilli()
                if (at > now) want(TYPE_PERIOD, fixedCodes.getValue(TYPE_PERIOD), at)
            }
        }
        health.reminders.mapNotNull { r -> CadenceSchedule.nextForReminder(r, now)?.let { r to it } }
            .minByOrNull { it.second }
            ?.let { (r, at) ->
                want(TYPE_CUSTOM_REMINDER, fixedCodes.getValue(TYPE_CUSTOM_REMINDER), at) {
                    putExtra(EXTRA_REMINDER_ID, r.id)
                    putExtra(EXTRA_SLOT, r.minuteOfDay)
                    putExtra(EXTRA_DAY, Format.localDate(at).toEpochDay())
                }
            }

        val am = context.getSystemService(AlarmManager::class.java)
        val allCodes = fixedCodes.values + FastingStages.all.indices.map { stageCode(it) }
        for (code in allCodes) {
            val target = wanted[code]
            if (target == null) {
                existing(context, code)?.let { am.cancel(it); it.cancel() }
            } else {
                val pi = PendingIntent.getBroadcast(context, code, target.second, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                set(context, am, target.first, pi)
            }
        }
    }

    fun medNudges(s: UserSettings, meds: List<MedicationEntity>, logs: List<MedLogEntity>, later: Map<String, Long>, now: Long): List<DoseNudges.Nudge> {
        val all = DoseNudges.all(meds, logs, later, Format.localDate(now), zone())
        return if (s.repeatMedReminders) all
        else all.filter { later[DoseNudges.key(it.med.id, it.day, it.slot)] == it.at }
    }

    private fun existing(context: Context, code: Int): PendingIntent? = PendingIntent.getBroadcast(
        context, code, Intent(context, ReminderReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
    )

    private fun set(context: Context, am: AlarmManager, at: Long, pi: PendingIntent) {
        try {
            if (canScheduleExact(context)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    private fun zone() = ZoneId.systemDefault()

    /** Due date at configured time; repeats per checkup cadence (daily/weekly/monthly/yearly) while overdue. */
    private fun nextCheckupReminder(s: UserSettings, health: HealthSchedule, now: Long): Long? {
        val first = Health.dueItems(health.labResults, health.reports, s.lastTested, s.trackedAreas?.let { HealthProfile.tracked(s) }).firstOrNull() ?: return null
        val h = s.checkupMinuteOfDay / 60
        val m = s.checkupMinuteOfDay % 60
        val atTime = { t: Long -> Format.localDate(t).atTime(h, m).atZone(zone()).toInstant().toEpochMilli() }
        val due = atTime(first.dueTime)
        if (due > now) return due
        return CadenceSchedule.nextOccurrence(s.checkupCadence, s.checkupMinuteOfDay, s.checkupDayOfWeek.toString(), s.checkupDayOfMonth, s.checkupMonthOfYear, now)
    }

    fun nextDaily(minuteOfDay: Int, now: Long): Long {
        val nowDt = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(now), zone())
        var dt = nowDt.toLocalDate().atTime(LocalTime.of(minuteOfDay / 60, minuteOfDay % 60))
        if (!dt.isAfter(nowDt)) dt = dt.plusDays(1)
        return dt.atZone(zone()).toInstant().toEpochMilli()
    }

    fun nextWeekly(dayOfWeek: Int, minuteOfDay: Int, now: Long): Long {
        val nowDt = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(now), zone())
        val time = LocalTime.of(minuteOfDay / 60, minuteOfDay % 60)
        var date = nowDt.toLocalDate().with(TemporalAdjusters.nextOrSame(DayOfWeek.of(dayOfWeek.coerceIn(1, 7))))
        if (!date.atTime(time).isAfter(nowDt)) date = date.plusWeeks(1)
        return date.atTime(time).atZone(zone()).toInstant().toEpochMilli()
    }

    fun nextWater(intervalHours: Int, now: Long): Long {
        val nowDt = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(now), zone())
        val step = intervalHours.coerceIn(1, 6).toLong()
        var date: LocalDate = nowDt.toLocalDate()
        repeat(2) {
            var t = date.atTime(WATER_DAY_START, 0)
            while (t.hour <= WATER_DAY_END && t.toLocalDate() == date) {
                if (t.isAfter(nowDt)) return t.atZone(zone()).toInstant().toEpochMilli()
                t = t.plusHours(step)
            }
            date = date.plusDays(1)
        }
        return date.atTime(WATER_DAY_START, 0).atZone(zone()).toInstant().toEpochMilli()
    }
}
