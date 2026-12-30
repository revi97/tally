package com.rev.onenumber.capture

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.annotation.VisibleForTesting
import com.rev.onenumber.OneNumberApp
import com.rev.onenumber.data.AppSettings
import com.rev.onenumber.data.CapturedDraftRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Opt-in NotificationListenerService that parses UPI, bank SMS, and card alerts locally
 * into pending drafts without touching the network or modifying ledger totals automatically.
 */
class PaymentNotificationListenerService : NotificationListenerService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn?.notification ?: return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val flags = notification.flags
        val category = notification.category
        val postTime = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()

        val app = applicationContext as? OneNumberApp ?: return
        serviceScope.launch {
            processNotification(
                ownPackageName = packageName,
                sourcePackage = pkg,
                title = title,
                text = text,
                bigText = bigText,
                flags = flags,
                category = category,
                postTimeMillis = postTime,
                settings = app.settingsRepository,
                draftRepository = app.capturedDraftRepository
            )
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private val IGNORED_CATEGORIES = setOf(
            Notification.CATEGORY_CALL,
            Notification.CATEGORY_PROGRESS,
            Notification.CATEGORY_TRANSPORT,
            Notification.CATEGORY_ALARM
        )

        @VisibleForTesting
        internal suspend fun processNotification(
            ownPackageName: String,
            sourcePackage: String,
            title: String,
            text: String,
            bigText: String = "",
            flags: Int = 0,
            category: String? = null,
            postTimeMillis: Long = System.currentTimeMillis(),
            settings: AppSettings,
            draftRepository: CapturedDraftRepository
        ): Long {
            if (sourcePackage == ownPackageName) return -1L
            if ((flags and Notification.FLAG_ONGOING_EVENT) != 0) return -1L
            if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) return -1L
            if (category != null && category in IGNORED_CATEGORIES) return -1L
            if (!settings.autoCaptureEnabled.first()) return -1L

            val defaultCurrency = settings.localCurrency.first()
            val parsed = PaymentNotificationParser.parse(
                packageName = sourcePackage,
                title = title,
                text = text,
                bigText = bigText,
                defaultCurrency = defaultCurrency
            ) ?: return -1L

            val sourceLabel = PaymentNotificationParser.sourceLabelForPackage(sourcePackage)
            val fingerprint = PaymentNotificationParser.computeFingerprint(
                packageName = sourcePackage,
                parsed = parsed,
                timestampMillis = postTimeMillis
            )
            return draftRepository.saveParsedDraft(
                parsed = parsed,
                sourceLabel = sourceLabel,
                fingerprint = fingerprint,
                timestampMillis = postTimeMillis
            )
        }
    }
}
