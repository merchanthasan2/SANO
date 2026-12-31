package com.sano.fasting.domain

import com.sano.fasting.data.CycleEntryEntity
import com.sano.fasting.data.DailyStepsEntity
import com.sano.fasting.data.FastEntity
import com.sano.fasting.data.LabResultEntity
import com.sano.fasting.data.MedLogEntity
import com.sano.fasting.data.MedicationEntity
import com.sano.fasting.data.SleepEntity
import com.sano.fasting.data.UnitSystem
import com.sano.fasting.data.UserSettings
import com.sano.fasting.data.VitalEntity
import com.sano.fasting.data.WeightEntity
import com.sano.fasting.data.WorkoutEntity
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** The analytics a person can switch on or off. Core ones start on; the rest wait until chosen. */
enum class Insight(val key: String, val title: String, val blurb: String, val defaultOn: Boolean) {
    HIGHLIGHTS("highlights", "Highlights", "A few sentences on what changed this week, at the top of Health", true),
    USUAL_RANGE("usual", "Your usual range", "Flags readings outside your own last 30 days", true),
    TREND_VIEW("trend_view", "Trend views", "Week, month, 3 months and year on every chart, with your average", true),
    TIME_IN_RANGE("in_range", "Time in range", "How many sugar and blood pressure readings were on target", true),
    MEDS_VS_READINGS("meds_effect", "Medicines and readings", "Readings on days you took a medicine compared with days you missed it", true),
    LAB_TIMELINE("lab_timeline", "Lab results over time", "Every lab test on one page with its trend", true),
    CONNECTIONS("connections", "Connections", "Links between sleep, steps, fasting and your readings", false),
    WEEKLY_CARD("weekly_card", "Weekly card", "Three wins and one thing to watch, every Monday", false),
    TIME_OF_DAY("time_of_day", "Time of day", "Morning, afternoon and evening patterns for blood pressure and sugar", false),
    WEIGHT_TREND("weight_trend", "Weight trend", "A smoothed weight line and when you may reach your goal", false),
    CYCLE_PATTERNS("cycle_patterns", "Cycle patterns", "Symptoms, mood, sleep and sugar in each phase of the cycle", false),
    DAILY_SCORE("score", "Daily score", "One number for yesterday, from what you track, with the reasons", false),
    BADGES("badges", "Streaks and badges", "Streaks for readings, sleep, steps and medicines", false),
    COMPARE("compare", "This month and last", "Each measure side by side with last month", false),
    STEPS("steps", "Steps over time", "Your daily steps from Health Connect, kept so you can see months", false),
    CHART_NOTES("chart_notes", "Notes on charts", "Pin a note such as \"started new medicine\" to a date on every chart", false);

    fun on(s: UserSettings): Boolean = s.insightSwitches[key] ?: defaultOn

    companion object {
        fun of(key: String?): Insight? = entries.firstOrNull { it.key == key }
    }
}

/** Something measured over time that the analytics can compare. */
enum class Metric(val key: String, val title: String, val area: HealthArea?, val lowerIsBetter: Boolean?) {
    BLOOD_PRESSURE("bp", "Blood pressure", HealthArea.BLOOD_PRESSURE, true),
    GLUCOSE("glucose", "Blood sugar", HealthArea.GLUCOSE, true),
    HEART_RATE("heart_rate", "Resting heart rate", HealthArea.VITALS, true),
    WEIGHT("weight", "Weight", HealthArea.WEIGHT, null),
    SLEEP("sleep", "Sleep", HealthArea.SLEEP, false),
    STEPS("steps", "Steps", null, false);

    companion object {
        fun of(key: String?): Metric? = entries.firstOrNull { it.key == key }
    }
}

/** Everything the analytics read, gathered once. */
data class HealthData(
    val vitals: List<VitalEntity> = emptyList(),
    val weights: List<WeightEntity> = emptyList(),
    val labs: List<LabResultEntity> = emptyList(),
    val meds: List<MedicationEntity> = emptyList(),
    val medLogs: List<MedLogEntity> = emptyList(),
    val fasts: List<FastEntity> = emptyList(),
    val sleep: List<SleepEntity> = emptyList(),
    val steps: List<DailyStepsEntity> = emptyList(),
    val workouts: List<WorkoutEntity> = emptyList(),
    val cycle: List<CycleEntryEntity> = emptyList(),
)

/** How values are shown: the person's units and goals. */
data class Units(
    val system: UnitSystem = UnitSystem.METRIC,
    val glucose: GlucoseUnit = GlucoseUnit.MG_DL,
    val goalWeightKg: Double? = null,
    val sleepGoalMin: Int = 480,
    val stepGoal: Int = 8000,
) {
    companion object {
        fun of(s: UserSettings) = Units(s.unitSystem, s.glucoseUnit, s.goalWeightKg, s.sleepGoalMinutes, s.stepGoal)
    }
}

enum class Tone { GOOD, WATCH, NEUTRAL }

data class Highlight(val metric: Metric?, val text: String, val tone: Tone, val weight: Double = 0.0)

/** A reading or day: when, the main value and, for blood pressure, the lower number. */
data class Point(val time: Long, val value: Double, val value2: Double? = null)

data class UsualRange(val low: Double, val high: Double, val median: Double, val count: Int, val low2: Double? = null, val high2: Double? = null)

enum class Versus { BELOW, WITHIN, ABOVE }

data class InRange(val low: Int, val inRange: Int, val high: Int) {
    val total get() = low + inRange + high
    val pct get() = if (total == 0) 0 else (inRange * 100f / total).roundToInt()
    val lowPct get() = if (total == 0) 0 else (low * 100f / total).roundToInt()
    val highPct get() = if (total == 0) 0 else 100 - pct - lowPct
}

data class MedEffect(
    val med: MedicationEntity,
    val metric: Metric,
    val takenAvg: Double,
    val missedAvg: Double,
    val takenDays: Int,
    val missedDays: Int,
    val text: String,
)

data class LabTrend(
    val marker: String,
    val name: String,
    val unit: String,
    val group: LabGroup?,
    val points: List<Point>,
    val latest: LabResultEntity,
    val previous: LabResultEntity?,
    val level: Level,
    val range: Pair<Double?, Double?>,
) {
    val change: Double? get() = previous?.let { latest.value - it.value }
}

