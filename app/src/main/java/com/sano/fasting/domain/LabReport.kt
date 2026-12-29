package com.sano.fasting.domain

import kotlinx.serialization.Serializable
import java.text.Normalizer
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Locale
import kotlin.math.abs

/** One printed line of a report, split where the columns are. */
data class ReportLine(val cells: List<String>) {
    val text: String get() = cells.joinToString(" ")
}

/** Why the app is not sure about a result and asks instead of filling it in. */
@Serializable
enum class Doubt { DIFFERENT_VALUES, NO_UNIT, UNKNOWN_UNIT, NOT_EXACT, UNUSUAL }

/** A result read from a report, already in the app's own unit. */
@Serializable
data class ReadResult(
    /** Key in [LabCatalog], or null for a test the app has no entry for. */
    val marker: String?,
    val name: String,
    val value: Double,
    val unit: String,
    val low: Double? = null,
    val high: Double? = null,
    val doubt: Doubt? = null,
    /** The values to choose from, for [Doubt.DIFFERENT_VALUES]. */
    val options: List<Double> = emptyList(),
    /** What the report says, when that is not simply the value. */
    val printed: String? = null,
)

data class ReadReport(
    val results: List<ReadResult>,
    val taken: LocalDateTime?,
    /** The day and month could be either way round. */
    val dateUnsure: Boolean,
    val lab: String?,
    val person: String?,
)

/**
 * Finds lab results in the text of a report. It knows no particular lab's layout: a result is a line with a known
 * test name, a number, and usually a unit and a range. Anything that could be read two ways is marked with a [Doubt].
 */
object LabReport {
    fun read(pages: List<List<ReportLine>>, today: LocalDate = LocalDate.now()): ReadReport {
        val lines = pages.flatten()
        val hits = mutableListOf<ReadResult>()
        var urine = false
        var table = false
        pages.forEach { page ->
            page.forEachIndexed { i, line ->
                val t = line.text.lowercase()
                when {
                    "sample type" in t || "specimen" in t -> urine = "urine" in t
                    t.trim().startsWith("urine") && line.text.none(Char::isDigit) -> urine = true
                    URINE_OVER.containsMatchIn(t) && line.cells.size == 1 -> urine = false
                }
                if (HEADER.containsMatchIn(t)) table = true else if (t.trim().startsWith("comment") || t.trim().startsWith("interpretation")) table = false
                val hit = result(line, page.getOrNull(i - 1), page.getOrNull(i + 1), table) ?: return@forEachIndexed
                // The same names mean something else in urine.
                if (!(urine && hit.marker in BLOOD_ONLY)) hits += hit
            }
        }
        val (taken, unsure) = date(lines, today)
        return ReadReport(merge(hits), taken, unsure, lab(lines), person(lines))
    }

    // ---- One line ----

    private fun result(line: ReportLine, before: ReportLine?, after: ReportLine?, table: Boolean): ReadResult? {
        // Ranges are hidden first, so "13 - 17" is never taken for a result.
        val text = line.cells.joinToString(" | ")
        val ranges = RANGE.findAll(text).map { it.range }.toList()
        for (m in NUMBER.findAll(text)) {
            if (ranges.any { m.groups[2]!!.range.first in it }) continue
            val rest = text.substring(m.range.last + 1)
            if (MONTH_NEXT.containsMatchIn(rest)) return null
            val lead = text.substring(0, m.range.first).trim(' ', '|')
            val key = if (lead.isEmpty()) {
                // A name printed over two lines sits half above and half below its number.
                val up = before?.takeIf { l -> NUMBER.find(l.text) == null }?.cells?.firstOrNull() ?: continue
                val down = after?.cells?.firstOrNull()?.takeIf { NUMBER.find(it) == null }
                (down?.let { marker("$up $it") } ?: marker(up) ?: continue).takeIf { follows(rest) } ?: continue
            } else marker(lead.replace("|", " ")) ?: marker(lead.substringBefore('|')) 
            if (key != null) return known(LabCatalog.of(key)!!, m, lead, rest)
            if (table && lead.isNotEmpty() && '|' !in lead) return other(lead, m, rest)
        }
        return null
    }

