package com.sano.fasting.notify

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.sano.fasting.SanoApp
import com.sano.fasting.data.durationMillis
import com.sano.fasting.domain.Format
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
                    "Have your last bite and a glass of water — your next ${s.plan.title} fast starts soon.",
                    "Start fast now", FastActionReceiver.ACTION_START,
                )
                AlarmScheduler.TYPE_FAST_START -> if (active == null) NotificationHelper.reminder(
                    context, 2, "Time to start your fast",
                    "Your ${s.plan.title} fast is scheduled for now. Tap Start and Sano will handle the rest.",
                    "Start fast", FastActionReceiver.ACTION_START,
                )
                AlarmScheduler.TYPE_FIRST_MEAL -> if (active == null) NotificationHelper.reminder(
                    context, 3, "Time to break your fast 🍽️", "Start with protein, fibre and healthy fats. Log your meal to keep your journal complete.",
                    "Log meal", FastActionReceiver.ACTION_OPEN_MEAL,
                )
                AlarmScheduler.TYPE_LAST_MEAL -> if (active == null) NotificationHelper.reminder(
                    context, 4, "Last meal reminder", "Plan your final meal of the day so your next fast starts on time.",
                    "Log meal", FastActionReceiver.ACTION_OPEN_MEAL,
                )
                AlarmScheduler.TYPE_WEIGH_IN -> NotificationHelper.reminder(
                    context, 5, "Weigh-in time ⚖️", "Step on the scale before breakfast for the most consistent results.",
                    "Log weight", FastActionReceiver.ACTION_OPEN_WEIGHT,
                )
                AlarmScheduler.TYPE_WATER -> {
                    val drunk = c.repository.waterTotalOn(LocalDate.now())
                    if (drunk < s.waterGoalMl) NotificationHelper.reminder(
                        context, 6, "Stay hydrated 💧",
                        "${Format.water(drunk, s.unitSystem)} of ${Format.water(s.waterGoalMl, s.unitSystem)} so far today." +
                            if (active != null) " Water keeps hunger in check while you fast (${Format.duration(active.durationMillis())} in)." else "",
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
