package com.sano.fasting.health

import android.content.Context
import android.net.Uri
import com.sano.fasting.data.MealEntity
import com.sano.fasting.data.MeasurementEntity
import com.sano.fasting.data.SanoRepository
import com.sano.fasting.data.SettingsRepository
import com.sano.fasting.data.VitalEntity
import com.sano.fasting.data.WaterEntity
import com.sano.fasting.data.WeightEntity
import com.sano.fasting.domain.GlucoseContext
import com.sano.fasting.domain.VitalType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.zip.ZipInputStream
import kotlin.math.roundToInt

/** Parsed records from a Samsung Health, WHOOP, Oura, Garmin, Fitbit, or generic wearable ZIP/CSV export. */
data class SamsungParsedData(
    val weights: List<WeightEntity> = emptyList(),
    val measurements: List<MeasurementEntity> = emptyList(),
    val water: List<WaterEntity> = emptyList(),
    val meals: List<MealEntity> = emptyList(),
    val vitals: List<VitalEntity> = emptyList(),
    val filesMatched: Int = 0,
    val detectedSources: Set<String> = emptySet(),
) {
    val totalCount: Int get() = weights.size + measurements.size + water.size + meals.size + vitals.size
    val isEmpty: Boolean get() = totalCount == 0
}

/**
 * Offline parser and importer for Samsung Health, WHOOP, Oura, Garmin, Fitbit, and generic wearable exports (.zip or .csv).
 */
object SamsungHealthImporter {
    private val TIMESTAMP_FORMATS = listOf(
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
        DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss"),
        DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm"),
    )

    private val DATE_FORMATS = listOf(
        DateTimeFormatter.ISO_LOCAL_DATE,
        DateTimeFormatter.ofPattern("yyyy/MM/dd"),
        DateTimeFormatter.ofPattern("MM/dd/yyyy"),
    )

    private const val LBS_TO_KG = 0.45359237

    private val KNOWN_HEADER_COLUMNS = setOf(
        "start_time",
        "create_time",
        "systolic",
        "weight",
        "weight_kg",
        "weight (kg)",
        "weight_lbs",
        "weight (lbs)",
        "body_fat",
        "body_fat_pct",
        "body fat (%)",
        "cycle start time",
        "wake onset",
        "sleep onset",
        "recovery score %",
        "resting heart rate (bpm)",
        "heart rate variability (ms)",
        "skin temp (celsius)",
        "blood oxygen %",
        "date",
        "timestamp",
        "time",
        "day",
        "resting_heart_rate",
        "resting heart rate",
        "resting hr",
        "rhr",
        "lowest_heart_rate",
        "heart_rate",
        "avg_hr",
        "bpm",
        "hrv",
        "rmssd",
        "spo2",
        "blood_oxygen",
        "average_spo2",
        "skin_temperature",
        "skin_temp",
        "temperature",
        "temp_c",
        "body_temperature",
        "glucose",
        "blood_glucose",
        "amount",
    )

