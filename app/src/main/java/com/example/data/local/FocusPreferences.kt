package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.focusDataStore: DataStore<Preferences> by preferencesDataStore(name = "focuslite_prefs")

enum class ThemeMode {
    LIGHT, DARK, SYSTEM;

    companion object {
        fun fromString(value: String?): ThemeMode =
            entries.firstOrNull { it.name == value } ?: LIGHT
    }
}

data class AppPreferences(
    val strictModeEnabled: Boolean = false,
    val sleepModeEnabled: Boolean = false,
    val defaultBedtimeMinutes: Int = 45,   // 12:45 AM
    val defaultWakeMinutes: Int = 480,     // 8:00 AM
    val sleepBufferMinutes: Int = 30,
    val sleepReminderEnabled: Boolean = true,
    val dailyGoalMinutes: Int = 60,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val linkBannerDismissed: Boolean = false
)

class FocusPreferences(private val context: Context) {

    private object Keys {
        val STRICT_MODE = booleanPreferencesKey("strict_mode_enabled")
        val SLEEP_MODE = booleanPreferencesKey("sleep_mode_enabled")
        val BEDTIME_MINS = intPreferencesKey("default_bedtime_minutes")
        val WAKE_MINS = intPreferencesKey("default_wake_minutes")
        val BUFFER_MINS = intPreferencesKey("sleep_buffer_minutes")
        val SLEEP_REMINDER = booleanPreferencesKey("sleep_reminder_enabled")
        val DAILY_GOAL_MINS = intPreferencesKey("daily_goal_minutes")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LINK_BANNER_DISMISSED = booleanPreferencesKey("link_banner_dismissed")
    }

    val preferencesFlow: Flow<AppPreferences> = context.focusDataStore.data.map { prefs ->
        AppPreferences(
            strictModeEnabled = prefs[Keys.STRICT_MODE] ?: false,
            sleepModeEnabled = prefs[Keys.SLEEP_MODE] ?: false,
            defaultBedtimeMinutes = prefs[Keys.BEDTIME_MINS] ?: 45,
            defaultWakeMinutes = prefs[Keys.WAKE_MINS] ?: 480,
            sleepBufferMinutes = prefs[Keys.BUFFER_MINS] ?: 30,
            sleepReminderEnabled = prefs[Keys.SLEEP_REMINDER] ?: true,
            dailyGoalMinutes = prefs[Keys.DAILY_GOAL_MINS] ?: 60,
            themeMode = ThemeMode.fromString(prefs[Keys.THEME_MODE]),
            linkBannerDismissed = prefs[Keys.LINK_BANNER_DISMISSED] ?: false
        )
    }

    suspend fun setStrictMode(enabled: Boolean) {
        context.focusDataStore.edit { it[Keys.STRICT_MODE] = enabled }
    }

    suspend fun setSleepMode(enabled: Boolean) {
        context.focusDataStore.edit { it[Keys.SLEEP_MODE] = enabled }
    }

    suspend fun setSleepTimes(bedtimeMinutes: Int, wakeMinutes: Int) {
        context.focusDataStore.edit {
            it[Keys.BEDTIME_MINS] = ((bedtimeMinutes % 1440) + 1440) % 1440
            it[Keys.WAKE_MINS] = ((wakeMinutes % 1440) + 1440) % 1440
        }
    }

    suspend fun setSleepBufferMinutes(minutes: Int) {
        context.focusDataStore.edit { it[Keys.BUFFER_MINS] = minutes.coerceIn(0, 120) }
    }

    suspend fun setSleepReminderEnabled(enabled: Boolean) {
        context.focusDataStore.edit { it[Keys.SLEEP_REMINDER] = enabled }
    }

    suspend fun setDailyGoalMinutes(minutes: Int) {
        context.focusDataStore.edit { it[Keys.DAILY_GOAL_MINS] = minutes.coerceIn(10, 300) }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.focusDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLinkBannerDismissed(dismissed: Boolean) {
        context.focusDataStore.edit { it[Keys.LINK_BANNER_DISMISSED] = dismissed }
    }
}
