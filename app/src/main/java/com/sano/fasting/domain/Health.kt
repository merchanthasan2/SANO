package com.sano.fasting.domain

import com.sano.fasting.data.LabResultEntity
import com.sano.fasting.data.MedLogEntity
import com.sano.fasting.data.MedicationEntity
import com.sano.fasting.data.ReportEntity
import com.sano.fasting.data.UnitSystem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

/** How a reading compares with typical adult reference ranges. Drives colour and wording only. */
enum class Level { LOW, NORMAL, BORDERLINE, HIGH, CRITICAL }

data class Assessment(val level: Level, val label: String)

@kotlinx.serialization.Serializable
enum class GlucoseUnit { MG_DL, MMOL_L }

enum class VitalType(val key: String, val title: String, val short: String) {
    BLOOD_PRESSURE("bp", "Blood pressure", "Blood pressure"),
    GLUCOSE("glucose", "Blood sugar", "Blood sugar"),
    HEART_RATE("heart_rate", "Resting heart rate", "Heart rate"),
    SPO2("spo2", "Blood oxygen", "Blood oxygen"),
    KETONES("ketones", "Blood ketones", "Ketones"),
    TEMPERATURE("temperature", "Body temperature", "Temperature");

    companion object {
        fun of(key: String?): VitalType? = entries.firstOrNull { it.key == key }
    }
}

enum class GlucoseContext(val key: String, val label: String) {
    FASTING("fasting", "Fasting"),
    BEFORE_MEAL("before_meal", "Before meal"),
    AFTER_MEAL("after_meal", "2h after meal"),
    BEDTIME("bedtime", "Bedtime"),
    RANDOM("random", "Random");

    companion object {
        fun of(key: String?): GlucoseContext = entries.firstOrNull { it.key == key } ?: RANDOM
    }
}

/** How a heart rate reading was taken. Entries without a context were logged by hand as resting readings. */
enum class HeartRateContext(val key: String, val label: String) {
    RESTING("resting", "Resting"),
    /** Lowest continuous sample of the day; recalculated as more samples sync. */
    RESTING_MIN("resting_min", "Resting, day's lowest"),
    /** Most recent continuous sample; may be from exercise. */
    LATEST("latest", "Latest, not resting"),
    /** Read from a Bluetooth band; may be from exercise. */
    LIVE("live", "Live, not resting");

    companion object {
        fun of(key: String?): HeartRateContext? = entries.firstOrNull { it.key == key }
        fun isResting(key: String?): Boolean = of(key).let { it != LATEST && it != LIVE }
        fun isDerived(key: String?): Boolean = of(key).let { it == RESTING_MIN || it == LATEST }

        /** An edited reading belongs to the person, so later syncs must not recalculate it. */
        fun afterEdit(key: String?): HeartRateContext = when (of(key)) {
            LATEST, LIVE -> LIVE
            else -> RESTING
        }
    }
}

enum class LabGroup(val title: String) {
    DIABETES("Diabetes"),
    THYROID("Thyroid"),
    LIPIDS("Heart & cholesterol"),
    KIDNEY("Kidney"),
    LIVER("Liver"),
    BLOOD("Blood count"),
    VITAMINS("Vitamins & minerals"),
    INFLAMMATION("Inflammation"),
    OTHER("Other tests"),
}

/**
 * A lab marker with a typical adult reference range. [warnHigh] marks a "borderline" band above [high]
 * (for example HbA1c 5.7–6.4 % is the prediabetes range).
 */
data class LabMarker(
    val key: String,
    val name: String,
    val group: LabGroup,
    val unit: String,
    val low: Double?,
    val high: Double?,
    val warnHigh: Double? = null,
    val decimals: Int = 1,
    val about: String,
    /** Usually only read from a report, so it stays out of forms and lists until there is a result. */
    val extra: Boolean = false,
)

