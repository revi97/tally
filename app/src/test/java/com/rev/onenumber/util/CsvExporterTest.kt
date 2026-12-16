package com.rev.onenumber.util

import com.rev.onenumber.data.PaymentType
import com.rev.onenumber.data.SpendCategory
import com.rev.onenumber.data.SpendEntity
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class CsvExporterTest {
    @Test
    fun buildsValidCsvWithHeaderAndRows() {
        val istZone = ZoneId.of("Asia/Kolkata")
        val ts = ZonedDateTime.of(2026, 12, 16, 14, 5, 9, 0, istZone).toInstant().toEpochMilli()
        val spends = listOf(
            SpendEntity(7L, 12_050L, SpendCategory.FOOD, PaymentType.UPI, ts)
        )

        val csv = CsvExporter.buildCsv(spends, istZone)
        val expected = "id,date,time,amount_inr,amount_paise,category,payment_type\n" +
            "7,2026-12-16,14:05:09,120.50,12050,Food,UPI\n"
        assertEquals(expected, csv)
    }
}