    private fun follows(rest: String) = rest.withoutFlag().let { UNIT.find(it) != null || RANGE.matchesAt(it, 0) }

    private fun String.withoutFlag() = trimStart(' ', '|').replace(FLAG, "").trimStart(' ', '|')

    private fun known(marker: LabMarker, m: MatchResult, lead: String, rest: String): ReadResult {
        val tail = rest.withoutFlag()
        // Some labs print the unit and range before the result.
        val earlier = lead.split('|').drop(1).map { it.trim() }
        val found = UNIT.find(tail) ?: earlier.firstNotNullOfOrNull { UNIT.find(it) }
        val raw = found?.value?.trim() ?: ANY_UNIT.find(tail)?.value
        val number = m.groupValues[2].replace(",", "").toDouble()
        val (lo, hi) = range(if (raw != null && tail.startsWith(raw)) tail.substring(raw.length) else tail).let { if (it.first == null && it.second == null) range(earlier.joinToString("|")) else it }
        val scale = if (raw == null) 1.0 else scale(marker, raw)
        val k = scale ?: 1.0
        val value = tidy(number * k)
        val next = SECOND.find(tail)?.takeIf { !RANGE.matchesAt(tail, 0) }?.groupValues?.get(1)?.toDoubleOrNull()
        val sign = m.groupValues[1]
        val doubt = when {
            scale == null -> Doubt.UNKNOWN_UNIT
            next != null && next != number -> Doubt.DIFFERENT_VALUES
            sign.isNotEmpty() -> Doubt.NOT_EXACT
            raw == null && marker.unit != "ratio" && !similar(marker, lo, hi) -> Doubt.NO_UNIT
            unusual(marker, value) -> Doubt.UNUSUAL
            else -> null
        }
        return ReadResult(
            marker.key, marker.name, value, marker.unit, lo?.let { tidy(it * k) }, hi?.let { tidy(it * k) }, doubt,
            if (doubt == Doubt.DIFFERENT_VALUES) listOf(value, tidy(next!! * k)) else emptyList(),
            when {
                sign.isNotEmpty() -> "$sign ${m.groupValues[2]}" + raw?.let { " $it" }.orEmpty()
                scale == null || k != 1.0 -> "${m.groupValues[2]} $raw"
                else -> null
            },
        )
    }

    /** A test the app does not know is kept only when the line is plainly a table row with a unit and a range. */
    private fun other(name: String, m: MatchResult, rest: String): ReadResult? {
        val tail = rest.withoutFlag()
        val unit = UNIT.find(tail)?.value?.trim() ?: return null
        val (lo, hi) = range(tail.substring(unit.length))
        if (lo == null && hi == null || m.groupValues[1].isNotEmpty() || name.length !in 3..40 || !name.first().isLetter()) return null
        return ReadResult(null, name.trim(' ', '-', ':'), m.groupValues[2].replace(",", "").toDouble(), unit, lo, hi)
    }

    private fun range(text: String): Pair<Double?, Double?> {
        text.split('|').map { it.trim() }.filter { it.isNotEmpty() }.forEach { cell ->
            val c = cell.trimStart('(', '[').replace(GOOD, "")
            RANGE.matchAt(c, 0)?.let { r ->
                val lo = r.groupValues[1].toDouble(); val hi = r.groupValues[2].toDouble()
                if (!c.substring(r.range.last + 1).startsWith(":") && lo < hi) return lo to hi
            }
            BOUND.matchAt(c, 0)?.let { b ->
                val n = b.groupValues[2].toDouble()
                return if (b.groupValues[1].let { it.startsWith(">") || it == "≥" }) n to null else null to n
            }
        }
        return null to null
    }

    /** Without a printed unit, a familiar range still shows which unit is meant. */
    private fun similar(m: LabMarker, lo: Double?, hi: Double?): Boolean {
        fun near(a: Double?, b: Double?) = if (a == null || b == null || a == 0.0 || b == 0.0) null else a / b in 0.5..2.0
        return listOfNotNull(near(lo, m.low), near(hi, m.high)).let { it.isNotEmpty() && it.all { ok -> ok } }
    }

