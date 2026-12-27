package com.sano.fasting.ui.setup

import com.sano.fasting.data.EmergencyCardEntity
import com.sano.fasting.data.HealthProfileEntity
import com.sano.fasting.data.UnitSystem
import com.sano.fasting.data.UserSettings
import com.sano.fasting.domain.GlucoseUnit
import com.sano.fasting.domain.HealthArea
import com.sano.fasting.domain.HealthProfile
import com.sano.fasting.domain.LifeStage
import com.sano.fasting.ui.ProfileAnswers
import com.sano.fasting.ui.theme.Hue
import kotlinx.serialization.Serializable
import java.time.LocalDate

/** Parts of the setup; the progress bar shows one segment for each. */
enum class Chapter(val title: String, val hue: Hue) { YOU("About you", Hue.SENIOR), HEALTH("Health", Hue.BODY), ROUTINE("Routine", Hue.HEART), SAFETY("Safety", Hue.MEDICINES) }

/** One question per screen. */
enum class Question(val chapter: Chapter, val hue: Hue, val icon: String) {
    WHO(Chapter.YOU, Hue.SENIOR, "family"),
    NAME(Chapter.YOU, Hue.MEDICINES, "person"),
    BORN(Chapter.YOU, Hue.FOOD, "today"),
    SEX(Chapter.YOU, Hue.LABS, "health"),
    STAGES(Chapter.YOU, Hue.WOMEN, "womens_health"),
    LAST_PERIOD(Chapter.YOU, Hue.WOMEN, "cycle"),
    CYCLE_LENGTH(Chapter.YOU, Hue.WOMEN, "cycle"),
    HEIGHT(Chapter.HEALTH, Hue.BODY, "height"),
    WEIGHT(Chapter.HEALTH, Hue.BODY, "weight"),
    CONDITIONS(Chapter.HEALTH, Hue.HEART, "health"),
    ALLERGIES(Chapter.HEALTH, Hue.EMERGENCY, "emergency"),
    MEDICINES(Chapter.HEALTH, Hue.MEDICINES, "capsule_bottle"),
    PRESSURE(Chapter.ROUTINE, Hue.HEART, "heart_pressure"),
    SUGAR(Chapter.ROUTINE, Hue.SUGAR, "blood_sugar"),
    SUGAR_UNIT(Chapter.ROUTINE, Hue.SUGAR, "blood_sugar"),
    EXERCISE(Chapter.ROUTINE, Hue.STEPS, "workout"),
    DOCTOR(Chapter.ROUTINE, Hue.LABS, "doctor"),
    CHECKUP(Chapter.ROUTINE, Hue.LABS, "checkup"),
    CONTACT(Chapter.SAFETY, Hue.EMERGENCY, "emergency"),
    LOOK(Chapter.SAFETY, Hue.SENIOR, "simple_mode"),
    REMINDERS(Chapter.SAFETY, Hue.MEDICINES, "reminder"),
}

/** Answers so far. Null or empty means not answered. */
@Serializable
data class Draft(
    val forWhom: String = "me",
    val name: String = "",
    val birthYear: Int? = null,
    val sex: String = "",
    val stages: Set<String> = emptySet(),
    val lastPeriodDaysAgo: Int? = null,
    val cycleLength: Int = 28,
    val units: UnitSystem = UnitSystem.METRIC,
    val heightCm: Double? = null,
    val weightKg: Double? = null,
    val conditions: Set<String> = emptySet(),
    val allergies: String = "",
    val takesMedicines: Boolean? = null,
    val bpPerWeek: Int? = null,
    val sugarPerWeek: Int? = null,
    val glucoseUnit: GlucoseUnit = GlucoseUnit.MG_DL,
    val workoutsPerWeek: Int? = null,
    /** "" means "only when needed"; null means not answered. */
    val doctorVisits: String? = null,
    /** -1 means never or not sure. */
    val checkupMonthsAgo: Double? = null,
    val contactName: String = "",
    val contactPhone: String = "",
    val simple: Boolean = false,
) {
    val other get() = forWhom == "other"

    /** The questions that apply, in order. Later answers can add or remove some. */
    fun questions(hasCycleData: Boolean = false, canAskNotifications: Boolean = true): List<Question> = Question.entries.filter { q ->
        when (q) {
            Question.STAGES -> sex == "female" || sex == "other"
            Question.LAST_PERIOD, Question.CYCLE_LENGTH -> LifeStage.PERIODS in stages && LifeStage.PREGNANT !in stages && !hasCycleData
            Question.SUGAR_UNIT -> (sugarPerWeek ?: 0) > 0
            Question.REMINDERS -> canAskNotifications
            else -> true
        }
    }

    fun profile(before: HealthProfileEntity?) = (before ?: HealthProfileEntity()).copy(
        forWhom = forWhom, birthYear = birthYear, sex = sex,
        lifeStages = if (sex == "female" || sex == "other") stages.sorted().joinToString(",") else "",
        conditions = conditions.sorted().joinToString(","), workoutsPerWeek = workoutsPerWeek, bpPerWeek = bpPerWeek, sugarPerWeek = sugarPerWeek,
        doctorVisits = doctorVisits.orEmpty(),
    )

    fun answers(s: UserSettings, before: HealthProfileEntity?, card: EmergencyCardEntity?, today: LocalDate = LocalDate.now()) = ProfileAnswers(
        profile = profile(before),
        settings = s.copy(
            name = name, unitSystem = units, heightCm = heightCm, glucoseUnit = glucoseUnit, simpleMode = simple, cycleLengthDays = cycleLength,
            lastTested = checkupMonthsAgo?.takeIf { it >= 0 }?.let { s.lastTested + (HealthArea.CHECKUPS.key to HealthProfile.monthsAgo(it)) } ?: s.lastTested,
        ),
        emergency = (card ?: EmergencyCardEntity()).let {
            it.copy(name = it.name.ifBlank { name.trim() }, allergies = allergies.trim(), contactName = contactName.trim(), contactPhone = contactPhone.trim())
        },
        weightKg = weightKg,
        lastPeriodStart = if (Question.LAST_PERIOD in questions()) lastPeriodDaysAgo?.let { today.minusDays(it.toLong()) } else null,
    )

    companion object {
        /** Starts from what is already known, so running setup again only means changing what is different. */
        fun from(s: UserSettings, p: HealthProfileEntity?, card: EmergencyCardEntity?, weightKg: Double?, hasMedicines: Boolean) = Draft(
            forWhom = p?.forWhom ?: "me", name = s.name, birthYear = p?.birthYear, sex = p?.sex.orEmpty(), stages = p?.stages.orEmpty(),
            cycleLength = s.cycleLengthDays, units = s.unitSystem, heightCm = s.heightCm, weightKg = weightKg, conditions = p?.conditionSet.orEmpty(),
            allergies = card?.allergies.orEmpty(), takesMedicines = if (hasMedicines) true else null, bpPerWeek = p?.bpPerWeek, sugarPerWeek = p?.sugarPerWeek,
            glucoseUnit = s.glucoseUnit, workoutsPerWeek = p?.workoutsPerWeek, doctorVisits = p?.doctorVisits,
            contactName = card?.contactName.orEmpty(), contactPhone = card?.contactPhone.orEmpty(), simple = s.simpleMode,
        )
    }
}