object LabCatalog {
    val markers: List<LabMarker> = listOf(
        // Diabetes
        LabMarker("hba1c", "HbA1c", LabGroup.DIABETES, "%", null, 5.6, 6.4, 1,
            "Average blood sugar over the past 2–3 months. 5.7–6.4 % is the prediabetes range; 6.5 % or higher suggests diabetes."),
        LabMarker("fbs", "Fasting glucose", LabGroup.DIABETES, "mg/dL", 70.0, 99.0, 125.0, 0,
            "Blood sugar after at least 8 hours without food. 100–125 mg/dL is the prediabetes range."),
        LabMarker("ppbs", "Post-meal glucose (2h)", LabGroup.DIABETES, "mg/dL", null, 139.0, 199.0, 0,
            "Blood sugar two hours after eating. 140–199 mg/dL suggests impaired glucose tolerance."),
        LabMarker("insulin", "Fasting insulin", LabGroup.DIABETES, "µIU/mL", 2.0, 25.0, null, 1,
            "High fasting insulin can be an early sign of insulin resistance."),
        // Thyroid
        LabMarker("tsh", "TSH", LabGroup.THYROID, "mIU/L", 0.4, 4.0, null, 2,
            "Thyroid-stimulating hormone. High TSH often means an underactive thyroid; low TSH an overactive one."),
        LabMarker("ft4", "Free T4", LabGroup.THYROID, "ng/dL", 0.8, 1.8, null, 2,
            "The main hormone made by the thyroid, in its active unbound form."),
        LabMarker("ft3", "Free T3", LabGroup.THYROID, "pg/mL", 2.3, 4.2, null, 2,
            "The most active thyroid hormone, in its unbound form."),
        LabMarker("t4", "Total T4", LabGroup.THYROID, "µg/dL", 5.0, 12.0, null, 1,
            "Total thyroxine, bound and unbound."),
        LabMarker("t3", "Total T3", LabGroup.THYROID, "ng/dL", 80.0, 200.0, null, 0,
            "Total triiodothyronine, bound and unbound."),
        LabMarker("anti_tpo", "Anti-TPO antibodies", LabGroup.THYROID, "IU/mL", null, 35.0, null, 0,
            "Raised antibodies point to autoimmune thyroid disease such as Hashimoto's."),
        // Lipids
        LabMarker("chol", "Total cholesterol", LabGroup.LIPIDS, "mg/dL", null, 199.0, 239.0, 0,
            "200–239 mg/dL is borderline high."),
        LabMarker("ldl", "LDL cholesterol", LabGroup.LIPIDS, "mg/dL", null, 99.0, 159.0, 0,
            "\"Bad\" cholesterol. Your doctor may set a lower target if you have other risk factors."),
        LabMarker("hdl", "HDL cholesterol", LabGroup.LIPIDS, "mg/dL", 40.0, null, null, 0,
            "\"Good\" cholesterol. Higher is generally better."),
        LabMarker("trig", "Triglycerides", LabGroup.LIPIDS, "mg/dL", null, 149.0, 199.0, 0,
            "Blood fats that often improve with fasting, less sugar and less alcohol."),
        LabMarker("non_hdl", "Non-HDL cholesterol", LabGroup.LIPIDS, "mg/dL", null, 129.0, 159.0, 0,
            "Total cholesterol minus HDL."),
        // Kidney
        LabMarker("creatinine", "Creatinine", LabGroup.KIDNEY, "mg/dL", 0.6, 1.3, null, 2,
            "A waste product filtered by the kidneys."),
        LabMarker("egfr", "eGFR", LabGroup.KIDNEY, "mL/min/1.73m²", 60.0, null, null, 0,
            "Estimated kidney filtering rate. Below 60 for three months or more suggests chronic kidney disease."),
        LabMarker("urea", "Blood urea nitrogen", LabGroup.KIDNEY, "mg/dL", 7.0, 20.0, null, 0,
            "Another kidney waste marker; also affected by hydration and protein intake."),
        LabMarker("uric_acid", "Uric acid", LabGroup.KIDNEY, "mg/dL", 3.5, 7.2, null, 1,
            "High levels can cause gout and kidney stones."),
        LabMarker("uacr", "Urine albumin/creatinine", LabGroup.KIDNEY, "mg/g", null, 29.0, 299.0, 0,
            "Protein in urine, an early sign of kidney damage, important for people with diabetes."),
        // Liver
        LabMarker("alt", "ALT (SGPT)", LabGroup.LIVER, "U/L", 7.0, 56.0, null, 0,
            "Liver enzyme; raised levels can indicate liver stress such as fatty liver."),
        LabMarker("ast", "AST (SGOT)", LabGroup.LIVER, "U/L", 10.0, 40.0, null, 0,
            "Liver and muscle enzyme."),
        LabMarker("alp", "Alkaline phosphatase", LabGroup.LIVER, "U/L", 44.0, 147.0, null, 0,
            "Enzyme from liver and bone."),
        LabMarker("ggt", "GGT", LabGroup.LIVER, "U/L", 8.0, 61.0, null, 0,
            "Liver enzyme sensitive to alcohol and bile-duct issues."),
        LabMarker("bilirubin", "Total bilirubin", LabGroup.LIVER, "mg/dL", 0.1, 1.2, null, 1,
            "A breakdown product of red blood cells processed by the liver."),
        LabMarker("albumin", "Albumin", LabGroup.LIVER, "g/dL", 3.5, 5.0, null, 1,
            "The main blood protein made by the liver."),
        // Blood count
        LabMarker("hb", "Haemoglobin", LabGroup.BLOOD, "g/dL", 12.0, 17.5, null, 1,
            "Carries oxygen in red blood cells. Low levels mean anaemia."),
        LabMarker("wbc", "White blood cells", LabGroup.BLOOD, "×10³/µL", 4.0, 11.0, null, 1,
            "Immune cells; high counts often accompany infection or inflammation."),
        LabMarker("platelets", "Platelets", LabGroup.BLOOD, "×10³/µL", 150.0, 450.0, null, 0,
            "Cells that help blood clot."),
        LabMarker("rbc", "Red blood cells", LabGroup.BLOOD, "×10⁶/µL", 4.2, 5.9, null, 2,
            "Oxygen-carrying cells."),
        LabMarker("hct", "Haematocrit", LabGroup.BLOOD, "%", 36.0, 52.0, null, 1,
            "The share of blood made up of red cells."),
        // Vitamins & minerals
        LabMarker("vit_d", "Vitamin D (25-OH)", LabGroup.VITAMINS, "ng/mL", 30.0, 100.0, null, 1,
            "Needed for bones, muscles and immunity. Below 20 ng/mL is deficient."),
        LabMarker("vit_b12", "Vitamin B12", LabGroup.VITAMINS, "pg/mL", 200.0, 900.0, null, 0,
            "Needed for nerves and red blood cells. Metformin can lower B12 over time."),
        LabMarker("ferritin", "Ferritin", LabGroup.VITAMINS, "ng/mL", 30.0, 300.0, null, 0,
            "Your iron stores."),
        LabMarker("iron", "Serum iron", LabGroup.VITAMINS, "µg/dL", 60.0, 170.0, null, 0,
            "Iron circulating in the blood."),
        LabMarker("calcium", "Calcium", LabGroup.VITAMINS, "mg/dL", 8.5, 10.5, null, 1,
            "Important for bones, nerves and muscles."),
        LabMarker("magnesium", "Magnesium", LabGroup.VITAMINS, "mg/dL", 1.7, 2.2, null, 1,
            "An electrolyte worth watching during longer fasts."),
        LabMarker("sodium", "Sodium", LabGroup.VITAMINS, "mmol/L", 135.0, 145.0, null, 0,
            "Key electrolyte for fluid balance."),
        LabMarker("potassium", "Potassium", LabGroup.VITAMINS, "mmol/L", 3.5, 5.1, null, 1,
            "Key electrolyte for heart and muscle function."),
        // Inflammation
        LabMarker("crp", "CRP or hs-CRP", LabGroup.INFLAMMATION, "mg/L", null, 3.0, null, 1,
            "A marker of inflammation; above 3 mg/L is linked with higher heart risk."),
        LabMarker("esr", "ESR", LabGroup.INFLAMMATION, "mm/hr", null, 20.0, null, 0,
            "A general, non-specific inflammation marker."),
        LabMarker("homocysteine", "Homocysteine", LabGroup.INFLAMMATION, "µmol/L", null, 15.0, null, 1,
            "Raised levels are linked with B-vitamin deficiency and heart risk."),
        // Read from full reports; shown once there is a result.
        extra("eag", "Estimated average glucose", LabGroup.DIABETES, "mg/dL", null, 114.0, 0, "Average blood sugar worked out from HbA1c."),
        extra("vldl", "VLDL cholesterol", LabGroup.LIPIDS, "mg/dL", null, 30.0, 0, "Cholesterol carried with triglycerides."),
        extra("chol_hdl", "Total to HDL cholesterol ratio", LabGroup.LIPIDS, "ratio", null, 5.0, 1, "Total cholesterol divided by HDL. Lower is generally better."),
        extra("ldl_hdl", "LDL to HDL cholesterol ratio", LabGroup.LIPIDS, "ratio", null, 3.5, 1, "LDL divided by HDL. Lower is generally better."),
        extra("blood_urea", "Urea", LabGroup.KIDNEY, "mg/dL", 17.0, 49.0, 0, "A waste product cleared by the kidneys. About twice the blood urea nitrogen figure."),
        extra("bilirubin_direct", "Direct bilirubin", LabGroup.LIVER, "mg/dL", null, 0.3, 2, "The part of bilirubin already processed by the liver."),
        extra("bilirubin_indirect", "Indirect bilirubin", LabGroup.LIVER, "mg/dL", 0.2, 0.8, 2, "The part of bilirubin not yet processed by the liver."),
        extra("protein_total", "Total protein", LabGroup.LIVER, "g/dL", 6.4, 8.3, 1, "Albumin and globulin together."),
        extra("globulin", "Globulin", LabGroup.LIVER, "g/dL", 2.0, 3.9, 1, "Blood proteins that include antibodies."),
        extra("ag_ratio", "Albumin to globulin ratio", LabGroup.LIVER, "ratio", 0.8, 2.1, 2, "Albumin divided by globulin."),
        extra("mcv", "MCV", LabGroup.BLOOD, "fL", 80.0, 100.0, 1, "The average size of red blood cells."),
        extra("mch", "MCH", LabGroup.BLOOD, "pg", 27.0, 33.0, 1, "The average haemoglobin in a red blood cell."),
        extra("mchc", "MCHC", LabGroup.BLOOD, "g/dL", 31.5, 36.0, 1, "How concentrated haemoglobin is in red blood cells."),
        extra("rdw", "RDW-CV", LabGroup.BLOOD, "%", 11.5, 14.5, 1, "How much red blood cells vary in size."),
        extra("neutrophils", "Neutrophils", LabGroup.BLOOD, "%", 40.0, 80.0, 0, "White cells that mainly fight bacteria."),
        extra("lymphocytes", "Lymphocytes", LabGroup.BLOOD, "%", 20.0, 40.0, 0, "White cells that mainly fight viruses."),
        extra("monocytes", "Monocytes", LabGroup.BLOOD, "%", 2.0, 10.0, 0, "White cells that clear up damaged tissue."),
        extra("eosinophils", "Eosinophils", LabGroup.BLOOD, "%", 1.0, 6.0, 0, "White cells that rise with allergies and some infections."),
        extra("basophils", "Basophils", LabGroup.BLOOD, "%", 0.0, 2.0, 0, "The rarest white cells."),
        extra("abs_neutrophils", "Absolute neutrophils", LabGroup.BLOOD, "×10³/µL", 2.0, 7.0, 2, "The number of neutrophils."),
        extra("abs_lymphocytes", "Absolute lymphocytes", LabGroup.BLOOD, "×10³/µL", 1.0, 3.0, 2, "The number of lymphocytes."),
        extra("abs_monocytes", "Absolute monocytes", LabGroup.BLOOD, "×10³/µL", 0.2, 1.0, 2, "The number of monocytes."),
        extra("abs_eosinophils", "Absolute eosinophils", LabGroup.BLOOD, "×10³/µL", 0.02, 0.5, 2, "The number of eosinophils."),
        extra("abs_basophils", "Absolute basophils", LabGroup.BLOOD, "×10³/µL", 0.0, 0.1, 2, "The number of basophils."),
        extra("mpv", "MPV", LabGroup.BLOOD, "fL", 6.5, 12.0, 1, "The average size of platelets."),
        extra("pdw", "PDW", LabGroup.BLOOD, "fL", 9.0, 17.0, 1, "How much platelets vary in size."),
        extra("folate", "Folate (vitamin B9)", LabGroup.VITAMINS, "ng/mL", 3.1, 20.5, 1, "Needed to make red blood cells."),
        extra("tibc", "Total iron binding capacity", LabGroup.VITAMINS, "µg/dL", 250.0, 460.0, 0, "How much iron the blood could carry."),
        extra("uibc", "Unsaturated iron binding capacity", LabGroup.VITAMINS, "µg/dL", 110.0, 370.0, 0, "The iron-carrying capacity not in use."),
        extra("transferrin_sat", "Transferrin saturation", LabGroup.VITAMINS, "%", 20.0, 50.0, 0, "The share of iron-carrying capacity in use."),
        extra("chloride", "Chloride", LabGroup.VITAMINS, "mmol/L", 98.0, 107.0, 0, "An electrolyte that moves with sodium."),
        extra("phosphorus", "Phosphorus", LabGroup.VITAMINS, "mg/dL", 2.5, 4.5, 1, "Works with calcium in bones."),
        extra("rheumatoid", "Rheumatoid factor", LabGroup.INFLAMMATION, "IU/mL", null, 14.0, 0, "An antibody that can point to rheumatoid arthritis. The limit differs between labs."),
    )

