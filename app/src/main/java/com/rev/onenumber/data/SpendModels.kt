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

data class SpendTotals(
    val monthPaise: Long = 0L,
    val todayPaise: Long = 0L,
    val addedTotalPaise: Long = 0L,
    val spentTotalPaise: Long = 0L
) {
    val balancePaise: Long get() = addedTotalPaise - spentTotalPaise
    val hasAddedMoney: Boolean get() = addedTotalPaise > 0L
}
