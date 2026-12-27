package com.sano.fasting.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.sano.fasting.MainActivity
import com.sano.fasting.R
import com.sano.fasting.data.FastEntity
import com.sano.fasting.data.UserSettings
import com.sano.fasting.data.durationMillis
import com.sano.fasting.data.MedicationEntity
import com.sano.fasting.data.ReminderEntity
import com.sano.fasting.data.targetMillis
import com.sano.fasting.domain.CadenceSchedule
import com.sano.fasting.domain.FastingPlans
import com.sano.fasting.domain.FastingStages
import com.sano.fasting.domain.Format
import com.sano.fasting.domain.ReminderKind

object NotificationHelper {
    const val CHANNEL_STATUS = "fasting_status"
    const val CHANNEL_ALERTS = "fasting_alerts"
    const val CHANNEL_REMINDERS = "reminders"
    const val CHANNEL_MEDS = "medications"
    const val CHANNEL_HEALTH = "health_checks"

    const val ID_ONGOING = 1
    const val ID_GOAL = 2
    const val ID_STAGE = 3
    const val ID_REMINDER_BASE = 10
    private const val ID_REFILL = 4101
    private const val ID_FAMILY = 4102
    const val ID_HEALTH = 40

    private const val BRAND_COLOR = 0xFF1E4038.toInt()

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannels(
            listOf(
                NotificationChannel(CHANNEL_STATUS, "Fasting timer", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Live timer while you fast"
                    setShowBadge(false)
                },
                NotificationChannel(CHANNEL_ALERTS, "Fasting milestones", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Goal reached and fasting stage alerts"
                },
                NotificationChannel(CHANNEL_REMINDERS, "Health reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Daily, weekly, monthly and yearly reminders for checks, vitals and habits"
                },
                NotificationChannel(CHANNEL_MEDS, "Medicine reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Reminders to take your medicines on time"
                },
                NotificationChannel(CHANNEL_HEALTH, "Lab tests & check-ups", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "When lab tests or check-ups are due"
                },
            )
        )
    }

    fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    @SuppressLint("MissingPermission")
    private fun post(context: Context, id: Int, builder: NotificationCompat.Builder) {
        if (!canNotify(context)) return
        try {
            NotificationManagerCompat.from(context).notify(id, builder.build())
        } catch (_: SecurityException) {
        }
    }

    fun cancel(context: Context, id: Int) = NotificationManagerCompat.from(context).cancel(id)

    fun openAppIntent(context: Context, action: String? = null, requestCode: Int = 0): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (action != null) this.action = action
        }
        return PendingIntent.getActivity(context, requestCode, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun base(context: Context, channel: String) = NotificationCompat.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_notification)
        .setColor(BRAND_COLOR)
        .setContentIntent(openAppIntent(context))
        .setAutoCancel(true)

    /** Live, silent notification showing the running fast with a system-rendered countdown. */
    fun updateOngoing(context: Context, settings: UserSettings, fast: FastEntity?) {
        if (fast == null || !settings.ongoingNotification) {
            cancel(context, ID_ONGOING); return
        }
        val now = System.currentTimeMillis()
        val elapsed = fast.durationMillis(now)
        val end = fast.startTime + fast.targetMillis
        val plan = FastingPlans.resolve(fast.planId, fast.targetMinutes / 60)
        val stage = FastingStages.current(elapsed)
        val reached = now >= end
        val pct = ((elapsed * 100) / fast.targetMillis.coerceAtLeast(1)).toInt().coerceIn(0, 100)
        val builder = base(context, CHANNEL_STATUS)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .addAction(0, "End fast", FastActionReceiver.pendingIntent(context, FastActionReceiver.ACTION_END))
        if (!reached) {
            builder.setContentTitle("Fasting · ${plan.title}")
                .setContentText("${stage.title} · goal at ${Format.time(end)}")
                .setWhen(end)
                .setChronometerCountDown(true)
                .setProgress(100, pct, false)
                .setSubText("$pct%")
        } else {
            builder.setContentTitle("Goal reached · ${Format.duration(elapsed)}")
                .setContentText("${stage.title} · end your fast whenever you're ready")
                .setWhen(fast.startTime)
                .setChronometerCountDown(false)
        }
        post(context, ID_ONGOING, builder)
    }

    fun goalReached(context: Context, fast: FastEntity) {
        val plan = FastingPlans.resolve(fast.planId, fast.targetMinutes / 60)
        post(context, ID_GOAL, base(context, CHANNEL_ALERTS)
            .setContentTitle("${plan.title} goal reached")
            .setContentText("Fantastic work. End your fast now or keep going.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .addAction(0, "End fast", FastActionReceiver.pendingIntent(context, FastActionReceiver.ACTION_END))
        )
    }

    fun goalSoon(context: Context, fast: FastEntity) {
        post(context, ID_GOAL, base(context, CHANNEL_ALERTS)
            .setContentTitle("30 minutes remaining")
            .setContentText("Your fasting goal is at ${Format.time(fast.startTime + fast.targetMillis)}. Almost there!")
        )
    }

    fun stage(context: Context, index: Int) {
        val stage = FastingStages.all.getOrNull(index) ?: return
        post(context, ID_STAGE, base(context, CHANNEL_ALERTS)
            .setContentTitle("${stage.startHour}h · ${stage.title}")
            .setContentText(stage.description)
            .setStyle(NotificationCompat.BigTextStyle().bigText(stage.description))
        )
    }

    fun medId(medId: Long, slot: Int) = 5000 + ((medId * 1440 + slot) % 100_000).toInt()

    fun medication(context: Context, med: MedicationEntity, day: Long, slot: Int, repeat: Boolean = false, last: Boolean = false) {
        val id = medId(med.id, slot)
        val text = listOf(med.dose, med.instructions).filter { it.isNotBlank() }.joinToString(" · ").ifEmpty { "Scheduled for ${Format.minuteOfDay(slot)}" } +
            if (last) "\nThis is the last reminder. If you missed it, check the leaflet or ask your pharmacist. Don't take a double dose." else ""
        val later = FastActionReceiver.medIntent(context, FastActionReceiver.ACTION_MED_LATER, med.id, day, slot)
        val taken = FastActionReceiver.medIntent(context, FastActionReceiver.ACTION_MED_TAKEN, med.id, day, slot)
        val skipped = FastActionReceiver.medIntent(context, FastActionReceiver.ACTION_MED_SKIPPED, med.id, day, slot)
        post(context, id, base(context, CHANNEL_MEDS)
            .setContentTitle(if (repeat) "Still due: ${med.name} (${Format.minuteOfDay(slot)})" else "Time for ${med.name}")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openAppIntent(context, MainActivity.ACTION_OPEN_MEDS, 33))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .addAction(0, "Taken", taken)
            .addAction(0, "In 10 min", later)
            .addAction(0, "Skip", skipped)
        )
    }

    /** Shown when a fast is started from a widget or notification before the safety questions were answered. */
    fun fastingCheck(context: Context) {
        val text = "Fasting isn't safe for everyone. Tap to answer one question before your first fast."
        post(context, ID_GOAL, base(context, CHANNEL_REMINDERS)
            .setContentTitle("Check before you fast")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openAppIntent(context, MainActivity.ACTION_TOGGLE_FAST, 36))
        )
    }

    fun refill(context: Context, meds: List<MedicationEntity>) {
        val lines = meds.joinToString("\n") { "${it.name}: ${com.sano.fasting.domain.Refills.label(it)}" }
        post(context, ID_REFILL, base(context, CHANNEL_MEDS)
            .setContentTitle(if (meds.size == 1) "Time to refill ${meds[0].name}" else "${meds.size} medicines are running low")
            .setContentText(lines.replace("\n", ", "))
            .setStyle(NotificationCompat.BigTextStyle().bigText(lines))
            .setContentIntent(openAppIntent(context, MainActivity.ACTION_OPEN_MEDS, 37))
        )
    }

    fun familySummary(context: Context) = post(context, ID_FAMILY, base(context, CHANNEL_REMINDERS)
        .setContentTitle("Your week is ready to share")
        .setContentText("Tap to check it, then send it to family.")
        .setContentIntent(openAppIntent(context, MainActivity.ACTION_OPEN_SUMMARY, 38))
    )

    fun checkupDue(context: Context, titles: List<String>) {
        if (titles.isEmpty()) return
        val title = if (titles.size == 1) "${titles.first()} due" else "${titles.size} health checks are due"
        val text = titles.joinToString(", ") + ". Book your tests and add the report to VitaSync when you have it."
        post(context, ID_HEALTH, base(context, CHANNEL_HEALTH)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openAppIntent(context, MainActivity.ACTION_OPEN_HEALTH, 34))
        )
    }

    fun customReminder(context: Context, reminder: ReminderEntity, isTest: Boolean = false) {
        val kind = ReminderKind.of(reminder.kind)
        val channel = if (kind == ReminderKind.TEST) CHANNEL_HEALTH else CHANNEL_REMINDERS
        val id = if (isTest) 4999 else 4000 + (reminder.id % 900).toInt()
        val cadenceText = CadenceSchedule.scheduleSummary(
            reminder.frequency, reminder.minuteOfDay, reminder.daysOfWeek, reminder.dayOfMonth, reminder.monthOfYear,
        )
        val body = buildString {
            if (isTest) append("[Test] ")
            append(kind.label)
            append(" · ")
            append(cadenceText)
            if (reminder.notes.isNotBlank()) append("\n${reminder.notes}")
        }
        val b = base(context, channel)
            .setContentTitle(reminder.title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openAppIntent(context, MainActivity.ACTION_OPEN_MEDS, 35))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
        if (!isTest && reminder.id > 0L) {
            b.addAction(0, "Mark done", FastActionReceiver.reminderDoneIntent(context, reminder.id))
        }
        post(context, id, b)
    }

    fun sendTestNotification(context: Context) {
        post(
            context,
            4998,
            base(context, CHANNEL_REMINDERS)
                .setContentTitle("VitaSync reminders are working")
                .setContentText("Your daily, weekly, monthly and yearly health and medicine alerts will appear like this.")
                .setStyle(NotificationCompat.BigTextStyle().bigText("Your daily, weekly, monthly and yearly health and medicine alerts will appear like this."))
                .setPriority(NotificationCompat.PRIORITY_HIGH),
        )
    }

    fun reminder(
        context: Context,
        slot: Int,
        title: String,
        text: String,
        actionLabel: String? = null,
        action: String? = null,
    ) {
        val b = base(context, CHANNEL_REMINDERS)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
        if (actionLabel != null && action != null) {
            // Opening a screen must use an activity PendingIntent directly (notification trampolines are blocked on Android 12+).
            val pi = when (action) {
                FastActionReceiver.ACTION_OPEN_MEAL -> openAppIntent(context, MainActivity.ACTION_LOG_MEAL, 31)
                FastActionReceiver.ACTION_OPEN_WEIGHT -> openAppIntent(context, MainActivity.ACTION_LOG_WEIGHT, 32)
                else -> FastActionReceiver.pendingIntent(context, action)
            }
            b.addAction(0, actionLabel, pi)
            if (action == FastActionReceiver.ACTION_OPEN_MEAL || action == FastActionReceiver.ACTION_OPEN_WEIGHT) b.setContentIntent(pi)
        }
        post(context, ID_REMINDER_BASE + slot, b)
    }
}