data class Connection(val text: String, val r: Double, val days: Int, val tone: Tone)

data class WeekCard(val wins: List<String>, val watch: String?)

enum class DayPart(val label: String, val from: Int, val to: Int) {
    MORNING("Morning", 5, 11), AFTERNOON("Afternoon", 11, 17), EVENING("Evening", 17, 22), NIGHT("Night", 22, 29);

    companion object {
        fun of(hour: Int): DayPart = entries.firstOrNull { hour in it.from until it.to || hour + 24 in it.from until it.to } ?: NIGHT
    }
}

data class HeatCell(val day: DayOfWeek, val part: DayPart, val average: Double?, val count: Int)

data class WeightTrend(val line: List<Point>, val currentKg: Double, val perWeekKg: Double?, val goalDate: LocalDate?)

data class PhasePattern(
    val phase: CyclePhase,
    val days: Int,
    val symptoms: List<Pair<CycleSymptom, Int>>,
    val moods: List<Pair<CycleMood, Int>>,
    val sleepMin: Double?,
    val glucose: Double?,
)

data class ScorePart(val label: String, val points: Int, val max: Int, val reason: String)

data class DayScore(val date: LocalDate, val score: Int, val parts: List<ScorePart>)

data class Streak(val key: String, val label: String, val current: Int, val best: Int, val unit: String = "days")

data class Comparison(val label: String, val now: String, val before: String, val tone: Tone)

enum class TrendRange(val label: String, val days: Int) {
    WEEK("Week", 7), MONTH("Month", 30), QUARTER("3 months", 91), YEAR("Year", 365)
}

object Analytics {
    private const val DAY = 86_400_000L

    /** The measures to talk about: those of tracked areas, and steps when that insight is on and steps exist. */
    fun metricsFor(tracked: Set<HealthArea>, s: UserSettings, hasSteps: Boolean): List<Metric> =
        Metric.entries.filter { m -> m.area?.let { it in tracked } ?: (hasSteps && Insight.STEPS.on(s)) }

    // ---- Series ---------------------------------------------------------------------------------------------------

    private fun day(t: Long): LocalDate = Format.localDate(t)

    /** Every reading of [m], oldest first. Sleep is one point per night (at wake time), steps one per day. */
    fun points(m: Metric, d: HealthData): List<Point> = when (m) {
        Metric.BLOOD_PRESSURE -> d.vitals.filter { it.type == VitalType.BLOOD_PRESSURE.key && it.value2 != null }.map { Point(it.time, it.value, it.value2) }
        Metric.GLUCOSE -> d.vitals.filter { it.type == VitalType.GLUCOSE.key }.map { Point(it.time, it.value) }
        Metric.HEART_RATE -> d.vitals.filter { it.type == VitalType.HEART_RATE.key && HeartRateContext.isResting(it.context) }.map { Point(it.time, it.value) }
        Metric.WEIGHT -> d.weights.map { Point(it.time, it.kg) }
        Metric.SLEEP -> SleepStats.nights(d.sleep).map { (date, min) -> Point(Format.startOfDay(date) + 8 * 3_600_000L, min.toDouble()) }
        Metric.STEPS -> d.steps.filter { it.steps > 0 }.map { Point(Format.startOfDay(LocalDate.ofEpochDay(it.epochDay)) + 12 * 3_600_000L, it.steps.toDouble()) }
    }.sortedBy { it.time }

    /** The average of each day that has readings. */
    fun daily(points: List<Point>): Map<LocalDate, Point> = points.groupBy { day(it.time) }.mapValues { (date, ps) ->
        Point(Format.startOfDay(date) + 12 * 3_600_000L, ps.map { it.value }.average(), ps.mapNotNull { it.value2 }.takeIf { it.isNotEmpty() }?.average())
    }.toSortedMap()

    private fun between(points: List<Point>, from: LocalDate, to: LocalDate) = points.filter { day(it.time).let { d -> !d.isBefore(from) && !d.isAfter(to) } }

    /** Readings averaged into days (week, month, 3 months) or weeks (year), for the trend view. */
    fun trend(points: List<Point>, range: TrendRange, today: LocalDate = LocalDate.now()): List<Point> {
        val from = today.minusDays(range.days - 1L)
        val inRange = between(points, from, today)
        if (range != TrendRange.YEAR) return daily(inRange).values.toList()
        return inRange.groupBy { ChronoUnit.WEEKS.between(from, day(it.time)) }.toSortedMap().map { (week, ps) ->
            Point(Format.startOfDay(from.plusWeeks(week)) + 3 * DAY, ps.map { it.value }.average(), ps.mapNotNull { it.value2 }.takeIf { it.isNotEmpty() }?.average())
        }
    }

    /** The band most adults aim for, drawn behind a chart, in stored units. */
    fun healthyBand(m: Metric, heightCm: Double? = null, sleepGoalMin: Int = 480): Pair<Double, Double>? = when (m) {
        Metric.BLOOD_PRESSURE -> 90.0 to 120.0
        Metric.GLUCOSE -> 70.0 to 140.0
        Metric.HEART_RATE -> 60.0 to 100.0
        Metric.SLEEP -> (sleepGoalMin - 60.0).coerceAtLeast(360.0) to (sleepGoalMin + 60.0)
        Metric.WEIGHT -> heightCm?.takeIf { it > 100 }?.let { val m2 = (it / 100) * (it / 100); 18.5 * m2 to 24.9 * m2 }
        Metric.STEPS -> null
    }

    // ---- Formatting -----------------------------------------------------------------------------------------------

    private fun n0(v: Double) = String.format(Locale.getDefault(), "%,.0f", v)

    fun value(m: Metric, v: Double, v2: Double? = null, u: Units): String = when (m) {
        Metric.BLOOD_PRESSURE -> if (v2 != null) "${v.roundToInt()}/${v2.roundToInt()}" else "${v.roundToInt()}"
        Metric.GLUCOSE -> Health.glucose(v, u.glucose)
        Metric.HEART_RATE -> "${v.roundToInt()} bpm"
        Metric.WEIGHT -> Format.weight(v, u.system)
        Metric.SLEEP -> minutes(v.roundToInt())
        Metric.STEPS -> n0(v)
    }