    private fun unusual(m: LabMarker, v: Double) = v != 0.0 && ((m.high ?: m.low)?.let { v > it * 20 } == true || m.low?.let { v < it / 20 } == true)

    private fun tidy(v: Double) = String.format(Locale.US, "%.4g", v).toDouble().let { if (abs(it - v) < 1e-9 * abs(v)) v else if (abs(v) >= 1000) Math.round(v * 10) / 10.0 else Math.round(v * 10_000) / 10_000.0 }

    // ---- The whole report ----

    /** Reports print results in a summary and again in detail. Equal ones become one; different ones become a question. */
    private fun merge(hits: List<ReadResult>): List<ReadResult> =
        hits.groupBy { it.marker ?: it.name.lowercase() }.values.map { same ->
            val sure = same.filter { it.doubt == null }.ifEmpty { same }
            val best = sure.firstOrNull { it.low != null || it.high != null } ?: sure.first()
            val values = (same.filter { it.doubt == null || it.doubt == Doubt.DIFFERENT_VALUES }.ifEmpty { same }).flatMap { it.options.ifEmpty { listOf(it.value) } }
                .fold(listOf<Double>()) { seen, v -> if (seen.any { abs(it - v) <= abs(v) * 0.005 }) seen else seen + v }
            if (values.size > 1) best.copy(doubt = Doubt.DIFFERENT_VALUES, options = values.take(4)) else best
        }.sortedBy { r -> LabCatalog.markers.indexOfFirst { it.key == r.marker }.let { if (it < 0) Int.MAX_VALUE else it } }

    private fun date(lines: List<ReportLine>, today: LocalDate): Pair<LocalDateTime?, Boolean> {
        data class D(val at: LocalDateTime, val unsure: Boolean, val timed: Boolean)
        val all = lines.flatMap { NUMERIC_DATE.findAll(it.text).toList() }
        val monthFirst = all.any { it.groupValues[2].toInt() > 12 } && all.none { it.groupValues[1].toInt() > 12 }
        val dayFirst = all.any { it.groupValues[1].toInt() > 12 }
        fun year(s: String) = s.toInt().let { if (it < 100) 2000 + it else it }
        fun at(text: String): D? {
            fun build(y: Int, m: Int, d: Int, end: Int, unsure: Boolean): D? = runCatching { LocalDate.of(y, m, d) }.getOrNull()
                ?.takeIf { it <= today.plusDays(1) && it.year > 1950 }?.let { day ->
                    val t = CLOCK.find(text, end)?.takeIf { it.range.first - end <= 4 }?.let { c ->
                        val h = c.groupValues[1].toInt(); val pm = c.groupValues[3].lowercase()
                        runCatching { LocalTime.of(if (pm == "pm" && h < 12) h + 12 else if (pm == "am" && h == 12) 0 else h, c.groupValues[2].toInt()) }.getOrNull()
                    }
                    D(day.atTime(t ?: LocalTime.of(9, 0)), unsure, t != null)
                }
            NAMED_DATE.find(text)?.let { r -> return build(year(r.groupValues[3]), MONTHS.indexOf(r.groupValues[2].take(3).lowercase()) + 1, r.groupValues[1].toInt(), r.range.last + 1, false) }
            ISO_DATE.find(text)?.let { r -> return build(r.groupValues[1].toInt(), r.groupValues[2].toInt(), r.groupValues[3].toInt(), r.range.last + 1, false) }
            NUMERIC_DATE.find(text)?.let { r ->
                val a = r.groupValues[1].toInt(); val b = r.groupValues[2].toInt()
                return build(year(r.groupValues[3]), if (monthFirst) a else b, if (monthFirst) b else a, r.range.last + 1, a <= 12 && b <= 12 && a != b && !monthFirst && !dayFirst)
            }
            return null
        }
        for (label in listOf(COLLECTED, REPORTED)) {
            val found = lines.indices.mapNotNull { i ->
                val r = label.find(lines[i].text) ?: return@mapNotNull null
                at(lines[i].text.substring(r.range.last + 1)) ?: lines.getOrNull(i + 1)?.let { at(it.text) }
            }
            val best = found.firstOrNull { !it.unsure } ?: found.firstOrNull()
            (found.firstOrNull { it.timed && it.at.toLocalDate() == best?.at?.toLocalDate() } ?: best)?.let { return it.at to it.unsure }
        }
        return null to false
    }

