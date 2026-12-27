package com.sano.fasting.health

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import java.time.LocalDate

private val Context.healthSyncDataStore: DataStore<Preferences> by preferencesDataStore(name = "health_sync")

/** Remembers external Health Connect record IDs already imported into Sano to prevent duplicate imports. */
class HealthSyncStore(private val context: Context) {
    private val importedKey = stringSetPreferencesKey("hc_imported_ids")
    private val heartRateDaysKey = stringSetPreferencesKey("hc_heart_rate_days")

    suspend fun importedIds(): Set<String> =
        context.healthSyncDataStore.data.first()[importedKey] ?: emptySet()

    suspend fun markImported(ids: Collection<String>) {
        if (ids.isEmpty()) return
        context.healthSyncDataStore.edit { prefs ->
            val current = prefs[importedKey] ?: emptySet()
            prefs[importedKey] = current + ids
        }
    }

    suspend fun clear() {
        context.healthSyncDataStore.edit { it.remove(importedKey); it.remove(heartRateDaysKey) }
    }

    /** Fingerprint of the continuous heart rate samples last processed for each day. */
    suspend fun heartRateDays(): Map<LocalDate, String> =
        context.healthSyncDataStore.data.first()[heartRateDaysKey].orEmpty().mapNotNull(::parseDay).toMap()

    suspend fun saveHeartRateDays(days: Map<LocalDate, String>) {
        if (days.isEmpty()) return
        context.healthSyncDataStore.edit { prefs ->
            val merged = prefs[heartRateDaysKey].orEmpty().mapNotNull(::parseDay).toMap() + days
            prefs[heartRateDaysKey] = merged.mapTo(mutableSetOf()) { (day, print) -> "${day.toEpochDay()}=$print" }
        }
    }

    private fun parseDay(entry: String): Pair<LocalDate, String>? {
        val day = entry.substringBefore('=').toLongOrNull() ?: return null
        return LocalDate.ofEpochDay(day) to entry.substringAfter('=')
    }
}
