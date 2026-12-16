package com.rev.onenumber.data

enum class EntryType {
    SPEND,
    ADD_MONEY
}

enum class SpendCategory(val label: String) {
    FOOD("Food"),
    TRAVEL("Travel"),
    SHOPPING("Shopping"),
    OTHER("Other")
}

enum class PaymentType(val label: String) {
    UPI("UPI"),
    CARD("Card"),
    CASH("Cash")
}

enum class AppCurrency(
    val code: String,
    val symbol: String,
    val displayName: String,
    val usesIndianGrouping: Boolean
) {
    INR("INR", "₹", "Indian Rupee", true),
    USD("USD", "$", "US Dollar", false),
    EUR("EUR", "€", "Euro", false),
    GBP("GBP", "£", "British Pound", false),
    JPY("JPY", "¥", "Japanese Yen", false),
    AED("AED", "AED", "UAE Dirham", false),
    SGD("SGD", "S$", "Singapore Dollar", false),
    AUD("AUD", "A$", "Australian Dollar", false),
    CAD("CAD", "C$", "Canadian Dollar", false);

    companion object {
        fun fromCode(code: String?): AppCurrency {
            return entries.firstOrNull { it.code == code } ?: INR
        }
    }
}

data class SpendTotals(
    val monthPaise: Long = 0L,
    val todayPaise: Long = 0L,
    val addedTotalPaise: Long = 0L,
    val spentTotalPaise: Long = 0L
) {
    val balancePaise: Long get() = addedTotalPaise - spentTotalPaise
    val hasAddedMoney: Boolean get() = addedTotalPaise > 0L
}
