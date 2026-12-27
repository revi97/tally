package com.rev.onenumber.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.rev.onenumber.MainActivity
import com.rev.onenumber.R
import com.rev.onenumber.data.SettingsRepository
import com.rev.onenumber.data.SpendDatabase
import kotlinx.coroutines.flow.first
import java.time.LocalDate

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        postIfEnabledAndDue(applicationContext)
        return Result.success()
    }

    companion object {
        const val CHANNEL_ID = "daily_reminder"
        private const val NOTIFICATION_ID = 9001

        fun ensureChannel(context: Context) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Daily spend check-in",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Quiet daily nudge to log your spends"
            }
            manager.createNotificationChannel(channel)
        }

        fun hasPostNotificationPermission(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        }

        fun isAppNotificationsAllowed(context: Context): Boolean {
            return hasPostNotificationPermission(context) &&
                NotificationManagerCompat.from(context).areNotificationsEnabled()
        }

        fun isChannelBlocked(context: Context): Boolean {
            if (!isAppNotificationsAllowed(context)) return false
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = manager.getNotificationChannel(CHANNEL_ID)
            return channel != null && channel.importance == NotificationManager.IMPORTANCE_NONE
        }

        fun areNotificationsEnabled(context: Context): Boolean {
            if (!isAppNotificationsAllowed(context)) return false
            return !isChannelBlocked(context)
        }

        suspend fun postIfEnabledAndDue(
            context: Context,
            today: LocalDate = LocalDate.now()
        ): Boolean {
            val settingsDao = SpendDatabase.getInstance(context).settingsDao()
            val settings = SettingsRepository(settingsDao)
            if (!settings.reminderEnabled.first()) return false

            val todayKey = today.toString()
            if (settings.getLastReminderPostedDate() == todayKey) return false

            val posted = postReminderNotification(context)
            if (posted) {
                settings.setLastReminderPostedDate(todayKey)
            }
            return posted
        }

        fun postReminderNotification(context: Context): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return false
            }
            if (!areNotificationsEnabled(context)) return false

            ensureChannel(context)

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                1001,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("Tally")
                .setContentText("Take a second to log today’s spends")
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()

            return try {
                NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
                true
            } catch (_: SecurityException) {
                false
            }
        }
    }
}
