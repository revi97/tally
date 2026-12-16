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
    fun buildsValidCsvWithCurrencyHeaderAndRows() {
        val istZone = ZoneId.of("Asia/Kolkata")
        val ts = ZonedDateTime.of(2026, 12, 16, 14, 5, 9, 0, istZone).toInstant().toEpochMilli()
        val spends = listOf(
            SpendEntity(7L, 12_050L, SpendCategory.FOOD, PaymentType.UPI, ts, EntryType.SPEND),
            SpendEntity(8L, 100_000L, SpendCategory.OTHER, PaymentType.UPI, ts, EntryType.ADD_MONEY),
            SpendEntity(9L, 50_000L, SpendCategory.OTHER, PaymentType.CREDIT_CARD, ts, EntryType.SPEND, note = "Gifts")
        )

        val csv = CsvExporter.buildCsv(spends, AppCurrency.USD, istZone)
        val expected = "id,type,date,time,currency,amount,amount_minor,category,payment_type\n" +
            "7,spend,2026-12-16,14:05:09,USD,120.50,12050,Food,UPI\n" +
            "8,add_money,2026-12-16,14:05:09,USD,1000.00,100000,Money added,UPI\n" +
            "9,spend,2026-12-16,14:05:09,USD,500.00,50000,Other (Gifts),Credit card\n"
        assertEquals(expected, csv)
    }
}