    private fun extra(key: String, name: String, group: LabGroup, unit: String, low: Double?, high: Double?, decimals: Int, about: String) =
        LabMarker(key, name, group, unit, low, high, null, decimals, about, extra = true)

    private val byKey = markers.associateBy { it.key }
    fun of(key: String): LabMarker? = byKey[key]
    /** The usual markers of a group, plus any others in [also]. */
    fun inGroup(group: LabGroup, also: Set<String> = emptySet()) = markers.filter { it.group == group && (!it.extra || it.key in also) }

    /** Markers shown by default in a full-body check-up form, in report order. */
    val checkupGroups = listOf(LabGroup.DIABETES, LabGroup.THYROID, LabGroup.LIPIDS, LabGroup.KIDNEY, LabGroup.LIVER, LabGroup.BLOOD, LabGroup.VITAMINS, LabGroup.INFLAMMATION)
}

object ReportCategories {
    const val CHECKUP = "Full body check-up"
    val all = listOf(CHECKUP, "Blood test", "Urine test", "Imaging / scan", "ECG / heart", "Prescription", "Doctor's notes", "Vaccination", "Other")
}

object Health {
    private const val MGDL_PER_MMOL = 18.0182

    // ---- Units ----
    fun glucoseValue(mgdl: Double, u: GlucoseUnit) = if (u == GlucoseUnit.MMOL_L) mgdl / MGDL_PER_MMOL else mgdl
    fun glucoseToMgdl(value: Double, u: GlucoseUnit) = if (u == GlucoseUnit.MMOL_L) value * MGDL_PER_MMOL else value
    fun glucoseUnit(u: GlucoseUnit) = if (u == GlucoseUnit.MMOL_L) "mmol/L" else "mg/dL"
    fun glucose(mgdl: Double, u: GlucoseUnit, withUnit: Boolean = true): String {
        val v = glucoseValue(mgdl, u)
        val s = if (u == GlucoseUnit.MMOL_L) String.format(Locale.getDefault(), "%.1f", v) else String.format(Locale.getDefault(), "%.0f", v)
        return if (withUnit) "$s ${glucoseUnit(u)}" else s
    }

