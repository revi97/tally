package com.rev.onenumber.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class DateTimeUtilsTest {
    private val istZone = ZoneId.of("Asia/Kolkata")

    @Test
    fun computesMonthAndDayBoundaries() {
        val date = LocalDate.of(2026, 12, 16)
        val todayStart = DateTimeUtils.startOfTodayMillis(date, istZone)
        val monthStart = DateTimeUtils.startOfMonthMillis(date, istZone)

        assertEquals(date, DateTimeUtils.localDateOf(todayStart, istZone))
        assertEquals(LocalDate.of(2026, 12, 1), DateTimeUtils.localDateOf(monthStart, istZone))
    }

    @Test
    fun formatsGroupHeaders() {
        val today = LocalDate.of(2026, 12, 16)
        assertEquals("Today", DateTimeUtils.formatGroupHeader(today, today))
        assertEquals("Yesterday", DateTimeUtils.formatGroupHeader(today.minusDays(1), today))
        assertEquals("10 Dec", DateTimeUtils.formatGroupHeader(LocalDate.of(2026, 12, 10), today))
        assertEquals("25 Nov 2025", DateTimeUtils.formatGroupHeader(LocalDate.of(2025, 11, 25), today))
    }
}
