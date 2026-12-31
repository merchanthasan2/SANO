package com.sano.fasting.notify

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.sano.fasting.SanoApp
import com.sano.fasting.domain.CadenceSchedule
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.Health
import com.sano.fasting.domain.HealthProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate

private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

private fun BroadcastReceiver.runAsync(block: suspend () -> Unit) {
    val pending = goAsync()
    receiverScope.launch {
        try { block() } finally { pending.finish() }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as SanoApp
        val type = intent.getStringExtra(AlarmScheduler.EXTRA_TYPE) ?: return
        runAsync {
            val c = app.container
            val s = c.settings.current()
            val active = c.repository.getActiveFast()
            when (type) {
                AlarmScheduler.TYPE_FAST_END -> if (active != null && s.remindFastEnd) NotificationHelper.goalReached(context, active)
                AlarmScheduler.TYPE_FAST_END_SOON -> if (active != null && s.remindFastEnd) NotificationHelper.goalSoon(context, active)
                AlarmScheduler.TYPE_STAGE -> if (active != null && s.remindStages) {
                    NotificationHelper.stage(context, intent.getIntExtra(AlarmScheduler.EXTRA_STAGE, -1))
                }
                AlarmScheduler.TYPE_EATING_CLOSING -> if (active == null) NotificationHelper.reminder(
                    context, 1, "Eating window closes in 30 min",
                    "Have your last bite and a glass of water. Your next ${s.plan.title} fast starts soon.",
                    "Start fast now", FastActionReceiver.ACTION_START,
                )
                AlarmScheduler.TYPE_FAST_START -> if (active == null) NotificationHelper.reminder(
                    context, 2, "Time to start your fast",
                    "Your ${s.plan.title} fast is scheduled for now. Tap Start and VitaSync will handle the rest.",
                    "Start fast", FastActionReceiver.ACTION_START,
                )
                AlarmScheduler.TYPE_FIRST_MEAL -> NotificationHelper.reminder(
                    context, 3, "Meal & nutrition log", "Log your meal to keep your daily health journal up to date.",
                    "Log meal", FastActionReceiver.ACTION_OPEN_MEAL,
                )
                AlarmScheduler.TYPE_LAST_MEAL -> NotificationHelper.reminder(
                    context, 4, "Evening meal check-in", "Record your evening meal or nutrition notes for today.",
                    "Log meal", FastActionReceiver.ACTION_OPEN_MEAL,
                )
                AlarmScheduler.TYPE_BEDTIME -> if (s.remindBedtime) NotificationHelper.reminder(
                    context, 8, "Time to wind down",
                    "Bed in about 30 minutes keeps your sleep regular. Aim for ${com.sano.fasting.domain.Analytics.minutes(s.sleepGoalMinutes)} tonight.",
                )
                AlarmScheduler.TYPE_WEIGH_IN -> NotificationHelper.reminder(
                    context, 5, "Weigh-in reminder", "Step on the scale for consistent weight tracking.",
                    "Log weight", FastActionReceiver.ACTION_OPEN_WEIGHT,
                )
                AlarmScheduler.TYPE_MEDS -> if (s.remindMeds) {
                    val slot = intent.getIntExtra(AlarmScheduler.EXTRA_SLOT, -1)
                    val day = intent.getLongExtra(AlarmScheduler.EXTRA_DAY, LocalDate.now().toEpochDay())
                    val due = Health.dosesOn(LocalDate.ofEpochDay(day), c.repository.getMeds().filter { it.remind }, c.repository.medLogsFor(day))
                        .filter { it.slot == slot && it.log == null }
                    due.forEach { NotificationHelper.medication(context, it.med, day, slot) }
                }
                AlarmScheduler.TYPE_MED_REPEAT -> if (s.remindMeds) {
                    val at = intent.getLongExtra(AlarmScheduler.EXTRA_AT, 0L)
                    val meds = c.repository.getMeds()
                    val today = Format.localDate(at).toEpochDay()
                    val logs = c.repository.medLogsFor(today - 1) + c.repository.medLogsFor(today)
                    AlarmScheduler.medNudges(s, meds, logs, DoseSnoozes(context).all(), at).filter { it.at == at }.forEach {
                        NotificationHelper.medication(context, it.med, it.day, it.slot, repeat = true, last = it.last && s.repeatMedReminders)
                    }
                }
                AlarmScheduler.TYPE_REFILL -> if (s.remindRefills) {
                    RefillNotices(context).takeNew(c.repository.getMeds()).takeIf { it.isNotEmpty() }?.let { NotificationHelper.refill(context, it) }
                }
                AlarmScheduler.TYPE_FAMILY_SUMMARY -> if (s.remindFamilySummary) NotificationHelper.familySummary(context)
                AlarmScheduler.TYPE_PERIOD_CARE -> NotificationHelper.reminder(
                    // Worded so it gives nothing away on a lock screen.
                    context, 8, "Time to freshen up", "It has been ${s.periodCareHours} hours.", "Done", FastActionReceiver.ACTION_PERIOD_CARE,
                )
                AlarmScheduler.TYPE_CHECKUP -> if (s.remindCheckups) {
                    val now = System.currentTimeMillis()
                    val due = Health.dueItems(c.repository.getLabs(), c.repository.getReports(), s.lastTested, s.trackedAreas?.let { HealthProfile.tracked(s) }).filter { it.dueTime <= now + 86_400_000L }
                    if (due.isNotEmpty()) {
                        NotificationHelper.checkupDue(context, due.map { it.title })
                        c.settings.update { it.copy(lastCheckupReminderAt = now) }
                    }
                }
                AlarmScheduler.TYPE_CUSTOM_REMINDER -> {
                    val reminderId = intent.getLongExtra(AlarmScheduler.EXTRA_REMINDER_ID, -1L)
                    val slot = intent.getIntExtra(AlarmScheduler.EXTRA_SLOT, -1)
                    val day = intent.getLongExtra(AlarmScheduler.EXTRA_DAY, LocalDate.now().toEpochDay())
                    val date = LocalDate.ofEpochDay(day)
                    val now = System.currentTimeMillis()
                    val due = c.repository.getReminders().filter { r ->
                        r.enabled && (
                            r.id == reminderId || (
                                r.minuteOfDay == slot &&
                                    CadenceSchedule.isScheduledOn(date, r.frequency, r.daysOfWeek, r.dayOfMonth, r.monthOfYear)
                                )
                            )
                    }
                    due.forEach { r ->
                        NotificationHelper.customReminder(context, r)
                        c.repository.markReminderNotified(r.id, now)
                    }
                }
                AlarmScheduler.TYPE_PERIOD -> if (s.remindPeriod && com.sano.fasting.domain.CycleAccess.allowed(c.repository.getProfile()?.sex, s)) {
                    val summary = com.sano.fasting.domain.CycleTracker.summarize(
                        c.repository.getCycleEntries(), s.cycleLengthDays, s.periodLengthDays,
                    )
                    val msg = when (val days = summary.daysUntilNextPeriod) {
                        null -> "Log your cycle status in VitaSync."
                        0 -> "Your next period is expected to start today."
                        1 -> "Your next period is expected tomorrow."
                        else -> if (days < 0) "Your period is ${-days} day${if (days == -1) "" else "s"} later than average."
                        else "Your next period is expected in $days days."
                    }
                    NotificationHelper.reminder(context, 7, "Period & cycle update", msg)
                }
                AlarmScheduler.TYPE_WATER -> {
                    val drunk = c.repository.waterTotalOn(LocalDate.now())
                    if (drunk < s.waterGoalMl || s.waterCadence != "daily") NotificationHelper.reminder(
                        context, 6, "Time for water",
                        "${Format.water(drunk, s.unitSystem)} of ${Format.water(s.waterGoalMl, s.unitSystem)} so far today.",
                        "+${Format.water(s.glassSizeMl, s.unitSystem)}", FastActionReceiver.ACTION_ADD_WATER,
                    )
                }
            }
            c.controller.sync()
        }
    }
}

