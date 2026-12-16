package com.sano.fasting.health

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.healthSyncDataStore: DataStore<Preferences> by preferencesDataStore(name = "health_sync")

/** Remembers external Health Connect record IDs already imported into Sano to prevent duplicate imports. */
class HealthSyncStore(private val context: Context) {
    private val importedKey = stringSetPreferencesKey("hc_imported_ids")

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
        context.healthSyncDataStore.edit { it.remove(importedKey) }
    }
}
