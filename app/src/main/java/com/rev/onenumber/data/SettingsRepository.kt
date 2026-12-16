package com.rev.onenumber.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rev.onenumber.util.PinHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

data class SecuritySettings(
    val pinEnabled: Boolean = false,
    val fingerprintEnabled: Boolean = false
) {
    val isLockEnabled: Boolean get() = pinEnabled || fingerprintEnabled
}

interface AppSettings {
    val reminderEnabled: Flow<Boolean>
    val securitySettings: Flow<SecuritySettings>
    val darkModeOverride: Flow<Boolean?>
    suspend fun setReminderEnabled(enabled: Boolean)
    suspend fun setPin(pin: String)
    suspend fun clearPin()
    suspend fun verifyPin(pin: String): Boolean
    suspend fun setFingerprintEnabled(enabled: Boolean)
    suspend fun setDarkModeOverride(dark: Boolean)
}

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) : AppSettings {
    private val reminderEnabledKey = booleanPreferencesKey("daily_reminder_enabled")
    private val pinHashKey = stringPreferencesKey("pin_hash")
    private val pinSaltKey = stringPreferencesKey("pin_salt")
    private val fingerprintEnabledKey = booleanPreferencesKey("fingerprint_enabled")
    private val darkModeOverrideKey = booleanPreferencesKey("dark_mode_override")

    override val reminderEnabled: Flow<Boolean> = context.settingsDataStore.data.map { prefs ->
        prefs[reminderEnabledKey] ?: false
    }

    override val securitySettings: Flow<SecuritySettings> = context.settingsDataStore.data.map { prefs ->
        val hasPin = !prefs[pinHashKey].isNullOrEmpty() && !prefs[pinSaltKey].isNullOrEmpty()
        val fp = prefs[fingerprintEnabledKey] ?: false
        SecuritySettings(pinEnabled = hasPin, fingerprintEnabled = fp)
    }

    override val darkModeOverride: Flow<Boolean?> = context.settingsDataStore.data.map { prefs ->
        prefs[darkModeOverrideKey]
    }

    override suspend fun setReminderEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[reminderEnabledKey] = enabled
        }
    }

    override suspend fun setPin(pin: String) {
        require(pin.length == 4 && pin.all { it.isDigit() }) { "PIN must be 4 digits" }
        val salt = PinHelper.generateSalt()
        val hash = PinHelper.hashPin(pin, salt)
        context.settingsDataStore.edit { prefs ->
            prefs[pinSaltKey] = salt
            prefs[pinHashKey] = hash
        }
    }

    override suspend fun clearPin() {
        context.settingsDataStore.edit { prefs ->
            prefs.remove(pinSaltKey)
            prefs.remove(pinHashKey)
        }
    }

    override suspend fun verifyPin(pin: String): Boolean {
        val prefs = context.settingsDataStore.data.first()
        val salt = prefs[pinSaltKey].orEmpty()
        val hash = prefs[pinHashKey].orEmpty()
        return PinHelper.verifyPin(pin, salt, hash)
    }

    override suspend fun setFingerprintEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[fingerprintEnabledKey] = enabled
        }
    }

    override suspend fun setDarkModeOverride(dark: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[darkModeOverrideKey] = dark
        }
    }
}
