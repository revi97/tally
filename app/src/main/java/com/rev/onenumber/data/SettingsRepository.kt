package com.rev.onenumber.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface ReminderSettings {
    val reminderEnabled: Flow<Boolean>
    suspend fun setReminderEnabled(enabled: Boolean)
}

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) : ReminderSettings {
    private val reminderEnabledKey = booleanPreferencesKey("daily_reminder_enabled")

    override val reminderEnabled: Flow<Boolean> = context.settingsDataStore.data.map { prefs ->
        prefs[reminderEnabledKey] ?: false
    }

    override suspend fun setReminderEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[reminderEnabledKey] = enabled
        }
    }
}
