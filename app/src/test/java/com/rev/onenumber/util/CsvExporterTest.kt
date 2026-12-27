package com.rev.onenumber.util

import com.rev.onenumber.data.AppCurrency
import com.rev.onenumber.data.EntryType
import com.rev.onenumber.data.PaymentType
import com.rev.onenumber.data.SpendCategory
import com.rev.onenumber.data.SpendEntity
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class CsvExporterTest {
    @Test
    fun buildsValidCsvWithBothCurrenciesAndPaidForColumns() {
        val istZone = ZoneId.of("Asia/Kolkata")
        val ts = ZonedDateTime.of(2026, 12, 16, 14, 5, 9, 0, istZone).toInstant().toEpochMilli()
        val spends = listOf(
            SpendEntity(
                id = 7L,
                amountPaise = 12_050L,
                category = SpendCategory.OTHER,
                paymentType = PaymentType.UPI,
                timestampMillis = ts,
                entryType = EntryType.SPEND,
                note = "Coffee",
                localCurrencyCode = "INR",
                entryAmountPaise = 12_050L,
                entryCurrencyCode = "INR",
                exchangeRateText = "1"
            ),
            SpendEntity(
                id = 8L,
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
                id = 9L,
                amountPaise = 85_000L,
                category = SpendCategory.OTHER,
                paymentType = PaymentType.CREDIT_CARD,
                timestampMillis = ts,
                entryType = EntryType.SPEND,
                note = "Gifts",
                localCurrencyCode = "INR",
                entryAmountPaise = 1_000L,
                entryCurrencyCode = "USD",
                exchangeRateText = "85"
            )
        )

        val csv = CsvExporter.buildCsv(spends, AppCurrency.INR, istZone)
        val expected = "id,type,date,time,local_currency,local_amount,entry_currency,entry_amount,exchange_rate,paid_for,payment_type\n" +
            "7,spend,2026-12-16,14:05:09,INR,120.50,INR,120.50,1,Coffee,UPI\n" +
            "8,add_money,2026-12-16,14:05:09,INR,1000.00,INR,1000.00,1,Money added,UPI\n" +
            "9,spend,2026-12-16,14:05:09,INR,850.00,USD,10.00,85,Gifts,Credit card\n"
        assertEquals(expected, csv)
    }
}