    /** A difference in the metric's own units, without a sign. */
    fun delta(m: Metric, d: Double, u: Units): String = when (m) {
        Metric.BLOOD_PRESSURE -> "${abs(d).roundToInt()}"
        Metric.GLUCOSE -> Health.glucose(abs(d), u.glucose)
        Metric.HEART_RATE -> "${abs(d).roundToInt()} bpm"
        Metric.WEIGHT -> Format.weight(abs(d), u.system)
        Metric.SLEEP -> minutes(abs(d).roundToInt())
        Metric.STEPS -> n0(abs(d))
    }

    fun minutes(min: Int): String = when {
        min < 60 -> "$min min"
        min % 60 == 0 -> "${min / 60} h"
        else -> "${min / 60} h ${min % 60} min"
    }

    /** How big a change must be before it is called a change. */
    private fun threshold(m: Metric, base: Double): Double = when (m) {
        Metric.BLOOD_PRESSURE -> 3.0
        Metric.GLUCOSE -> 6.0
        Metric.HEART_RATE -> 3.0
        Metric.WEIGHT -> 0.3
        Metric.SLEEP -> 20.0
        Metric.STEPS -> maxOf(500.0, base * 0.1)
    }

    private fun better(m: Metric, change: Double, current: Double, u: Units): Boolean? = when (m) {
        Metric.WEIGHT -> u.goalWeightKg?.let { goal -> if (abs(current - goal) < 0.5) null else (goal < current) == (change < 0) }
        Metric.SLEEP -> if (current > u.sleepGoalMin + 60 && change > 0) null else change > 0
        else -> m.lowerIsBetter?.let { lower -> if (lower) change < 0 else change > 0 }
    }

    // ---- 1. Highlights --------------------------------------------------------------------------------------------

    /** A few plain sentences about the last 7 days compared with the 7 before. */
    fun highlights(d: HealthData, metrics: Collection<Metric>, u: Units, usual: Boolean, today: LocalDate = LocalDate.now()): List<Highlight> {
        val out = mutableListOf<Highlight>()
        val weekFrom = today.minusDays(6)
        for (m in metrics) {
            val all = points(m, d)
            if (all.isEmpty()) continue
            if (usual) unusualLatest(m, all, u, today)?.let { out += it }
            val now = between(all, weekFrom, today)
            val before = between(all, today.minusDays(13), today.minusDays(7))
            val minCount = if (m == Metric.WEIGHT) 1 else 2
            if (now.size < minCount) continue
            val a = now.map { it.value }.average()
            val a2 = now.mapNotNull { it.value2 }.takeIf { it.isNotEmpty() }?.average()
            val what = when (m) {
                Metric.BLOOD_PRESSURE -> "Blood pressure averaged ${value(m, a, a2, u)} this week"
                Metric.GLUCOSE -> "Blood sugar averaged ${value(m, a, null, u)} this week"
                Metric.HEART_RATE -> "Resting heart rate averaged ${value(m, a, null, u)} this week"
                Metric.WEIGHT -> "Weight averaged ${value(m, a, null, u)} this week"
                Metric.SLEEP -> "You slept ${value(m, a, null, u)} a night this week"
                Metric.STEPS -> "You walked ${value(m, a, null, u)} steps a day this week"
            }
            if (before.size < minCount) {
                out += Highlight(m, "$what.", Tone.NEUTRAL, 0.1)
                continue
            }
            val b = before.map { it.value }.average()
            val change = a - b
            val limit = threshold(m, b)
            if (abs(change) < limit) {
                out += Highlight(m, "$what, about the same as last week.", Tone.NEUTRAL, 0.2)
                continue
            }
            val word = when (m) {
                Metric.SLEEP, Metric.STEPS -> if (change > 0) "more" else "less"
                else -> if (change > 0) "higher" else "lower"
            }
            val amount = if (m == Metric.STEPS) "${(abs(change) / b * 100).roundToInt()}%" else delta(m, change, u)
            val tone = when (better(m, change, a, u)) { true -> Tone.GOOD; false -> Tone.WATCH; null -> Tone.NEUTRAL }
            out += Highlight(m, "$what, $amount $word than last week.", tone, 1 + abs(change) / limit)
        }
        Health.adherence(d.meds, d.medLogs, 7, today)?.let { a ->
            val pct = (a * 100).roundToInt()
            out += Highlight(null, "You took $pct% of your medicine doses in the last 7 days.", if (pct >= 90) Tone.GOOD else if (pct >= 70) Tone.NEUTRAL else Tone.WATCH, if (pct < 90) 3.0 else 0.5)
        }
        return out.sortedByDescending { it.weight }.take(4)
    }

    private fun unusualLatest(m: Metric, all: List<Point>, u: Units, today: LocalDate): Highlight? {
        val last = all.last()
        if (day(last.time).isBefore(today.minusDays(2))) return null
        val range = usualRange(m, all, last.time) ?: return null
        val vs = versus(range, last.value, last.value2)
        if (vs == Versus.WITHIN) return null
        val word = if (vs == Versus.ABOVE) "higher" else "lower"
        val usualText = if (m == Metric.BLOOD_PRESSURE && range.low2 != null && range.high2 != null) {
            "${range.low.roundToInt()}–${range.high.roundToInt()} over ${range.low2.roundToInt()}–${range.high2.roundToInt()}"
        } else "${value(m, range.low, null, u)}–${value(m, range.high, null, u)}"
        val tone = if (m.lowerIsBetter == true && vs == Versus.BELOW) Tone.NEUTRAL else Tone.WATCH
        val name = if (m == Metric.SLEEP) "Last night's sleep" else "Your latest ${m.title.lowercase()}"
        return Highlight(m, "$name, ${value(m, last.value, last.value2, u)}, was $word than your usual $usualText.", tone, 5.0)
    }

    // ---- 2. Your usual range --------------------------------------------------------------------------------------

    private fun percentile(sorted: List<Double>, p: Double): Double {
        if (sorted.size == 1) return sorted[0]
        val pos = p * (sorted.size - 1)
        val lo = pos.toInt(); val hi = minOf(lo + 1, sorted.size - 1)
        return sorted[lo] + (sorted[hi] - sorted[lo]) * (pos - lo)
    }

    private fun minSpread(m: Metric) = when (m) {
        Metric.BLOOD_PRESSURE -> 8.0; Metric.GLUCOSE -> 15.0; Metric.HEART_RATE -> 6.0
        Metric.WEIGHT -> 1.0; Metric.SLEEP -> 60.0; Metric.STEPS -> 2000.0
    }

