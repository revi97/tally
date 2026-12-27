package com.rev.onenumber.util

import com.rev.onenumber.data.AppCurrency
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

data class FxRatesSnapshot(
    val ratesPerUsd: Map<String, Double> = CurrencyConverter.BUNDLED_RATES_PER_USD,
    val updatedAtMillis: Long = 0L,
    val isLive: Boolean = false
)

object CurrencyConverter {
    val BUNDLED_RATES_PER_USD: Map<String, Double> = mapOf(
        "USD" to 1.0,
        "INR" to 85.0,
        "EUR" to 0.92,
        "GBP" to 0.79,
        "JPY" to 153.0,
        "AED" to 3.6725,
        "SGD" to 1.34,
        "AUD" to 1.56,
        "CAD" to 1.42,
        "CHF" to 0.89,
        "CNY" to 7.28,
        "HKD" to 7.78,
        "NZD" to 1.72,
        "KRW" to 1430.0,
        "THB" to 34.2,
        "MYR" to 4.46,
        "IDR" to 15950.0,
        "PHP" to 58.6,
        "VND" to 25400.0,
        "TWD" to 32.5,
        "SAR" to 3.75,
        "QAR" to 3.64,
        "KWD" to 0.308,
        "BHD" to 0.376,
        "OMR" to 0.385,
        "PKR" to 278.0,
        "BDT" to 120.0,
        "LKR" to 292.0,
        "NPR" to 136.0,
        "ZAR" to 18.1,
        "BRL" to 6.05,
        "MXN" to 20.2,
        "TRY" to 35.0,
        "PLN" to 4.06,
        "SEK" to 11.0,
        "NOK" to 11.2,
        "DKK" to 6.86,
        "CZK" to 23.9,
        "HUF" to 392.0,
        "ILS" to 3.62,
        "EGP" to 50.8,
        "NGN" to 1550.0,
        "KES" to 129.0
    )

    fun convertPaise(
        amountPaise: Long,
        from: AppCurrency,
        to: AppCurrency,
        snapshot: FxRatesSnapshot = FxRatesSnapshot()
    ): Long? {
        if (from.code == to.code) return amountPaise
        if (amountPaise == 0L) return 0L

        val fromRate = snapshot.ratesPerUsd[from.code] ?: BUNDLED_RATES_PER_USD[from.code] ?: return null
        val toRate = snapshot.ratesPerUsd[to.code] ?: BUNDLED_RATES_PER_USD[to.code] ?: return null
        if (fromRate <= 0.0 || toRate <= 0.0) return null

        val convertedPaise = BigDecimal(amountPaise)
            .multiply(BigDecimal.valueOf(toRate), MathContext.DECIMAL64)
            .divide(BigDecimal.valueOf(fromRate), MathContext.DECIMAL64)

        return if (to.fractionDigits == 0) {
            val wholeUnits = convertedPaise
                .divide(BigDecimal(100), MathContext.DECIMAL64)
                .setScale(0, RoundingMode.HALF_UP)
            wholeUnits.multiply(BigDecimal(100)).toLong()
        } else {
            convertedPaise.setScale(0, RoundingMode.HALF_UP).toLong()
        }
    }

    fun formatLocalEquivalent(
        amountPaise: Long,
        activeCurrency: AppCurrency,
        localCurrency: AppCurrency,
        snapshot: FxRatesSnapshot = FxRatesSnapshot()
    ): String? {
        if (activeCurrency.code == localCurrency.code) return null
        val convertedPaise = convertPaise(amountPaise, activeCurrency, localCurrency, snapshot) ?: return null
        return "≈ ${CurrencyFormatter.formatPaise(convertedPaise, localCurrency)}"
    }

    fun formatUnitRate(
        from: AppCurrency,
        to: AppCurrency,
        snapshot: FxRatesSnapshot = FxRatesSnapshot()
    ): String? {
        val numeric = formatNumericRate(from, to, snapshot)
        if (numeric.isEmpty()) return null
        return if (from.code == to.code) {
            "1 ${from.code} = 1 ${to.code}"
        } else {
            "1 ${from.code} ≈ $numeric ${to.code}"
        }
    }

    fun formatNumericRate(
        from: AppCurrency,
        to: AppCurrency,
        snapshot: FxRatesSnapshot = FxRatesSnapshot()
    ): String {
        if (from.code == to.code) return "1"
        val fromRate = snapshot.ratesPerUsd[from.code] ?: BUNDLED_RATES_PER_USD[from.code] ?: return ""
        val toRate = snapshot.ratesPerUsd[to.code] ?: BUNDLED_RATES_PER_USD[to.code] ?: return ""
        if (fromRate <= 0.0 || toRate <= 0.0) return ""

        val ratio = BigDecimal.valueOf(toRate)
            .divide(BigDecimal.valueOf(fromRate), MathContext.DECIMAL64)
        val scale = if (ratio >= BigDecimal.TEN) 2 else 4
        return ratio.setScale(scale, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
    }
}