    fun tempValue(c: Double, units: UnitSystem) = if (units == UnitSystem.IMPERIAL) c * 9 / 5 + 32 else c
    fun tempToC(v: Double, units: UnitSystem) = if (units == UnitSystem.IMPERIAL) (v - 32) * 5 / 9 else v
    fun tempUnit(units: UnitSystem) = if (units == UnitSystem.IMPERIAL) "°F" else "°C"

    fun number(v: Double, decimals: Int): String = when (decimals) {
        0 -> String.format(Locale.getDefault(), "%.0f", v)
        1 -> String.format(Locale.getDefault(), "%.1f", v)
        else -> String.format(Locale.getDefault(), "%.2f", v)
    }

    // ---- Assessments (typical adult ranges; not a diagnosis) ----
    fun bloodPressure(sys: Double, dia: Double): Assessment = when {
        sys > 180 || dia > 120 -> Assessment(Level.CRITICAL, "Very high")
        sys >= 140 || dia >= 90 -> Assessment(Level.HIGH, "High, stage 2")
        sys >= 130 || dia >= 80 -> Assessment(Level.HIGH, "High, stage 1")
        sys < 90 || dia < 60 -> Assessment(Level.LOW, "Low")
        sys >= 120 -> Assessment(Level.BORDERLINE, "Elevated")
        else -> Assessment(Level.NORMAL, "Normal")
    }

