package com.sano.fasting.domain

import com.sano.fasting.data.CycleEntryEntity
import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class FlowLevel(val key: String, val label: String) {
    SPOTTING("spotting", "Spotting"),
    LIGHT("light", "Light"),
    MEDIUM("medium", "Medium"),
    HEAVY("heavy", "Heavy");

    val isFullFlow: Boolean get() = this != SPOTTING

    companion object {
        fun of(key: String?): FlowLevel? = entries.firstOrNull { it.key == key }
    }
}

enum class CycleSymptom(val key: String, val label: String) {
    CRAMPS("cramps", "Cramps"),
    FATIGUE("fatigue", "Fatigue"),
    HEADACHE("headache", "Headache"),
    BLOATING("bloating", "Bloating"),
    TENDER("tender", "Tender"),
    BACKACHE("backache", "Backache"),
    ACNE("acne", "Breakouts"),
    NAUSEA("nausea", "Nausea"),
    INSOMNIA("insomnia", "Poor sleep");

    companion object {
        fun parse(csv: String): Set<CycleSymptom> =
            csv.split(',').mapNotNull { key -> entries.firstOrNull { it.key == key.trim() } }.toSet()

        fun csv(items: Collection<CycleSymptom>): String =
            entries.filter { it in items }.joinToString(",") { it.key }
    }
}

enum class CycleMood(val key: String, val label: String) {
    CALM("calm", "Calm"),
    HAPPY("happy", "Good"),
    ENERGETIC("energetic", "Energetic"),
    LOW("low", "Low"),
    ANXIOUS("anxious", "Anxious"),
    IRRITABLE("irritable", "Irritable");

    companion object {
        fun of(key: String?): CycleMood? = entries.firstOrNull { it.key == key }
    }
}

enum class OvulationResult(val key: String, val label: String) {
    NEGATIVE("negative", "Low"),
    HIGH("high", "High"),
    PEAK("peak", "Peak");

    companion object {
        fun of(key: String?): OvulationResult? = entries.firstOrNull { it.key == key }
    }
}

enum class CyclePhase(val label: String, val subtitle: String) {
    MENSTRUAL("Menstrual", "Period days"),
    FOLLICULAR("Follicular", "Preparing for ovulation"),
    FERTILE("Fertile window", "Estimated ovulation window"),
    LUTEAL("Luteal", "Post-ovulation phase"),
}

data class PeriodSpan(
    val start: LocalDate,
    val end: LocalDate,
    val lengthDays: Int,
    val cycleLengthAfter: Int?,
)

data class CycleSummary(
    val spans: List<PeriodSpan>,
    val averageCycleLength: Int,
    val averagePeriodLength: Int,
    val currentCycleDay: Int?,
    val currentPhase: CyclePhase?,
    val nextPeriodStart: LocalDate?,
    val daysUntilNextPeriod: Int?,
    val ovulationDay: LocalDate?,
    val fertileDays: Set<LocalDate>,
    val predictedPeriodDays: Set<LocalDate>,
    val isOnPeriodToday: Boolean,
)

