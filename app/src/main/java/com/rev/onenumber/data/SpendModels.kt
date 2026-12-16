package com.rev.onenumber.data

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

data class SpendTotals(
    val monthPaise: Long = 0L,
    val todayPaise: Long = 0L
)