    fun glucose(mgdl: Double, context: GlucoseContext): Assessment = when {
        mgdl < 54 -> Assessment(Level.CRITICAL, "Very low")
        mgdl < 70 -> Assessment(Level.LOW, "Low")
        mgdl >= 300 -> Assessment(Level.CRITICAL, "Very high")
        context == GlucoseContext.FASTING || context == GlucoseContext.BEFORE_MEAL -> when {
            mgdl <= 99 -> Assessment(Level.NORMAL, "In range")
            mgdl <= 125 -> Assessment(Level.BORDERLINE, "Above range")
            else -> Assessment(Level.HIGH, "High")
        }
        else -> when {
            mgdl < 140 -> Assessment(Level.NORMAL, "In range")
            mgdl < 200 -> Assessment(Level.BORDERLINE, "Above range")
            else -> Assessment(Level.HIGH, "High")
        }
    }

    fun heartRate(bpm: Double): Assessment = when {
        bpm < 40 -> Assessment(Level.CRITICAL, "Very low")
        bpm < 60 -> Assessment(Level.LOW, "Below 60")
        bpm <= 100 -> Assessment(Level.NORMAL, "Normal")
        bpm <= 120 -> Assessment(Level.HIGH, "High")
        else -> Assessment(Level.CRITICAL, "Very high")
    }

