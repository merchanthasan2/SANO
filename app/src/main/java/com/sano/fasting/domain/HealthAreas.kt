package com.sano.fasting.domain

import com.sano.fasting.data.UserSettings

/** Sections of the "What do you want to track?" picker. */
enum class AreaGroup(val title: String, val subtitle: String) {
    DAILY("Everyday habits", "The rhythm of your day"),
    HEART("Heart & metabolism", "Readings you take at home"),
    LABS("Lab checks", "Know when you were last tested"),
    CARE("Care & records", "Medicines and check-up reports"),
}

/** Everything the app can track. */
enum class HealthArea(
    val key: String,
    val title: String,
    val iconName: String,
    val blurb: String,
    val group: AreaGroup,
) {
    FASTING("fasting", "Fasting", "timer", "Timer, stages & streaks", AreaGroup.DAILY),
    MEALS("meals", "Meal times", "meals", "Meals & eating window", AreaGroup.DAILY),
    WATER("water", "Water", "water", "Daily water goal", AreaGroup.DAILY),
    WEIGHT("weight", "Weight", "weight", "Weight, BMI & goal", AreaGroup.DAILY),
    MEASUREMENTS("measurements", "Measurements", "ruler", "Waist, hips & body fat", AreaGroup.DAILY),
    BLOOD_PRESSURE("bp", "Blood pressure", "heart", "Rated by standard ranges", AreaGroup.HEART),
    GLUCOSE("glucose", "Blood sugar", "glucose", "Readings, HbA1c and diabetes", AreaGroup.HEART),
    VITALS("vitals", "Pulse & oxygen", "pulse", "Heart rate, blood oxygen and temperature", AreaGroup.HEART),
    KETONES("ketones", "Ketones", "ketones", "See ketosis while fasting", AreaGroup.HEART),
    THYROID("thyroid", "Thyroid", "thyroid", "TSH, T3 & T4", AreaGroup.LABS),
    CHOLESTEROL("lipids", "Cholesterol", "lipids", "LDL, HDL & triglycerides", AreaGroup.LABS),
    ORGANS("organs", "Kidney & liver", "organs", "Creatinine, eGFR, ALT…", AreaGroup.LABS),
    VITAMINS("vitamins", "Vitamins & blood", "vitamins", "Vitamin D, B12, iron, Hb", AreaGroup.LABS),
    CYCLE("cycle", "Period & cycle", "cycle", "Period calendar, symptoms & predictions", AreaGroup.CARE),
    MEDICINES("meds", "Medicines", "meds", "Schedules & reminders", AreaGroup.CARE),
    CHECKUPS("checkups", "Check-ups & reports", "checkups", "Full body check-up files", AreaGroup.CARE);

    /** Lab groups whose results belong to this area. */
    val labGroups: Set<LabGroup>
        get() = when (this) {
            GLUCOSE -> setOf(LabGroup.DIABETES)
            THYROID -> setOf(LabGroup.THYROID)
            CHOLESTEROL -> setOf(LabGroup.LIPIDS)
            ORGANS -> setOf(LabGroup.KIDNEY, LabGroup.LIVER)
            VITAMINS -> setOf(LabGroup.BLOOD, LabGroup.VITAMINS)
            CHECKUPS -> setOf(LabGroup.INFLAMMATION, LabGroup.OTHER)
            else -> emptySet()
        }

    /** Vital types logged under this area. */
    val vitalTypes: Set<VitalType>
        get() = when (this) {
            BLOOD_PRESSURE -> setOf(VitalType.BLOOD_PRESSURE)
            GLUCOSE -> setOf(VitalType.GLUCOSE)
            VITALS -> setOf(VitalType.HEART_RATE, VitalType.SPO2, VitalType.TEMPERATURE)
            KETONES -> setOf(VitalType.KETONES)
            else -> emptySet()
        }

    /** Areas whose last test date the setup wizard asks for, so due-date reminders work from day one. */
    val asksLastTest: Boolean get() = group == AreaGroup.LABS || this == CHECKUPS || this == GLUCOSE

    companion object {
        fun of(key: String?): HealthArea? = entries.firstOrNull { it.key == key }
        fun forLabGroup(g: LabGroup): HealthArea = entries.firstOrNull { g in it.labGroups } ?: CHECKUPS
        fun forVital(t: VitalType): HealthArea = entries.first { t in it.vitalTypes }

        /** What a fresh install starts with: medicines first, then the readings most people keep. Fasting is only ever added by choice. */
        val CORE: Set<HealthArea> = setOf(MEDICINES, BLOOD_PRESSURE, GLUCOSE, WEIGHT, CHECKUPS)
    }
}

object HealthProfile {
    /**
     * The areas the person tracks. Before they have chosen (installs from before the wizard existed),
     * this is the fasting essentials plus every area that already holds data, so nothing disappears.
     */
    fun tracked(s: UserSettings, hasData: (HealthArea) -> Boolean = { false }): Set<HealthArea> =
        s.trackedAreas?.mapNotNull { HealthArea.of(it) }?.toSet()
            ?: (HealthArea.CORE + HealthArea.entries.filter(hasData))

    /** Answers for "When was your last … test?" and the date each one stands for (months ago). */
    val lastTestChoices: List<Pair<String, Double?>> = listOf(
        "Last 3 months" to 1.5,
        "3–6 months" to 4.5,
        "6–12 months" to 9.0,
        "Over a year" to 18.0,
        "Never / not sure" to null,
    )

    fun monthsAgo(months: Double, now: Long = System.currentTimeMillis()): Long = now - (months * 30.44 * 86_400_000L).toLong()
}
