package com.rev.onenumber

import android.app.Application
import com.rev.onenumber.data.AppUpdateService
import com.rev.onenumber.data.CapturedDraftRepository
import com.rev.onenumber.data.ExchangeRateService
import com.rev.onenumber.data.SettingsRepository
import com.rev.onenumber.data.SpendDatabase
import com.rev.onenumber.data.SpendRepository
import com.rev.onenumber.reminder.ReminderWorker
import com.rev.onenumber.widget.SpendWidgetUpdater

class OneNumberApp : Application() {
    val database: SpendDatabase by lazy { SpendDatabase.getInstance(this) }
    val spendRepository: SpendRepository by lazy {
        SpendRepository(
            spendDao = database.spendDao(),
            onDataChanged = { SpendWidgetUpdater.refreshAllAsync(this) }
        )
    }
    val capturedDraftRepository: CapturedDraftRepository by lazy {
        CapturedDraftRepository(database.capturedDraftDao())
    }
    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(
            settingsDao = database.settingsDao(),
            onDisplaySettingChanged = { SpendWidgetUpdater.refreshAllAsync(this) }
        )
    }
    var exchangeRateService: ExchangeRateService = ExchangeRateService()
    var appUpdateService: AppUpdateService = AppUpdateService()

    override fun onCreate() {
        super.onCreate()
        ReminderWorker.ensureChannel(this)
    }
}
