package com.rev.onenumber.data

import com.rev.onenumber.util.PinHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class SecuritySettings(
    val pinEnabled: Boolean = false,
    val fingerprintEnabled: Boolean = false
) {
    val isLockEnabled: Boolean get() = pinEnabled || fingerprintEnabled
}

data class DarkModeState(
    val overrideDark: Boolean? = null
)

interface AppSettings {
    val reminderEnabled: Flow<Boolean>
    val securitySettings: Flow<SecuritySettings>
    val darkModeOverride: Flow<Boolean?>
    val currency: Flow<AppCurrency>
    suspend fun setReminderEnabled(enabled: Boolean)
    suspend fun setPin(pin: String)
    suspend fun clearPin()
    suspend fun verifyPin(pin: String): Boolean
    suspend fun setFingerprintEnabled(enabled: Boolean)
    suspend fun setDarkModeOverride(dark: Boolean)
    suspend fun setCurrency(currency: AppCurrency)
}

class SettingsRepository(
    private val settingsDao: SettingsDao,
    private val onDisplaySettingChanged: () -> Unit = {}
) : AppSettings {
    private val settingsMap: Flow<Map<String, String>> = settingsDao.observeAll().map { list ->
        list.associate { it.key to it.value }
    }

    override val reminderEnabled: Flow<Boolean> = settingsMap.map { map ->
        map[KEY_REMINDER_ENABLED]?.toBooleanStrictOrNull() ?: false
    }

    override val securitySettings: Flow<SecuritySettings> = settingsMap.map { map ->
        val hasPin = !map[KEY_PIN_HASH].isNullOrEmpty() && !map[KEY_PIN_SALT].isNullOrEmpty()
        val fp = map[KEY_FINGERPRINT_ENABLED]?.toBooleanStrictOrNull() ?: false
        SecuritySettings(pinEnabled = hasPin, fingerprintEnabled = fp)
    }

    override val darkModeOverride: Flow<Boolean?> = settingsMap.map { map ->
        map[KEY_DARK_MODE_OVERRIDE]?.toBooleanStrictOrNull()
    }

    override val currency: Flow<AppCurrency> = settingsMap.map { map ->
        AppCurrency.fromCode(map[KEY_CURRENCY_CODE])
    }

    override suspend fun setReminderEnabled(enabled: Boolean) {
        settingsDao.upsert(AppSettingEntity(KEY_REMINDER_ENABLED, enabled.toString()))
    }

    override suspend fun setPin(pin: String) {
        require(pin.length == 4 && pin.all { it.isDigit() }) { "PIN must be 4 digits" }
        val salt = PinHelper.generateSalt()
        val hash = PinHelper.hashPin(pin, salt)
        settingsDao.upsert(AppSettingEntity(KEY_PIN_SALT, salt))
        settingsDao.upsert(AppSettingEntity(KEY_PIN_HASH, hash))
    }

    override suspend fun clearPin() {
        settingsDao.deleteByKey(KEY_PIN_SALT)
        settingsDao.deleteByKey(KEY_PIN_HASH)
    }

    override suspend fun verifyPin(pin: String): Boolean {
        val salt = settingsDao.getValue(KEY_PIN_SALT).orEmpty()
        val hash = settingsDao.getValue(KEY_PIN_HASH).orEmpty()
        return PinHelper.verifyPin(pin, salt, hash)
    }

    override suspend fun setFingerprintEnabled(enabled: Boolean) {
        settingsDao.upsert(AppSettingEntity(KEY_FINGERPRINT_ENABLED, enabled.toString()))
    }

    override suspend fun setDarkModeOverride(dark: Boolean) {
        settingsDao.upsert(AppSettingEntity(KEY_DARK_MODE_OVERRIDE, dark.toString()))
    }

    override suspend fun setCurrency(currency: AppCurrency) {
        settingsDao.upsert(AppSettingEntity(KEY_CURRENCY_CODE, currency.code))
        onDisplaySettingChanged()
    }

    private companion object {
        const val KEY_REMINDER_ENABLED = "daily_reminder_enabled"
        const val KEY_PIN_HASH = "pin_hash"
        const val KEY_PIN_SALT = "pin_salt"
        const val KEY_FINGERPRINT_ENABLED = "fingerprint_enabled"
        const val KEY_DARK_MODE_OVERRIDE = "dark_mode_override"
        const val KEY_CURRENCY_CODE = "currency_code"
    }
}
