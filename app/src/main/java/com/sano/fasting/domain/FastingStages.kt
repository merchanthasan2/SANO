package com.sano.fasting.domain

enum class StageKind { SUGAR_RISE, SUGAR_FALL, GLYCOGEN, FAT_BURN, KETOSIS, AUTOPHAGY, GROWTH_HORMONE, DEEP_RENEWAL }

data class FastingStage(
    val kind: StageKind,
    val startHour: Int,
    val title: String,
    val headline: String,
    val description: String,
)

object FastingStages {
    val all = listOf(
        FastingStage(StageKind.SUGAR_RISE, 0, "Blood sugar rises", "Digesting",
            "Your body is digesting your last meal. Blood sugar and insulin rise as nutrients are absorbed and stored."),
        FastingStage(StageKind.SUGAR_FALL, 4, "Blood sugar falls", "Settling",
            "Digestion winds down and insulin drops. Your body begins drawing on stored glycogen for energy."),
        FastingStage(StageKind.GLYCOGEN, 8, "Glycogen depletes", "Switching",
            "Liver glycogen stores run low. Your metabolism starts preparing to switch to fat as its main fuel."),
        FastingStage(StageKind.FAT_BURN, 12, "Fat burning", "Burning",
            "The metabolic switch: your body increasingly burns stored fat and begins producing ketones."),
        FastingStage(StageKind.KETOSIS, 18, "Ketosis", "Clarity",
            "Ketone levels climb. Many people notice steadier energy and sharper focus in this phase."),
        FastingStage(StageKind.AUTOPHAGY, 24, "Autophagy", "Renewal",
            "Cellular clean-up (autophagy) is thought to ramp up, recycling worn-out cell components."),
        FastingStage(StageKind.GROWTH_HORMONE, 48, "Growth hormone peak", "Repair",
            "Growth hormone levels can rise substantially, helping preserve lean muscle during the fast."),
        FastingStage(StageKind.DEEP_RENEWAL, 72, "Deep renewal", "Extended",
            "An extended fast. Only attempt with medical guidance; break it gently with a small meal."),
    )

    fun current(elapsedMillis: Long): FastingStage {
        val hours = elapsedMillis / 3_600_000.0
        return all.last { it.startHour <= hours }
    }

    fun next(elapsedMillis: Long): FastingStage? {
        val hours = elapsedMillis / 3_600_000.0
        return all.firstOrNull { it.startHour > hours }
    }

    const val DISCLAIMER = "Stage timings are general estimates and vary from person to person. VitaSync is not medical advice — " +
        "talk to a healthcare professional before fasting if you are pregnant, diabetic, underweight or take medication."
}
