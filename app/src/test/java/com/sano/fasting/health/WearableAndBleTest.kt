package com.sano.fasting.health

import com.sano.fasting.domain.VitalType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class WearableAndBleTest {

    @Test
    fun parseBleMeasurementUint8AndUint16WithRrAndHrv() {
        // Simple 8-bit HR packet: flags = 0x00, bpm = 72
        val simple = BleHeartRateParser.parseMeasurement(byteArrayOf(0x00, 72))
        assertNotNull(simple)
        assertEquals(72, simple!!.bpm)
        assertNull(simple.sensorContact)
        assertTrue(simple.rrIntervalsMs.isEmpty())
        assertNull(simple.hrvRmssdMs)

        // 16-bit HR + sensor contact detected + RR intervals:
        // flags = 0x17 (uint16 + contact supported + contact detected + RR present)
        // bpm = 152 (LE: 0x98, 0x00), RR ticks = 820 (0x34, 0x03), 860 (0x5C, 0x03)
        // 820 * 1000 / 1024 = 801 ms; 860 * 1000 / 1024 = 840 ms; RMSSD = 39 ms
        val withRr = BleHeartRateParser.parseMeasurement(
            byteArrayOf(
                0x17,
                0x98.toByte(),
                0x00,
                0x34,
                0x03,
                0x5C,
                0x03,
            ),
        )
        assertNotNull(withRr)
        assertEquals(152, withRr!!.bpm)
        assertEquals(true, withRr.sensorContact)
        assertEquals(listOf(801, 840), withRr.rrIntervalsMs)
        assertEquals(39, withRr.hrvRmssdMs)

        // Energy Expended skipped + 3 RR intervals:
        // flags = 0x18 (energy expended present + RR present)
        // bpm = 68, dummy energy = (0x12, 0x34), RR ticks = 800 (0x20, 0x03), 830 (0x3E, 0x03), 790 (0x16, 0x03)
        // ms = [781, 811, 771], diffs = [30, -40], RMSSD = sqrt((900 + 1600) / 2) = 35 ms
        val withEnergy = BleHeartRateParser.parseMeasurement(
            byteArrayOf(
                0x18,
                68,
                0x12,
                0x34,
                0x20,
                0x03,
                0x3E,
                0x03,
                0x16,
                0x03,
            ),
        )
        assertNotNull(withEnergy)
        assertEquals(68, withEnergy!!.bpm)
        assertNull(withEnergy.sensorContact)
        assertEquals(listOf(781, 811, 771), withEnergy.rrIntervalsMs)
        assertEquals(35, withEnergy.hrvRmssdMs)

        // Invalid / short / out-of-range packets return null
        assertNull(BleHeartRateParser.parseMeasurement(byteArrayOf()))
        assertNull(BleHeartRateParser.parseMeasurement(byteArrayOf(0x00)))
        assertNull(BleHeartRateParser.parseMeasurement(byteArrayOf(0x01, 0x48)))
        assertNull(BleHeartRateParser.parseMeasurement(byteArrayOf(0x00, 20)))
        assertNull(BleHeartRateParser.parseMeasurement(byteArrayOf(0x00, 250.toByte())))
    }

    @Test
    fun aggregateDailyContinuousHrPicksDailyMinimumAndFreshLatest() {
        val zone = ZoneOffset.UTC
        val samsungPkg = "com.sec.android.app.shealth"
        val day1 = LocalDate.of(2026, 12, 13)
        val day2Covered = LocalDate.of(2026, 12, 14)
        val today = LocalDate.of(2026, 12, 15)

        fun ts(day: LocalDate, hour: Int, minute: Int = 0): Long =
            day.atTime(hour, minute).toInstant(zone).toEpochMilli()

        val nowMillis = ts(today, 18, 0)

        val samples = listOf(
            // Day 1 (not covered, > 24h ago): 3 valid samples + 2 out-of-range invalid samples
            HeartRateSyncAggregator.HrSample(ts(day1, 3, 0), 25.0, samsungPkg),
            HeartRateSyncAggregator.HrSample(ts(day1, 4, 0), 61.0, samsungPkg),
            HeartRateSyncAggregator.HrSample(ts(day1, 9, 0), 88.0, samsungPkg),
            HeartRateSyncAggregator.HrSample(ts(day1, 14, 0), 124.0, samsungPkg),
            HeartRateSyncAggregator.HrSample(ts(day1, 16, 0), 225.0, samsungPkg),
            // Day 2 (covered for resting min, latest still within 24h of nowMillis)
            HeartRateSyncAggregator.HrSample(ts(day2Covered, 20, 0), 59.0, samsungPkg),
            HeartRateSyncAggregator.HrSample(ts(day2Covered, 22, 0), 66.0, samsungPkg),
            // Today (not covered, latest >= 2h after min and >= 3 bpm higher, within 24h)
            HeartRateSyncAggregator.HrSample(ts(today, 5, 30), 57.0, samsungPkg),
            HeartRateSyncAggregator.HrSample(ts(today, 17, 0), 74.0, samsungPkg),
        )

        val result = HeartRateSyncAggregator.aggregateDailyContinuousHr(
            samples = samples,
            coveredRestingDays = setOf(day2Covered),
            zone = zone,
            nowMillis = nowMillis,
        )

        assertEquals(4, result.size)
        assertTrue(result.all { it.type == VitalType.HEART_RATE.key })

        // Day 1 resting min: 61.0 over 88.0/124.0, invalid <30 / >220 ignored
        assertEquals(61.0, result[0].value, 0.001)
        assertEquals(ts(day1, 4, 0), result[0].time)
        assertEquals("Resting min (3) · Samsung Health", result[0].note)

        // Day 2 covered: resting min skipped, fresh Latest emitted
        assertEquals(66.0, result[1].value, 0.001)
        assertEquals(ts(day2Covered, 22, 0), result[1].time)
        assertEquals("Latest · Samsung Health", result[1].note)

        // Today: both resting min and fresh Latest emitted
        assertEquals(57.0, result[2].value, 0.001)
        assertEquals(ts(today, 5, 30), result[2].time)
        assertEquals("Resting min (2) · Samsung Health", result[2].note)

        assertEquals(74.0, result[3].value, 0.001)
        assertEquals(ts(today, 17, 0), result[3].time)
        assertEquals("Latest · Samsung Health", result[3].note)
    }

    @Test
    fun wearableRegistryResolvesPackagesAndBleDeviceNames() {
        assertEquals("Samsung Health", WearableRegistry.resolvePackageLabel("com.sec.android.app.shealth"))
        assertEquals("WHOOP", WearableRegistry.resolvePackageLabel("com.whoop.android"))
        assertEquals("Garmin", WearableRegistry.resolvePackageLabel("com.garmin.android.apps.connectmobile"))
        assertEquals("Fitbit & Google Fit", WearableRegistry.resolvePackageLabel("com.fitbit.FitbitMobile"))
        assertEquals("Oura Ring", WearableRegistry.resolvePackageLabel("com.ouraring.oura"))
        assertEquals("Polar", WearableRegistry.resolvePackageLabel("fi.polar.polarflow"))
        assertEquals("Health Sync", WearableRegistry.resolvePackageLabel("com.example.healthsync"))
        assertNull(WearableRegistry.resolvePackageLabel(null))
        assertNull(WearableRegistry.resolvePackageLabel("   "))

        assertEquals(WearableBand.WHOOP, WearableRegistry.inferBandFromDeviceName("WHOOP 4.0 C091"))
        assertEquals(WearableBand.POLAR, WearableRegistry.inferBandFromDeviceName("Polar H10 8A1B"))
        assertEquals(WearableBand.GARMIN, WearableRegistry.inferBandFromDeviceName("Forerunner 965"))
        assertEquals(WearableBand.SAMSUNG, WearableRegistry.inferBandFromDeviceName("Galaxy Watch7"))
        assertNull(WearableRegistry.inferBandFromDeviceName("Unknown Beacon"))
    }

    @Test
    fun samsungImporterParsesWhoopOuraAndGenericWearableCsvAndZip() {
        // 1. WHOOP physiological_cycles.csv inside a ZIP archive (with blank and "null" rows)
        val whoopCsv = """
            Cycle start time,Recovery score %,Resting heart rate (bpm),Heart rate variability (ms),Skin temp (celsius),Blood oxygen %
            2026-12-01 07:00:00,84,52,68,33.6,97.5

            null,null,null,null,null,null
        """.trimIndent()

        val garminCsv = """
            date,resting_heart_rate,spo2
            2026-12-01,50,97.0
        """.trimIndent()

        val zipBytes = ByteArrayOutputStream().apply {
            ZipOutputStream(this).use { zos ->
                zos.putNextEntry(ZipEntry("physiological_cycles.csv"))
                zos.write(whoopCsv.toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                zos.putNextEntry(ZipEntry("garmin_daily.csv"))
                zos.write(garminCsv.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }.toByteArray()

        val zipParsed = SamsungHealthImporter.parseBytes(zipBytes)
        assertEquals(2, zipParsed.filesMatched)
        assertTrue(zipParsed.detectedSources.contains("WHOOP"))
        assertTrue(zipParsed.detectedSources.contains("Garmin"))

        val whoopHr = zipParsed.vitals.firstOrNull {
            it.type == VitalType.HEART_RATE.key && it.note?.contains("WHOOP") == true
        }
        assertNotNull(whoopHr)
        assertEquals(52.0, whoopHr!!.value, 0.001)
        assertTrue(whoopHr.note!!.contains("Recovery 84%"))
        assertTrue(whoopHr.note!!.contains("HRV 68 ms"))

        val whoopSpo2 = zipParsed.vitals.firstOrNull {
            it.type == VitalType.SPO2.key && it.note == "WHOOP"
        }
        assertNotNull(whoopSpo2)
        assertEquals(97.5, whoopSpo2!!.value, 0.001)

        val whoopTemp = zipParsed.vitals.firstOrNull {
            it.type == VitalType.TEMPERATURE.key && it.note == "WHOOP"
        }
        assertNotNull(whoopTemp)
        assertEquals(33.6, whoopTemp!!.value, 0.001)

        val garminHr = zipParsed.vitals.firstOrNull {
            it.type == VitalType.HEART_RATE.key && it.note == "Garmin"
        }
        assertNotNull(garminHr)
        assertEquals(50.0, garminHr!!.value, 0.001)

        // 2. Oura standalone CSV
        val ouraCsv = """
            day,lowest_heart_rate,average_spo2,skin_temperature,readiness_score
            2026-12-02,54,98.2,36.4,88
        """.trimIndent()

        val ouraParsed = SamsungHealthImporter.parseBytes(ouraCsv.toByteArray(Charsets.UTF_8))
        assertEquals(1, ouraParsed.filesMatched)
        assertTrue(ouraParsed.detectedSources.contains("Oura"))

        val ouraHr = ouraParsed.vitals.firstOrNull { it.type == VitalType.HEART_RATE.key }
        assertNotNull(ouraHr)
        assertEquals(54.0, ouraHr!!.value, 0.001)
        assertTrue(ouraHr.note!!.contains("Oura"))

        val ouraSpo2 = ouraParsed.vitals.firstOrNull { it.type == VitalType.SPO2.key }
        assertNotNull(ouraSpo2)
        assertEquals(98.2, ouraSpo2!!.value, 0.001)

        val ouraTemp = ouraParsed.vitals.firstOrNull { it.type == VitalType.TEMPERATURE.key }
        assertNotNull(ouraTemp)
        assertEquals(36.4, ouraTemp!!.value, 0.001)

        // 3. Generic CSV with pounds -> kg conversion, resting HR, and body fat %
        val genericCsv = """
            date,weight (lbs),resting hr,body fat (%)
            2026-12-03,200,58,18.5
        """.trimIndent()

        val genericParsed = SamsungHealthImporter.parseBytes(genericCsv.toByteArray(Charsets.UTF_8))
        assertEquals(1, genericParsed.filesMatched)
        assertEquals(1, genericParsed.weights.size)
        assertEquals(90.718, genericParsed.weights[0].kg, 0.01)

        val genericHr = genericParsed.vitals.firstOrNull { it.type == VitalType.HEART_RATE.key }
        assertNotNull(genericHr)
        assertEquals(58.0, genericHr!!.value, 0.001)

        assertEquals(1, genericParsed.measurements.size)
        assertEquals(18.5, genericParsed.measurements[0].bodyFatPct!!, 0.001)
    }

    @Test
    fun healthSyncCategoryHeartRateKeyCompatibility() {
        val categories = HealthSyncCategory.fromKeys(listOf("heart_rate", "vitals"))
        assertEquals(setOf(HealthSyncCategory.HEART_RATE, HealthSyncCategory.VITALS), categories)
    }
}
