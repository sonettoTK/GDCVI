package com.keran.pocketlog.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.keran.pocketlog.data.model.AppConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class AppConfigManager(private val context: Context) {

    private object PreferencesKeys {
        val OFFSET_RANGE = doublePreferencesKey("offset_range")
        val MAX_WORKERS = intPreferencesKey("max_workers")
        val TODAY_SUCCESS_COUNT = intPreferencesKey("today_success_count")
        val LAST_RESET_DATE = stringPreferencesKey("last_reset_date")
    }

    val configFlow: Flow<AppConfig> = context.dataStore.data
        .map { preferences ->
            val offsetRange = preferences[PreferencesKeys.OFFSET_RANGE] ?: 0.0030
            val maxWorkers = preferences[PreferencesKeys.MAX_WORKERS] ?: 3
            val todaySuccessCount = preferences[PreferencesKeys.TODAY_SUCCESS_COUNT] ?: 0
            val lastResetDate = preferences[PreferencesKeys.LAST_RESET_DATE] ?: ""
            AppConfig(offsetRange, maxWorkers, todaySuccessCount, lastResetDate)
        }

    suspend fun updateConfig(config: AppConfig) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.OFFSET_RANGE] = config.offsetRange
            preferences[PreferencesKeys.MAX_WORKERS] = config.maxWorkers
            preferences[PreferencesKeys.TODAY_SUCCESS_COUNT] = config.todaySuccessCount
            preferences[PreferencesKeys.LAST_RESET_DATE] = config.lastResetDate
        }
    }
}
