package com.rev.onenumber.data

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.rev.onenumber.reminder.ReminderWorker
import com.rev.onenumber.util.CsvShareHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomAndSettingsIntegrationTest {

    @Test
    fun sqliteDataSurvivesDatabaseCloseAndReopen() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "restart_persist_${System.nanoTime()}.db"

        val db1 = Room.databaseBuilder(context, SpendDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        try {
            val repo1 = SpendRepository(db1.spendDao())
            val settings1 = SettingsRepository(db1.settingsDao())
            repo1.addMoney(500_000L, PaymentType.UPI)
            repo1.addSpend(12_050L, SpendCategory.FOOD, PaymentType.DEBIT_CARD)
            repo1.addSpend(25_000L, SpendCategory.OTHER, PaymentType.CREDIT_CARD, note = "Medicine")
            settings1.setDarkModeOverride(true)
            settings1.setCurrency(AppCurrency.GBP)
            settings1.setLocalCurrency(AppCurrency.INR)
            settings1.setReminderEnabled(true)
            settings1.setReminderTime(8, 30)
            settings1.setOnboardingCompleted(true)
            settings1.saveFxRates(mapOf("USD" to 1.0, "GBP" to 0.78, "INR" to 85.5), 1_700_000_000_000L)
            settings1.setPin("9876")
        } finally {
            db1.close()
        }

        val db2 = Room.databaseBuilder(context, SpendDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        try {
            val repo2 = SpendRepository(db2.spendDao())
            val settings2 = SettingsRepository(db2.settingsDao())
            val totals = repo2.getTotalsOnce()
            assertEquals(37_050L, totals.monthPaise)
            assertEquals(500_000L, totals.addedTotalPaise)
            assertEquals(462_950L, totals.balancePaise)
            val savedRows = repo2.getAllSpendsOnce()
            assertEquals("Medicine", savedRows.first { it.category == SpendCategory.OTHER }.note)
            assertEquals(PaymentType.CREDIT_CARD, savedRows.first { it.category == SpendCategory.OTHER }.paymentType)
            assertEquals(PaymentType.DEBIT_CARD, SpendConverters().toPaymentType("CARD"))
            assertEquals(true, settings2.darkModeOverride.first())
            assertEquals(AppCurrency.GBP, settings2.currency.first())
            assertEquals(AppCurrency.INR, settings2.localCurrency.first())
            assertTrue(settings2.reminderEnabled.first())
            assertEquals(ReminderTime(8, 30), settings2.reminderTime.first())
            assertTrue(settings2.onboardingCompleted.first())
            val rates = settings2.fxRates.first()
            assertTrue(rates.isLive)
            assertEquals(85.5, rates.ratesPerUsd["INR"]!!, 0.0001)
            assertTrue(settings2.verifyPin("9876"))
            assertFalse(settings2.verifyPin("0000"))
        } finally {
            db2.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun roomSpendsAndSettingsPersistInSqlite() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SpendDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = SpendRepository(db.spendDao())
            repo.addMoney(100_000L, PaymentType.UPI)
            val spendId = repo.addSpend(12_000L, SpendCategory.FOOD, PaymentType.UPI)

            val totals = repo.getTotalsOnce()
            assertEquals(12_000L, totals.monthPaise)
            assertEquals(12_000L, totals.todayPaise)
            assertEquals(100_000L, totals.addedTotalPaise)
            assertEquals(88_000L, totals.balancePaise)

            val settings = SettingsRepository(db.settingsDao())
            settings.setDarkModeOverride(true)
            assertEquals(true, settings.darkModeOverride.first())

            settings.setReminderEnabled(true)
            assertTrue(settings.reminderEnabled.first())

            settings.setCurrency(AppCurrency.EUR)
            assertEquals(AppCurrency.EUR, settings.currency.first())

            settings.setPin("4321")
            assertTrue(settings.securitySettings.first().pinEnabled)
            assertTrue(settings.verifyPin("4321"))
            assertFalse(settings.verifyPin("1111"))
            settings.clearPin()
            assertFalse(settings.securitySettings.first().pinEnabled)

            repo.deleteSpend(spendId)
            assertEquals(100_000L, repo.getTotalsOnce().balancePaise)
        } finally {
            db.close()
        }
    }

    @Test
    fun migrationFromV1ToV3PreservesExistingSpendsAndCreatesSettingsTable() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_${System.nanoTime()}.db"
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `spends` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `amountPaise` INTEGER NOT NULL, `category` TEXT NOT NULL, `paymentType` TEXT NOT NULL, `timestampMillis` INTEGER NOT NULL)"
                    )
                    db.execSQL(
                        "INSERT INTO spends (id, amountPaise, category, paymentType, timestampMillis) VALUES (1, 15000, 'FOOD', 'UPI', 1700000000000)"
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        helper.writableDatabase.close()

        val migrated = Room.databaseBuilder(context, SpendDatabase::class.java, dbName)
            .addMigrations(
                SpendDatabase.MIGRATION_1_2,
                SpendDatabase.MIGRATION_2_3,
                SpendDatabase.MIGRATION_3_4,
                SpendDatabase.MIGRATION_4_5,
                SpendDatabase.MIGRATION_5_6
            )
            .allowMainThreadQueries()
            .build()
        try {
            runBlocking {
                val rows = migrated.spendDao().getAllNewestFirst()
                assertEquals(1, rows.size)
                assertEquals(15_000L, rows[0].amountPaise)
                assertEquals(EntryType.SPEND, rows[0].entryType)

                val settings = SettingsRepository(migrated.settingsDao())
                settings.setDarkModeOverride(false)
                assertEquals(false, settings.darkModeOverride.first())
            }
        } finally {
            migrated.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun csvShareHelperWritesAndBuildsShareIntent() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val entries = listOf(
            SpendEntity(
                id = 1L,
                amountPaise = 12_000L,
                category = SpendCategory.FOOD,
                paymentType = PaymentType.UPI,
                timestampMillis = System.currentTimeMillis(),
                entryType = EntryType.SPEND,
                note = "Lunch",
                localCurrencyCode = "JPY",
                entryAmountPaise = 12_000L,
                entryCurrencyCode = "JPY",
                exchangeRateText = "1"
            )
        )
        val targetFile = File(context.cacheDir, "test_export.csv")
        val wrote = CsvShareHelper.writeCsvToUri(context, Uri.fromFile(targetFile), entries, AppCurrency.JPY)
        assertTrue(wrote)
        assertTrue(targetFile.readText().contains("1,spend,"))
        assertTrue(targetFile.readText().contains(",JPY,120.00,JPY,120.00,1,Lunch,UPI"))

        val shareChooser = CsvShareHelper.buildShareIntent(context, entries, AppCurrency.JPY)
        assertEquals(Intent.ACTION_CHOOSER, shareChooser.action)
    }

    @Test
    fun reminderNotificationPostsWhenPermissionGranted() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        val posted = ReminderWorker.postReminderNotification(app)
        assertTrue(posted)

        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertNotNull(nm.getNotificationChannel("daily_reminder"))
        assertEquals(1, Shadows.shadowOf(nm).size())
    }

    @Test
    fun reminderWorkerPostsAtMostOncePerDayWhenEnabled() = runBlocking {
        SpendDatabase.resetInstanceForTests()
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val settings = SettingsRepository(SpendDatabase.getInstance(app).settingsDao())
        settings.setReminderEnabled(true)

        val day1 = java.time.LocalDate.of(2026, 12, 16)
        val day2 = java.time.LocalDate.of(2026, 12, 17)
        assertTrue(ReminderWorker.postIfEnabledAndDue(app, today = day1))
        assertFalse(ReminderWorker.postIfEnabledAndDue(app, today = day1))
        assertTrue(ReminderWorker.postIfEnabledAndDue(app, today = day2))
        SpendDatabase.resetInstanceForTests()
    }
}