object CycleTracker {
    /**
     * Groups logged cycle entries into distinct periods and derives average cycle length,
     * current cycle day/phase, fertile window, and next predicted period dates.
     */
    fun summarize(
        entries: List<CycleEntryEntity>,
        configuredCycleLength: Int = 28,
        configuredPeriodLength: Int = 5,
        today: LocalDate = LocalDate.now(),
    ): CycleSummary {
        val defaultCycle = configuredCycleLength.coerceIn(18, 45)
        val defaultPeriod = configuredPeriodLength.coerceIn(2, 10)

        val bleeding = entries
            .mapNotNull { entry ->
                FlowLevel.of(entry.flow)?.let { LocalDate.ofEpochDay(entry.epochDay) to it }
            }
            .sortedBy { it.first }

        // Group entries within <= 1 gap day into candidate bleeding clusters, then drop isolated 1-day spotting
        // clusters that aren't within 2 days of full flow so mid-cycle spotting does not distort period boundaries.
        val rawClusters = mutableListOf<List<Pair<LocalDate, FlowLevel>>>()
        var current = mutableListOf<Pair<LocalDate, FlowLevel>>()
        for (item in bleeding) {
            if (current.isEmpty()) {
                current.add(item)
            } else {
                val gap = ChronoUnit.DAYS.between(current.last().first, item.first)
                if (gap <= 2) {
                    current.add(item)
                } else {
                    rawClusters += current
                    current = mutableListOf(item)
                }
            }
        }
        if (current.isNotEmpty()) rawClusters += current

        val periodClusters = rawClusters.filter { cluster ->
            cluster.any { it.second.isFullFlow } || cluster.size >= 2
        }

        val spanStarts = periodClusters.map { it.first().first }
        val spans = periodClusters.mapIndexed { idx, cluster ->
            val start = cluster.first().first
            val end = cluster.last().first
            val len = (ChronoUnit.DAYS.between(start, end).toInt() + 1).coerceAtLeast(1)
            val cycleAfter = spanStarts.getOrNull(idx + 1)?.let { nextStart ->
                val diff = ChronoUnit.DAYS.between(start, nextStart).toInt()
                diff.takeIf { it in 18..60 }
            }
            PeriodSpan(start = start, end = end, lengthDays = len, cycleLengthAfter = cycleAfter)
        }

        val measuredCycles = spans.mapNotNull { it.cycleLengthAfter }.takeLast(6)
        val avgCycle = if (measuredCycles.isNotEmpty()) {
            Math.round(measuredCycles.average()).toInt().coerceIn(18, 45)
        } else {
            defaultCycle
        }

        val measuredPeriods = spans.takeLast(6).map { it.lengthDays }.filter { it in 2..12 }
        val avgPeriod = if (measuredPeriods.isNotEmpty()) {
            Math.round(measuredPeriods.average()).toInt().coerceIn(2, 10)
        } else {
            defaultPeriod
        }

        val lastSpan = spans.lastOrNull()
        val lastStart = lastSpan?.start
        val isOnPeriodToday = entries.any { it.epochDay == today.toEpochDay() && FlowLevel.of(it.flow) != null } ||
            (lastSpan != null && !today.isBefore(lastSpan.start) && !today.isAfter(lastSpan.end))

        if (lastStart == null || lastStart.isAfter(today)) {
            return CycleSummary(
                spans = spans,
                averageCycleLength = avgCycle,
                averagePeriodLength = avgPeriod,
                currentCycleDay = null,
                currentPhase = null,
                nextPeriodStart = null,
                daysUntilNextPeriod = null,
                ovulationDay = null,
                fertileDays = emptySet(),
                predictedPeriodDays = emptySet(),
                isOnPeriodToday = isOnPeriodToday,
            )
        }

        val cycleDay = ChronoUnit.DAYS.between(lastStart, today).toInt() + 1
        var nextStart = lastStart.plusDays(avgCycle.toLong())
        while (ChronoUnit.DAYS.between(nextStart, today) > avgPeriod) {
            nextStart = nextStart.plusDays(avgCycle.toLong())
        }
        val daysUntil = ChronoUnit.DAYS.between(today, nextStart).toInt()

        val currentCycleExpectedStart = nextStart
        val ovulationDay = currentCycleExpectedStart.minusDays(14)
        val fertileDays = (-5L..1L).map { ovulationDay.plusDays(it) }.toSet()

        val predicted = mutableSetOf<LocalDate>()
        for (cycleOffset in 0..2) {
            val base = nextStart.plusDays(cycleOffset.toLong() * avgCycle)
            for (d in 0 until avgPeriod) {
                predicted += base.plusDays(d.toLong())
            }
        }

        val phase = when {
            isOnPeriodToday || cycleDay <= avgPeriod -> CyclePhase.MENSTRUAL
            today in fertileDays -> CyclePhase.FERTILE
            today.isBefore(ovulationDay.minusDays(5)) -> CyclePhase.FOLLICULAR
            else -> CyclePhase.LUTEAL
        }

        return CycleSummary(
            spans = spans,
            averageCycleLength = avgCycle,
            averagePeriodLength = avgPeriod,
            currentCycleDay = cycleDay,
            currentPhase = phase,
            nextPeriodStart = nextStart,
            daysUntilNextPeriod = daysUntil,
            ovulationDay = ovulationDay,
            fertileDays = fertileDays,
            predictedPeriodDays = predicted,
            isOnPeriodToday = isOnPeriodToday,
        )
    }
}
