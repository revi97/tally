package com.rev.onenumber.data

import com.rev.onenumber.util.CurrencyConverter
import com.rev.onenumber.util.FxRatesSnapshot
import com.rev.onenumber.util.PinHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.util.Locale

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
    val reminderTime: Flow<ReminderTime>
    val notificationPermissionAsked: Flow<Boolean>
    val onboardingCompleted: Flow<Boolean>
    val securitySettings: Flow<SecuritySettings>
    val darkModeOverride: Flow<Boolean?>
    val currency: Flow<AppCurrency>
    val localCurrency: Flow<AppCurrency>
    val fxRates: Flow<FxRatesSnapshot>
    val autoCaptureEnabled: Flow<Boolean>
    val autoUpdateCheckEnabled: Flow<Boolean>
    val lastUpdateCheckAtMillis: Flow<Long>
    val monthlyCapPaise: Flow<Long>
    suspend fun setReminderEnabled(enabled: Boolean)
    suspend fun setReminderTime(hour: Int, minute: Int)
    suspend fun setNotificationPermissionAsked(asked: Boolean)
    suspend fun setOnboardingCompleted(completed: Boolean)
    suspend fun getLastReminderPostedDate(): String?
    suspend fun setLastReminderPostedDate(date: String)
    suspend fun setPin(pin: String)
    suspend fun clearPin()
    suspend fun verifyPin(pin: String): Boolean
    suspend fun setFingerprintEnabled(enabled: Boolean)
    suspend fun setDarkModeOverride(dark: Boolean)
    suspend fun setCurrency(currency: AppCurrency)
    suspend fun setLocalCurrency(currency: AppCurrency)
    suspend fun saveFxRates(ratesPerUsd: Map<String, Double>, updatedAtMillis: Long)
    suspend fun setAutoCaptureEnabled(enabled: Boolean)
    suspend fun setAutoUpdateCheckEnabled(enabled: Boolean)
    suspend fun setLastUpdateCheckAtMillis(timestampMillis: Long)
    suspend fun setMonthlyCapPaise(capPaise: Long)
}

