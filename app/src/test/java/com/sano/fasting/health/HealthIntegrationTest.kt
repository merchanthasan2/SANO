package com.sano.fasting.health

import com.sano.fasting.data.MealEntity
import com.sano.fasting.data.MeasurementEntity
import com.sano.fasting.data.VitalEntity
import com.sano.fasting.data.WaterEntity
import com.sano.fasting.data.WeightEntity
import com.sano.fasting.domain.GlucoseContext
import com.sano.fasting.domain.VitalType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class HealthIntegrationTest {

    @Test
    fun parseWeightAndBodyFatCsv() {
        val csv = """
            com.samsung.shealth.weight,1,0
            start_time,weight,body_fat,time_offset
            2026-10-01 07:30:00.000,78.4,21.5,UTC+0530
            2026-10-02 07:35:00.000,78.1,,UTC+0530
        """.trimIndent()

        val parsed = SamsungHealthImporter.parseBytes(csv.toByteArray(Charsets.UTF_8))
        assertEquals(1, parsed.filesMatched)
        assertEquals(2, parsed.weights.size)
        assertEquals(78.4, parsed.weights[0].kg, 0.001)
        assertEquals(1, parsed.measurements.size)
        assertEquals(21.5, parsed.measurements[0].bodyFatPct!!, 0.001)
    }

    @Test
    fun parseZipWithMultipleSamsungTables() {
        val bpCsv = """
            com.samsung.shealth.blood_pressure,1,0
            start_time,systolic,diastolic,pulse,time_offset
            2026-11-10 08:00:00,122,78,66,UTC+0000
        """.trimIndent()

        val glucoseCsv = """
            com.samsung.shealth.blood_glucose,1,0
            start_time,glucose,meal_type,time_offset
            2026-11-10 07:00:00,5.5,80001,UTC+0000
            2026-11-10 14:00:00,142,80002,UTC+0000
        """.trimIndent()

        val waterCsv = """
            com.samsung.health.water_intake,1,0
            start_time,amount,unit_amount,time_offset
            2026-11-10 09:00:00,250,250,UTC+0000
        """.trimIndent()

        val foodCsv = """
            com.samsung.shealth.food_intake,1,0
            start_time,meal_type,name,calorie,time_offset
            2026-11-10 12:30:00,100002,"Chicken, rice & greens",580,UTC+0000
        """.trimIndent()

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            listOf(
                "com.samsung.shealth.blood_pressure.20261110.csv" to bpCsv,
                "com.samsung.shealth.blood_glucose.20261110.csv" to glucoseCsv,
                "com.samsung.health.water_intake.20261110.csv" to waterCsv,
                "com.samsung.shealth.food_intake.20261110.csv" to foodCsv,
            ).forEach { (name, body) ->
                zos.putNextEntry(ZipEntry(name))
                zos.write(body.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }

        val parsed = SamsungHealthImporter.parseBytes(baos.toByteArray())
        assertEquals(4, parsed.filesMatched)
        assertEquals(1, parsed.water.size)
        assertEquals(250, parsed.water[0].ml)

        assertEquals(1, parsed.meals.size)
        assertEquals("lunch", parsed.meals[0].type)
        assertEquals("Chicken, rice & greens", parsed.meals[0].description)
        assertEquals(580, parsed.meals[0].calories)

        val bp = parsed.vitals.firstOrNull { it.type == VitalType.BLOOD_PRESSURE.key }
        assertNotNull(bp)
        assertEquals(122.0, bp!!.value, 0.001)
        assertEquals(78.0, bp.value2!!, 0.001)
        assertEquals(66.0, bp.value3!!, 0.001)

        val glucoses = parsed.vitals.filter { it.type == VitalType.GLUCOSE.key }
        assertEquals(2, glucoses.size)
        // 5.5 mmol/L auto-converted to mg/dL (~99.1)
        assertEquals(5.5 * 18.0182, glucoses[0].value, 0.1)
        assertEquals(GlucoseContext.FASTING.key, glucoses[0].context)
        assertEquals(142.0, glucoses[1].value, 0.001)
        assertEquals(GlucoseContext.AFTER_MEAL.key, glucoses[1].context)
    }

    @Test
    fun dedupePreventsDuplicateImportsWithinTimeWindow() {
        val t = 1_760_000_000_000L
        val weights = listOf(WeightEntity(id = 1, time = t, kg = 75.0))
        assertTrue(HealthDedupe.hasWeight(weights, t + 30_000L, 75.02))
        assertFalse(HealthDedupe.hasWeight(weights, t + 120_000L, 75.0))
        assertFalse(HealthDedupe.hasWeight(weights, t, 76.0))

        val water = listOf(WaterEntity(id = 1, time = t, ml = 250))
        assertTrue(HealthDedupe.hasWater(water, t + 10_000L, 250))
        assertFalse(HealthDedupe.hasWater(water, t, 300))

        val bfs = listOf(MeasurementEntity(id = 1, time = t, bodyFatPct = 20.0))
        assertTrue(HealthDedupe.hasBodyFat(bfs, t + 5_000L, 20.05))
        assertFalse(HealthDedupe.hasBodyFat(bfs, t, 22.0))

        val meals = listOf(MealEntity(id = 1, time = t, type = "lunch", description = "Salad", calories = 350))
        assertTrue(HealthDedupe.hasMeal(meals, t + 1_000L, "lunch", "salad", 350))
        assertFalse(HealthDedupe.hasMeal(meals, t, "dinner", "Salad", 350))

        val vitals = listOf(VitalEntity(id = 1, time = t, type = VitalType.BLOOD_PRESSURE.key, value = 120.0, value2 = 80.0))
        assertTrue(HealthDedupe.hasVital(vitals, VitalType.BLOOD_PRESSURE, t + 15_000L, 120.0, 80.0))
        assertFalse(HealthDedupe.hasVital(vitals, VitalType.BLOOD_PRESSURE, t, 125.0, 80.0))
    }

    @Test
    fun categoryRoundTrip() {
        val set = HealthSyncCategory.fromKeys(listOf("weight", "bp", "unknown_key"))
        assertEquals(setOf(HealthSyncCategory.WEIGHT, HealthSyncCategory.BLOOD_PRESSURE), set)
    }
}