    suspend fun parseUri(context: Context, uri: Uri): Result<SamsungParsedData> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Could not open the selected file")
            parseBytes(bytes)
        }
    }

    /** Pure-JVM entry point: handles both ZIP archives (PK header) and standalone CSVs. */
    fun parseBytes(bytes: ByteArray): SamsungParsedData {
        val acc = Accumulator()
        if (bytes.size >= 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory && entry.name.endsWith(".csv", ignoreCase = true)) {
                        val content = zis.readBytes()
                        parseCsvStream(entry.name, ByteArrayInputStream(content), acc)
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } else {
            parseCsvStream("", ByteArrayInputStream(bytes), acc)
        }
        return acc.build()
    }

    suspend fun commit(
        data: SamsungParsedData,
        repo: SanoRepository,
        settings: SettingsRepository,
    ): Result<HealthSyncReport> = HealthConnectSync.exclusively { commitImport(data, repo, settings) }

    private suspend fun commitImport(
        data: SamsungParsedData,
        repo: SanoRepository,
        settings: SettingsRepository,
    ): Result<HealthSyncReport> = withContext(Dispatchers.IO) {
        runCatching {
            val existingWeights = repo.getWeights().toMutableList()
            val existingMeasurements = repo.getMeasurements().toMutableList()
            val existingWater = repo.getWater().toMutableList()
            val existingMeals = repo.getMeals().toMutableList()
            val existingVitals = repo.getVitals().toMutableList()

            var skipped = 0
            val newWeights = mutableListOf<WeightEntity>()
            data.weights.forEach { w ->
                if (HealthDedupe.hasWeight(existingWeights, w.time, w.kg)) skipped++
                else {
                    newWeights += w
                    existingWeights += w
                }
            }
            val newMeasurements = mutableListOf<MeasurementEntity>()
            data.measurements.forEach { m ->
                val pct = m.bodyFatPct
                if (pct != null && HealthDedupe.hasBodyFat(existingMeasurements, m.time, pct)) skipped++
                else {
                    newMeasurements += m
                    existingMeasurements += m
                }
            }
            val newWater = mutableListOf<WaterEntity>()
            data.water.forEach { w ->
                if (HealthDedupe.hasWater(existingWater, w.time, w.ml)) skipped++
                else {
                    newWater += w
                    existingWater += w
                }
            }
            val newMeals = mutableListOf<MealEntity>()
            data.meals.forEach { m ->
                if (HealthDedupe.hasMeal(existingMeals, m.time, m.type, m.description, m.calories)) skipped++
                else {
                    newMeals += m
                    existingMeals += m
                }
            }
            val newVitals = mutableListOf<VitalEntity>()
            data.vitals.forEach { v ->
                val vt = VitalType.of(v.type) ?: return@forEach
                if (HealthDedupe.hasVital(existingVitals, vt, v.time, v.value, v.value2)) skipped++
                else {
                    newVitals += v
                    existingVitals += v
                }
            }

            repo.importHealthBatch(newWeights, newMeasurements, newWater, newMeals, newVitals)
            settings.update { it.copy(lastSamsungImportAt = System.currentTimeMillis()) }
            HealthSyncReport(
                weightsImported = newWeights.size,
                bodyFatImported = newMeasurements.size,
                waterImported = newWater.size,
                mealsImported = newMeals.size,
                vitalsImported = newVitals.size,
                skippedDuplicates = skipped,
            )
        }
    }

    internal enum class TableKind {
        WEIGHT, WATER, FOOD, BLOOD_PRESSURE, BLOOD_GLUCOSE, HEART_RATE, SPO2, TEMPERATURE, WEARABLE_MULTI
    }

    internal fun parseCsvStream(name: String, stream: InputStream, acc: Accumulator) {
        val reader = BufferedReader(InputStreamReader(stream, Charsets.UTF_8))
        val firstLine = reader.readLine()?.removePrefix("\uFEFF") ?: return
        val firstFields = splitCsvLine(firstLine)
        val firstIsHeader = looksLikeHeader(firstFields)
        val isSamsungMeta = "com.samsung." in firstLine.lowercase() || "shealth." in name.lowercase() || "com.samsung." in name.lowercase()

        var kind = detectTable(name) ?: if (!firstIsHeader || isSamsungMeta) detectTable(firstLine) else null

        // Samsung Health CSVs put a metadata line first, then the column headers on line 2.
        val headerFields: List<String> = if (firstIsHeader) {
            firstFields
        } else {
            val secondLine = reader.readLine()?.removePrefix("\uFEFF") ?: return
            if (kind == null) kind = detectTable(secondLine)
            splitCsvLine(secondLine)
        }
        if (headerFields.isEmpty()) return
        val cols = headerFields.mapIndexed { idx, col -> col.trim().lowercase() to idx }.toMap()
        if (!isSamsungMeta && shouldUseWearableMulti(kind, cols.keys)) {
            kind = TableKind.WEARABLE_MULTI
        }
        if (kind == null) kind = inferTableFromColumns(cols.keys) ?: return

        val sourceLabel = detectSourceLabel(name, firstLine, cols.keys)
        acc.filesMatched++
        acc.detectedSources += sourceLabel
        val hrDailyMin = mutableMapOf<LocalDate, Pair<Long, Double>>()

        reader.forEachLine { raw ->
            if (raw.isBlank()) return@forEachLine
            val row = splitCsvLine(raw)
            fun col(vararg names: String): String? {
                for (n in names) {
                    val idx = cols[n] ?: continue
                    val v = row.getOrNull(idx)?.trim()
                    if (!v.isNullOrEmpty() && !v.equals("null", ignoreCase = true)) return v
                }
                return null
            }

            val time = parseTimestamp(
                col(
                    "cycle start time",
                    "wake onset",
                    "sleep onset",
                    "start_time",
                    "timestamp",
                    "time",
                    "date",
                    "day",
                    "create_time",
                    "update_time",
                ),
            ) ?: return@forEachLine

            when (kind) {
                TableKind.WEIGHT -> {
                    val kg = parseWeightKg { names -> col(*names) }
                    if (kg != null) acc.weights += WeightEntity(time = time, kg = kg)
                    val bf = col("body_fat", "body_fat_pct", "body fat (%)", "body_fat_mass")
                        ?.toDoubleOrNull()?.takeIf { it in 2.0..75.0 }
                    if (bf != null) acc.measurements += MeasurementEntity(time = time, bodyFatPct = bf)
                }
                TableKind.WATER -> {
                    val ml = col("amount", "intake", "water_intake")?.toDoubleOrNull()?.roundToInt()?.takeIf { it in 10..5000 }
                    if (ml != null) acc.water += WaterEntity(time = time, ml = ml)
                }
                TableKind.FOOD -> {
                    val type = parseSamsungMealType(col("meal_type"))
                    val desc = col("name", "food_name", "title", "description", "comment")
                        ?.takeIf { it.isNotBlank() } ?: defaultMealName(type)
                    val kcal = col("calorie", "calories", "energy")?.toDoubleOrNull()?.roundToInt()?.takeIf { it in 1..10_000 }
                    if (kcal != null || col("name", "food_name", "title", "description") != null) {
                        acc.meals += MealEntity(time = time, type = type, description = desc, calories = kcal)
                    }
                }
                TableKind.BLOOD_PRESSURE -> {
                    val sys = col("systolic")?.toDoubleOrNull()?.takeIf { it in 50.0..260.0 }
                    val dia = col("diastolic")?.toDoubleOrNull()?.takeIf { it in 30.0..180.0 }
                    val pulse = col("pulse", "heart_rate")?.toDoubleOrNull()?.takeIf { it in 25.0..220.0 }
                    if (sys != null && dia != null) {
                        acc.vitals += VitalEntity(time = time, type = VitalType.BLOOD_PRESSURE.key, value = sys, value2 = dia, value3 = pulse)
                    }
                }
                TableKind.BLOOD_GLUCOSE -> {
                    val rawVal = col("glucose", "blood_glucose", "value")?.toDoubleOrNull() ?: return@forEachLine
                    val unitStr = col("unit", "unit_type")?.lowercase().orEmpty()
                    val mgDl = when {
                        "mmol" in unitStr -> rawVal * 18.0182
                        "mg" in unitStr -> rawVal
                        rawVal <= 45.0 -> rawVal * 18.0182
                        else -> rawVal
                    }.takeIf { it in 20.0..800.0 } ?: return@forEachLine
                    val ctx = parseSamsungGlucoseContext(col("meal_type", "meal_time", "measuring_position"))
                    acc.vitals += VitalEntity(time = time, type = VitalType.GLUCOSE.key, value = mgDl, context = ctx.key)
                }
                TableKind.HEART_RATE -> {
                    val bpm = col("resting_heart_rate", "heart_rate", "min", "bpm")?.toDoubleOrNull()
                        ?.takeIf { it in 30.0..220.0 } ?: return@forEachLine
                    if (col("resting_heart_rate") != null) {
                        acc.vitals += VitalEntity(time = time, type = VitalType.HEART_RATE.key, value = bpm)
                    } else {
                        val day = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toLocalDate()
                        val cur = hrDailyMin[day]
                        if (cur == null || bpm < cur.second) hrDailyMin[day] = time to bpm
                    }
                }
                TableKind.SPO2 -> {
                    val pct = col("spo2", "oxygen_saturation", "saturation")?.toDoubleOrNull()?.takeIf { it in 50.0..100.0 }
                    if (pct != null) acc.vitals += VitalEntity(time = time, type = VitalType.SPO2.key, value = pct)
                }
                TableKind.TEMPERATURE -> {
                    val rawTemp = col("temperature", "body_temperature")?.toDoubleOrNull() ?: return@forEachLine
                    val c = if (rawTemp > 50.0) (rawTemp - 32.0) * 5.0 / 9.0 else rawTemp
                    if (c in 30.0..45.0) acc.vitals += VitalEntity(time = time, type = VitalType.TEMPERATURE.key, value = c)
                }
                TableKind.WEARABLE_MULTI -> parseWearableMultiRow(time, sourceLabel, acc) { names -> col(*names) }
            }
        }

        hrDailyMin.values.forEach { (time, bpm) ->
            acc.vitals += VitalEntity(time = time, type = VitalType.HEART_RATE.key, value = bpm)
        }
    }

    private fun parseWearableMultiRow(
        time: Long,
        sourceLabel: String,
        acc: Accumulator,
        col: (Array<out String>) -> String?,
    ) {
        val hr = col(
            arrayOf(
                "resting heart rate (bpm)",
                "resting_heart_rate",
                "resting heart rate",
                "resting hr",
                "rhr",
                "lowest_heart_rate",
                "heart_rate",
                "avg_hr",
                "average hr (bpm)",
                "bpm",
            ),
        )?.toDoubleOrNull()?.takeIf { it in 25.0..240.0 }
        if (hr != null) {
            val recoveryPct = col(arrayOf("recovery score %", "recovery_score", "readiness_score", "readiness"))
                ?.toDoubleOrNull()?.roundToInt()?.takeIf { it in 0..100 }
            val hrvMs = col(arrayOf("heart rate variability (ms)", "hrv", "rmssd", "hrv_ms", "average_hrv"))
                ?.toDoubleOrNull()?.roundToInt()?.takeIf { it in 1..400 }
            val note = buildList {
                add(sourceLabel)
                if (recoveryPct != null) add("Recovery $recoveryPct%")
                if (hrvMs != null) add("HRV $hrvMs ms")
            }.joinToString(" · ")
            acc.vitals += VitalEntity(
                time = time,
                type = VitalType.HEART_RATE.key,
                value = hr,
                note = note,
            )
        }

        val spo2 = col(
            arrayOf("blood oxygen %", "spo2", "blood_oxygen", "average_spo2", "oxygen_saturation", "saturation"),
        )?.toDoubleOrNull()?.takeIf { it in 50.0..100.0 }
        if (spo2 != null) {
            acc.vitals += VitalEntity(
                time = time,
                type = VitalType.SPO2.key,
                value = spo2,
                note = sourceLabel,
            )
        }

        val rawTemp = col(
            arrayOf("skin temp (celsius)", "skin_temperature", "skin_temp", "temperature", "temp_c", "body_temperature"),
        )?.toDoubleOrNull()
        if (rawTemp != null) {
            val tempC = if (rawTemp > 50.0) (rawTemp - 32.0) * 5.0 / 9.0 else rawTemp
            if (tempC in 28.0..45.0) {
                acc.vitals += VitalEntity(
                    time = time,
                    type = VitalType.TEMPERATURE.key,
                    value = tempC,
                    note = sourceLabel,
                )
            }
        }

        val weightKg = parseWeightKg { names -> col(names) }
        if (weightKg != null) {
            acc.weights += WeightEntity(time = time, kg = weightKg)
        }

        val bodyFat = col(arrayOf("body_fat", "body_fat_pct", "body fat (%)", "body_fat_mass"))
            ?.toDoubleOrNull()?.takeIf { it in 2.0..75.0 }
        if (bodyFat != null) {
            acc.measurements += MeasurementEntity(time = time, bodyFatPct = bodyFat)
        }
    }

    private fun parseWeightKg(col: (Array<out String>) -> String?): Double? {
        val unit = col(arrayOf("unit", "weight_unit"))?.lowercase().orEmpty()
        val kg = col(arrayOf("weight_kg", "weight (kg)"))?.toDoubleOrNull()
            ?: col(arrayOf("weight_lbs", "weight (lbs)"))?.toDoubleOrNull()?.times(LBS_TO_KG)
            ?: col(arrayOf("weight"))?.toDoubleOrNull()?.let { if ("lb" in unit) it * LBS_TO_KG else it }
        return kg?.takeIf { it in 20.0..350.0 }
    }

    internal class Accumulator {
        val weights = mutableListOf<WeightEntity>()
        val measurements = mutableListOf<MeasurementEntity>()
        val water = mutableListOf<WaterEntity>()
        val meals = mutableListOf<MealEntity>()
        val vitals = mutableListOf<VitalEntity>()
        var filesMatched = 0
        val detectedSources = linkedSetOf<String>()

        fun build() = SamsungParsedData(
            weights = weights.sortedBy { it.time },
            measurements = measurements.sortedBy { it.time },
            water = water.sortedBy { it.time },
            meals = meals.sortedBy { it.time },
            vitals = vitals.sortedBy { it.time },
            filesMatched = filesMatched,
            detectedSources = detectedSources.toSet(),
        )
    }

    internal fun detectTable(hint: String): TableKind? {
        val h = hint.lowercase()
        return when {
            "shealth.weight" in h || "health.weight" in h -> TableKind.WEIGHT
            "water_intake" in h -> TableKind.WATER
            "food_intake" in h || "health.nutrition" in h -> TableKind.FOOD
            "blood_pressure" in h -> TableKind.BLOOD_PRESSURE
            "blood_glucose" in h -> TableKind.BLOOD_GLUCOSE
            "heart_rate" in h -> TableKind.HEART_RATE
            "oxygen_saturation" in h || "spo2" in h -> TableKind.SPO2
            "body_temperature" in h -> TableKind.TEMPERATURE
            "physiological_cycles" in h || h.endsWith("sleeps.csv") || h == "sleeps" ||
                "cycle start time" in h || "recovery score %" in h || "resting heart rate (bpm)" in h ||
                "oura" in h || "garmin" in h || "fitbit" in h -> TableKind.WEARABLE_MULTI
            else -> null
        }
    }

    private fun shouldUseWearableMulti(detectedKind: TableKind?, cols: Set<String>): Boolean {
        if (detectedKind == TableKind.WEARABLE_MULTI) return true
        val hasWhoopCols = "cycle start time" in cols || "recovery score %" in cols ||
            "resting heart rate (bpm)" in cols || "skin temp (celsius)" in cols ||
            "blood oxygen %" in cols || "heart rate variability (ms)" in cols
        if (hasWhoopCols) return true

        val domains = listOf(
            cols.any { it in HR_COLS } || "hrv" in cols || "rmssd" in cols || "average_hrv" in cols,
            cols.any { it in SPO2_COLS },
            cols.any { it in TEMP_COLS },
            cols.any { it in WEIGHT_COLS } || cols.any { it in BODY_FAT_COLS },
        ).count { it }
        if (domains >= 2) return true

        val hasGenericWearableAlias = cols.any {
            it in setOf(
                "date", "day", "timestamp", "wake onset", "sleep onset",
                "resting heart rate", "resting hr", "rhr", "avg_hr", "lowest_heart_rate",
                "hrv", "rmssd", "hrv_ms", "average_hrv",
                "blood_oxygen", "average_spo2",
                "skin_temperature", "skin_temp", "temp_c",
                "weight_kg", "weight (kg)", "weight_lbs", "weight (lbs)",
                "body_fat_pct", "body fat (%)",
            )
        }
        return detectedKind == null && hasGenericWearableAlias && domains >= 1
    }

    private fun inferTableFromColumns(cols: Set<String>): TableKind? = when {
        "systolic" in cols && "diastolic" in cols -> TableKind.BLOOD_PRESSURE
        "glucose" in cols || "blood_glucose" in cols -> TableKind.BLOOD_GLUCOSE
        "amount" in cols && "unit_amount" in cols -> TableKind.WATER
        "calorie" in cols && "meal_type" in cols -> TableKind.FOOD
        shouldUseWearableMulti(null, cols) -> TableKind.WEARABLE_MULTI
        "spo2" in cols || "oxygen_saturation" in cols -> TableKind.SPO2
        "body_temperature" in cols -> TableKind.TEMPERATURE
        "weight" in cols && ("start_time" in cols || "create_time" in cols) -> TableKind.WEIGHT
        "resting_heart_rate" in cols || ("heart_rate" in cols && "min" in cols) -> TableKind.HEART_RATE
        else -> null
    }

    private fun detectSourceLabel(name: String, firstLine: String, cols: Set<String>): String {
        val n = name.lowercase()
        val f = firstLine.lowercase()
        return when {
            "com.samsung." in n || "com.samsung." in f || "shealth." in n || "shealth." in f || "samsung" in n -> "Samsung Health"
            "whoop" in n || "physiological_cycles" in n || "cycle start time" in cols ||
                "recovery score %" in cols || "resting heart rate (bpm)" in cols -> "WHOOP"
            "oura" in n || "average_spo2" in cols || "readiness_score" in cols || "lowest_heart_rate" in cols -> "Oura"
            "garmin" in n -> "Garmin"
            "fitbit" in n -> "Fitbit"
            else -> "Wearable CSV"
        }
    }

    private val HR_COLS = setOf(
        "resting heart rate (bpm)", "resting_heart_rate", "resting heart rate",
        "resting hr", "rhr", "lowest_heart_rate", "heart_rate", "avg_hr", "average hr (bpm)", "bpm",
    )
    private val SPO2_COLS = setOf("blood oxygen %", "spo2", "blood_oxygen", "average_spo2", "oxygen_saturation", "saturation")
    private val TEMP_COLS = setOf("skin temp (celsius)", "skin_temperature", "skin_temp", "temperature", "temp_c", "body_temperature")
    private val WEIGHT_COLS = setOf("weight", "weight_kg", "weight (kg)", "weight_lbs", "weight (lbs)")
    private val BODY_FAT_COLS = setOf("body_fat", "body_fat_pct", "body fat (%)", "body_fat_mass")

    private fun looksLikeHeader(fields: List<String>): Boolean =
        fields.any { it.trim().lowercase() in KNOWN_HEADER_COLUMNS }

    internal fun splitCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        sb.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == ',' && !inQuotes -> {
                    out += sb.toString()
                    sb.clear()
                }
                else -> sb.append(ch)
            }
            i++
        }
        out += sb.toString()
        return out
    }

    internal fun parseTimestamp(rawTime: String?): Long? {
        val text = rawTime?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        text.toLongOrNull()?.let { num ->
            return if (num > 1_000_000_000_000L) num else num * 1000L
        }
        runCatching { return Instant.parse(text).toEpochMilli() }
        runCatching { return OffsetDateTime.parse(text).toInstant().toEpochMilli() }
        for (fmt in TIMESTAMP_FORMATS) {
            runCatching {
                // Samsung Health and wearable CSV exports store naive timestamps in UTC unless offset is specified.
                return LocalDateTime.parse(text, fmt).toInstant(ZoneOffset.UTC).toEpochMilli()
            }
        }
        for (fmt in DATE_FORMATS) {
            runCatching {
                return LocalDate.parse(text, fmt).atTime(8, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
            }
        }
        return null
    }

    private fun parseSamsungMealType(raw: String?): String = when (raw?.trim()?.lowercase()) {
        "100001", "breakfast" -> "breakfast"
        "100002", "lunch" -> "lunch"
        "100003", "dinner" -> "dinner"
        "100004", "100005", "100006", "100007", "snack", "morning_snack", "afternoon_snack", "evening_snack" -> "snack"
        else -> "lunch"
    }

    private fun defaultMealName(type: String): String = when (type) {
        "breakfast" -> "Breakfast"
        "lunch" -> "Lunch"
        "dinner" -> "Dinner"
        "snack" -> "Snack"
        else -> "Meal"
    }

    private fun parseSamsungGlucoseContext(raw: String?): GlucoseContext {
        val v = raw?.trim()?.lowercase() ?: return GlucoseContext.RANDOM
        return when {
            v == "80001" || "fast" in v -> GlucoseContext.FASTING
            v == "80002" || "after" in v || "post" in v -> GlucoseContext.AFTER_MEAL
            v == "80003" || "before" in v || "pre" in v -> GlucoseContext.BEFORE_MEAL
            v == "80005" || "bed" in v || "sleep" in v -> GlucoseContext.BEDTIME
            else -> GlucoseContext.RANDOM
        }
    }
}
