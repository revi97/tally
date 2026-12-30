package com.rev.onenumber.util

import java.math.BigDecimal
import java.math.RoundingMode

object AmountInputHelper {
    private const val MAX_INTEGER_DIGITS = 7
    private const val MAX_DECIMAL_DIGITS = 2

    fun appendDigit(current: String, digit: Char): String {
        if (!digit.isDigit()) return current
        val dotIndex = current.indexOf('.')
        if (dotIndex >= 0) {
            val decimals = current.substring(dotIndex + 1)
            if (decimals.length >= MAX_DECIMAL_DIGITS) return current
            return current + digit
        }
        if (current.isEmpty() && digit == '0') return ""
        if (current == "0") return if (digit == '0') "0" else digit.toString()
        if (current.length >= MAX_INTEGER_DIGITS) return current
        return current + digit
    }

    fun appendDecimal(current: String): String {
        if (current.contains('.')) return current
        if (current.isEmpty()) return "0."
        return "$current."
    }

    fun backspace(current: String): String {
        return if (current.isEmpty()) "" else current.dropLast(1)
    }

    fun toPaise(current: String): Long {
        val trimmed = current.trim()
        if (trimmed.isEmpty() || trimmed == ".") return 0L
        return runCatching {
            val normalized = if (trimmed.endsWith(".")) trimmed.dropLast(1) else trimmed
            if (normalized.isEmpty()) return 0L
            BigDecimal(normalized)
                .movePointRight(2)
                .setScale(0, RoundingMode.DOWN)
                .longValueExact()
        }.getOrDefault(0L)
    }

    fun fromPaise(paise: Long): String {
        if (paise <= 0L) return ""
        val whole = paise / 100L
        val cents = paise % 100L
        return if (cents == 0L) {
            whole.toString()
        } else {
            val trimmed = cents.toString().padStart(2, '0').trimEnd('0')
            "$whole.$trimmed"
        }
    }
}