    fun spo2(pct: Double): Assessment = when {
        pct >= 95 -> Assessment(Level.NORMAL, "Normal")
        pct >= 91 -> Assessment(Level.BORDERLINE, "Below normal")
        else -> Assessment(Level.CRITICAL, "Low")
    }

    fun ketones(mmol: Double): Assessment = when {
        mmol < 0.5 -> Assessment(Level.LOW, "Not in ketosis")
        mmol < 1.5 -> Assessment(Level.NORMAL, "Light ketosis")
        mmol <= 3.0 -> Assessment(Level.NORMAL, "Optimal ketosis")
        mmol <= 6.0 -> Assessment(Level.BORDERLINE, "High ketones")
        else -> Assessment(Level.CRITICAL, "Very high")
    }

    fun temperature(c: Double): Assessment = when {
        c < 35.0 -> Assessment(Level.CRITICAL, "Too low")
        c < 36.0 -> Assessment(Level.LOW, "Low")
        c <= 37.2 -> Assessment(Level.NORMAL, "Normal")
        c <= 38.0 -> Assessment(Level.BORDERLINE, "Slightly raised")
        c < 39.5 -> Assessment(Level.HIGH, "Fever")
        else -> Assessment(Level.CRITICAL, "High fever")
    }

    fun range(low: Double?, high: Double?, decimals: Int): String = when {
        low != null && high != null -> "${number(low, decimals)}–${number(high, decimals)}"
        low != null -> "≥ ${number(low, decimals)}"
        high != null -> "≤ ${number(high, decimals)}"
        else -> "—"
    }

    /** Uses the range printed on the report when the user entered one, otherwise the catalog range. */
    fun lab(result: LabResultEntity): Assessment {
        val m = LabCatalog.of(result.marker)
        val custom = result.refLow != null || result.refHigh != null
        val low = if (custom) result.refLow else m?.low
        val high = if (custom) result.refHigh else m?.high
        val warn = if (custom) null else m?.warnHigh
        val v = result.value
        return when {
            low == null && high == null -> Assessment(Level.NORMAL, "Recorded")
            low != null && v < low -> Assessment(Level.LOW, "Low")
            high != null && v > high -> if (warn != null && v <= warn) Assessment(Level.BORDERLINE, "Borderline") else Assessment(Level.HIGH, "High")
            else -> Assessment(Level.NORMAL, "In range")
        }
    }