    private fun band(values: List<Double>, spread: Double): Triple<Double, Double, Double> {
        val sorted = values.sorted()
        val med = percentile(sorted, 0.5)
        var lo = percentile(sorted, 0.1); var hi = percentile(sorted, 0.9)
        if (hi - lo < spread) { lo = minOf(lo, med - spread / 2); hi = maxOf(hi, med + spread / 2) }
        return Triple(lo, hi, med)
    }

    /** The middle 80% of the person's own readings in the 30 days before [before], from at least 7 readings. */
    fun usualRange(m: Metric, all: List<Point>, before: Long = Long.MAX_VALUE): UsualRange? {
        val window = all.filter { it.time < before && it.time >= minOf(before, all.lastOrNull()?.time ?: 0L) - 30 * DAY }
        if (window.size < 7) return null
        val (lo, hi, med) = band(window.map { it.value }, minSpread(m))
        val second = window.mapNotNull { it.value2 }.takeIf { it.size >= 7 }?.let { band(it, minSpread(m) * 0.75) }
        return UsualRange(lo, hi, med, window.size, second?.first, second?.second)
    }

    fun versus(r: UsualRange, v: Double, v2: Double? = null): Versus {
        val above = v > r.high || (v2 != null && r.high2 != null && v2 > r.high2)
        val below = v < r.low || (v2 != null && r.low2 != null && v2 < r.low2)
        return when { above -> Versus.ABOVE; below -> Versus.BELOW; else -> Versus.WITHIN }
    }

    // ---- 4. Time in range -----------------------------------------------------------------------------------------

    /** Sugar target by when it was measured: 70–130 fasting or before a meal, 70–180 otherwise (mg/dL). */
    fun glucoseTarget(context: GlucoseContext): Pair<Double, Double> = when (context) {
        GlucoseContext.FASTING, GlucoseContext.BEFORE_MEAL -> 70.0 to 130.0
        else -> 70.0 to 180.0
    }

    fun glucoseInRange(vitals: List<VitalEntity>, days: Int, today: LocalDate = LocalDate.now()): InRange {
        val from = Format.startOfDay(today.minusDays(days - 1L))
        var lo = 0; var ok = 0; var hi = 0
        vitals.filter { it.type == VitalType.GLUCOSE.key && it.time >= from }.forEach {
            val (a, b) = glucoseTarget(GlucoseContext.of(it.context))
            when { it.value < a -> lo++; it.value > b -> hi++; else -> ok++ }
        }
        return InRange(lo, ok, hi)
    }

    /** Blood pressure at target means below 130/80 and not below 90/60. */
    fun bpAtTarget(vitals: List<VitalEntity>, days: Int, today: LocalDate = LocalDate.now()): InRange {
        val from = Format.startOfDay(today.minusDays(days - 1L))
        var lo = 0; var ok = 0; var hi = 0
        vitals.filter { it.type == VitalType.BLOOD_PRESSURE.key && it.value2 != null && it.time >= from }.forEach {
            val dia = it.value2 ?: 0.0
            when { it.value < 90 || dia < 60 -> lo++; it.value >= 130 || dia >= 80 -> hi++; else -> ok++ }
        }
        return InRange(lo, ok, hi)
    }

    // ---- 5. Medicines and readings --------------------------------------------------------------------------------

    private fun metricsFor(med: MedicationEntity): List<Metric> {
        val p = (med.purpose + " " + med.name).lowercase()
        return when {
            listOf("pressure", "bp", "hypertension", "amlodipine", "lisinopril", "losartan", "telmisartan", "ramipril").any { it in p } -> listOf(Metric.BLOOD_PRESSURE)
            listOf("diab", "sugar", "glucose", "insulin", "metformin", "gliclazide", "sitagliptin").any { it in p } -> listOf(Metric.GLUCOSE)
            else -> listOf(Metric.BLOOD_PRESSURE, Metric.GLUCOSE)
        }
    }

    /** For each medicine, readings on days every dose was taken against days one was missed, over 90 days. */
    fun medEffects(d: HealthData, u: Units, today: LocalDate = LocalDate.now(), days: Int = 90, minDays: Int = 4): List<MedEffect> {
        val out = mutableListOf<MedEffect>()
        for (med in d.meds.filter { it.active }) {
            val taken = mutableSetOf<LocalDate>(); val missed = mutableSetOf<LocalDate>()
            for (i in 1..days) {
                val date = today.minusDays(i.toLong())
                if (Format.startOfDay(date.plusDays(1)) <= med.createdAt) continue
                val doses = Health.dosesOn(date, listOf(med), d.medLogs)
                if (doses.isEmpty()) continue
                if (doses.all { it.taken }) taken += date else missed += date
            }
            if (taken.size < minDays || missed.size < minDays) continue
            val best = metricsFor(med).mapNotNull { m ->
                val byDay = daily(points(m, d))
                val t = taken.mapNotNull { byDay[it]?.value }; val x = missed.mapNotNull { byDay[it]?.value }
                if (t.size < minDays || x.size < minDays) return@mapNotNull null
                val diff = t.average() - x.average()
                if (abs(diff) < threshold(m, x.average()) * 1.3) return@mapNotNull null
                Triple(m, t, x)
            }.maxByOrNull { abs(it.second.average() - it.third.average()) / threshold(it.first, 1.0) } ?: continue
            val (m, t, x) = best
            val diff = t.average() - x.average()
            val word = if (diff < 0) "lower" else "higher"
            out += MedEffect(
                med, m, t.average(), x.average(), t.size, x.size,
                "On days you took every dose of ${med.name}, your ${m.title.lowercase()} was ${delta(m, diff, u)} $word " +
                    "(${value(m, t.average(), null, u)} against ${value(m, x.average(), null, u)} on days you missed one).",
            )
        }
        return out
    }

    // ---- 6. Lab results over time ---------------------------------------------------------------------------------