    private fun lab(lines: List<ReportLine>): String? {
        val i = lines.indexOfFirst { "performed at" in it.text.lowercase() }
        val named = if (i >= 0) lines[i].text.substringAfter("performed at").trim(' ', ':').ifEmpty { lines.getOrNull(i + 1)?.text.orEmpty() } else ""
        return (named.takeIf { it.length in 3..60 }
            ?: lines.take(40).flatMap { it.cells }.firstOrNull { it.length in 5..60 && ':' !in it && LAB_NAME.containsMatchIn(it) })?.trim()
    }

    private fun person(lines: List<ReportLine>): String? {
        lines.forEach { line ->
            line.cells.forEachIndexed { i, cell ->
                val r = PERSON.find(cell) ?: return@forEachIndexed
                val name = cell.substring(r.range.last + 1).trim(' ', ':').ifEmpty { line.cells.getOrNull(i + 1).orEmpty().trim(' ', ':') }
                    .replace(TITLE, "").trim()
                if (name.length in 2..50 && name.none(Char::isDigit)) return name.lowercase().split(' ').joinToString(" ") { w -> w.replaceFirstChar(Char::uppercase) }
            }
        }
        return null
    }

    // ---- Names ----

    private fun words(name: String): List<String> = Normalizer.normalize(name, Normalizer.Form.NFKD).lowercase()
        .replace(Regex("\\p{M}+"), "").replace("haem", "hem").replace("leuco", "leuko")
        .replace(Regex("[^a-z0-9]+"), " ").trim().split(' ').filter { it.isNotEmpty() && it !in FILLER }

    private fun key(name: String): String = words(name).let { w -> if ("hdl" in w && "ldl" in w || "ratio" in w) w else w.sorted() }.joinToString(" ")

    /** The catalogue key for a printed name: as printed, without what is in brackets, or only what is in brackets. */
    internal fun marker(name: String): String? {
        val bare = name.replace(Regex("\\([^)]*\\)"), " ").replace(Regex("\\([^)]*$"), " ")
        val inside = Regex("\\(([^)]*)\\)").find(name)?.groupValues?.get(1)
        return listOfNotNull(name, bare, inside?.takeIf { bare.isNotBlank() }).firstNotNullOfOrNull { ALIASES[key(it).ifEmpty { "-" }] }
    }

    private val FILLER = setOf("serum", "plasma", "quantitative", "level", "levels", "estimation", "test", "s", "ultrasensitive", "ultra", "sensitive", "calculated", "direct method")

