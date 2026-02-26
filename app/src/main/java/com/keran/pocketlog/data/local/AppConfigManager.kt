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
        val AUTO_CHECK_IN_ENABLED = booleanPreferencesKey("auto_check_in_enabled")
        val AUTO_CHECK_IN_TIME = stringPreferencesKey("auto_check_in_time")
        val IS_CUSTOM_DELAY_ENABLED = booleanPreferencesKey("is_custom_delay_enabled")
        val CUSTOM_DELAY_MINUTES = intPreferencesKey("custom_delay_minutes")
        val IS_RANDOM_DELAY_ENABLED = booleanPreferencesKey("is_random_delay_enabled")
        val IS_KEEP_ALIVE_ENABLED = booleanPreferencesKey("is_keep_alive_enabled")
        val IS_HIDE_BACKGROUND_CARD_ENABLED = booleanPreferencesKey("is_hide_background_card_enabled")
        val NEXT_SCHEDULED_CHECK_IN_TIME = longPreferencesKey("next_scheduled_check_in_time")
        val RANDOM_DELAY_MILLIS = longPreferencesKey("random_delay_millis")
    }

    val configFlow: Flow<AppConfig> = context.dataStore.data
        .map { preferences ->
            val offsetRange = preferences[PreferencesKeys.OFFSET_RANGE] ?: 0.0030
            val maxWorkers = preferences[PreferencesKeys.MAX_WORKERS] ?: 3
            val todaySuccessCount = preferences[PreferencesKeys.TODAY_SUCCESS_COUNT] ?: 0
            val lastResetDate = preferences[PreferencesKeys.LAST_RESET_DATE] ?: ""
            val autoCheckInEnabled = preferences[PreferencesKeys.AUTO_CHECK_IN_ENABLED] ?: false
            val autoCheckInTime = preferences[PreferencesKeys.AUTO_CHECK_IN_TIME] ?: "07:00"
            val isCustomDelayEnabled = preferences[PreferencesKeys.IS_CUSTOM_DELAY_ENABLED] ?: false
            val customDelayMinutes = preferences[PreferencesKeys.CUSTOM_DELAY_MINUTES] ?: 0
            val isRandomDelayEnabled = preferences[PreferencesKeys.IS_RANDOM_DELAY_ENABLED] ?: false
            val isKeepAliveEnabled = preferences[PreferencesKeys.IS_KEEP_ALIVE_ENABLED] ?: false
            val isHideBackgroundCardEnabled = preferences[PreferencesKeys.IS_HIDE_BACKGROUND_CARD_ENABLED] ?: false
            val nextScheduledCheckInTime = preferences[PreferencesKeys.NEXT_SCHEDULED_CHECK_IN_TIME] ?: 0L
            val randomDelayMillis = preferences[PreferencesKeys.RANDOM_DELAY_MILLIS] ?: 0L
            
            AppConfig(
                offsetRange, 
                maxWorkers, 
                todaySuccessCount, 
                lastResetDate, 
                autoCheckInEnabled, 
                autoCheckInTime,
                isCustomDelayEnabled,
                customDelayMinutes,
                isRandomDelayEnabled,
                isKeepAliveEnabled,
                isHideBackgroundCardEnabled,
                nextScheduledCheckInTime,
                randomDelayMillis
            )
        }

    suspend fun updateConfig(config: AppConfig) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.OFFSET_RANGE] = config.offsetRange
            preferences[PreferencesKeys.MAX_WORKERS] = config.maxWorkers
            preferences[PreferencesKeys.TODAY_SUCCESS_COUNT] = config.todaySuccessCount
            preferences[PreferencesKeys.LAST_RESET_DATE] = config.lastResetDate
            preferences[PreferencesKeys.AUTO_CHECK_IN_ENABLED] = config.autoCheckInEnabled
            preferences[PreferencesKeys.AUTO_CHECK_IN_TIME] = config.autoCheckInTime
            preferences[PreferencesKeys.IS_CUSTOM_DELAY_ENABLED] = config.isCustomDelayEnabled
            preferences[PreferencesKeys.CUSTOM_DELAY_MINUTES] = config.customDelayMinutes
            preferences[PreferencesKeys.IS_RANDOM_DELAY_ENABLED] = config.isRandomDelayEnabled
            preferences[PreferencesKeys.IS_KEEP_ALIVE_ENABLED] = config.isKeepAliveEnabled
            preferences[PreferencesKeys.IS_HIDE_BACKGROUND_CARD_ENABLED] = config.isHideBackgroundCardEnabled
            preferences[PreferencesKeys.NEXT_SCHEDULED_CHECK_IN_TIME] = config.nextScheduledCheckInTime
            preferences[PreferencesKeys.RANDOM_DELAY_MILLIS] = config.randomDelayMillis
        }
    }
}
