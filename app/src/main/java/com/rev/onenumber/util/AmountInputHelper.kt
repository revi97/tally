package com.rev.onenumber.util

object AmountInputHelper {
    private const val MAX_DIGITS = 7

    fun appendDigit(current: String, digit: Char): String {
        if (!digit.isDigit()) return current
        if (current.isEmpty() && digit == '0') return ""
        if (current.length >= MAX_DIGITS) return current
        return current + digit
    }

    fun backspace(current: String): String {
        return if (current.isEmpty()) "" else current.dropLast(1)
    }

    fun toPaise(current: String): Long {
        val rupees = current.toLongOrNull() ?: 0L
        return rupees * 100L
    }
}
