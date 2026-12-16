package com.sano.fasting.domain

import com.sano.fasting.data.FastEntity
import com.sano.fasting.data.WaterEntity
import com.sano.fasting.data.WeightEntity
import com.sano.fasting.data.durationMillis
import com.sano.fasting.data.reachedGoal
import java.time.LocalDate

data class FastStats(
    val totalFasts: Int,
    val totalMillis: Long,
    val averageMillis: Long,
    val longestMillis: Long,
    val successRate: Int,
    val currentStreak: Int,
    val bestStreak: Int,
    val goalDays: Set<LocalDate>,
    val partialDays: Set<LocalDate>,
)

object Stats {
    fun compute(completed: List<FastEntity>, today: LocalDate = LocalDate.now(Format.zone())): FastStats {
        val durations = completed.map { it.durationMillis() }
        val goalDays = completed.filter { it.reachedGoal() }.map { Format.localDate(it.endTime!!) }.toSet()
        val partialDays = completed.filter { !it.reachedGoal() }.map { Format.localDate(it.endTime!!) }.toSet() - goalDays

        var current = 0
        var day = if (today in goalDays) today else today.minusDays(1)
        while (day in goalDays) { current++; day = day.minusDays(1) }

        var best = 0; var run = 0; var prev: LocalDate? = null
        for (d in goalDays.sorted()) {
            run = if (prev != null && prev.plusDays(1) == d) run + 1 else 1
            best = maxOf(best, run); prev = d
        }
        return FastStats(
            totalFasts = completed.size,
            totalMillis = durations.sum(),
            averageMillis = if (durations.isEmpty()) 0 else durations.sum() / durations.size,
            longestMillis = durations.maxOrNull() ?: 0,
            successRate = if (completed.isEmpty()) 0 else completed.count { it.reachedGoal() } * 100 / completed.size,
            currentStreak = current,
            bestStreak = best,
            goalDays = goalDays,
            partialDays = partialDays,
        )
    }

    /** Hours fasted on each of the given days, splitting fasts that cross midnight. */
    fun hoursPerDay(fasts: List<FastEntity>, days: List<LocalDate>, now: Long = System.currentTimeMillis()): List<Float> =
        days.map { d ->
            val from = Format.startOfDay(d); val to = Format.startOfDay(d.plusDays(1))
            fasts.sumOf { f ->
                val s = maxOf(f.startTime, from); val e = minOf(f.endTime ?: now, to)
                if (e > s) e - s else 0L
            } / 3_600_000f
        }

    fun waterStreak(water: List<WaterEntity>, goalMl: Int, today: LocalDate = LocalDate.now(Format.zone())): Int {
        val perDay = water.groupBy { Format.localDate(it.time) }.mapValues { e -> e.value.sumOf { it.ml } }
        var n = 0; var d = if ((perDay[today] ?: 0) >= goalMl) today else today.minusDays(1)
        while ((perDay[d] ?: 0) >= goalMl) { n++; d = d.minusDays(1) }
        return n
    }

    fun bestWaterStreak(water: List<WaterEntity>, goalMl: Int): Int {
        val days = water.groupBy { Format.localDate(it.time) }.filterValues { v -> v.sumOf { it.ml } >= goalMl }.keys.sorted()
        var best = 0; var run = 0; var prev: LocalDate? = null
        for (d in days) { run = if (prev != null && prev.plusDays(1) == d) run + 1 else 1; best = maxOf(best, run); prev = d }
        return best
    }

    fun weightLostKg(weights: List<WeightEntity>, startKg: Double?): Double {
        val first = startKg ?: weights.firstOrNull()?.kg ?: return 0.0
        val last = weights.lastOrNull()?.kg ?: return 0.0
        return (first - last).coerceAtLeast(0.0)
    }
}
