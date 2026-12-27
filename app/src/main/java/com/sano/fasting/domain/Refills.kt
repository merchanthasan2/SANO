package com.sano.fasting.domain

import com.sano.fasting.data.MedicationEntity
import kotlin.math.floor

/** Works out how long the medicine someone has at home will last. */
object Refills {
    /** Warnings go out when this many days are left, and once more at each lower step. */
    val WARN_DAYS = listOf(7, 3, 1, 0)
    private const val AS_NEEDED_LOW_DOSES = 5

    fun dosesPerDay(m: MedicationEntity): Double {
        val times = Health.parseTimes(m.times).size
        return when (ReminderCadence.of(m.frequency)) {
            ReminderCadence.DAILY -> times.toDouble()
            ReminderCadence.WEEKLY -> times * CadenceSchedule.parseDaysOfWeek(m.daysOfWeek).size.coerceAtLeast(1) / 7.0
            ReminderCadence.MONTHLY -> times / 30.4
            ReminderCadence.QUARTERLY -> times / 91.3
            ReminderCadence.HALF_YEARLY -> times / 182.6
            ReminderCadence.YEARLY -> times / 365.25
            ReminderCadence.AS_NEEDED -> 0.0
        }
    }

    /** Full days the stock lasts; null when stock isn't counted or the medicine has no schedule. */
    fun daysLeft(m: MedicationEntity): Int? {
        val stock = m.stock ?: return null
        val perDay = dosesPerDay(m) * m.perDose
        return if (perDay <= 0.0) null else floor(stock / perDay + 1e-6).toInt()
    }

    fun isLow(m: MedicationEntity): Boolean {
        if (!m.active) return false
        val stock = m.stock ?: return false
        return daysLeft(m)?.let { it <= WARN_DAYS.first() } ?: (stock <= AS_NEEDED_LOW_DOSES * m.perDose)
    }

    /** The warning step a medicine is at (7, 3, 1 or 0 days), or null while there is enough. */
    fun step(m: MedicationEntity): Int? = if (!isLow(m)) null else (daysLeft(m) ?: if ((m.stock ?: 0.0) <= 0.0) 0 else WARN_DAYS.first())
        .let { d -> WARN_DAYS.last { d <= it } }

    fun label(m: MedicationEntity): String? {
        val stock = m.stock ?: return null
        val left = "${Health.number(stock, if (stock % 1.0 == 0.0) 0 else 1)} left"
        if (stock <= 0.0) return "None left"
        return when (val d = daysLeft(m)) {
            null -> left
            0 -> "$left · less than a day"
            1 -> "$left · about 1 day"
            else -> "$left · about $d days"
        }
    }
}
