package com.sano.fasting.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable enum class UnitSystem { METRIC, IMPERIAL }
@Serializable enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Serializable
data class UserSettings(
    val onboardingDone: Boolean = false,
    val name: String = "",
    val planId: String = "16_8",
    val customFastHours: Int = 16,
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    val heightCm: Double? = null,
    val startWeightKg: Double? = null,
    val goalWeightKg: Double? = null,
    val waterGoalMl: Int = 2500,
    val glassSizeMl: Int = 250,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    // Security
    val appLock: Boolean = false,
    val lockTimeoutSec: Int = 30,
    /** Off unless chosen. Replaces an older switch whose name didn't say that it blocked screenshots. */
    val blockScreenshots: Boolean = false,
    /** Larger text and buttons, and a shorter home screen. */
    val simpleMode: Boolean = false,
    /** Repeat a medicine reminder until it is answered. */
    val repeatMedReminders: Boolean = true,
    /** When the person went through the "check before you fast" questions; 0 if never. */
    val fastingCheckedAt: Long = 0L,
    // Notifications (health-first defaults; fasting alerts stay off unless fasting is enabled)
    val ongoingNotification: Boolean = true,
    val remindFastEnd: Boolean = false,
    val remindStages: Boolean = false,
    val remindFastStart: Boolean = false,
    val fastStartMinuteOfDay: Int = 20 * 60,
    val remindEatingClosing: Boolean = false,
    val remindMeals: Boolean = false,
    val firstMealMinuteOfDay: Int = 12 * 60,
    val lastMealMinuteOfDay: Int = 19 * 60,
    val mealCadence: String = "daily",
    val mealDayOfWeek: Int = 1,
    val mealDayOfMonth: Int = 1,
    val mealMonthOfYear: Int = 1,
    val remindWeighIn: Boolean = false,
    val weighInMinuteOfDay: Int = 7 * 60 + 30,
    val weighInWeekly: Boolean = false,
    /** "daily", "weekly", "monthly", or "yearly" */
    val weighInCadence: String = "daily",
    /** 1 = Monday … 7 = Sunday */
    val weighInDayOfWeek: Int = 1,
    val weighInDayOfMonth: Int = 1,
    val weighInMonthOfYear: Int = 1,
    val remindWater: Boolean = false,
    val waterIntervalHours: Int = 2,
    val waterCadence: String = "daily",
    val waterDayOfWeek: Int = 1,
    val waterDayOfMonth: Int = 1,
    val waterMonthOfYear: Int = 1,
    val waterReminderMinuteOfDay: Int = 9 * 60,
    // Backup
    val autoBackup: Boolean = false,
    val backupFolderUri: String? = null,
    val lastBackupAt: Long = 0L,
    val keepBackups: Int = 10,
    /** When a backup was last restored, while that can still be undone; otherwise 0. */
    val restoredAt: Long = 0L,
    // Health
    val glucoseUnit: com.sano.fasting.domain.GlucoseUnit = com.sano.fasting.domain.GlucoseUnit.MG_DL,
    val remindMeds: Boolean = true,
    val remindCheckups: Boolean = true,
    val checkupCadence: String = "yearly",
    val checkupMinuteOfDay: Int = 10 * 60,
    val checkupDayOfWeek: Int = 1,
    val checkupDayOfMonth: Int = 1,
    val checkupMonthOfYear: Int = 1,
    val lastCheckupReminderAt: Long = 0L,
    /** Keys of the [com.sano.fasting.domain.HealthArea]s the person tracks; null until they first choose. */
    val trackedAreas: List<String>? = null,
    /** Whether the health profile wizard has been shown (finished or dismissed). */
    val healthSetupDone: Boolean = false,
    /** Area key → approximate time of the last test, as answered in the wizard. */
    val lastTested: Map<String, Long> = emptyMap(),
    // Connected Health (Health Connect + Samsung Health)
    val healthConnectEnabled: Boolean = false,
    val healthConnectAutoSync: Boolean = true,
    val healthConnectImport: Boolean = true,
    val healthConnectExport: Boolean = true,
    val healthConnectTypes: List<String> = com.sano.fasting.health.HealthSyncCategory.DEFAULT_KEYS,
    val lastHealthSyncAt: Long = 0L,
    val lastSamsungImportAt: Long = 0L,
    // Period & cycle tracker
    val cycleLengthDays: Int = 28,
    val periodLengthDays: Int = 5,
    val remindPeriod: Boolean = false,
    val periodReminderDaysBefore: Int = 2,
    /** When a pad, tampon or cup was last changed, while a reminder is running; otherwise 0. */
    val periodCareChangedAt: Long = 0L,
    val periodCareHours: Int = 6,
    /** Lets someone whose profile says male use the cycle tracker anyway: for a partner, or to try it out. */
    val cycleForOther: Boolean = false,
    /** Who the cycle is tracked for, when [cycleForOther] is on. */
    val cycleOtherName: String = "",
    val cycleOtherAge: Int? = null,
    // Insights and sleep
    /** Analytics switched on or off by the person, by [com.sano.fasting.domain.Insight] key; the rest use their defaults. */
    val insightSwitches: Map<String, Boolean> = emptyMap(),
    val sleepGoalMinutes: Int = 8 * 60,
    val stepGoal: Int = 8000,
    val remindBedtime: Boolean = false,
    val bedtimeMinute: Int = 22 * 60 + 30,
    /** What the trend widget shows: a [com.sano.fasting.domain.Metric] key. */
    val widgetMetric: String = "weight",
    /** Sleep is added once to what an existing install tracks, the first time this version runs. */
    val sleepIntroduced: Boolean = false,
    /** The Monday (epoch day) whose weekly card was closed on Home. */
    val weekCardClosed: Long = 0L,
    // Care
    val remindRefills: Boolean = true,
    /** Weekly nudge to send the family summary. */
    val remindFamilySummary: Boolean = false,
    val familySummaryDay: Int = 7,
    val familySummaryMinute: Int = 18 * 60,
    /** Hides the "tell us about you" card after it was closed. */
    val profileCardDismissed: Boolean = false,
    // In-app updates
    val updateSourceUrl: String = com.sano.fasting.update.AppUpdater.DEFAULT_SOURCE_URL,
    val autoCheckUpdates: Boolean = true,
    val lastUpdateCheckAt: Long = 0L,
    val dismissedUpdateTag: String? = null,
) {
    val plan get() = com.sano.fasting.domain.FastingPlans.resolve(planId, customFastHours)
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Settings are stored as one JSON document so new fields get defaults automatically. */
class SettingsRepository(private val context: Context) {
    private val key = stringPreferencesKey("settings_json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val settings: Flow<UserSettings> = context.dataStore.data
        .map { prefs -> prefs[key]?.let { runCatching { json.decodeFromString<UserSettings>(it) }.getOrNull() } ?: UserSettings() }
        .distinctUntilChanged()

    suspend fun current(): UserSettings = settings.first()

    suspend fun update(transform: (UserSettings) -> UserSettings) {
        context.dataStore.edit { prefs ->
            val now = prefs[key]?.let { runCatching { json.decodeFromString<UserSettings>(it) }.getOrNull() } ?: UserSettings()
            prefs[key] = json.encodeToString(UserSettings.serializer(), transform(now))
        }
    }
}