    private val ALIASES: Map<String, String> = mapOf(
        "hba1c" to "hba1c|glycosylated hemoglobin|glycated hemoglobin|glycosylated hemoglobin hba1c|hemoglobin a1c|a1c|hba1c glycosylated hemoglobin",
        "fbs" to "fasting glucose|glucose fasting|fasting blood sugar|fbs|fasting blood glucose|blood glucose fasting|blood sugar fasting|fasting plasma glucose|glucose fasting fbs|sugar fasting",
        "ppbs" to "ppbs|post prandial blood sugar|glucose post prandial|glucose pp|postprandial glucose|glucose postprandial|post meal glucose 2h|blood sugar pp|blood glucose post prandial|postprandial blood sugar|glucose 2 hours post meal",
        "insulin" to "insulin fasting|fasting insulin",
        "eag" to "estimated average glucose|eag|average blood glucose|mean blood glucose|average glucose|estimated average glucose eag|mean plasma glucose",
        "tsh" to "tsh|thyroid stimulating hormone|tsh thyroid stimulating hormone|thyrotropin|tsh 3rd generation",
        "ft4" to "free t4|ft4|free thyroxine|t4 free|free t4 ft4|thyroxine free",
        "ft3" to "free t3|ft3|free triiodothyronine|t3 free|triiodothyronine free",
        "t4" to "total t4|t4|thyroxine total|total thyroxine|t4 thyroxine|total thyroxine t4|thyroxine",
        "t3" to "total t3|t3|triiodothyronine total|total triiodothyronine|t3 triiodothyronine|total triiodothyronine t3|triiodothyronine",
        "anti_tpo" to "anti tpo|anti tpo antibodies|anti thyroid peroxidase|tpo antibody|anti thyroid peroxidase antibody|thyroid peroxidase antibodies|tpo antibodies",
        "chol" to "total cholesterol|cholesterol|cholesterol total",
        "ldl" to "ldl cholesterol|ldl|ldl c|low density lipoprotein|ldl cholesterol direct|low density lipoprotein cholesterol|cholesterol ldl direct",
        "hdl" to "hdl cholesterol|hdl|hdl c|high density lipoprotein|hdl cholesterol direct|high density lipoprotein cholesterol|cholesterol hdl direct",
        "trig" to "triglycerides|triglyceride|tg",
        "non_hdl" to "non hdl cholesterol|non hdl|non hdl c",
        "vldl" to "vldl cholesterol|vldl|vldl c",
        "chol_hdl" to "cholesterol hdl cholesterol|cholesterol hdl cholesterol ratio|tc hdl cholesterol ratio|total cholesterol hdl ratio|cholesterol hdl ratio|chol hdl ratio|tc hdl ratio|total cholesterol hdl cholesterol ratio|tc hdl c ratio",
        "ldl_hdl" to "ldl hdl cholesterol|ldl hdl cholesterol ratio|ldl hdl ratio|ldl hdl|ldl c hdl c ratio|ldl cholesterol hdl cholesterol ratio",
        "creatinine" to "creatinine|blood creatinine",
        "egfr" to "egfr|estimated gfr|gfr estimated|estimated glomerular filtration rate|egfr ckd epi",
        "urea" to "blood urea nitrogen|bun|urea nitrogen|blood urea nitrogen bun|urea nitrogen blood",
        "blood_urea" to "urea|blood urea",
        "uric_acid" to "uric acid",
        "uacr" to "microalbumin albumin creatinine ratio|albumin creatinine ratio|urine albumin creatinine ratio|microalbumin creatinine ratio|acr|uacr|urine albumin creatinine|urinary albumin creatinine ratio",
        "alt" to "alt|sgpt|alanine transaminase|alanine aminotransferase|alt sgpt|sgpt alt|alanine transaminase sgpt",
        "ast" to "ast|sgot|aspartate transaminase|aspartate aminotransferase|ast sgot|sgot ast|aspartate transaminase sgot",
        "alp" to "alkaline phosphatase|alp|alkaline phosphatase alp",
        "ggt" to "ggt|gamma glutamyl transferase|gamma glutamyltransferase|ggtp|gamma gt|gamma glutamyl transpeptidase|gamma glutamyl transferase ggt",
        "bilirubin" to "total bilirubin|bilirubin",
        "bilirubin_direct" to "direct bilirubin|conjugated bilirubin|bilirubin conjugated direct",
        "bilirubin_indirect" to "indirect bilirubin|unconjugated bilirubin|bilirubin unconjugated indirect",
        "albumin" to "albumin",
        "protein_total" to "total protein|total proteins|protein|proteins total",
        "globulin" to "globulin",
        "ag_ratio" to "a g ratio|albumin globulin ratio|ag ratio",
        "hb" to "hemoglobin|hb|hgb|hemoglobin hb",
        "wbc" to "total leukocyte count|wbc|white blood cells|wbc count|tlc|total wbc count|white blood cell count|leukocyte count|total leukocytes count|total leukocyte count tlc|total leukocyte count wbc|white blood cells wbc",
        "platelets" to "platelet count|platelets|plt|platelets count",
        "rbc" to "rbc|red blood cells|rbc count|total rbc count|red blood cell count|erythrocyte count|total rbc|total red blood cells",
        "hct" to "hct|hematocrit|pcv|packed cell volume|hematocrit pcv|pcv hematocrit",
        "mcv" to "mcv|mean corpuscular volume", "mch" to "mch|mean corpuscular hemoglobin|mean cell hemoglobin",
        "mchc" to "mchc|mean corpuscular hemoglobin concentration|mean corpuscular hemoglobin conc", "rdw" to "rdw cv|rdw|red cell distribution width|red cell distribution width rdw cv",
        "neutrophils" to "neutrophils|neutrophil|segmented neutrophils|polymorphs", "lymphocytes" to "lymphocytes|lymphocyte", "monocytes" to "monocytes|monocyte",
        "eosinophils" to "eosinophils|eosinophil", "basophils" to "basophils|basophil",
        "abs_neutrophils" to "absolute neutrophil count|absolute neutrophils|neutrophils absolute|neutrophils absolute count|anc",
        "abs_lymphocytes" to "absolute lymphocyte count|absolute lymphocytes|lymphocytes absolute|lymphocytes absolute count|alc",
        "abs_monocytes" to "absolute monocyte count|absolute monocytes|monocytes absolute|monocytes absolute count|amc",
        "abs_eosinophils" to "absolute eosinophil count|absolute eosinophils|eosinophils absolute|eosinophils absolute count|aec",
        "abs_basophils" to "absolute basophil count|absolute basophils|basophils absolute|basophils absolute count|abc",
        "mpv" to "mpv|mean platelet volume", "pdw" to "pdw|platelet distribution width",
        "vit_d" to "vitamin d|vitamin d 25 oh|25 oh vitamin d|vitamin d 25 hydroxy|25 hydroxy vitamin d|vitamin d total|vitamin d 25 hydroxy total|25 oh vitamin d total|vitamin d total 25 hydroxy|vit d",
        "vit_b12" to "vitamin b12|b12|vit b12|cyanocobalamin|vitamin b 12", "folate" to "folate|folic acid|vitamin b9|vitamin b9 folic acid",
        "ferritin" to "ferritin", "iron" to "iron|serum iron", "tibc" to "tibc|total iron binding capacity|total iron binding capacity tibc",
        "uibc" to "uibc|unsaturated iron binding capacity|unsaturated iron binding capacity uibc", "transferrin_sat" to "transferrin saturation|saturation transferrin|iron saturation|percent transferrin saturation",
        "calcium" to "calcium|calcium total|total calcium", "magnesium" to "magnesium", "phosphorus" to "phosphorus|phosphate|inorganic phosphorus|phosphorus inorganic",
        "sodium" to "sodium|sodium na", "potassium" to "potassium|potassium k", "chloride" to "chloride|chloride cl",
        "crp" to "crp|hs crp|hscrp|c reactive protein|high sensitivity c reactive protein|c reactive protein crp|high c reactive protein|hs c reactive protein",
        "esr" to "esr|erythrocyte sedimentation rate|erythrocyte sedimentation rate esr", "homocysteine" to "homocysteine",
        "rheumatoid" to "rheumatoid factor|ra factor|rf|rheumatoid factor ra",
    ).flatMap { (k, names) -> names.split('|').map { key(it) to k } }.toMap()