    fun rangeOf(result: LabResultEntity): Pair<Double?, Double?> {
        if (result.refLow != null || result.refHigh != null) return result.refLow to result.refHigh
        val m = LabCatalog.of(result.marker)
        return m?.low to m?.high
    }

    // ---- Re-test schedule ----
    data class DueItem(val title: String, val detail: String, val lastTime: Long, val dueTime: Long, val group: LabGroup?)

    /**
     * When each tested area is due again: 3 months after an out-of-range result, otherwise 12 months.
     * A full-body check-up is due a year after the last one.
     */
    fun dueItems(
        results: List<LabResultEntity>,
        reports: List<ReportEntity>,
        lastTested: Map<String, Long> = emptyMap(),
        tracked: Set<HealthArea>? = null,
    ): List<DueItem> {
        val out = mutableListOf<DueItem>()
        results.groupBy { LabCatalog.of(it.marker)?.group ?: LabGroup.OTHER }
            .filterKeys { it != LabGroup.OTHER }
            .forEach { (group, list) ->
                val lastTime = list.maxOf { it.time }
                val latestSet = list.filter { sameDay(it.time, lastTime) }
                val flagged = latestSet.filter { lab(it).level != Level.NORMAL }
                val months = if (flagged.isNotEmpty()) 3L else 12L
                val names = latestSet.map { LabCatalog.of(it.marker)?.name ?: it.name }.distinct()
                val detail = if (flagged.isNotEmpty()) "${flagged.first().let { LabCatalog.of(it.marker)?.name ?: it.name }} was out of range. Recheck in 3 months"
                else names.take(3).joinToString(", ") + if (names.size > 3) " +${names.size - 3}" else ""
                out += DueItem("${group.title} tests", detail, lastTime, plusMonths(lastTime, months), group)
            }
        val lastCheckup = reports.filter { it.category == ReportCategories.CHECKUP }.maxOfOrNull { it.time }
        val answeredCheckup = lastTested[HealthArea.CHECKUPS.key]
        if (lastCheckup != null && (answeredCheckup == null || lastCheckup >= answeredCheckup)) {
            out += DueItem("Full body check-up", "Yearly preventive check-up", lastCheckup, plusMonths(lastCheckup, 12), null)
        } else if (answeredCheckup != null) {
            out += DueItem("Full body check-up", "Yearly preventive check-up, date you gave", answeredCheckup, plusMonths(answeredCheckup, 12), null)
        }
        // Areas with only an answered "last tested" date (no results logged yet, or older ones).
        HealthArea.entries.filter { it.group == AreaGroup.LABS || it == HealthArea.GLUCOSE }.forEach { area ->
            val answered = lastTested[area.key] ?: return@forEach
            val groups = area.labGroups
            val fromResults = out.filter { it.group in groups }
            if (fromResults.any { it.lastTime >= answered }) return@forEach
            out.removeAll(fromResults)
            val title = if (area == HealthArea.GLUCOSE) "Diabetes tests" else "${area.title} tests"
            out += DueItem(title, "Yearly check, date you gave", answered, plusMonths(answered, 12), groups.first())
        }
        val shown = if (tracked == null) out else out.filter { item ->
            val area = item.group?.let { HealthArea.forLabGroup(it) } ?: HealthArea.CHECKUPS
            area in tracked
        }
        return shown.sortedBy { it.dueTime }
    }

    private fun zone() = ZoneId.systemDefault()
    private fun sameDay(a: Long, b: Long) = Format.localDate(a) == Format.localDate(b)
    fun plusMonths(t: Long, months: Long): Long = Instant.ofEpochMilli(t).atZone(zone()).plusMonths(months).toInstant().toEpochMilli()

    fun ago(t: Long, now: Long = System.currentTimeMillis()): String {
        val days = ChronoUnit.DAYS.between(Format.localDate(t), Format.localDate(now))
        return when {
            days <= 0 -> "today"
            days == 1L -> "yesterday"
            days < 14 -> "$days days ago"
            days < 60 -> "${days / 7} weeks ago"
            days < 365 -> "${days / 30} months ago"
            else -> String.format(Locale.getDefault(), "%.1f years ago", days / 365.0).replace(".0 ", " ")
        }
    }

