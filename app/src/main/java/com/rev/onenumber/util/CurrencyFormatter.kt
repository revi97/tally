package com.rev.onenumber.util

import com.rev.onenumber.data.AppCurrency

object CurrencyFormatter {
    fun formatPaise(
        amountPaise: Long,
        currency: AppCurrency = AppCurrency.INR
    ): String {
        val negative = amountPaise < 0L
        val absPaise = kotlin.math.abs(amountPaise)
        val wholeUnits = absPaise / 100L
        val remainderSubunits = absPaise % 100L

        val formattedWhole = formatInteger(wholeUnits, currency.usesIndianGrouping)
        val prefix = if (negative) "-${currency.symbol} " else "${currency.symbol} "
        return if (remainderSubunits == 0L) {
            "$prefix$formattedWhole"
        } else {
            val subunitSuffix = remainderSubunits.toString().padStart(2, '0')
            "$prefix$formattedWhole.$subunitSuffix"
        }
    }

    fun formatInputRupees(
        rawDigits: String,
        currency: AppCurrency = AppCurrency.INR
    ): String {
        if (rawDigits.isEmpty()) {
            return "${currency.symbol} 0"
        }
        val dotIndex = rawDigits.indexOf('.')
        if (dotIndex < 0) {
            val value = rawDigits.toLongOrNull() ?: 0L
            return "${currency.symbol} ${formatInteger(value, currency.usesIndianGrouping)}"
        }
        val intPartText = rawDigits.substring(0, dotIndex)
        val decPartText = rawDigits.substring(dotIndex + 1)
        val intValue = intPartText.toLongOrNull() ?: 0L
        val formattedInt = formatInteger(intValue, currency.usesIndianGrouping)
        return "${currency.symbol} $formattedInt.$decPartText"
    }

    private fun formatInteger(value: Long, indianGrouping: Boolean): String {
        val digits = value.toString()
        if (digits.length <= 3) return digits
        return if (indianGrouping) {
            val lastThree = digits.takeLast(3)
            val rest = digits.dropLast(3)
            val groupedRest = rest.reversed().chunked(2).joinToString(",").reversed()
            "$groupedRest,$lastThree"
        } else {
            digits.reversed().chunked(3).joinToString(",").reversed()
        }
    }
}
