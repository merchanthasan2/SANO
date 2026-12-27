package com.sano.fasting.notify

import android.content.Context
import com.sano.fasting.data.MedicationEntity
import com.sano.fasting.domain.Refills

/** Remembers which refill warning was last given, so each step (7, 3, 1, 0 days) is announced once. Holds only row numbers. */
class RefillNotices(context: Context) {
    private val prefs = context.getSharedPreferences("refill_notices", Context.MODE_PRIVATE)

    /** Medicines that reached a new warning step since last time. */
    fun takeNew(meds: List<MedicationEntity>): List<MedicationEntity> {
        val edit = prefs.edit()
        val due = meds.filter { m ->
            val key = m.id.toString()
            val step = Refills.step(m)
            if (step == null) { edit.remove(key); return@filter false }
            val isNew = step < prefs.getInt(key, Int.MAX_VALUE)
            if (isNew) edit.putInt(key, step)
            isNew
        }
        edit.commit()
        return due
    }
}
