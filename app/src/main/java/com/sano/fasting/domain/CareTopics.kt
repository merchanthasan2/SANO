package com.sano.fasting.domain

import com.sano.fasting.data.HealthProfileEntity

/** Care that depends on who the person is. Everyone can open every topic; the profile only decides which come first. */
enum class CareTopic(val key: String, val title: String, val subtitle: String) {
    WOMEN("women", "Women's health", "Periods, hygiene, pregnancy and menopause"),
    MEN("men", "Men's health", "Prostate, testicular and heart health"),
    SENIOR("senior", "Healthy ageing", "Steady on your feet, sharp eyes, up-to-date medicines");

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key }
    }
}

/** Something worth doing regularly. [cadence] is what the one-tap reminder uses. */
data class CareItem(
    val title: String,
    val detail: String,
    val icon: String,
    val cadence: ReminderCadence,
    val kind: ReminderKind = ReminderKind.HABIT,
    val minuteOfDay: Int = 10 * 60,
    /** Shown only for these life stages; empty means always. */
    val stages: Set<String> = emptySet(),
)

object LifeStage {
    const val PERIODS = "periods"
    const val PREGNANT = "pregnant"
    const val MENOPAUSE = "menopause"
}

object Care {
    const val NOTE = "General information, not medical advice. Which tests you need and how often depends on your age, history and country, so ask your doctor."

    fun relevant(p: HealthProfileEntity?, year: Int = java.time.LocalDate.now().year): List<CareTopic> {
        if (p == null) return emptyList()
        return buildList {
            if (p.isSenior(year)) add(CareTopic.SENIOR)
            if (p.sex == "female" || p.stages.isNotEmpty()) add(CareTopic.WOMEN)
            if (p.sex == "male") add(CareTopic.MEN)
        }
    }

    fun items(topic: CareTopic, stages: Set<String> = emptySet()): List<CareItem> =
        all.getValue(topic).filter { it.stages.isEmpty() || stages.isEmpty() || it.stages.any(stages::contains) }

    private val all: Map<CareTopic, List<CareItem>> = mapOf(
        CareTopic.WOMEN to listOf(
            CareItem("Check pad and tampon supplies", "Restock before your next period.", "pad", ReminderCadence.MONTHLY, stages = setOf(LifeStage.PERIODS)),
            CareItem("Breast awareness", "Know how yours normally look and feel. See a doctor about any lump, dimpling or discharge.", "womens_health", ReminderCadence.MONTHLY),
            CareItem("Cervical screening", "Ask when your next smear or HPV test is due. It's often every 3 to 5 years.", "checkup", ReminderCadence.YEARLY, ReminderKind.TEST),
            CareItem("Pregnancy appointment", "Bring your questions and your medicine list. Ask before starting or stopping any medicine.", "pregnancy", ReminderCadence.MONTHLY, ReminderKind.TEST, stages = setOf(LifeStage.PREGNANT)),
            CareItem("Iron and haemoglobin test", "Heavy periods and pregnancy can lower iron. Ask if you're often tired.", "lab", ReminderCadence.YEARLY, ReminderKind.TEST, stages = setOf(LifeStage.PERIODS, LifeStage.PREGNANT)),
            CareItem("Bone strength", "Bone loss speeds up after menopause. Ask about a bone density scan, calcium and vitamin D.", "bones", ReminderCadence.YEARLY, ReminderKind.TEST, stages = setOf(LifeStage.MENOPAUSE)),
            CareItem("Menopause review", "Hot flushes, sleep, mood and any bleeding after menopause are all worth raising.", "menopause", ReminderCadence.HALF_YEARLY, stages = setOf(LifeStage.MENOPAUSE)),
        ),
        CareTopic.MEN to listOf(
            CareItem("Know what's normal", "Notice any new lump, swelling or ache in a testicle, and see a doctor about it.", "mens_health", ReminderCadence.MONTHLY),
            CareItem("Prostate conversation", "From about 50, or 45 with a family history, ask your doctor whether a PSA test makes sense for you.", "prostate_check", ReminderCadence.YEARLY, ReminderKind.TEST),
            CareItem("Heart check", "Blood pressure and cholesterol, even when you feel well.", "heart_pressure", ReminderCadence.YEARLY, ReminderKind.TEST),
            CareItem("Strength and movement", "Muscle work on two days a week helps weight, sugar and mood.", "workout", ReminderCadence.WEEKLY),
            CareItem("How are you, really?", "Low mood, poor sleep or drinking more than you'd like are good reasons to talk to someone.", "family", ReminderCadence.MONTHLY),
        ),
        CareTopic.SENIOR to listOf(
            CareItem("Medicine review", "Ask your doctor or pharmacist to go through everything you take, including supplements.", "capsule_bottle", ReminderCadence.HALF_YEARLY, ReminderKind.TEST),
            CareItem("Balance practice", "Heel-to-toe walking or standing on one leg beside a counter, a few minutes at a time.", "steps", ReminderCadence.DAILY),
            CareItem("Home safety walk-through", "Loose rugs, dark stairs, slippery bathroom floors. Fix one thing each time.", "senior_care", ReminderCadence.QUARTERLY),
            CareItem("Eye test", "Good sight prevents falls and catches glaucoma and cataracts early.", "eyes", ReminderCadence.YEARLY, ReminderKind.TEST),
            CareItem("Hearing check", "Missing words in conversation is worth a test.", "checkup", ReminderCadence.YEARLY, ReminderKind.TEST),
            CareItem("Vaccines", "Ask which ones are due, such as flu, pneumonia or shingles.", "doctor", ReminderCadence.YEARLY, ReminderKind.TEST),
            CareItem("Foot check", "Look for cuts, blisters or colour changes, especially with diabetes.", "steps", ReminderCadence.WEEKLY),
            CareItem("Drink a glass of water", "Thirst fades with age. Follow your doctor's limit if you have one.", "water", ReminderCadence.DAILY, minuteOfDay = 11 * 60),
        ),
    )
}