    // ---- Units ----

    private fun unit(raw: String): String = Normalizer.normalize(raw, Normalizer.Form.NFKC).lowercase().replace('μ', 'u').replace('µ', 'u')
        .replace("mcg", "ug").replace("cu.mm", "ul").replace("cumm", "ul").replace("cu mm", "ul").replace("mm3", "ul").replace("mm^3", "ul").replace("creatinine", "")
        .replace(Regex("[\\s×*^]"), "").trimStart('x').removeSuffix(".")
        .let { u -> SAME[u] ?: u }

    private val SAME = buildMap {
        fun all(to: String, vararg from: String) = from.forEach { put(it, to) }
        all("ng/ml", "ug/l"); all("pg/ml", "ng/l"); all("miu/l", "uiu/ml", "uu/ml", "mu/l"); all("u/l", "iu/l"); all("mmol/l", "meq/l")
        all("mm/hr", "mm/h", "mm/1sthour", "mm/1sthr", "mm1sthr", "mm1sthour", "mm/hour")
        all("103/ul", "thou/ul", "k/ul", "109/l", "thousand/ul", "thousands/ul", "10e3/ul", "10e9/l")
        all("106/ul", "million/ul", "millions/ul", "mill/ul", "mili/ul", "mil/ul", "m/ul", "1012/l", "10e6/ul", "10e12/l")
        all("/ul", "cells/ul", "cell/ul"); all("lakh/ul", "lakhs/ul", "lac/ul", "lacs/ul"); all("mg/g", "ug/mg", "mg/gm"); all("g/dl", "gm/dl", "g%", "gm%", "gms/dl")
        all("ml/min/1.73m2", "ml/min/1.73sqm", "ml/min/1.73m²", "ml/min"); all("mg/dl", "mg%", "mgs/dl")
    }

