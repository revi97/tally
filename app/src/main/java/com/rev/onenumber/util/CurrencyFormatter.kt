package com.rev.onenumber.util

object CurrencyFormatter {
    fun formatPaise(amountPaise: Long): String {
        val negative = amountPaise < 0L
        val absPaise = kotlin.math.abs(amountPaise)
        val wholeRupees = absPaise / 100L
        val remainderPaise = absPaise % 100L

        val formattedWhole = formatIndianInteger(wholeRupees)
        val prefix = if (negative) "-₹ " else "₹ "
        return if (remainderPaise == 0L) {
            "$prefix$formattedWhole"
        } else {
            val paiseSuffix = remainderPaise.toString().padStart(2, '0')
            "$prefix$formattedWhole.$paiseSuffix"
        }
    }

    fun formatInputRupees(rawDigits: String): String {
        val value = rawDigits.toLongOrNull() ?: 0L
        return "₹ ${formatIndianInteger(value)}"
    }

    private fun formatIndianInteger(value: Long): String {
        val digits = value.toString()
        if (digits.length <= 3) return digits
        val lastThree = digits.takeLast(3)
        val rest = digits.dropLast(3)
        val groupedRest = rest.reversed().chunked(2).joinToString(",").reversed()
        return "$groupedRest,$lastThree"
    }
}
