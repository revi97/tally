package com.rev.onenumber.util

import com.rev.onenumber.data.AppCurrency
import com.rev.onenumber.data.EntryType
import com.rev.onenumber.data.PaymentType
import com.rev.onenumber.data.SpendEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class SmartPaceCalculatorTest {
    private val ist = ZoneId.of("Asia/Kolkata")

    @Test
    fun calculatesDailyPaceMonthEndForecastAndZeroSpendStreak() {
        val today = LocalDate.of(2026, 12, 15)
        val dec12 = ZonedDateTime.of(2026, 12, 12, 10, 0, 0, 0, ist).toInstant().toEpochMilli()
        val spends = listOf(
            SpendEntity(
                id = 1L,
                amountPaise = 150_000L, // ₹ 1,500 across 15 days -> ₹ 100/day -> Est ₹ 3,100 in 31d
                paymentType = PaymentType.UPI,
                timestampMillis = dec12,
                entryType = EntryType.SPEND,
                localCurrencyCode = "INR"
            )
        )

        val summary = SmartPaceCalculator.calculate(
            monthPaise = 150_000L,
            monthlyCapPaise = 400_000L, // ₹ 4,000 cap -> ~23% under cap
            spends = spends,
            today = today,
            localCurrency = AppCurrency.INR,
            zoneId = ist
        )

        assertEquals(10_000L, summary.dailyPacePaise)
        assertEquals(310_000L, summary.projectedMonthEndPaise)
        assertEquals(PaceGuardrailStatus.ON_TRACK, summary.status)
        assertEquals(-23, summary.deltaPercentVsCap)
        // Dec 15, Dec 14, Dec 13 had zero spend since last spend on Dec 12 -> 3 days
        assertEquals(3, summary.zeroSpendStreakDays)
        assertEquals(
            "₹ 100/day · Est ₹ 3,100 · 23% under ₹ 4,000 cap · 3d no-spend",
            SmartPaceCalculator.formatHomeLine(summary, AppCurrency.INR)
        )
    }

    @Test
    fun detectsNearLimitAndOverCapAndHidesWhenLedgerEmptyWithoutCap() {
        val today = LocalDate.of(2026, 12, 10) // 10/31 -> 3.1x multiplier
        val empty = SmartPaceCalculator.calculate(
            monthPaise = 0L,
            monthlyCapPaise = 0L,
            spends = emptyList(),
            today = today,
            localCurrency = AppCurrency.INR,
            zoneId = ist
        )
        assertFalse(empty.shouldShow)

        val nearLimit = SmartPaceCalculator.calculate(
            monthPaise = 100_000L, // Est 310_000 vs cap 250_000 -> +24% over pace
            monthlyCapPaise = 250_000L,
            spends = emptyList(),
            today = today,
            localCurrency = AppCurrency.INR,
            zoneId = ist
        )
        assertTrue(nearLimit.shouldShow)
        assertEquals(PaceGuardrailStatus.NEAR_LIMIT, nearLimit.status)
        assertEquals("24% over pace", SmartPaceCalculator.formatWidgetGuardrail(nearLimit, AppCurrency.INR))

        val overCap = SmartPaceCalculator.calculate(
            monthPaise = 300_000L,
            monthlyCapPaise = 250_000L,
            spends = emptyList(),
            today = today,
            localCurrency = AppCurrency.INR,
            zoneId = ist
        )
        assertEquals(PaceGuardrailStatus.OVER_CAP, overCap.status)
    }
}
