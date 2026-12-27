package com.rev.onenumber.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.rev.onenumber.data.ReminderTime
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    private const val WORK_NAME = "one_number_daily_9pm_reminder"
    private const val ALARM_REQUEST_CODE = 9101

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
        val now = ZonedDateTime.now()
        val initialDelay = calculateInitialDelayToNext(now, hour = hour, minute = minute)
        val triggerAtMillis = now.plus(initialDelay).toInstant().toEpochMilli()

        scheduleAlarm(appContext, triggerAtMillis)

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
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        alarmManager?.cancel(alarmPendingIntent(appContext))
        WorkManager.getInstance(appContext).cancelUniqueWork(WORK_NAME)
    }

    private fun scheduleAlarm(context: Context, triggerAtMillis: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = alarmPendingIntent(context)
        alarmManager.cancel(pendingIntent)
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    private fun alarmPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ReminderAlarmReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