    /** What to multiply a printed value by, or null when the unit is not one we know for this test. */
    private fun scale(m: LabMarker, raw: String): Double? {
        val from = unit(raw)
        return if (from == unit(m.unit)) 1.0 else SCALES["${m.key} $from"]
    }

    private val SCALES: Map<String, Double> = buildMap {
        fun of(unit: String, k: Double, vararg keys: String) = keys.forEach { put("$it $unit", k) }
        val counts = arrayOf("wbc", "platelets", "abs_neutrophils", "abs_lymphocytes", "abs_monocytes", "abs_eosinophils", "abs_basophils")
        of("/ul", 0.001, *counts); of("lakh/ul", 100.0, "platelets"); of("/ul", 1e-6, "rbc")
        of("mmol/l", 18.0182, "fbs", "ppbs", "eag"); of("mmol/l", 38.67, "chol", "ldl", "hdl", "non_hdl", "vldl"); of("mmol/l", 88.57, "trig")
        of("umol/l", 1 / 88.42, "creatinine"); of("umol/l", 1 / 59.48, "uric_acid"); of("umol/l", 1 / 17.1, "bilirubin", "bilirubin_direct", "bilirubin_indirect")
        of("mmol/l", 2.801, "urea"); of("mmol/l", 6.006, "blood_urea"); of("mg/mmol", 8.84, "uacr")
        of("g/l", 0.1, "hb", "mchc", "albumin", "globulin", "protein_total"); of("l/l", 100.0, "hct")
        of("nmol/l", 1 / 2.496, "vit_d"); of("pmol/l", 1.355, "vit_b12"); of("nmol/l", 0.4413, "folate"); of("umol/l", 5.587, "iron", "tibc", "uibc")
        of("mmol/l", 4.008, "calcium"); of("mmol/l", 2.431, "magnesium"); of("mmol/l", 3.097, "phosphorus")
        of("ng/ml", 100.0, "t3"); of("nmol/l", 65.1, "t3"); of("nmol/l", 1 / 12.87, "t4"); of("pmol/l", 1 / 12.87, "ft4"); of("pmol/l", 1 / 1.536, "ft3")
        of("mg/dl", 10.0, "crp")
    }

    // ---- Patterns ----

