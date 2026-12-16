package com.rev.onenumber.util

import com.rev.onenumber.data.AppCurrency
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
    fun formatsIndianAndWesternGroupingByCurrency() {
        assertEquals("₹ 7,120", CurrencyFormatter.formatPaise(712_000L, AppCurrency.INR))
        assertEquals("₹ 1,24,500", CurrencyFormatter.formatPaise(12_450_000L, AppCurrency.INR))
        assertEquals("$ 124,500", CurrencyFormatter.formatPaise(12_450_000L, AppCurrency.USD))
        assertEquals("€ 12,345.50", CurrencyFormatter.formatPaise(1_234_550L, AppCurrency.EUR))
    }

    @Test
    fun formatsPaiseWhenPresent() {
        assertEquals("₹ 120.50", CurrencyFormatter.formatPaise(12_050L))
        assertEquals("₹ 0.05", CurrencyFormatter.formatPaise(5L))
    }

    @Test
    fun formatsRawInputRupeesAndOtherCurrencies() {
        assertEquals("₹ 0", CurrencyFormatter.formatInputRupees(""))
        assertEquals("₹ 120", CurrencyFormatter.formatInputRupees("120"))
        assertEquals("₹ 12,345", CurrencyFormatter.formatInputRupees("12345", AppCurrency.INR))
        assertEquals("$ 12,345", CurrencyFormatter.formatInputRupees("12345", AppCurrency.USD))
        assertEquals("₹ 0.", CurrencyFormatter.formatInputRupees("0."))
        assertEquals("₹ 1,234.5", CurrencyFormatter.formatInputRupees("1234.5", AppCurrency.INR))
        assertEquals("$ 1,234.50", CurrencyFormatter.formatInputRupees("1234.50", AppCurrency.USD))
    }
}