class SettingsRepository(
    private val settingsDao: SettingsDao,
    private val onDisplaySettingChanged: () -> Unit = {},
    private val detectLocalCurrency: () -> AppCurrency = { AppCurrency.detectDeviceLocalCurrency() }
) : AppSettings {
    private val settingsMap: Flow<Map<String, String>> = settingsDao.observeAll().map { list ->
        list.associate { it.key to it.value }
    }

    override val reminderEnabled: Flow<Boolean> = settingsMap
        .map { map -> map[KEY_REMINDER_ENABLED]?.toBooleanStrictOrNull() ?: false }
        .distinctUntilChanged()

    override val reminderTime: Flow<ReminderTime> = settingsMap
        .map { map ->
            val hour = map[KEY_REMINDER_HOUR]?.toIntOrNull()?.takeIf { it in 0..23 }
                ?: ReminderTime.DEFAULT_HOUR
            val minute = map[KEY_REMINDER_MINUTE]?.toIntOrNull()?.takeIf { it in 0..59 }
                ?: ReminderTime.DEFAULT_MINUTE
            ReminderTime(hour = hour, minute = minute)
        }
        .distinctUntilChanged()

    override val notificationPermissionAsked: Flow<Boolean> = settingsMap
        .map { map -> map[KEY_NOTIFICATION_PERMISSION_ASKED]?.toBooleanStrictOrNull() ?: false }
        .distinctUntilChanged()

    override val onboardingCompleted: Flow<Boolean> = settingsMap
        .map { map -> map[KEY_ONBOARDING_COMPLETED]?.toBooleanStrictOrNull() ?: false }
        .distinctUntilChanged()

    override val securitySettings: Flow<SecuritySettings> = settingsMap
        .map { map ->
            val hasPin = !map[KEY_PIN_HASH].isNullOrEmpty() && !map[KEY_PIN_SALT].isNullOrEmpty()
            val fp = map[KEY_FINGERPRINT_ENABLED]?.toBooleanStrictOrNull() ?: false
            SecuritySettings(pinEnabled = hasPin, fingerprintEnabled = fp)
        }
        .distinctUntilChanged()

    override val darkModeOverride: Flow<Boolean?> = settingsMap
        .map { map -> map[KEY_DARK_MODE_OVERRIDE]?.toBooleanStrictOrNull() }
        .distinctUntilChanged()

    override val currency: Flow<AppCurrency> = settingsMap
        .map { map -> AppCurrency.fromCode(map[KEY_CURRENCY_CODE]) }
        .distinctUntilChanged()

    override val localCurrency: Flow<AppCurrency> = settingsMap
        .map { map ->
            val savedCode = map[KEY_LOCAL_CURRENCY_CODE]
            if (savedCode.isNullOrBlank()) detectLocalCurrency() else AppCurrency.fromCode(savedCode)
        }
        .distinctUntilChanged()

    override val fxRates: Flow<FxRatesSnapshot> = settingsMap
        .map { map -> map[KEY_FX_RATES_JSON] to map[KEY_FX_RATES_UPDATED_AT] }
        .distinctUntilChanged()
        .map { (json, rawUpdatedAt) ->
            val updatedAt = rawUpdatedAt?.toLongOrNull() ?: 0L
            val parsed = if (json.isNullOrBlank()) emptyMap() else decodeRatesJson(json)
            if (parsed.isEmpty()) {
                FxRatesSnapshot(
                    ratesPerUsd = CurrencyConverter.BUNDLED_RATES_PER_USD,
                    updatedAtMillis = 0L,
                    isLive = false
                )
            } else {
                FxRatesSnapshot(
                    ratesPerUsd = CurrencyConverter.BUNDLED_RATES_PER_USD + parsed,
                    updatedAtMillis = updatedAt,
                    isLive = updatedAt > 0L
                )
            }
        }

    override val autoCaptureEnabled: Flow<Boolean> = settingsMap
        .map { map -> map[KEY_AUTO_CAPTURE_ENABLED]?.toBooleanStrictOrNull() ?: false }
        .distinctUntilChanged()

    override val autoUpdateCheckEnabled: Flow<Boolean> = settingsMap
        .map { map -> map[KEY_AUTO_UPDATE_CHECK_ENABLED]?.toBooleanStrictOrNull() ?: false }
        .distinctUntilChanged()

    override val lastUpdateCheckAtMillis: Flow<Long> = settingsMap
        .map { map -> map[KEY_LAST_UPDATE_CHECK_AT]?.toLongOrNull() ?: 0L }
        .distinctUntilChanged()

    override val monthlyCapPaise: Flow<Long> = settingsMap
        .map { map -> (map[KEY_MONTHLY_CAP_PAISE]?.toLongOrNull() ?: 0L).coerceAtLeast(0L) }
        .distinctUntilChanged()

    override suspend fun setReminderEnabled(enabled: Boolean) {
        settingsDao.upsert(AppSettingEntity(KEY_REMINDER_ENABLED, enabled.toString()))
    }

    override suspend fun setReminderTime(hour: Int, minute: Int) {
        require(hour in 0..23) { "Hour must be in 0..23" }
        require(minute in 0..59) { "Minute must be in 0..59" }
        settingsDao.upsert(AppSettingEntity(KEY_REMINDER_HOUR, hour.toString()))
        settingsDao.upsert(AppSettingEntity(KEY_REMINDER_MINUTE, minute.toString()))
    }

    override suspend fun setNotificationPermissionAsked(asked: Boolean) {
        settingsDao.upsert(AppSettingEntity(KEY_NOTIFICATION_PERMISSION_ASKED, asked.toString()))
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        settingsDao.upsert(AppSettingEntity(KEY_ONBOARDING_COMPLETED, completed.toString()))
    }

    override suspend fun getLastReminderPostedDate(): String? {
        return settingsDao.getValue(KEY_LAST_REMINDER_POSTED_DATE)
    }

    override suspend fun setLastReminderPostedDate(date: String) {
        settingsDao.upsert(AppSettingEntity(KEY_LAST_REMINDER_POSTED_DATE, date))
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

    override suspend fun setLocalCurrency(currency: AppCurrency) {
        settingsDao.upsert(AppSettingEntity(KEY_LOCAL_CURRENCY_CODE, currency.code))
        onDisplaySettingChanged()
    }

    override suspend fun saveFxRates(ratesPerUsd: Map<String, Double>, updatedAtMillis: Long) {
        val jsonObj = JSONObject()
        for ((code, rate) in ratesPerUsd) {
            if (rate.isFinite() && rate > 0.0) {
                jsonObj.put(code.uppercase(Locale.US), rate)
            }
        }
        settingsDao.upsert(AppSettingEntity(KEY_FX_RATES_JSON, jsonObj.toString()))
        settingsDao.upsert(AppSettingEntity(KEY_FX_RATES_UPDATED_AT, updatedAtMillis.toString()))
    }

    override suspend fun setAutoCaptureEnabled(enabled: Boolean) {
        settingsDao.upsert(AppSettingEntity(KEY_AUTO_CAPTURE_ENABLED, enabled.toString()))
    }

    override suspend fun setAutoUpdateCheckEnabled(enabled: Boolean) {
        settingsDao.upsert(AppSettingEntity(KEY_AUTO_UPDATE_CHECK_ENABLED, enabled.toString()))
    }

    override suspend fun setLastUpdateCheckAtMillis(timestampMillis: Long) {
        settingsDao.upsert(AppSettingEntity(KEY_LAST_UPDATE_CHECK_AT, timestampMillis.toString()))
    }

    override suspend fun setMonthlyCapPaise(capPaise: Long) {
        settingsDao.upsert(AppSettingEntity(KEY_MONTHLY_CAP_PAISE, capPaise.coerceAtLeast(0L).toString()))
        onDisplaySettingChanged()
    }

    private fun decodeRatesJson(raw: String): Map<String, Double> {
        return runCatching {
            val obj = JSONObject(raw)
            val result = LinkedHashMap<String, Double>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val rawKey = keys.next()
                val rate = obj.optDouble(rawKey, Double.NaN)
                if (rate.isFinite() && rate > 0.0) {
                    result[rawKey.uppercase(Locale.US)] = rate
                }
            }
            result
        }.getOrDefault(emptyMap())
    }

    private companion object {
        const val KEY_REMINDER_ENABLED = "daily_reminder_enabled"
        const val KEY_REMINDER_HOUR = "daily_reminder_hour"
        const val KEY_REMINDER_MINUTE = "daily_reminder_minute"
        const val KEY_NOTIFICATION_PERMISSION_ASKED = "notification_permission_asked"
        const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        const val KEY_LAST_REMINDER_POSTED_DATE = "last_reminder_posted_date"
        const val KEY_PIN_HASH = "pin_hash"
        const val KEY_PIN_SALT = "pin_salt"
        const val KEY_FINGERPRINT_ENABLED = "fingerprint_enabled"
        const val KEY_DARK_MODE_OVERRIDE = "dark_mode_override"
        const val KEY_CURRENCY_CODE = "currency_code"
        const val KEY_LOCAL_CURRENCY_CODE = "local_currency_code"
        const val KEY_FX_RATES_JSON = "fx_rates_json"
        const val KEY_FX_RATES_UPDATED_AT = "fx_rates_updated_at"
        const val KEY_AUTO_CAPTURE_ENABLED = "auto_capture_enabled"
        const val KEY_AUTO_UPDATE_CHECK_ENABLED = "auto_update_check_enabled"
        const val KEY_LAST_UPDATE_CHECK_AT = "last_update_check_at"
        const val KEY_MONTHLY_CAP_PAISE = "monthly_cap_paise"
    }
}
