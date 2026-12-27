package com.sano.fasting.domain

data class FastingPlan(
    val id: String,
    val title: String,
    val name: String,
    val fastHours: Int,
    val eatHours: Int,
    val level: String,
    val description: String,
) {
    val targetMinutes: Int get() = fastHours * 60
}

object FastingPlans {
    val presets = listOf(
        FastingPlan("13_11", "13:11", "Circadian", 13, 11, "Beginner", "A gentle overnight fast that follows your natural body clock. Perfect place to start."),
        FastingPlan("14_10", "14:10", "Gentle", 14, 10, "Beginner", "Skip late-night snacking and push breakfast back a little. Easy to sustain."),
        FastingPlan("16_8", "16:8", "Leangains", 16, 8, "Popular", "The most popular plan: 16 hours fasting, 8-hour eating window. Usually means skipping breakfast."),
        FastingPlan("18_6", "18:6", "Focused", 18, 6, "Intermediate", "Longer time in the fat-burning zone with a 6-hour eating window, often two meals."),
        FastingPlan("20_4", "20:4", "Warrior", 20, 4, "Advanced", "A compact 4-hour eating window. Best once 16:8 and 18:6 feel easy."),
        FastingPlan("23_1", "23:1", "OMAD", 23, 1, "Advanced", "One meal a day. Demanding, so make that one meal nutrient-dense."),
        FastingPlan("36_12", "36h", "Monk fast", 36, 12, "Expert", "A full day and two nights. Occasional use only; hydrate and listen to your body."),
    )

    fun custom(hours: Int) = FastingPlan(
        "custom", "${hours}h", "Custom", hours, (24 - hours).coerceAtLeast(1), "Custom",
        "Your own fasting goal of $hours hours.",
    )

    fun resolve(id: String, customHours: Int): FastingPlan =
        presets.firstOrNull { it.id == id } ?: custom(customHours)
}