    fun labTrends(labs: List<LabResultEntity>): List<LabTrend> = labs.groupBy { it.marker.ifBlank { it.name.lowercase() } }.map { (key, rs) ->
        val sorted = rs.sortedBy { it.time }
        val latest = sorted.last()
        val marker = LabCatalog.of(key)
        LabTrend(
            key, marker?.name ?: latest.name, latest.unit, marker?.group, sorted.map { Point(it.time, it.value) },
            latest, sorted.getOrNull(sorted.size - 2), Health.lab(latest).level, Health.rangeOf(latest),
        )
    }.sortedWith(compareBy<LabTrend>({ it.group?.ordinal ?: Int.MAX_VALUE }, { -it.latest.time }))

    // ---- 7. Connections -------------------------------------------------------------------------------------------

    fun pearson(xs: List<Double>, ys: List<Double>): Double {
        val n = xs.size
        if (n < 3) return 0.0
        val mx = xs.average(); val my = ys.average()
        var sxy = 0.0; var sxx = 0.0; var syy = 0.0
        for (i in 0 until n) { val a = xs[i] - mx; val b = ys[i] - my; sxy += a * b; sxx += a * a; syy += b * b }
        return if (sxx == 0.0 || syy == 0.0) 0.0 else sxy / sqrt(sxx * syy)
    }

    private fun morning(points: List<Point>) = daily(points.filter { Instant.ofEpochMilli(it.time).atZone(Format.zone()).hour < 12 })

