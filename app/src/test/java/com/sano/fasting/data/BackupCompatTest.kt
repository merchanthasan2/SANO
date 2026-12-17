package com.sano.fasting.data

import com.sano.fasting.update.AppUpdater
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCompatTest {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun fullBackupDataRoundTripsAllSettingsAndHealthEntities() {
        val original = BackupData(
            format = "sano-backup",
            version = 3,
            exportedAt = 1_760_000_000_000L,
            appVersion = "1.0.22",
            settings = UserSettings(
                onboardingDone = true,
                name = "Alex",
                planId = "18_6",
                customFastHours = 18,
                unitSystem = UnitSystem.IMPERIAL,
                goalWeightKg = 74.5,
                themeMode = ThemeMode.DARK,
                trackedAreas = listOf("thyroid", "glucose", "cycle"),
                healthSetupDone = true,
                healthConnectEnabled = true,
                cycleLengthDays = 30,
                periodLengthDays = 6,
                remindPeriod = true,
                updateSourceUrl = "https://example.com/kairo/releases.json",
                autoCheckUpdates = false,
            ),
            fasts = listOf(
                FastEntity(
                    id = 1L,
                    startTime = 1_759_900_000_000L,
                    endTime = 1_759_964_800_000L,
                    targetMinutes = 18 * 60,
                    planId = "18_6",
                    mood = 4,
                    note = "Felt great",
                ),
            ),
            medications = listOf(
                MedicationEntity(
                    id = 10L,
                    name = "Levothyroxine",
                    dose = "50 mcg",
                    purpose = "Thyroid",
                    times = "420",
                    instructions = "Empty stomach",
                    remind = true,
                    active = true,
                    createdAt = 1_759_000_000_000L,
                    frequency = "daily",
                ),
                MedicationEntity(
                    id = 11L,
                    name = "Vitamin D3",
                    dose = "2000 IU",
                    purpose = "Supplement",
                    times = "780",
                    frequency = "weekly",
                    daysOfWeek = "1,4",
                    createdAt = 1_759_000_000_000L,
                ),
            ),
            reminders = listOf(
                ReminderEntity(
                    id = 20L,
                    title = "HbA1c blood test",
                    kind = "test",
                    frequency = "monthly",
                    minuteOfDay = 540,
                    dayOfMonth = 15,
                    enabled = true,
                    notes = "Fasting morning draw",
                    lastCompletedAt = 1_758_000_000_000L,
                ),
            ),
            cycleEntries = listOf(
                CycleEntryEntity(
                    id = 30L,
                    epochDay = 20_350L,
                    flow = "medium",
                    symptoms = "cramps,fatigue",
                    mood = "calm",
                    ovulationTest = "negative",
                    basalTempC = 36.4,
                    note = "Day 2",
                ),
            ),
        )

        val encoded = json.encodeToString(BackupData.serializer(), original)
        val decoded = json.decodeFromString(BackupData.serializer(), encoded)

        assertEquals(original, decoded)
        val restoredSettings = assertNotNullAndGet(decoded.settings)
        assertEquals("https://example.com/kairo/releases.json", restoredSettings.updateSourceUrl)
        assertFalse(restoredSettings.autoCheckUpdates)
        assertEquals(30, restoredSettings.cycleLengthDays)
        assertEquals(6, restoredSettings.periodLengthDays)
        assertTrue(restoredSettings.remindPeriod)
        assertEquals(2, decoded.medications.size)
        assertEquals("Levothyroxine", decoded.medications[0].name)
        assertEquals(1, decoded.reminders.size)
        assertEquals("HbA1c blood test", decoded.reminders[0].title)
        assertEquals(1, decoded.cycleEntries.size)
        assertEquals("medium", decoded.cycleEntries[0].flow)
    }

    @Test
    fun legacyBackupJsonWithoutNewFieldsAndWithUnknownKeysRestoresSafely() {
        val legacyJson = """
            {
              "format": "sano-backup",
              "version": 1,
              "exportedAt": 1700000000000,
              "appVersion": "0.9.0",
              "futureRemovedField": { "legacyFlag": true, "count": 42 },
              "settings": {
                "onboardingDone": true,
                "name": "Sam",
                "planId": "16_8",
                "customFastHours": 16,
                "unitSystem": "METRIC",
                "themeMode": "LIGHT",
                "futureRemovedField": "obsolete-setting"
              },
              "fasts": [
                {
                  "id": 5,
                  "startTime": 1699900000000,
                  "endTime": 1699957600000,
                  "targetMinutes": 960,
                  "planId": "16_8",
                  "futureRemovedField": 99
                }
              ],
              "weights": [
                {
                  "id": 2,
                  "time": 1699958000000,
                  "kg": 79.2
                }
              ]
            }
        """.trimIndent()

        val decoded = json.decodeFromString(BackupData.serializer(), legacyJson)

        assertEquals("sano-backup", decoded.format)
        assertEquals(1, decoded.version)
        assertEquals("0.9.0", decoded.appVersion)
        assertEquals(1, decoded.fasts.size)
        assertEquals(1, decoded.weights.size)
        assertTrue(decoded.medications.isEmpty())
        assertTrue(decoded.reminders.isEmpty())
        assertTrue(decoded.cycleEntries.isEmpty())

        val settings = assertNotNullAndGet(decoded.settings)
        assertTrue(settings.onboardingDone)
        assertEquals("Sam", settings.name)
        assertEquals(ThemeMode.LIGHT, settings.themeMode)
        // Newer Kairo/health fields default cleanly when absent in legacy backups
        assertEquals(AppUpdater.DEFAULT_SOURCE_URL, settings.updateSourceUrl)
        assertTrue(settings.autoCheckUpdates)
        assertNull(settings.trackedAreas)
        assertFalse(settings.healthConnectEnabled)
        assertEquals(28, settings.cycleLengthDays)
    }

    private fun <T> assertNotNullAndGet(value: T?): T {
        assertNotNull(value)
        return value!!
    }
}
