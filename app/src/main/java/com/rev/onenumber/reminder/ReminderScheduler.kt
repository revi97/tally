package com.rev.onenumber.reminder

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.rev.onenumber.data.ReminderTime
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    private const val WORK_NAME = "one_number_daily_9pm_reminder"

    fun calculateInitialDelayToNext(
        now: ZonedDateTime,
        hour: Int = ReminderTime.DEFAULT_HOUR,
        minute: Int = ReminderTime.DEFAULT_MINUTE
    ): Duration {
        val targetToday = now.toLocalDate().atTime(hour, minute).atZone(now.zone)
        val nextRun = if (now.isBefore(targetToday)) targetToday else targetToday.plusDays(1)
        return Duration.between(now, nextRun)
    }

    fun calculateInitialDelayToNext9Pm(now: ZonedDateTime): Duration {
        return calculateInitialDelayToNext(
            now = now,
            hour = ReminderTime.DEFAULT_HOUR,
            minute = ReminderTime.DEFAULT_MINUTE
        )
    }

    fun scheduleDaily(
        context: Context,
        hour: Int = ReminderTime.DEFAULT_HOUR,
        minute: Int = ReminderTime.DEFAULT_MINUTE
    ) {
        val appContext = context.applicationContext
        ReminderWorker.ensureChannel(appContext)
        val initialDelay = calculateInitialDelayToNext(ZonedDateTime.now(), hour = hour, minute = minute)
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelay.toMillis(), TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
            request
        )
    }

    fun scheduleDaily9Pm(context: Context) {
        scheduleDaily(context, ReminderTime.DEFAULT_HOUR, ReminderTime.DEFAULT_MINUTE)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
    }
}
