package com.sano.fasting.domain

import com.sano.fasting.data.SleepEntity
import java.time.Instant
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class StageAverages(val deep: Int, val rem: Int, val light: Int, val awake: Int, val nights: Int)

data class SleepSummary(
    val nights: Int,
    val averageMin: Int,
    val debtMin: Int,
    val consistency: Int?,
    val bedtime: Int?,
    val wake: Int?,
    val stages: StageAverages?,
    val best: Pair<LocalDate, Int>?,
    val worst: Pair<LocalDate, Int>?,
    val rested: Double?,
)

object SleepStats {
    private val zone get() = Format.zone()

    private fun minuteOfDay(t: Long): Int = Instant.ofEpochMilli(t).atZone(zone).let { it.hour * 60 + it.minute }

    /** A short daytime session that is not the main night. */
    fun isNap(s: SleepEntity): Boolean {
        val startMin = minuteOfDay(s.start)
        return s.end - s.start < 3 * 3_600_000L && startMin in 9 * 60 until 19 * 60
    }

    /** Minutes asleep for each night, by the date woken up. Naps are left out; split nights are added together. */
    fun nights(sleep: List<SleepEntity>): Map<LocalDate, Int> =
        sleep.filter { !isNap(it) && it.end > it.start }.groupBy { Format.localDate(it.end) }
            .mapValues { (_, ss) -> ss.sumOf { it.minutes.coerceAtLeast(0) } }.toSortedMap()

    /** The average clock time of a set of minute-of-day values, handling the wrap at midnight. */
    fun circularMean(minutes: List<Int>): Int? {
        if (minutes.isEmpty()) return null
        val angles = minutes.map { it / 1440.0 * 2 * Math.PI }
        val a = atan2(angles.sumOf { sin(it) }, angles.sumOf { cos(it) })
        return ((a / (2 * Math.PI) * 1440).roundToInt() + 1440) % 1440
    }

    private fun circularSpread(minutes: List<Int>): Double {
        val mean = circularMean(minutes) ?: return 0.0
        val diffs = minutes.map { m -> val d = abs(m - mean) % 1440; minOf(d, 1440 - d).toDouble() }
        return sqrt(diffs.sumOf { it * it } / diffs.size)
    }

    /**
     * How regular bed and wake times are, 0–100, over the last [days] nights: 100 when they never move,
     * 0 when they wander by 90 minutes or more. Needs 5 nights.
     */
    fun consistency(sleep: List<SleepEntity>, days: Int = 14, today: LocalDate = LocalDate.now()): Int? {
        val recent = mainSessions(sleep, days, today)
        if (recent.size < 5) return null
        val spread = (circularSpread(recent.map { minuteOfDay(it.start) }) + circularSpread(recent.map { minuteOfDay(it.end) })) / 2
        return (100 - spread / 90 * 100).roundToInt().coerceIn(0, 100)
    }

    /** The longest session of each night in the window. */
    private fun mainSessions(sleep: List<SleepEntity>, days: Int, today: LocalDate): List<SleepEntity> {
        val from = today.minusDays(days.toLong())
        return sleep.filter { !isNap(it) && Format.localDate(it.end).let { d -> d.isAfter(from) && !d.isAfter(today) } }
            .groupBy { Format.localDate(it.end) }.values.map { ss -> ss.maxBy { it.end - it.start } }
    }

    /** Minutes short of the goal over the last 7 nights; nights over the goal do not pay it back. */
    fun debt(sleep: List<SleepEntity>, goalMin: Int, today: LocalDate = LocalDate.now(), days: Int = 7): Int {
        val n = nights(sleep)
        return (0 until days).sumOf { i -> n[today.minusDays(i.toLong())]?.let { (goalMin - it).coerceAtLeast(0) } ?: 0 }
    }

    fun summary(sleep: List<SleepEntity>, goalMin: Int, days: Int = 30, today: LocalDate = LocalDate.now()): SleepSummary? {
        val from = today.minusDays(days.toLong())
        val n = nights(sleep).filterKeys { it.isAfter(from) && !it.isAfter(today) }
        if (n.isEmpty()) return null
        val main = mainSessions(sleep, days, today)
        val staged = sleep.filter { Format.localDate(it.end).isAfter(from) && it.deepMin != null && it.remMin != null }
        val stages = staged.takeIf { it.isNotEmpty() }?.let { st ->
            StageAverages(st.map { it.deepMin ?: 0 }.average().roundToInt(), st.map { it.remMin ?: 0 }.average().roundToInt(),
                st.map { it.lightMin ?: 0 }.average().roundToInt(), st.map { it.awakeMin ?: 0 }.average().roundToInt(), st.size)
        }
        val rested = sleep.filter { Format.localDate(it.end).isAfter(from) && it.quality != null }.map { it.quality!!.toDouble() }.takeIf { it.isNotEmpty() }?.average()
        return SleepSummary(
            nights = n.size,
            averageMin = n.values.average().roundToInt(),
            debtMin = debt(sleep, goalMin, today),
            consistency = consistency(sleep, 14, today),
            bedtime = circularMean(main.map { minuteOfDay(it.start) }),
            wake = circularMean(main.map { minuteOfDay(it.end) }),
            stages = stages,
            best = n.maxByOrNull { it.value }?.toPair(),
            worst = n.minByOrNull { it.value }?.toPair(),
            rested = rested,
        )
    }
}
