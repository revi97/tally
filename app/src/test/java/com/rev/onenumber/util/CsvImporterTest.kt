package com.rev.onenumber.util

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.rev.onenumber.data.AppCurrency
import com.rev.onenumber.data.EntryType
import com.rev.onenumber.data.PaymentType
import com.rev.onenumber.data.SpendCategory
import com.rev.onenumber.data.SpendDatabase
import com.rev.onenumber.data.SpendEntity
import com.rev.onenumber.data.SpendRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CsvImporterTest {
    private val istZone = ZoneId.of("Asia/Kolkata")

    @Test
    fun roundTripsTallyExportedDualCurrencyAndQuotedCsv() {
        val ts = ZonedDateTime.of(2026, 12, 20, 14, 5, 9, 0, istZone).toInstant().toEpochMilli()
        val original = listOf(
            SpendEntity(
                id = 1L,
                amountPaise = 12_050L,
                category = SpendCategory.OTHER,
                paymentType = PaymentType.UPI,
                timestampMillis = ts,
                entryType = EntryType.SPEND,
                note = "Tea, \"special\" snacks",
                localCurrencyCode = "INR",
                entryAmountPaise = 12_050L,
                entryCurrencyCode = "INR",
                exchangeRateText = "1"
            ),
            SpendEntity(
                id = 2L,
                amountPaise = 100_000L,
                category = SpendCategory.OTHER,
                paymentType = PaymentType.UPI,
                timestampMillis = ts,
                entryType = EntryType.ADD_MONEY,
                note = "",
                localCurrencyCode = "INR",
                entryAmountPaise = 100_000L,
                entryCurrencyCode = "INR",
                exchangeRateText = "1"
            ),
            SpendEntity(
                id = 3L,
                amountPaise = 92_951L,
                category = SpendCategory.OTHER,
                paymentType = PaymentType.CREDIT_CARD,
                timestampMillis = ts,
                entryType = EntryType.SPEND,
                note = "Cloud",
                localCurrencyCode = "INR",
                entryAmountPaise = 1_000L,
                entryCurrencyCode = "USD",
                exchangeRateText = "92.95"
            ),
            SpendEntity(
                id = 4L,
                amountPaise = 5_000L,
                category = SpendCategory.OTHER,
                paymentType = PaymentType.DEBIT_CARD,
                timestampMillis = ts,
                entryType = EntryType.SPEND,
                note = "",
                localCurrencyCode = "INR",
                entryAmountPaise = 5_000L,
                entryCurrencyCode = "INR",
                exchangeRateText = "1"
            )
        )

        val csv = "\uFEFF" + CsvExporter.buildCsv(original, AppCurrency.INR, istZone).replace("\n", "\r\n")
        val parsed = CsvImporter.parseCsv(csv, AppCurrency.INR, istZone)

        assertEquals(0, parsed.skippedInvalidRows)
        assertEquals(4, parsed.entries.size)
        assertEquals("Tea, \"special\" snacks", parsed.entries[0].note)
        assertEquals(12_050L, parsed.entries[0].amountPaise)
        assertEquals(EntryType.ADD_MONEY, parsed.entries[1].entryType)
        assertEquals("", parsed.entries[1].note)
        assertEquals(92_951L, parsed.entries[2].amountPaise)
        assertEquals(1_000L, parsed.entries[2].entryAmountPaise)
        assertEquals("USD", parsed.entries[2].entryCurrencyCode)
        assertEquals("92.95", parsed.entries[2].exchangeRateText)
        assertEquals(PaymentType.CREDIT_CARD, parsed.entries[2].paymentType)
        assertEquals("", parsed.entries[3].note)
    }

    @Test
    fun parsesFlexibleExcelHeadersAndSkipsInvalidRows() {
        val raw = """
            note,payment,amount,currency,date,time
            "Latte, oat milk",Debit card,₹ 150.50,INR,27/12/2026,9:30 AM
            Bad date row,Cash,50,INR,not-a-date,10:00
            Zero row,UPI,0,INR,2026-12-27,10:00
            Metro,Cash,45,INR,2026-12-26,
        """.trimIndent()

        val result = CsvImporter.parseCsv(raw, AppCurrency.INR, istZone)
        assertEquals(2, result.skippedInvalidRows)
        assertEquals(2, result.entries.size)
        assertEquals("Latte, oat milk", result.entries[0].note)
        assertEquals(15_050L, result.entries[0].amountPaise)
        assertEquals(PaymentType.DEBIT_CARD, result.entries[0].paymentType)
        assertEquals("Metro", result.entries[1].note)
        assertEquals(4_500L, result.entries[1].amountPaise)
        assertEquals(PaymentType.CASH, result.entries[1].paymentType)
    }

    @Test
    fun importsBatchIntoRoomAndSkipsDuplicatesOnReimport() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SpendDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = SpendRepository(db.spendDao(), zoneIdProvider = { istZone })
            val csv = """
                id,type,date,time,local_currency,local_amount,entry_currency,entry_amount,exchange_rate,paid_for,payment_type
                1,spend,2026-12-27,10:00:00,INR,100.00,INR,100.00,1,Coffee,UPI
                2,spend,2026-12-27,10:00:00,INR,100.00,INR,100.00,1,Coffee,UPI
                3,add_money,2026-12-27,11:00:00,INR,500.00,INR,500.00,1,Money added,Bank
            """.trimIndent()

            val parsed = CsvImporter.parseCsv(csv, AppCurrency.INR, istZone)
            val firstImport = repo.importSpends(parsed.entries)
            assertEquals(3, firstImport.importedCount)
            assertEquals(0, firstImport.duplicateCount)
            assertEquals(3, repo.getAllSpendsOnce().size)

            // Re-importing the exact same CSV skips all 3 already-present entries
            val secondImport = repo.importSpends(parsed.entries)
            assertEquals(0, secondImport.importedCount)
            assertEquals(3, secondImport.duplicateCount)
            assertEquals(3, repo.getAllSpendsOnce().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun importsRealSamsungS23LegacyCsvFormatWithoutLosingCategoryOrDetails() {
        val legacyInrCsv = """
            id,type,date,time,currency,amount,amount_minor,category,payment_type
            5,spend,2026-12-17,11:21:54,INR,100.00,10000,Shopping,UPI
            4,spend,2026-12-17,05:39:30,INR,3270.00,327000,Other (c-10),Credit card
            3,spend,2026-12-17,01:20:01,INR,140.00,14000,Other (tablets),Credit card
            2,spend,2026-12-17,01:03:22,INR,2400.00,240000,Other (c-5),Credit card
        """.trimIndent()

        val inrParsed = CsvImporter.parseCsv(legacyInrCsv, AppCurrency.INR, istZone)
        assertEquals(0, inrParsed.skippedInvalidRows)
        assertEquals(4, inrParsed.entries.size)
        assertEquals("Shopping", inrParsed.entries[0].note)
        assertEquals(10_000L, inrParsed.entries[0].amountPaise)
        assertEquals(PaymentType.UPI, inrParsed.entries[0].paymentType)
        assertEquals("c-10", inrParsed.entries[1].note)
        assertEquals(327_000L, inrParsed.entries[1].amountPaise)
        assertEquals(PaymentType.CREDIT_CARD, inrParsed.entries[1].paymentType)
        assertEquals("tablets", inrParsed.entries[2].note)
        assertEquals("c-5", inrParsed.entries[3].note)

        val legacyThbCsv = """
            id,type,date,time,currency,amount,amount_minor,category,payment_type
            6,spend,2026-12-17,11:22:35,THB,100.00,10000,Food,Cash
        """.trimIndent()
        val thbParsed = CsvImporter.parseCsv(legacyThbCsv, AppCurrency.INR, istZone)
        assertEquals(1, thbParsed.entries.size)
        assertEquals("THB", thbParsed.entries[0].localCurrencyCode)
        assertEquals("THB", thbParsed.entries[0].entryCurrencyCode)
        assertEquals("Food", thbParsed.entries[0].note)
        assertEquals(PaymentType.CASH, thbParsed.entries[0].paymentType)
    }
}
