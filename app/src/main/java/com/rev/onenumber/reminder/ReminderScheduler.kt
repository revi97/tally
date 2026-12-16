package com.rev.onenumber.reminder

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    private const val WORK_NAME = "one_number_daily_9pm_reminder"

    fun calculateInitialDelayToNext9Pm(now: ZonedDateTime): Duration {
        val today9Pm = now.toLocalDate().atTime(21, 0).atZone(now.zone)
        val nextRun = if (now.isBefore(today9Pm)) today9Pm else today9Pm.plusDays(1)
        return Duration.between(now, nextRun)
    }

    fun scheduleDaily9Pm(context: Context) {
        val appContext = context.applicationContext
        ReminderWorker.ensureChannel(appContext)
        val initialDelay = calculateInitialDelayToNext9Pm(ZonedDateTime.now())
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelay.toMillis(), TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
            request
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
    }
}