    fun dueLabel(due: Long, now: Long = System.currentTimeMillis()): String {
        val days = ChronoUnit.DAYS.between(Format.localDate(now), Format.localDate(due))
        return when {
            days < -1 -> "Overdue by ${span(-days)}"
            days in -1..0 -> "Due today"
            days == 1L -> "Due tomorrow"
            else -> "Due in ${span(days)}"
        }
    }

    private fun span(days: Long) = when {
        days < 14 -> "$days days"
        days < 60 -> "${days / 7} weeks"
        days < 365 -> "${days / 30} months"
        else -> "${days / 365} yr"
    }

    // ---- Medications ----
    fun parseTimes(csv: String): List<Int> = csv.split(',').mapNotNull { it.trim().toIntOrNull() }.filter { it in 0 until 1440 }.distinct().sorted()
    fun timesCsv(times: List<Int>) = times.distinct().sorted().joinToString(",")

    data class Dose(val med: MedicationEntity, val slot: Int, val log: MedLogEntity?) {
        val taken get() = log?.taken == true
        val skipped get() = log != null && !log.taken
    }

    enum class DoseStatus { TAKEN, SKIPPED, OVERDUE, DUE_NOW, UPCOMING }

    fun doseStatus(dose: Dose, nowMinute: Int): DoseStatus = when {
        dose.taken -> DoseStatus.TAKEN
        dose.skipped -> DoseStatus.SKIPPED
        nowMinute > dose.slot + 30 -> DoseStatus.OVERDUE
        kotlin.math.abs(nowMinute - dose.slot) <= 30 -> DoseStatus.DUE_NOW
        else -> DoseStatus.UPCOMING
    }

    fun doseStatusLabel(dose: Dose, nowMinute: Int): String = when (doseStatus(dose, nowMinute)) {
        DoseStatus.TAKEN -> dose.log?.let { "Taken, ${Format.time(it.time)}" } ?: "Taken"
        DoseStatus.SKIPPED -> "Skipped"
        DoseStatus.OVERDUE -> "Overdue by ${Format.duration((nowMinute - dose.slot) * 60_000L)}"
        DoseStatus.DUE_NOW -> "Due now"
        DoseStatus.UPCOMING -> "In ${Format.duration((dose.slot - nowMinute) * 60_000L)}"
    }

    fun dosesOn(date: LocalDate, meds: List<MedicationEntity>, logs: List<MedLogEntity>): List<Dose> {
        val day = date.toEpochDay()
        val dayLogs = logs.filter { it.day == day }
        return meds.filter { m ->
            m.active && CadenceSchedule.isScheduledOn(date, m.frequency, m.daysOfWeek, m.dayOfMonth, m.monthOfYear)
        }.flatMap { m ->
            parseTimes(m.times).map { slot -> Dose(m, slot, dayLogs.firstOrNull { it.medId == m.id && it.slot == slot }) }
        }.sortedWith(compareBy({ it.slot }, { it.med.name.lowercase() }))
    }

    /** The next dose time strictly after [now] among medications with reminders on, with its minute-of-day. */
    fun nextDose(meds: List<MedicationEntity>, now: Long): Pair<Long, Int>? =
        meds.mapNotNull { CadenceSchedule.nextForMedication(it, now) }.minByOrNull { it.first }

    fun adherence(meds: List<MedicationEntity>, logs: List<MedLogEntity>, days: Int = 7, today: LocalDate = LocalDate.now()): Float? {
        var due = 0; var taken = 0
        for (i in 1..days) {
            val doses = dosesOn(today.minusDays(i.toLong()), meds.filter { it.createdAt <= Format.startOfDay(today.minusDays(i.toLong() - 1)) }, logs)
            due += doses.size; taken += doses.count { it.taken }
        }
        return if (due == 0) null else taken.toFloat() / due
    }

    const val DISCLAIMER = "Ranges shown are typical adult reference ranges and differ by lab, age, sex and condition. " +
        "VitaSync is not a diagnostic tool. Always discuss your results and medicines with your doctor."

}
