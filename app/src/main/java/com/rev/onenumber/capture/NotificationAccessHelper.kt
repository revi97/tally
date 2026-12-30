package com.rev.onenumber.capture

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat

/**
 * Helper for checking and opening Android Notification Listener access for opt-in auto-capture.
 */
object NotificationAccessHelper {
    fun hasNotificationAccess(context: Context): Boolean {
        val enabledPackages = NotificationManagerCompat.getEnabledListenerPackages(context)
        if (context.packageName in enabledPackages) return true
        val raw = runCatching {
            Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        }.getOrNull().orEmpty()
        return raw.split(':').any { entry ->
            entry.startsWith("${context.packageName}/")
        }
    }

    fun buildNotificationAccessIntent(): Intent {
        return Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    }
}
