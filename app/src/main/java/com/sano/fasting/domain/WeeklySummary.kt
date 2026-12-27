package com.sano.fasting.domain

import com.sano.fasting.data.MedLogEntity
import com.sano.fasting.data.MedicationEntity
import com.sano.fasting.data.ReminderEntity
import com.sano.fasting.data.UserSettings
import com.sano.fasting.data.VitalEntity
import com.sano.fasting.data.WeightEntity
import com.sano.fasting.data.WorkoutEntity
import java.time.LocalDate

/** A plain-text week for family or a carer. It reports what was logged and never judges or diagnoses. */
object WeeklySummary {
    enum class Section(val title: String) { MEDICINES("Medicines"), READINGS("Readings"), ACTIVITY("Exercise and steps"), REFILLS("Refills"), COMING_UP("Coming up") }

    data class Data(
        val meds: List<MedicationEntity> = emptyList(), val logs: List<MedLogEntity> = emptyList(), val vitals: List<VitalEntity> = emptyList(),
        val weights: List<WeightEntity> = emptyList(), val workouts: List<WorkoutEntity> = emptyList(), val steps: List<Pair<LocalDate, Long>>? = null,
        val reminders: List<ReminderEntity> = emptyList(),
    )

    /** The lines of each section for the seven full days before [today]; sections with nothing to say are left out. */
    fun sections(d: Data, s: UserSettings, today: LocalDate = LocalDate.now()): Map<Section, List<String>> {
        val from = Format.startOfDay(today.minusDays(7))
        val to = Format.startOfDay(today)
        val out = linkedMapOf<Section, List<String>>()
        fun put(k: Section, lines: List<String>) { if (lines.isNotEmpty()) out[k] = lines }

        val doses = (1L..7L).flatMap { i ->
            val date = today.minusDays(i)
            Health.dosesOn(date, d.meds.filter { it.createdAt <= Format.startOfDay(date.plusDays(1)) }, d.logs)
        }
        put(Section.MEDICINES, buildList {
            if (doses.isEmpty()) return@buildList
            add("${doses.count { it.taken }} of ${doses.size} doses marked taken")
            doses.filter { !it.taken }.groupBy { it.med.name }.forEach { (name, list) ->
                val skipped = list.count { it.skipped }
                val open = list.size - skipped
                add("$name: " + listOfNotNull(if (skipped > 0) "$skipped skipped" else null, if (open > 0) "$open not marked" else null).joinToString(", "))
            }
        })

        put(Section.READINGS, buildList {
            val week = d.vitals.filter { it.time in from until to }
            week.filter { it.type == VitalType.BLOOD_PRESSURE.key && it.value2 != null }.takeIf { it.isNotEmpty() }?.let { l ->
                add("Blood pressure: average ${l.map { it.value }.average().toInt()}/${l.mapNotNull { it.value2 }.average().toInt()} from ${count(l.size, "reading")}")
            }
            week.filter { it.type == VitalType.GLUCOSE.key }.takeIf { it.isNotEmpty() }?.let { l ->
                val lo = Health.glucose(l.minOf { it.value }, s.glucoseUnit, withUnit = false)
                val hi = Health.glucose(l.maxOf { it.value }, s.glucoseUnit)
                add("Blood sugar: ${if (l.size == 1) hi else "$lo to $hi"} from ${count(l.size, "reading")}")
            }
            d.weights.filter { it.time < to }.maxByOrNull { it.time }?.takeIf { it.time >= from }?.let { add("Weight: ${Format.weight(it.kg, s.unitSystem)}") }
        })

        put(Section.ACTIVITY, buildList {
            val done = d.workouts.filter { it.time in from until to }
            if (done.isNotEmpty()) add("Exercised ${count(done.size, "time")}, ${done.sumOf { it.minutes }} minutes in all")
            d.steps?.filter { it.first < today && it.second > 0 }?.takeIf { it.isNotEmpty() }?.let { l ->
                add("About ${java.text.NumberFormat.getIntegerInstance().format(l.sumOf { it.second } / l.size)} steps a day")
            }
        })
        put(Section.REFILLS, d.meds.filter(Refills::isLow).map { "${it.name}: ${Refills.label(it)}" })
        val now = Format.startOfDay(today)
        put(Section.COMING_UP, d.reminders.filter { it.kind == ReminderKind.TEST.key }
            .mapNotNull { r -> CadenceSchedule.nextForReminder(r, now)?.let { r to it } }
            .filter { it.second < now + 14 * 86_400_000L }.sortedBy { it.second }.map { (r, at) -> "${r.title}: ${Format.date(at)}" })
        return out
    }

    fun text(name: String, sections: Map<Section, List<String>>, today: LocalDate = LocalDate.now()): String = buildString {
        val first = Format.shortDate(Format.startOfDay(today.minusDays(7)))
        val last = Format.shortDate(Format.startOfDay(today.minusDays(1)))
        append(if (name.isBlank()) "My week" else "${name.trim()}'s week").append(", $first to $last\n")
        sections.forEach { (k, lines) -> append("\n${k.title}\n"); lines.forEach { append("- $it\n") } }
        append("\nSent from VitaSync")
    }

    private fun count(n: Int, word: String) = "$n $word${if (n == 1) "" else "s"}"
}
