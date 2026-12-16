package com.rev.onenumber

import android.app.Application
import com.rev.onenumber.data.SettingsRepository
import com.rev.onenumber.data.SpendDatabase
import com.rev.onenumber.data.SpendRepository

class OneNumberApp : Application() {
    val database: SpendDatabase by lazy { SpendDatabase.getInstance(this) }
    val spendRepository: SpendRepository by lazy {
        SpendRepository(database.spendDao())
    }
    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(this)
    }
}
