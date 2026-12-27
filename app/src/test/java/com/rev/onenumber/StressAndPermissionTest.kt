package com.rev.onenumber

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.rev.onenumber.data.AppCurrency
import com.rev.onenumber.data.EntryType
import com.rev.onenumber.data.ExchangeRateService
import com.rev.onenumber.data.PaymentType
import com.rev.onenumber.data.ReminderTime
import com.rev.onenumber.data.SecuritySettings
import com.rev.onenumber.data.SettingsRepository
import com.rev.onenumber.data.SpendCategory
import com.rev.onenumber.data.SpendDatabase
import com.rev.onenumber.data.SpendEntity
import com.rev.onenumber.data.SpendRepository
import com.rev.onenumber.reminder.ReminderWorker
import com.rev.onenumber.ui.settings.SettingsScreen
import com.rev.onenumber.ui.theme.OneNumberTheme
import com.rev.onenumber.util.CsvExporter
import com.rev.onenumber.util.CurrencyConverter
import com.rev.onenumber.util.FxRatesSnapshot
import com.rev.onenumber.util.HistoryDateFilter
import com.rev.onenumber.util.HistoryFilterHelper
import com.rev.onenumber.util.HistoryFilterState
import com.rev.onenumber.util.HistoryGrouping
import com.rev.onenumber.util.HistorySortOrder
import com.rev.onenumber.util.SpendChartHelper
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StressAndPermissionTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var context: Context
    private lateinit var db: SpendDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        if (runCatching { WorkManager.getInstance(context) }.isFailure) {
            runCatching {
                WorkManager.initialize(context, Configuration.Builder().build())
            }
        }
        db = Room.inMemoryDatabaseBuilder(context, SpendDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun stressTenThousandEntriesFilterGroupChartAndCsvWithinBudget() = runBlocking {
        val zone = ZoneId.of("Asia/Kolkata")
        val today = LocalDate.of(2026, 12, 27)
        val baseMs = ZonedDateTime.of(2026, 12, 27, 18, 0, 0, 0, zone).toInstant().toEpochMilli()
        val repo = SpendRepository(db.spendDao(), zoneIdProvider = { zone })

        val startMs = System.currentTimeMillis()
        val entities = List(10_000) { i ->
            val payment = PaymentType.entries[i % PaymentType.entries.size]
            val type = if (i % 10 == 0) EntryType.ADD_MONEY else EntryType.SPEND
            SpendEntity(
                amountPaise = ((i % 500) + 1) * 100L,
                category = SpendCategory.OTHER,
                paymentType = payment,
                timestampMillis = baseMs - (i.toLong() * 60_000L), // spans ~7 days
                entryType = type,
                note = if (type == EntryType.SPEND) "Item $i" else "",
                localCurrencyCode = "INR",
                entryAmountPaise = ((i % 500) + 1) * 100L,
                entryCurrencyCode = "INR",
                exchangeRateText = "1"
            )
        }
        entities.forEach { db.spendDao().insert(it) }

        val loaded = repo.getAllSpendsOnce()
        assertEquals(10_000, loaded.size)

        val totals = repo.getTotalsOnce(today = today, localCurrency = AppCurrency.INR)
        assertTrue(totals.monthPaise > 0L)
        assertTrue(totals.addedTotalPaise > 0L)

        val filtered = HistoryFilterHelper.filterAndSort(
            spends = loaded,
            state = HistoryFilterState(
                query = "Item 99",
                dateFilter = HistoryDateFilter.LAST_7_DAYS,
                paymentFilter = PaymentType.CREDIT_CARD,
                sortOrder = HistorySortOrder.HIGHEST_AMOUNT
            ),
            today = today,
            zoneId = zone
        )
        assertTrue(filtered.isNotEmpty())
        assertTrue(filtered.all { it.paymentType == PaymentType.CREDIT_CARD })
        assertTrue(filtered.zipWithNext().all { (a, b) -> a.amountPaise >= b.amountPaise })

        val groups = HistoryGrouping.groupByDay(loaded, today, zone)
        assertTrue(groups.size in 7..9)

        val dailyBars = SpendChartHelper.buildDailyBars(loaded, today, daysCount = 14, zoneId = zone, localCurrencyCode = "INR")
        val monthlyBars = SpendChartHelper.buildMonthlyBars(loaded, today, monthsCount = 6, zoneId = zone, localCurrencyCode = "INR")
        assertEquals(14, dailyBars.size)
        assertEquals(6, monthlyBars.size)

        val csv = CsvExporter.buildCsv(loaded, zoneId = zone, currency = AppCurrency.INR)
        assertTrue(csv.lines().size >= 10_001)

        val elapsed = System.currentTimeMillis() - startMs
        // Sanity upper bound: even under Robolectric + JVM overhead, 10k end-to-end stays fast
        assertTrue("10k stress pipeline took too long: ${elapsed}ms", elapsed < 20_000L)
    }

    @Test
    fun stressConcurrentWritesAndCorruptFxCacheResilience() = runBlocking {
        val displayTriggerCount = AtomicInteger(0)
        val settingsRepo = SettingsRepository(
            settingsDao = db.settingsDao(),
            onDisplaySettingChanged = { displayTriggerCount.incrementAndGet() }
        )
        val spendRepo = SpendRepository(db.spendDao())

        // Concurrent coroutine writes to Room SQLite
        coroutineScope {
            val jobs = (1..50).map { idx ->
                async {
                    spendRepo.addSpend(
                        amountPaise = idx * 100L,
                        paymentType = PaymentType.entries[idx % PaymentType.entries.size],
                        note = "Concurrent $idx",
                        entryCurrency = AppCurrency.USD,
                        localCurrency = AppCurrency.INR,
                        fxRates = FxRatesSnapshot(mapOf("USD" to 1.0, "INR" to 85.0), 1L, true)
                    )
                }
            }
            jobs.awaitAll()
        }
        assertEquals(50, spendRepo.getAllSpendsOnce().size)

        // FX rate save should NOT trigger unnecessary widget display refreshes
        val beforeTriggers = displayTriggerCount.get()
        settingsRepo.saveFxRates(mapOf("USD" to 1.0, "INR" to 92.5), 1_700_000_000_000L)
        assertEquals(beforeTriggers, displayTriggerCount.get())

        // Corrupt JSON in app_settings safely falls back to bundled rates without crashing
        db.settingsDao().upsert(com.rev.onenumber.data.AppSettingEntity("fx_rates_json", "{not_valid_json"))
        val snapshot = settingsRepo.fxRates.first()
        assertTrue(snapshot.ratesPerUsd.isNotEmpty())
        assertFalse(snapshot.isLive)

        // Large & zero-decimal currency conversion precision guard
        val convertedJpy = CurrencyConverter.convertPaise(
            amountPaise = 10_000_00L, // $10,000 USD
            from = AppCurrency.USD,
            to = AppCurrency.JPY,
            snapshot = FxRatesSnapshot(mapOf("USD" to 1.0, "JPY" to 153.4), 1L, true)
        )
        assertEquals(1_534_000_00L, convertedJpy)

        // ExchangeRateService rejects negative/NaN rates gracefully
        val service = ExchangeRateService(
            httpGet = { """{"result":"success","rates":{"USD":1.0,"BAD":-5.0,"INR":90.2}}""" }
        )
        val fetched = service.fetchLatestUsdRates().getOrThrow()
        assertFalse(fetched.containsKey("BAD"))
        assertEquals(90.2, fetched["INR"]!!, 0.0001)
    }

    @Test
    fun disabledNotificationsFromOsSettingsRecoveryInAppSettings() {
        val shadowApp = Shadows.shadowOf(composeRule.activity.application)
        shadowApp.grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ReminderWorker.ensureChannel(context)
        val channel = nm.getNotificationChannel(ReminderWorker.CHANNEL_ID)!!
        channel.importance = NotificationManager.IMPORTANCE_NONE
        nm.createNotificationChannel(channel)

        var reminderEnabled = true // Was enabled before user disabled notification channel in OS Settings

        composeRule.setContent {
            OneNumberTheme {
                SettingsScreen(
                    reminderEnabled = reminderEnabled,
                    reminderTime = ReminderTime(21, 0),
                    notificationPermissionAsked = true,
                    currency = AppCurrency.USD,
                    localCurrency = AppCurrency.INR,
                    securitySettings = SecuritySettings(),
                    onBack = {},
                    onSetReminderEnabled = { reminderEnabled = it },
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

        // Switch must report OFF when OS notification channel is blocked, and text indicates blocked
        composeRule.onAllNodes(isToggleable()).onFirst().assertIsOff()
        composeRule.onNodeWithText("Notifications blocked · Tap to allow").assertIsDisplayed()

        // Tapping Daily check-in opens the Tally notification recovery dialog (NOT "One Number")
        composeRule.onNodeWithText("Daily check-in at 9:00 PM").performClick()
        composeRule.onNodeWithText("Allow notifications").assertIsDisplayed()
        composeRule.onNodeWithText(
            "The “Daily spend check-in” notification category is turned off for Tally. Turn it on in Notification Settings to receive daily check-in reminders."
        ).assertIsDisplayed()

        // Tapping "Open settings" fires Android Channel Notification Settings intent
        composeRule.onNodeWithText("Open settings").performClick()
        val launched = Shadows.shadowOf(composeRule.activity).nextStartedActivity
        assertEquals(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS, launched.action)
        assertEquals(ReminderWorker.CHANNEL_ID, launched.getStringExtra(Settings.EXTRA_CHANNEL_ID))

        // Simulate user enabling notifications in Android Settings and returning to app (ON_RESUME)
        channel.importance = NotificationManager.IMPORTANCE_DEFAULT
        nm.createNotificationChannel(channel)
        composeRule.runOnUiThread {
            val lc = composeRule.activity.lifecycle as androidx.lifecycle.LifecycleRegistry
            lc.handleLifecycleEvent(androidx.lifecycle.Lifecycle.Event.ON_PAUSE)
            lc.handleLifecycleEvent(androidx.lifecycle.Lifecycle.Event.ON_RESUME)
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodes(isToggleable()).onFirst().let {
                runCatching { it.assertIsOn(); true }.getOrDefault(false)
            }
        }
        assertTrue(reminderEnabled)
        val works = WorkManager.getInstance(context)
            .getWorkInfosForUniqueWork("one_number_daily_9pm_reminder")
            .get()
        assertTrue(works.any { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING })
    }

    @Test
    fun appLevelNotificationsDisabledRecoveryFromSettingsToggle() {
        val shadowApp = Shadows.shadowOf(composeRule.activity.application)
        shadowApp.grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = Shadows.shadowOf(nm)
        shadowNm.setNotificationsEnabled(false)

        var reminderEnabled = false

        composeRule.setContent {
            OneNumberTheme {
                SettingsScreen(
                    reminderEnabled = reminderEnabled,
                    reminderTime = ReminderTime(20, 30),
                    notificationPermissionAsked = true,
                    currency = AppCurrency.INR,
                    localCurrency = AppCurrency.INR,
                    securitySettings = SecuritySettings(),
                    onBack = {},
                    onSetReminderEnabled = { reminderEnabled = it },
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

        composeRule.onNodeWithText("Blocked · Tap to allow notifications").assertIsDisplayed()
        composeRule.onNodeWithText("Daily check-in at 8:30 PM").performClick()
        composeRule.onNodeWithText(
            "Notifications are currently turned off for Tally. Open Android Settings and enable Notifications to receive daily check-in reminders."
        ).assertIsDisplayed()
        composeRule.onNodeWithText("Open settings").performClick()

        val launched = Shadows.shadowOf(composeRule.activity).nextStartedActivity
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, launched.action)

        shadowNm.setNotificationsEnabled(true)
        composeRule.runOnUiThread {
            val lc = composeRule.activity.lifecycle as androidx.lifecycle.LifecycleRegistry
            lc.handleLifecycleEvent(androidx.lifecycle.Lifecycle.Event.ON_PAUSE)
            lc.handleLifecycleEvent(androidx.lifecycle.Lifecycle.Event.ON_RESUME)
        }

        composeRule.waitUntil(timeoutMillis = 3_000) { reminderEnabled }
        assertTrue(reminderEnabled)
    }
}
