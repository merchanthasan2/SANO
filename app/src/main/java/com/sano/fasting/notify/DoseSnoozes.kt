package com.sano.fasting.notify

import android.content.Context
import com.sano.fasting.domain.DoseNudges
import java.time.LocalDate

/** Doses the person answered with "Later", and when to remind again. Holds only row numbers, never medicine names. */
class DoseSnoozes(context: Context) {
    private val prefs = context.getSharedPreferences("dose_snoozes", Context.MODE_PRIVATE)

    fun all(): Map<String, Long> = prefs.all.mapNotNull { (k, v) -> (v as? Long)?.let { k to it } }.toMap()

    fun later(medId: Long, day: Long, slot: Int, now: Long = System.currentTimeMillis()) {
        val oldest = LocalDate.now().minusDays(2).toEpochDay()
        prefs.edit().apply {
            prefs.all.keys.filter { (it.split('/').getOrNull(1)?.toLongOrNull() ?: 0L) < oldest }.forEach(::remove)
            putLong(DoseNudges.key(medId, day, slot), now + DoseNudges.INTERVAL_MS)
        }.commit()
    }
}
