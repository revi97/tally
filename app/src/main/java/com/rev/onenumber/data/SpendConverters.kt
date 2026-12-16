package com.rev.onenumber.data

import androidx.room.TypeConverter

class SpendConverters {
    @TypeConverter
    fun fromEntryType(entryType: EntryType): String = entryType.name

    @TypeConverter
    fun toEntryType(value: String): EntryType =
        EntryType.entries.firstOrNull { it.name == value } ?: EntryType.SPEND

    @TypeConverter
    fun fromCategory(category: SpendCategory): String = category.name

    @TypeConverter
    fun toCategory(value: String): SpendCategory =
        SpendCategory.entries.firstOrNull { it.name == value } ?: SpendCategory.OTHER

    @TypeConverter
    fun fromPaymentType(paymentType: PaymentType): String = paymentType.name

    @TypeConverter
    fun toPaymentType(value: String): PaymentType = when (value) {
        "CARD" -> PaymentType.DEBIT_CARD
        else -> PaymentType.entries.firstOrNull { it.name == value } ?: PaymentType.UPI
    }
}
