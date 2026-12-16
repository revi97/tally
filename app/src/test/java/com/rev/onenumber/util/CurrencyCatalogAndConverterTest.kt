package com.rev.onenumber.util

import com.rev.onenumber.data.AppCurrency
import com.rev.onenumber.data.ExchangeRateService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CurrencyCatalogAndConverterTest {

    @Test
    fun catalogIncludesAllWorldCurrenciesAndSupportsSearch() {
        val all = AppCurrency.entries
        assertTrue("Expected full world ISO catalog, got ${all.size}", all.size >= 100)
        assertNotNull(all.firstOrNull { it.code == "CHF" })
        assertNotNull(all.firstOrNull { it.code == "THB" })
        assertNull(all.firstOrNull { it.code == "XXX" })
        assertNull(all.firstOrNull { it.code == "XTS" })

        val chfMatches = AppCurrency.search("Swiss")
        assertTrue(chfMatches.any { it.code == "CHF" })

        val codeMatch = AppCurrency.search("jpy")
        assertEquals("JPY", codeMatch.first().code)

        val euroMatches = AppCurrency.search("€")
        assertEquals("EUR", euroMatches.first().code)
    }

    @Test
    fun detectsLocaleCurrencyWithCleanFallback() {
        assertEquals("USD", AppCurrency.detectDeviceLocalCurrency(Locale.US).code)
        assertEquals("INR", AppCurrency.detectDeviceLocalCurrency(Locale.Builder().setLanguage("en").setRegion("IN").build()).code)
        assertEquals("JPY", AppCurrency.detectDeviceLocalCurrency(Locale.JAPAN).code)
    }

    @Test
    fun convertsAndFormatsLocalCurrencyEquivalentAccurately() {
        val snapshot = FxRatesSnapshot(
            ratesPerUsd = mapOf("USD" to 1.0, "INR" to 85.0, "JPY" to 150.0),
            updatedAtMillis = 1_700_000_000_000L,
            isLive = true
        )
        // $25.00 USD -> ₹ 2,125 INR
        assertEquals(
            212_500L,
            CurrencyConverter.convertPaise(2_500L, AppCurrency.USD, AppCurrency.INR, snapshot)
        )
        assertEquals(
            "≈ ₹ 2,125",
            CurrencyConverter.formatLocalEquivalent(2_500L, AppCurrency.USD, AppCurrency.INR, snapshot)
        )

        // Same currency returns null for equivalent label
        assertNull(
            CurrencyConverter.formatLocalEquivalent(2_500L, AppCurrency.INR, AppCurrency.INR, snapshot)
        )

        // Zero-decimal currency (JPY) rounds to whole units
        val jpyPaise = CurrencyConverter.convertPaise(1_000L, AppCurrency.USD, AppCurrency.JPY, snapshot)
        assertEquals(150_000L, jpyPaise)
        assertEquals("≈ ¥ 1,500", CurrencyConverter.formatLocalEquivalent(1_000L, AppCurrency.USD, AppCurrency.JPY, snapshot))
    }

    @Test
    fun parsesPrimaryAndFallbackExchangeRatePayloads() = runBlocking {
        val primaryJson = """{"result":"success","rates":{"USD":1,"INR":85.25,"EUR":0.92,"BAD":-1}}"""
        val parsedPrimary = ExchangeRateService.parseOpenErApiJson(primaryJson)!!
        assertEquals(85.25, parsedPrimary["INR"]!!, 0.0001)
        assertEquals(0.92, parsedPrimary["EUR"]!!, 0.0001)
        assertNull(parsedPrimary["BAD"])

        val fallbackJson = """{"usd":{"inr":85.4,"gbp":0.79}}"""
        val parsedFallback = ExchangeRateService.parseCurrencyApiJson(fallbackJson)!!
        assertEquals(85.4, parsedFallback["INR"]!!, 0.0001)
        assertEquals(0.79, parsedFallback["GBP"]!!, 0.0001)

        // Falls back cleanly if primary endpoint throws
        val service = ExchangeRateService { url ->
            if (url.contains("open.er-api")) error("network error") else fallbackJson
        }
        val fetched = service.fetchLatestUsdRates().getOrThrow()
        assertEquals(85.4, fetched["INR"]!!, 0.0001)
    }
}