    /** Fast hours of fasts that ended on each day; days without a fast count as 0 once fasting has started. */
    private fun fastHours(fasts: List<FastEntity>): Map<LocalDate, Double> {
        val done = fasts.filter { it.endTime != null }
        if (done.isEmpty()) return emptyMap()
        val byDay = done.groupBy { day(it.endTime!!) }.mapValues { (_, fs) -> fs.maxOf { (it.endTime!! - it.startTime) / 3_600_000.0 } }
        val first = byDay.keys.min()
        val last = byDay.keys.max()
        return generateSequence(first) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }.associateWith { byDay[it] ?: 0.0 }
    }

    private class Pairing(val what: String, val x: Map<LocalDate, Double>, val y: Map<LocalDate, Double>, val shift: Long, val yMetric: Metric, val describe: (Double, Boolean) -> String)

    /** Links between what the person does and their readings, shown only with 14 or more paired days and a clear difference. */
    fun connections(d: HealthData, u: Units, today: LocalDate = LocalDate.now(), minDays: Int = 14): List<Connection> {
        val sleep = SleepStats.nights(d.sleep).mapValues { it.value.toDouble() }
        val steps = d.steps.filter { it.steps > 0 }.associate { LocalDate.ofEpochDay(it.epochDay) to it.steps.toDouble() }
        val bpMorning = morning(points(Metric.BLOOD_PRESSURE, d)).mapValues { it.value.value }
        val hr = daily(points(Metric.HEART_RATE, d)).mapValues { it.value.value }
        val sugarFasting = daily(d.vitals.filter { it.type == VitalType.GLUCOSE.key && GlucoseContext.of(it.context) == GlucoseContext.FASTING }.map { Point(it.time, it.value) }).mapValues { it.value.value }
        val sugar = daily(points(Metric.GLUCOSE, d)).mapValues { it.value.value }
        val fasting = fastHours(d.fasts)
        val sleepText = { cut: Double, above: Boolean -> if (above) "On nights you sleep more than ${minutes(cut.roundToInt())}" else "After nights under ${minutes(cut.roundToInt())}" }
        val stepsText = { cut: Double, above: Boolean -> if (above) "On days after more than ${n0(cut)} steps" else "On days after fewer than ${n0(cut)} steps" }
        val pairs = listOf(
            Pairing("sleep", sleep, bpMorning, 0, Metric.BLOOD_PRESSURE, sleepText),
            Pairing("sleep", sleep, hr, 0, Metric.HEART_RATE, sleepText),
            Pairing("sleep", sleep, sugarFasting, 0, Metric.GLUCOSE, sleepText),
            Pairing("steps", steps, bpMorning, 1, Metric.BLOOD_PRESSURE, stepsText),
            Pairing("steps", steps, sugar, 1, Metric.GLUCOSE, stepsText),
            Pairing("steps", steps, sleep, 1, Metric.SLEEP) { cut, above -> if (above) "After days with more than ${n0(cut)} steps" else "After days with fewer than ${n0(cut)} steps" },
            Pairing("fasting", fasting, sugar, 0, Metric.GLUCOSE) { cut, above -> if (above) "On days you fast longer than ${cut.roundToInt()} hours" else "On days with shorter fasts" },
        )
        val from = today.minusDays(120)
        return pairs.mapNotNull { p ->
            val days = p.x.keys.filter { it.isAfter(from) && p.y.containsKey(it.plusDays(p.shift)) }
            if (days.size < minDays) return@mapNotNull null
            val xs = days.map { p.x.getValue(it) }; val ys = days.map { p.y.getValue(it.plusDays(p.shift)) }
            val r = pearson(xs, ys)
            if (abs(r) < 0.3) return@mapNotNull null
            val cut = xs.sorted().let { percentile(it, 0.5) }
            val hiY = days.indices.filter { xs[it] > cut }.map { ys[it] }; val loY = days.indices.filter { xs[it] <= cut }.map { ys[it] }
            if (hiY.size < 5 || loY.size < 5) return@mapNotNull null
            val diff = hiY.average() - loY.average()
            if (abs(diff) < threshold(p.yMetric, loY.average())) return@mapNotNull null
            // Phrase from the side that sounds natural: little sleep → higher readings.
            val lead = p.what != "sleep" || diff > 0
            val shown = if (lead) diff else -diff
            val word = if (p.yMetric == Metric.SLEEP) { if (shown > 0) "longer" else "shorter" } else { if (shown > 0) "higher" else "lower" }
            val subject = when (p.yMetric) {
                Metric.BLOOD_PRESSURE -> "your morning blood pressure"
                Metric.GLUCOSE -> if (p.y === sugarFasting) "your fasting sugar" else "your blood sugar"
                Metric.HEART_RATE -> "your resting heart rate"
                Metric.SLEEP -> "you tend to sleep"
                else -> "it"
            }
            val text = if (p.yMetric == Metric.SLEEP) "${p.describe(cut, lead)}, $subject ${minutes(abs(shown).roundToInt())} $word."
            else "${p.describe(cut, lead)}, $subject tends to be ${delta(p.yMetric, shown, u)} $word."
            val good = better(p.yMetric, shown, ys.average(), u)
            Connection(text, r, days.size, when (good) { true -> Tone.GOOD; false -> Tone.WATCH; null -> Tone.NEUTRAL })
        }.sortedByDescending { abs(it.r) }
    }

    // ---- 9. Weekly card -------------------------------------------------------------------------------------------

    /** Three wins and one thing to watch from the last 7 days. */
    fun weekCard(d: HealthData, metrics: Collection<Metric>, u: Units, today: LocalDate = LocalDate.now()): WeekCard? {
        val wins = mutableListOf<Pair<Double, String>>()
        val watch = mutableListOf<Pair<Double, String>>()
        highlights(d, metrics, u, usual = false, today = today).forEach { h ->
            when (h.tone) { Tone.GOOD -> wins += h.weight to h.text; Tone.WATCH -> watch += h.weight to h.text; Tone.NEUTRAL -> Unit }
        }
        val bp = bpAtTarget(d.vitals, 7, today)
        if (bp.total >= 3) { if (bp.pct >= 70) wins += 1.5 to "${bp.pct}% of blood pressure readings were at target." else if (bp.pct < 40) watch += 1.5 to "Only ${bp.pct}% of blood pressure readings were at target." }
        val sugar = glucoseInRange(d.vitals, 7, today)
        if (sugar.total >= 3) { if (sugar.pct >= 70) wins += 1.5 to "${sugar.pct}% of sugar readings were in range." else if (sugar.pct < 50) watch += 1.5 to "${sugar.pct}% of sugar readings were in range." }
        val nights = SleepStats.nights(d.sleep).filterKeys { it.isAfter(today.minusDays(7)) }
        val goalNights = nights.values.count { it >= u.sleepGoalMin - 15 }
        if (nights.size >= 3 && goalNights >= 4) wins += 1.2 to "You reached your sleep goal on $goalNights nights."
        val stepDays = d.steps.count { LocalDate.ofEpochDay(it.epochDay).isAfter(today.minusDays(7)) && it.steps >= u.stepGoal }
        if (stepDays >= 3) wins += 1.1 to "You reached ${n0(u.stepGoal.toDouble())} steps on $stepDays days."
        val fastsDone = d.fasts.count { f -> f.endTime?.let { day(it).isAfter(today.minusDays(7)) && it - f.startTime >= f.targetMinutes * 60_000L } == true }
        if (fastsDone >= 2) wins += 1.0 to "You completed $fastsDone fasts."
        val loggedDays = (d.vitals.map { day(it.time) } + d.weights.map { day(it.time) }).filter { it.isAfter(today.minusDays(7)) }.toSet().size
        if (loggedDays >= 5) wins += 0.8 to "You logged readings on $loggedDays of the last 7 days."
        if (wins.isEmpty() && watch.isEmpty()) return null
        return WeekCard(wins.sortedByDescending { it.first }.map { it.second }.distinct().take(3), watch.maxByOrNull { it.first }?.second)
    }

    // ---- 10. Time of day ------------------------------------------------------------------------------------------

    fun heatmap(points: List<Point>, days: Int = 90, today: LocalDate = LocalDate.now()): List<HeatCell> {
        val recent = between(points, today.minusDays(days - 1L), today)
        val zone = Format.zone()
        val grouped = recent.groupBy { val z = Instant.ofEpochMilli(it.time).atZone(zone); z.dayOfWeek to DayPart.of(z.hour) }
        return DayOfWeek.entries.flatMap { dow -> DayPart.entries.map { part -> grouped[dow to part].let { HeatCell(dow, part, it?.map { p -> p.value }?.average(), it?.size ?: 0) } } }
    }

    fun byDayPart(points: List<Point>, days: Int = 90, today: LocalDate = LocalDate.now()): Map<DayPart, Pair<Double, Int>> {
        val zone = Format.zone()
        return between(points, today.minusDays(days - 1L), today).groupBy { DayPart.of(Instant.ofEpochMilli(it.time).atZone(zone).hour) }
            .mapValues { (_, ps) -> ps.map { it.value }.average() to ps.size }
    }

    /** "Morning blood pressure is 8 higher than evening" when both have 5 or more readings. */
    fun dayPartText(m: Metric, points: List<Point>, u: Units, today: LocalDate = LocalDate.now()): String? {
        val parts = byDayPart(points, 90, today).filterValues { it.second >= 5 }
        if (parts.size < 2) return null
        val hi = parts.maxBy { it.value.first }; val lo = parts.minBy { it.value.first }
        val diff = hi.value.first - lo.value.first
        if (diff < threshold(m, lo.value.first)) return "Your ${m.title.lowercase()} is much the same at any time of day."
        return "${hi.key.label} ${m.title.lowercase()} is ${delta(m, diff, u)} higher than ${lo.key.label.lowercase()}, on average."
    }

    fun glucoseByContext(vitals: List<VitalEntity>, days: Int = 90, today: LocalDate = LocalDate.now()): Map<GlucoseContext, Pair<Double, Int>> {
        val from = Format.startOfDay(today.minusDays(days - 1L))
        return vitals.filter { it.type == VitalType.GLUCOSE.key && it.time >= from }.groupBy { GlucoseContext.of(it.context) }
            .mapValues { (_, vs) -> vs.map { it.value }.average() to vs.size }.toSortedMap(compareBy { it.ordinal })
    }

    // ---- 11. Weight trend -----------------------------------------------------------------------------------------

    /** A smoothed weight line (each day moves a tenth of the way to that day's weight) with the weekly rate and goal date. */
    fun weightTrend(weights: List<WeightEntity>, goalKg: Double?, today: LocalDate = LocalDate.now()): WeightTrend? {
        if (weights.size < 3) return null
        val byDay = weights.groupBy { day(it.time) }.mapValues { (_, ws) -> ws.map { it.kg }.average() }.toSortedMap()
        val first = byDay.firstKey()
        var t = byDay.getValue(first)
        val line = mutableListOf<Point>()
        var date = first
        val last = maxOf(byDay.lastKey(), first)
        while (!date.isAfter(last)) {
            byDay[date]?.let { t += 0.1 * (it - t) }
            if (byDay.containsKey(date) || date == last) line += Point(Format.startOfDay(date) + 12 * 3_600_000L, t)
            date = date.plusDays(1)
        }
        val recent = line.filter { day(it.time).isAfter(last.minusDays(28)) }
        val perWeek = if (recent.size >= 3 && ChronoUnit.DAYS.between(day(recent.first().time), day(recent.last().time)) >= 7) {
            val xs = recent.map { (it.time - recent.first().time) / DAY.toDouble() }; val ys = recent.map { it.value }
            val mx = xs.average(); val my = ys.average()
            val slope = xs.indices.sumOf { (xs[it] - mx) * (ys[it] - my) } / xs.indices.sumOf { (xs[it] - mx) * (xs[it] - mx) }.coerceAtLeast(1e-9)
            slope * 7
        } else null
        val current = line.last().value
        val goalDate = if (goalKg != null && perWeek != null && abs(perWeek) >= 0.05 && (goalKg - current) * perWeek > 0) {
            val weeks = (goalKg - current) / perWeek
            if (weeks <= 104) today.plusDays((weeks * 7).roundToInt().toLong()) else null
        } else null
        return WeightTrend(line, current, perWeek, goalDate)
    }

    // ---- 12. Cycle patterns ---------------------------------------------------------------------------------------

    /** The phase each logged day fell in, from the periods logged so far. */
    fun phaseOf(date: LocalDate, starts: List<LocalDate>, cycleLen: Int, periodLen: Int): CyclePhase? {
        val start = starts.lastOrNull { !it.isAfter(date) } ?: return null
        val next = starts.firstOrNull { it.isAfter(start) }
        val len = next?.let { ChronoUnit.DAYS.between(start, it).toInt() } ?: cycleLen
        val k = ChronoUnit.DAYS.between(start, date).toInt() + 1
        if (k > len + 7) return null
        val ovulation = (len - 14).coerceAtLeast(periodLen + 2)
        return when {
            k <= periodLen -> CyclePhase.MENSTRUAL
            k < ovulation - 4 -> CyclePhase.FOLLICULAR
            k <= ovulation + 1 -> CyclePhase.FERTILE
            else -> CyclePhase.LUTEAL
        }
    }

    fun cyclePatterns(d: HealthData, cycleLen: Int, periodLen: Int, today: LocalDate = LocalDate.now()): List<PhasePattern> {
        val summary = CycleTracker.summarize(d.cycle, cycleLen, periodLen, today)
        val starts = summary.spans.map { it.start }
        if (starts.size < 2) return emptyList()
        val avgPeriod = summary.averagePeriodLength
        val avgCycle = summary.averageCycleLength
        fun phase(date: LocalDate) = phaseOf(date, starts, avgCycle, avgPeriod)
        val logs = d.cycle.mapNotNull { e -> phase(LocalDate.ofEpochDay(e.epochDay))?.let { it to e } }.groupBy({ it.first }, { it.second })
        val sleep = SleepStats.nights(d.sleep).entries.mapNotNull { (date, min) -> phase(date)?.let { it to min.toDouble() } }.groupBy({ it.first }, { it.second })
        val sugar = daily(points(Metric.GLUCOSE, d)).entries.mapNotNull { (date, p) -> phase(date)?.let { it to p.value } }.groupBy({ it.first }, { it.second })
        return CyclePhase.entries.mapNotNull { ph ->
            val entries = logs[ph].orEmpty()
            val days = entries.size
            if (days == 0 && sleep[ph] == null && sugar[ph] == null) return@mapNotNull null
            val symptoms = entries.flatMap { CycleSymptom.parse(it.symptoms) }.groupingBy { it }.eachCount()
                .map { (s, c) -> s to (c * 100 / days.coerceAtLeast(1)) }.sortedByDescending { it.second }.take(3)
            val moods = entries.mapNotNull { CycleMood.of(it.mood) }.groupingBy { it }.eachCount()
                .map { (m, c) -> m to (c * 100 / days.coerceAtLeast(1)) }.sortedByDescending { it.second }.take(2)
            PhasePattern(ph, days, symptoms, moods, sleep[ph]?.takeIf { it.size >= 2 }?.average(), sugar[ph]?.takeIf { it.size >= 2 }?.average())
        }
    }

    // ---- 13. Daily score ------------------------------------------------------------------------------------------

    /**
     * A 0–100 score for one finished day, from the parts the person tracks and has data for. Each part counts the same.
     * Sleep is the night that ended that morning.
     */
    fun dayScore(d: HealthData, tracked: Set<HealthArea>, u: Units, date: LocalDate = LocalDate.now().minusDays(1)): DayScore? {
        data class Raw(val label: String, val fraction: Double, val reason: String)
        val raw = mutableListOf<Raw>()
        if (HealthArea.SLEEP in tracked) SleepStats.nights(d.sleep)[date]?.let { min ->
            raw += Raw("Sleep", (min.toDouble() / u.sleepGoalMin).coerceIn(0.0, 1.0), "slept ${minutes(min)}")
        }
        val steps = d.steps.firstOrNull { it.epochDay == date.toEpochDay() }?.steps
        val workoutMin = d.workouts.filter { day(it.time) == date }.sumOf { it.minutes }
        if (steps != null || workoutMin > 0) {
            val f = maxOf((steps ?: 0L).toDouble() / u.stepGoal, workoutMin / 30.0).coerceIn(0.0, 1.0)
            val why = listOfNotNull(steps?.let { "${n0(it.toDouble())} steps" }, if (workoutMin > 0) "$workoutMin min exercise" else null).joinToString(", ")
            raw += Raw("Activity", f, why)
        }
        if (HealthArea.MEDICINES in tracked) {
            val doses = Health.dosesOn(date, d.meds.filter { it.createdAt < Format.startOfDay(date.plusDays(1)) }, d.medLogs)
            if (doses.isNotEmpty()) {
                val taken = doses.count { it.taken }
                raw += Raw("Medicines", taken.toDouble() / doses.size, if (taken == doses.size) "took all ${doses.size} doses" else "took $taken of ${doses.size} doses")
            }
        }
        val readings = d.vitals.filter { day(it.time) == date && (it.type == VitalType.BLOOD_PRESSURE.key || it.type == VitalType.GLUCOSE.key) }
            .filter { (it.type == VitalType.BLOOD_PRESSURE.key && HealthArea.BLOOD_PRESSURE in tracked) || (it.type == VitalType.GLUCOSE.key && HealthArea.GLUCOSE in tracked) }
        if (readings.isNotEmpty()) {
            val ok = readings.count {
                if (it.type == VitalType.GLUCOSE.key) glucoseTarget(GlucoseContext.of(it.context)).let { (a, b) -> it.value in a..b }
                else it.value in 90.0..<130.0 && (it.value2 ?: 0.0) in 60.0..<80.0
            }
            raw += Raw("Readings", ok.toDouble() / readings.size, "$ok of ${readings.size} readings on target")
        }
        if (raw.isEmpty()) return null
        val max = 100.0 / raw.size
        val parts = raw.map { ScorePart(it.label, (it.fraction * max).roundToInt(), max.roundToInt(), it.reason) }
        return DayScore(date, parts.sumOf { it.points }.coerceIn(0, 100), parts)
    }

    // ---- 14. Streaks ----------------------------------------------------------------------------------------------

    private fun streaks(days: Set<LocalDate>, today: LocalDate): Pair<Int, Int> {
        if (days.isEmpty()) return 0 to 0
        var best = 0; var run = 0; var prev: LocalDate? = null
        for (dd in days.sorted()) { run = if (prev != null && dd == prev.plusDays(1)) run + 1 else 1; best = maxOf(best, run); prev = dd }
        // The current run may end today or yesterday (today is not over yet).
        var cur = 0
        var dd = if (today in days) today else today.minusDays(1)
        while (dd in days) { cur++; dd = dd.minusDays(1) }
        return cur to best
    }

    fun streaks(d: HealthData, tracked: Set<HealthArea>, u: Units, today: LocalDate = LocalDate.now()): List<Streak> {
        val out = mutableListOf<Streak>()
        fun add(key: String, label: String, days: Set<LocalDate>) { val (c, b) = streaks(days, today); if (b > 0) out += Streak(key, label, c, b) }
        if (HealthArea.BLOOD_PRESSURE in tracked) add("bp", "Blood pressure checked", d.vitals.filter { it.type == VitalType.BLOOD_PRESSURE.key }.map { day(it.time) }.toSet())
        if (HealthArea.GLUCOSE in tracked) add("glucose", "Sugar checked", d.vitals.filter { it.type == VitalType.GLUCOSE.key }.map { day(it.time) }.toSet())
        if (HealthArea.WEIGHT in tracked) add("weight", "Weighed in", d.weights.map { day(it.time) }.toSet())
        if (HealthArea.SLEEP in tracked) add("sleep", "Sleep goal reached", SleepStats.nights(d.sleep).filterValues { it >= u.sleepGoalMin - 15 }.keys)
        add("steps", "${n0(u.stepGoal.toDouble())} steps", d.steps.filter { it.steps >= u.stepGoal }.map { LocalDate.ofEpochDay(it.epochDay) }.toSet())
        if (HealthArea.MEDICINES in tracked && d.meds.any { it.active }) {
            val first = d.meds.minOf { it.createdAt }.let { day(it) }
            val full = mutableSetOf<LocalDate>()
            var dd = first
            while (!dd.isAfter(today)) {
                val doses = Health.dosesOn(dd, d.meds, d.medLogs)
                if (doses.isNotEmpty() && doses.all { it.taken }) full += dd
                else if (doses.isEmpty() && dd != today) full += dd
                dd = dd.plusDays(1)
            }
            add("meds", "Every medicine taken", full)
        }
        return out.sortedByDescending { it.current }
    }

    /** Badges for health habits, in the same form as the fasting badges. */
    fun badges(streaks: List<Streak>): List<Achievement> = streaks.flatMap { s ->
        listOf(7, 30, 100).map { target ->
            Achievement("${s.key}_$target", "${s.label}: $target days", "${s.label} $target days in a row",
                if (target >= 30) BadgeIcon.TROPHY else BadgeIcon.FLAME, (s.best.toFloat() / target).coerceIn(0f, 1f), "${minOf(s.best, target)}/${target}d")
        }
    }

    // ---- 15. This month and last ----------------------------------------------------------------------------------

    fun compareMonths(d: HealthData, metrics: Collection<Metric>, u: Units, today: LocalDate = LocalDate.now()): List<Comparison> {
        val thisFrom = today.withDayOfMonth(1)
        val lastFrom = thisFrom.minusMonths(1); val lastTo = thisFrom.minusDays(1)
        val out = mutableListOf<Comparison>()
        for (m in metrics) {
            val all = points(m, d)
            val a = between(all, thisFrom, today); val b = between(all, lastFrom, lastTo)
            if (a.isEmpty() || b.isEmpty()) continue
            val av = a.map { it.value }.average(); val bv = b.map { it.value }.average()
            val tone = if (abs(av - bv) < threshold(m, bv)) Tone.NEUTRAL else when (better(m, av - bv, av, u)) { true -> Tone.GOOD; false -> Tone.WATCH; null -> Tone.NEUTRAL }
            out += Comparison(m.title, value(m, av, a.mapNotNull { it.value2 }.takeIf { it.isNotEmpty() }?.average(), u), value(m, bv, b.mapNotNull { it.value2 }.takeIf { it.isNotEmpty() }?.average(), u), tone)
        }
        val adhNow = Health.adherence(d.meds, d.medLogs, today.dayOfMonth - 1, today).takeIf { today.dayOfMonth > 1 }
        val adhBefore = Health.adherence(d.meds, d.medLogs, lastTo.dayOfMonth, thisFrom)
        if (adhNow != null && adhBefore != null) {
            val diff = adhNow - adhBefore
            out += Comparison("Medicine doses taken", "${(adhNow * 100).roundToInt()}%", "${(adhBefore * 100).roundToInt()}%",
                if (abs(diff) < 0.05f) Tone.NEUTRAL else if (diff > 0) Tone.GOOD else Tone.WATCH)
        }
        val fNow = d.fasts.count { f -> f.endTime?.let { !day(it).isBefore(thisFrom) } == true }
        val fBefore = d.fasts.count { f -> f.endTime?.let { day(it).let { x -> !x.isBefore(lastFrom) && !x.isAfter(lastTo) } } == true }
        if (fNow + fBefore > 0) out += Comparison("Fasts completed", "$fNow", "$fBefore", Tone.NEUTRAL)
        return out
    }
}
