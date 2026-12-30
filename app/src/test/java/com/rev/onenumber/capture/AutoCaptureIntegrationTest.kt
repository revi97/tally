package com.rev.onenumber.capture

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.rev.onenumber.data.AppCurrency
import com.rev.onenumber.data.CapturedDraftEntity
import com.rev.onenumber.data.CapturedDraftRepository
import com.rev.onenumber.data.EntryType
import com.rev.onenumber.data.PaymentType
import com.rev.onenumber.data.ReminderTime
import com.rev.onenumber.data.SecuritySettings
import com.rev.onenumber.data.SettingsRepository
import com.rev.onenumber.data.SpendDatabase
import com.rev.onenumber.data.SpendRepository
import com.rev.onenumber.ui.home.HomeScreen
import com.rev.onenumber.ui.settings.SettingsScreen
import com.rev.onenumber.ui.theme.OneNumberTheme
import com.rev.onenumber.util.FxRatesSnapshot
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AutoCaptureIntegrationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var context: Context
    private lateinit var db: SpendDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, SpendDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun listenerServiceStagesDeduplicatesAndConfirmsDraftIntoRoom() = runBlocking {
        val zone = ZoneId.of("Asia/Kolkata")
        val day = LocalDate.of(2026, 12, 30)
        val baseMillis = ZonedDateTime.of(2026, 12, 30, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
        val settings = SettingsRepository(db.settingsDao())
        val spendRepo = SpendRepository(db.spendDao(), zoneIdProvider = { zone })
        val draftRepo = CapturedDraftRepository(db.capturedDraftDao())

        // Strictly opt-in: ignored while disabled
        val ignoredId = PaymentNotificationListenerService.processNotification(
            ownPackageName = context.packageName,
            sourcePackage = "com.google.android.apps.nbu.paisa.user",
            title = "GPay",
            text = "Paid ₹250 to Cafe",
            settings = settings,
            draftRepository = draftRepo
        )
        assertEquals(-1L, ignoredId)
        assertTrue(draftRepo.getPendingDraftsOnce().isEmpty())

        // Enable auto-capture -> stages draft cleanly
        settings.setAutoCaptureEnabled(true)
        val firstId = PaymentNotificationListenerService.processNotification(
            ownPackageName = context.packageName,
            sourcePackage = "com.google.android.apps.nbu.paisa.user",
            title = "GPay",
            text = "Paid ₹250 to Cafe",
            postTimeMillis = baseMillis,
            settings = settings,
            draftRepository = draftRepo
        )
        assertTrue(firstId > 0L)

        // Duplicate update within same minute is ignored
        val dupId = PaymentNotificationListenerService.processNotification(
            ownPackageName = context.packageName,
            sourcePackage = "com.google.android.apps.nbu.paisa.user",
            title = "GPay",
            text = "Paid ₹250 to Cafe",
            postTimeMillis = baseMillis + 10_000L,
            settings = settings,
            draftRepository = draftRepo
        )
        assertEquals(-1L, dupId)

        // Ongoing notifications are ignored
        val ongoingId = PaymentNotificationListenerService.processNotification(
            ownPackageName = context.packageName,
            sourcePackage = "com.phonepe.app",
            title = "PhonePe",
            text = "Paid ₹100 to Auto",
            flags = Notification.FLAG_ONGOING_EVENT,
            postTimeMillis = baseMillis + 20_000L,
            settings = settings,
            draftRepository = draftRepo
        )
        assertEquals(-1L, ongoingId)

        val drafts = draftRepo.getPendingDraftsOnce()
        assertEquals(1, drafts.size)
        assertEquals(25_000L, drafts[0].amountPaise)
        assertEquals("GPay", drafts[0].sourceLabel)
        assertEquals("Cafe", drafts[0].merchantNote)

        // Confirm draft -> inserts into spends and deletes draft
        val savedSpendId = draftRepo.confirmDraft(
            draft = drafts[0],
            spendRepository = spendRepo,
            localCurrency = AppCurrency.INR,
            fxRates = FxRatesSnapshot()
        )
        assertTrue(savedSpendId > 0L)
        assertTrue(draftRepo.getPendingDraftsOnce().isEmpty())
        assertEquals(25_000L, spendRepo.getTotalsOnce(today = day).monthPaise)
        assertEquals("Cafe", spendRepo.getAllSpendsOnce().single().note)
    }

    @Test
    fun settingsAutoCaptureOpensListenerSettingsAndResumesEnabled() {
        var autoCapture by mutableStateOf(false)

        composeRule.setContent {
            OneNumberTheme {
                SettingsScreen(
                    reminderEnabled = false,
                    reminderTime = ReminderTime(21, 0),
                    notificationPermissionAsked = true,
                    currency = AppCurrency.INR,
                    localCurrency = AppCurrency.INR,
                    securitySettings = SecuritySettings(),
                    autoCaptureEnabled = autoCapture,
                    onBack = {},
                    onSetReminderEnabled = {},
                    onSetAutoCaptureEnabled = { autoCapture = it },
                    onSetCurrency = {},
                    onSetPin = {},
                    onClearPin = {},
                    onVerifyPin = { false },
                    onSetFingerprintEnabled = {},
                    onSuppressNextLock = {},
                    onLoadSpendsForExport = { emptyList() }
                )
            }
        }

        // Verify Auto-capture toggle starts OFF
        composeRule.onNodeWithText("Read payment alerts").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Off · Allow").assertIsDisplayed()

        // Tap toggle without listener access -> explanation dialog
        composeRule.onNodeWithText("Read payment alerts").performClick()
        composeRule.onNodeWithText("Allow notification access").assertIsDisplayed()
        composeRule.onNodeWithText("Open settings").performClick()

        val launched = Shadows.shadowOf(composeRule.activity).nextStartedActivity
        assertEquals(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS, launched.action)

        // Simulate user granting listener access in Android Settings and returning
        val component = ComponentName(context, PaymentNotificationListenerService::class.java)
        Settings.Secure.putString(
            context.contentResolver,
            "enabled_notification_listeners",
            component.flattenToString()
        )
        composeRule.runOnUiThread {
            val lc = composeRule.activity.lifecycle as androidx.lifecycle.LifecycleRegistry
            lc.handleLifecycleEvent(androidx.lifecycle.Lifecycle.Event.ON_PAUSE)
            lc.handleLifecycleEvent(androidx.lifecycle.Lifecycle.Event.ON_RESUME)
        }

        composeRule.waitUntil(timeoutMillis = 3_000) { autoCapture }
        assertTrue(autoCapture)
        composeRule.onNodeWithText("Access on").assertIsDisplayed()
        composeRule.onAllNodes(isToggleable())[1].assertIsOn()
    }

    @Test
    fun homeScreenDisplaysPendingDraftAndInvokesConfirmEditDismiss() {
        val draft = CapturedDraftEntity(
            id = 7L,
            amountPaise = 42_500L,
            currencyCode = "INR",
            entryType = EntryType.SPEND,
            paymentType = PaymentType.UPI,
            merchantNote = "Blue Tokai",
            sourceLabel = "GPay",
            fingerprint = "fp7",
            timestampMillis = 1_767_000_000_000L
        )
        var confirmed: CapturedDraftEntity? = null
        var edited: CapturedDraftEntity? = null
        var dismissedId: Long? = null

        composeRule.setContent {
            OneNumberTheme {
                HomeScreen(
                    totals = com.rev.onenumber.data.SpendTotals(),
                    localCurrency = AppCurrency.INR,
                    isDarkTheme = false,
                    snackbarHostState = SnackbarHostState(),
                    pendingDrafts = listOf(draft),
                    onConfirmDraft = { confirmed = it },
                    onEditDraft = { edited = it },
                    onDismissDraft = { dismissedId = it },
                    onToggleDarkMode = {},
                    onAddSpendClick = {},
                    onAddMoneyClick = {},
                    onHistoryClick = {},
                    onSettingsClick = {}
                )
            }
        }

        composeRule.onNodeWithText("Spent ₹ 425").assertIsDisplayed()
        composeRule.onNodeWithText("Blue Tokai · UPI · GPay").assertIsDisplayed()
        composeRule.onNodeWithText("Confirm").performClick()
        composeRule.onNodeWithText("Edit").performClick()
        composeRule.onNodeWithContentDescription("Dismiss captured alert").performClick()
        assertEquals(draft, confirmed)
        assertEquals(draft, edited)
        assertEquals(7L, dismissedId)
    }
}
