package com.sano.fasting.domain

import com.sano.fasting.data.FastEntity
import com.sano.fasting.data.UserSettings
import com.sano.fasting.data.WaterEntity
import com.sano.fasting.data.WeightEntity

enum class BadgeIcon { FIRST, FLAME, TROPHY, CLOCK, MOON, STAR, SCALE, TARGET, DROP, BOLT }

data class Achievement(
    val id: String,
    val title: String,
    val description: String,
    val icon: BadgeIcon,
    val progress: Float,
    val label: String,
) {
    val unlocked get() = progress >= 1f
}

object Achievements {
    fun compute(
        completed: List<FastEntity>,
        weights: List<WeightEntity>,
        water: List<WaterEntity>,
        settings: UserSettings,
    ): List<Achievement> {
        val stats = Stats.compute(completed)
        val totalHours = stats.totalMillis / 3_600_000.0
        val longestH = stats.longestMillis / 3_600_000.0
        val lost = Stats.weightLostKg(weights, settings.startWeightKg)
        val waterBest = Stats.bestWaterStreak(water, settings.waterGoalMl)
        val goalReached = settings.goalWeightKg?.let { goal ->
            val start = settings.startWeightKg ?: weights.firstOrNull()?.kg
            val last = weights.lastOrNull()?.kg
            if (start == null || last == null) 0f
            else if (start == goal) 1f
            else ((start - last) / (start - goal)).toFloat().coerceIn(0f, 1f)
        } ?: 0f

        fun count(n: Int, target: Int) = (n.toFloat() / target).coerceIn(0f, 1f)
        fun lbl(n: Number, target: Number, unit: String = "") = "${minOf(n.toDouble(), target.toDouble()).toInt()}/${target}$unit"

        return listOf(
            Achievement("first", "First step", "Complete your first fast", BadgeIcon.FIRST, count(stats.totalFasts, 1), lbl(stats.totalFasts, 1)),
            Achievement("streak3", "Warming up", "Reach your goal 3 days in a row", BadgeIcon.FLAME, count(stats.bestStreak, 3), lbl(stats.bestStreak, 3, "d")),
            Achievement("streak7", "On fire", "7-day goal streak", BadgeIcon.FLAME, count(stats.bestStreak, 7), lbl(stats.bestStreak, 7, "d")),
            Achievement("streak30", "Unstoppable", "30-day goal streak", BadgeIcon.TROPHY, count(stats.bestStreak, 30), lbl(stats.bestStreak, 30, "d")),
            Achievement("fasts10", "Habit builder", "Complete 10 fasts", BadgeIcon.STAR, count(stats.totalFasts, 10), lbl(stats.totalFasts, 10)),
            Achievement("fasts50", "Dedicated", "Complete 50 fasts", BadgeIcon.STAR, count(stats.totalFasts, 50), lbl(stats.totalFasts, 50)),
            Achievement("fasts100", "Centurion", "Complete 100 fasts", BadgeIcon.TROPHY, count(stats.totalFasts, 100), lbl(stats.totalFasts, 100)),
            Achievement("h18", "Into ketosis", "Fast for 18 hours", BadgeIcon.BOLT, (longestH / 18).toFloat().coerceIn(0f, 1f), "${minOf(longestH, 18.0).toInt()}/18h"),
            Achievement("h24", "Full day", "Fast for 24 hours", BadgeIcon.MOON, (longestH / 24).toFloat().coerceIn(0f, 1f), "${minOf(longestH, 24.0).toInt()}/24h"),
            Achievement("hours100", "100 hours", "Fast 100 hours in total", BadgeIcon.CLOCK, (totalHours / 100).toFloat().coerceIn(0f, 1f), lbl(totalHours, 100, "h")),
            Achievement("hours500", "500 hours", "Fast 500 hours in total", BadgeIcon.CLOCK, (totalHours / 500).toFloat().coerceIn(0f, 1f), lbl(totalHours, 500, "h")),
            Achievement("lost1", "First kilo", "Lose your first 1 kg", BadgeIcon.SCALE, (lost / 1.0).toFloat().coerceIn(0f, 1f), String.format("%.1f/1 kg", minOf(lost, 1.0))),
            Achievement("lost5", "Lighter", "Lose 5 kg", BadgeIcon.SCALE, (lost / 5.0).toFloat().coerceIn(0f, 1f), String.format("%.1f/5 kg", minOf(lost, 5.0))),
            Achievement("goal", "Goal crusher", "Reach your goal weight", BadgeIcon.TARGET, goalReached, "${(goalReached * 100).toInt()}%"),
            Achievement("water7", "Hydration hero", "Hit your water goal 7 days running", BadgeIcon.DROP, count(waterBest, 7), lbl(waterBest, 7, "d")),
        )
    }
}