    private const val N = "\\d+(?:\\.\\d+)?"
    private val NUMBER = Regex("(?<![\\w.,/:^-])([<>≤≥]=?)?\\s*(\\d{1,3}(?:,\\d{3})+(?:\\.\\d+)?|$N)(?=\\s|$|\\||[HL*](?:\\s|$|\\|)|%|fL|pg|[a-zµμ]{1,4}/)")
    private val RANGE = Regex("(?<![\\d.])($N)\\s*(?:-|–|—|to)\\s*($N)(?![\\d.]*\\s*:)")
    private val BOUND = Regex("(<\\s*=?|>\\s*=?|≤|≥|up\\s*to|less than)\\s*($N)", RegexOption.IGNORE_CASE)
    private val GOOD = Regex("^(?:low\\s*\\(desirable\\)|normal|desirable|optimal|non[- ]diabetic|adults?)\\s*:?\\s*", RegexOption.IGNORE_CASE)
    private val SECOND = Regex("^($N)(?=\\s|$|\\|)")
    private val FLAG = Regex("^(?:\\*+|[HL]{1,2}|high|low|abnormal|normal|↑|↓)(?=\\s|$|\\|)\\s*", RegexOption.IGNORE_CASE)
    private val MONTHS = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
    private val MONTH_NEXT = Regex("^[\\s/-]*(?:${MONTHS.joinToString("|")})", RegexOption.IGNORE_CASE)
    private const val PER = "\\s*/\\s*"
    private const val VOLUME = "(?:cu\\.?\\s?mm|mm\\^?3|[uµμ]l|l)"
    private val UNIT = Regex(
        "^(?:%|ratio|fl|pg(?!\\w|\\s*/)|mm(?:$PER| )(?:1st )?(?:hr|hour|h)|(?:ml)$PER(?:min)(?:${PER}1.73\\s*(?:m2|m²|m\\^2|sq\\.?m))?|" +
            "(?:x\\s*|×\\s*)?10\\s*[\\^*]?\\s*(?:3|6|9|12|³|⁶|⁹|¹²)$PER$VOLUME|(?:thou(?:sands?)?|k|mill?(?:ions?)?|mili|lakhs?|lacs?|cells?)?$PER$VOLUME(?!\\w)|" +
            "(?:m[gG]|mcg|gms?|g|ng|pg|[uµμ]g|mmol|[uµμ]mol|nmol|pmol|meq|m?iu|[uµμ]iu|m?u|[uµμ]u)$PER(?:dl|ml|l|mmol|mg|gm?(?:\\s+creatinine)?)(?!\\w)|(?:gm?|mg)%)",
        RegexOption.IGNORE_CASE,
    )
    private val ANY_UNIT = Regex("^[A-Za-zµμ%^\\d.]*[A-Za-zµμ][A-Za-zµμ^\\d.]*/[A-Za-zµμ\\d.^]+")
    private val HEADER = Regex("(?:test|investigation|parameter|examination).*(?:result|value|observed)")
    private val URINE_OVER = Regex("profile|serum|blood|liver|thyroid|vitamin|calcium|lipid|hematology|haematology")
    private val BLOOD_ONLY = setOf("albumin", "creatinine", "fbs", "uric_acid", "sodium", "potassium", "chloride", "calcium", "phosphorus", "bilirubin", "urea", "blood_urea", "protein_total", "rbc", "wbc")
    private val NAMED_DATE = Regex("(\\d{1,2})[\\s/.-]*(${MONTHS.joinToString("|")})[a-z]*[\\s/.,-]*(\\d{4}|\\d{2})(?!\\d)", RegexOption.IGNORE_CASE)
    private val ISO_DATE = Regex("(?<!\\d)(\\d{4})-(\\d{1,2})-(\\d{1,2})(?!\\d)")
    private val NUMERIC_DATE = Regex("(?<!\\d)(\\d{1,2})[/.-](\\d{1,2})[/.-](\\d{4}|\\d{2})(?!\\d)")
    private val CLOCK = Regex("(\\d{1,2}):(\\d{2})(?::\\d{2})?\\s*(am|pm)?", RegexOption.IGNORE_CASE)
    private val COLLECTED = Regex("collection date|date of collection|sample collect\\w*|collected(?: on| at| date)?|sample drawn|collection", RegexOption.IGNORE_CASE)
    private val REPORTED = Regex("report(?:ed)?(?: date| on)?|registered(?: on)?|date", RegexOption.IGNORE_CASE)
    private val LAB_NAME = Regex("diagnostic|patholog|laborator|\\blabs?\\b|hospital|clinic\\b|healthcare", RegexOption.IGNORE_CASE)
    private val PERSON = Regex("^\\s*(?:(?:customer|patient|client|pt\\.?)(?:'s)?\\s*name\\s*:?|name\\s*:)", RegexOption.IGNORE_CASE)
    private val TITLE = Regex("^(?:mr|mrs|ms|miss|dr|master|smt|shri)\\b[.\\s]*", RegexOption.IGNORE_CASE)
}
