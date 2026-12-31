package com.sano.fasting.domain

import com.sano.fasting.data.HealthProfileEntity
import com.sano.fasting.data.ReminderEntity
import java.time.LocalDate

/** Turns the answers from the setup questions into reminders and things to track. */
object ProfilePlan {
    const val BP = "Blood pressure check"
    const val BP_EVENING = "Evening blood pressure check"
    const val SUGAR = "Blood sugar check"
    const val SUGAR_EVENING = "Evening blood sugar check"
    const val EXERCISE = "Time to move"
    const val DOCTOR = "Doctor visit"
    /** Stands for "twice a day" in a times-a-week answer. */
    const val TWICE_DAILY = 14

    /** Spreads [timesPerWeek] over the week, as ISO weekdays. */
    fun days(timesPerWeek: Int): List<Int> = when (timesPerWeek) {
        1 -> listOf(1)
        2 -> listOf(1, 4)
        3 -> listOf(1, 3, 5)
        4 -> listOf(1, 3, 5, 7)
        5 -> listOf(1, 2, 3, 4, 5)
        6 -> listOf(1, 2, 3, 4, 5, 6)
        else -> listOf(1, 2, 3, 4, 5, 6, 7)
    }

    private fun check(title: String, perWeek: Int, minute: Int, kind: ReminderKind) = ReminderEntity(
        title = title, kind = kind.key, minuteOfDay = minute,
        frequency = if (perWeek >= 7) "daily" else "weekly", daysOfWeek = CadenceSchedule.daysOfWeekCsv(days(perWeek)),
    )

    fun reminders(p: HealthProfileEntity, today: LocalDate = LocalDate.now()): List<ReminderEntity> = buildList {
        fun checks(perWeek: Int?, title: String, evening: String, morning: Int) {
            if (perWeek == null || perWeek <= 0) return
            add(check(title, perWeek, morning, ReminderKind.VITAL))
            if (perWeek >= TWICE_DAILY) add(check(evening, 7, 19 * 60, ReminderKind.VITAL))
        }
        checks(p.bpPerWeek, BP, BP_EVENING, 8 * 60 + 30)
        checks(p.sugarPerWeek, SUGAR, SUGAR_EVENING, 7 * 60 + 30)
        if ((p.workoutsPerWeek ?: 0) > 0) add(check(EXERCISE, p.workoutsPerWeek!!, 17 * 60 + 30, ReminderKind.HABIT))
        val yesterday = today.minusDays(1)
        if (p.doctorVisits.isNotEmpty()) add(
            // Counted from yesterday, so the first one comes an interval from now and not later today.
            ReminderEntity(title = DOCTOR, kind = ReminderKind.TEST.key, frequency = p.doctorVisits, minuteOfDay = 10 * 60,
                dayOfMonth = yesterday.dayOfMonth, monthOfYear = yesterday.monthValue, notes = "Book your next visit"),
        )
    }

    /**
     * What to save and delete after the answers changed from [before] to [after]. Only reminders whose answer changed are touched,
     * so times someone adjusted by hand survive.
     */
    fun changes(before: HealthProfileEntity?, after: HealthProfileEntity, existing: List<ReminderEntity>, today: LocalDate = LocalDate.now()): Pair<List<ReminderEntity>, List<ReminderEntity>> {
        val old = before?.let { reminders(it, today) }.orEmpty().associateBy { it.title }
        val new = reminders(after, today).associateBy { it.title }
        val save = new.values.filter { it != old[it.title] }.map { n ->
            existing.firstOrNull { it.title == n.title }?.let { e -> n.copy(id = e.id, minuteOfDay = e.minuteOfDay, notes = e.notes.ifBlank { n.notes }) } ?: n
        }
        val delete = (old.keys - new.keys).mapNotNull { t -> existing.firstOrNull { it.title == t } }
        return save to delete
    }

    fun areas(p: HealthProfileEntity, takesMedicines: Boolean, tracksFasting: Boolean): Set<HealthArea> = buildSet {
        add(HealthArea.WEIGHT); add(HealthArea.SLEEP); add(HealthArea.CHECKUPS)
        if (takesMedicines) add(HealthArea.MEDICINES)
        val c = p.conditionSet
        if ((p.bpPerWeek ?: 0) > 0 || "bp" in c || "heart" in c) add(HealthArea.BLOOD_PRESSURE)
        if ((p.sugarPerWeek ?: 0) > 0 || "diabetes" in c) add(HealthArea.GLUCOSE)
        if ("heart" in c || "lungs" in c) add(HealthArea.VITALS)
        if ("thyroid" in c) add(HealthArea.THYROID)
        if ("cholesterol" in c || "heart" in c) add(HealthArea.CHOLESTEROL)
        if ("kidney" in c) add(HealthArea.ORGANS)
        if (LifeStage.PERIODS in p.stages) add(HealthArea.CYCLE)
        if (tracksFasting) add(HealthArea.FASTING)
    }

    val conditions: List<Pair<String, String>> = listOf(
        "bp" to "High blood pressure", "diabetes" to "Diabetes", "heart" to "Heart condition", "cholesterol" to "High cholesterol",
        "thyroid" to "Thyroid", "kidney" to "Kidney or liver", "lungs" to "Asthma or lungs", "joints" to "Joints or bones",
    )
    fun conditionNames(p: HealthProfileEntity) = conditions.filter { it.first in p.conditionSet }.joinToString(", ") { it.second }
}
