package com.rev.onenumber.util

import org.junit.Assert.assertEquals
import org.junit.Test

class CurrencyFormatterTest {
    @Test
    fun formatsZeroAndSmallAmounts() {
        assertEquals("₹ 0", CurrencyFormatter.formatPaise(0L))
        assertEquals("₹ 90", CurrencyFormatter.formatPaise(9_000L))
        assertEquals("₹ 120", CurrencyFormatter.formatPaise(12_000L))
    }

    @Test
    fun formatsIndianGrouping() {
        assertEquals("₹ 7,120", CurrencyFormatter.formatPaise(712_000L))
        assertEquals("₹ 1,24,500", CurrencyFormatter.formatPaise(12_450_000L))
        assertEquals("₹ 10,00,000", CurrencyFormatter.formatPaise(100_000_000L))
    }

    @Test
    fun formatsPaiseWhenPresent() {
        assertEquals("₹ 120.50", CurrencyFormatter.formatPaise(12_050L))
        assertEquals("₹ 0.05", CurrencyFormatter.formatPaise(5L))
    }

    @Test
    fun formatsRawInputRupees() {
        assertEquals("₹ 0", CurrencyFormatter.formatInputRupees(""))
        assertEquals("₹ 120", CurrencyFormatter.formatInputRupees("120"))
        assertEquals("₹ 12,345", CurrencyFormatter.formatInputRupees("12345"))
    }
}
