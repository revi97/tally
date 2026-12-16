package com.rev.onenumber.util

import com.rev.onenumber.data.EntryType
import com.rev.onenumber.data.PaymentType
import com.rev.onenumber.data.SpendCategory
import com.rev.onenumber.data.SpendEntity
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class SpendChartHelperTest {
    private val istZone = ZoneId.of("Asia/Kolkata")

    @Test
    fun buildsDailyAndMonthlySpendBarsExcludingAddMoney() {
        val today = LocalDate.of(2026, 12, 16)
        val todayTs = ZonedDateTime.of(2026, 12, 16, 13, 0, 0, 0, istZone).toInstant().toEpochMilli()
        val dec10Ts = ZonedDateTime.of(2026, 12, 10, 9, 0, 0, 0, istZone).toInstant().toEpochMilli()
        val novTs = ZonedDateTime.of(2026, 11, 20, 15, 0, 0, 0, istZone).toInstant().toEpochMilli()

        val items = listOf(
            SpendEntity(1L, 12_000L, SpendCategory.FOOD, PaymentType.UPI, todayTs, EntryType.SPEND),
            SpendEntity(2L, 8_000L, SpendCategory.TRAVEL, PaymentType.CASH, todayTs, EntryType.SPEND),
            SpendEntity(3L, 1_000_000L, SpendCategory.OTHER, PaymentType.UPI, todayTs, EntryType.ADD_MONEY),
            SpendEntity(4L, 30_000L, SpendCategory.SHOPPING, PaymentType.CREDIT_CARD, dec10Ts, EntryType.SPEND),
            SpendEntity(5L, 50_000L, SpendCategory.OTHER, PaymentType.UPI, novTs, EntryType.SPEND)
        )

        val dailyBars = SpendChartHelper.buildDailyBars(items, today, daysCount = 14, zoneId = istZone)
        assertEquals(14, dailyBars.size)
        assertEquals("16 Dec", dailyBars.last().fullLabel)
        assertEquals(20_000L, dailyBars.last().amountPaise)
        assertEquals(30_000L, dailyBars.first { it.fullLabel == "10 Dec" }.amountPaise)

        val monthlyBars = SpendChartHelper.buildMonthlyBars(items, today, monthsCount = 6, zoneId = istZone)
        assertEquals(6, monthlyBars.size)
        assertEquals("Dec 2026", monthlyBars.last().fullLabel)
        assertEquals(50_000L, monthlyBars.last().amountPaise)
        assertEquals("Nov 2026", monthlyBars[4].fullLabel)
        assertEquals(50_000L, monthlyBars[4].amountPaise)
    }
}
