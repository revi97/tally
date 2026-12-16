package com.rev.onenumber.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rev.onenumber.data.SettingsRepository
import com.rev.onenumber.data.SpendDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = SettingsRepository(SpendDatabase.getInstance(appContext).settingsDao())
                if (settings.reminderEnabled.first()) {
                    ReminderWorker.postIfEnabledAndDue(appContext)
                    val time = settings.reminderTime.first()
                    ReminderScheduler.scheduleDaily(appContext, time.hour, time.minute)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