/** Handles notification / widget action buttons. */
class FastActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as SanoApp
        val action = intent.action ?: return
        runAsync {
            val c = app.container
            when (action) {
                ACTION_START -> c.controller.startFast()
                ACTION_END -> c.controller.endFast()
                ACTION_TOGGLE -> c.controller.toggleFast()
                ACTION_ADD_WATER -> c.controller.addWater()
                ACTION_PERIOD_CARE -> {
                    c.settings.update { it.copy(periodCareChangedAt = System.currentTimeMillis()) }
                    NotificationHelper.cancel(context, NotificationHelper.ID_REMINDER_BASE + 8)
                }
                ACTION_MED_TAKEN, ACTION_MED_SKIPPED, ACTION_MED_LATER -> {
                    val medId = intent.getLongExtra(EXTRA_MED, -1)
                    val day = intent.getLongExtra(EXTRA_DAY, -1)
                    val slot = intent.getIntExtra(EXTRA_SLOT, -1)
                    if (medId >= 0 && day >= 0 && slot >= 0) {
                        if (action == ACTION_MED_LATER) DoseSnoozes(context).later(medId, day, slot)
                        else c.repository.setDose(medId, day, slot, action == ACTION_MED_TAKEN)
                        NotificationHelper.cancel(context, NotificationHelper.medId(medId, slot))
                        c.controller.sync()
                    }
                    return@runAsync
                }
                ACTION_REMINDER_DONE -> {
                    val reminderId = intent.getLongExtra(EXTRA_REMINDER, -1)
                    if (reminderId >= 0) {
                        c.repository.markReminderDone(reminderId)
                        NotificationHelper.cancel(context, 4000 + (reminderId % 900).toInt())
                    }
                    return@runAsync
                }
            }
            for (slot in 1..6) NotificationHelper.cancel(context, NotificationHelper.ID_REMINDER_BASE + slot)
            if (action == ACTION_END) NotificationHelper.cancel(context, NotificationHelper.ID_GOAL)
        }
    }

    companion object {
        const val ACTION_START = "com.sano.fasting.START_FAST"
        const val ACTION_END = "com.sano.fasting.END_FAST"
        const val ACTION_TOGGLE = "com.sano.fasting.TOGGLE_FAST"
        const val ACTION_ADD_WATER = "com.sano.fasting.ADD_WATER"
        const val ACTION_OPEN_MEAL = "com.sano.fasting.OPEN_MEAL"
        const val ACTION_OPEN_WEIGHT = "com.sano.fasting.OPEN_WEIGHT"
        const val ACTION_MED_TAKEN = "com.sano.fasting.MED_TAKEN"
        const val ACTION_MED_SKIPPED = "com.sano.fasting.MED_SKIPPED"
        const val ACTION_MED_LATER = "com.sano.fasting.MED_LATER"
        const val ACTION_PERIOD_CARE = "com.sano.fasting.PERIOD_CARE"
        const val ACTION_REMINDER_DONE = "com.sano.fasting.REMINDER_DONE"
        private const val EXTRA_MED = "med"
        private const val EXTRA_DAY = "day"
        private const val EXTRA_SLOT = "slot"
        private const val EXTRA_REMINDER = "reminder"

        fun reminderDoneIntent(context: Context, reminderId: Long): PendingIntent {
            val intent = Intent(context, FastActionReceiver::class.java).setAction(ACTION_REMINDER_DONE)
                .setData(android.net.Uri.parse("sano://reminder/$reminderId"))
                .putExtra(EXTRA_REMINDER, reminderId)
            return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }

        fun medIntent(context: Context, action: String, medId: Long, day: Long, slot: Int): PendingIntent {
            val intent = Intent(context, FastActionReceiver::class.java).setAction(action)
                .setData(android.net.Uri.parse("sano://dose/$medId/$day/$slot"))
                .putExtra(EXTRA_MED, medId).putExtra(EXTRA_DAY, day).putExtra(EXTRA_SLOT, slot)
            return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }

        fun pendingIntent(context: Context, action: String): PendingIntent {
            val intent = Intent(context, FastActionReceiver::class.java).setAction(action)
            return PendingIntent.getBroadcast(context, action.hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as SanoApp
        runAsync {
            app.container.controller.sync()
            app.container.backups.scheduleAutoBackup(app.container.settings.current())
        }
    }
}
