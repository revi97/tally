package com.rev.onenumber.data

import androidx.room.TypeConverter

class SpendConverters {
    @TypeConverter
    fun fromCategory(category: SpendCategory): String = category.name

    @TypeConverter
    fun toCategory(value: String): SpendCategory =
        SpendCategory.entries.firstOrNull { it.name == value } ?: SpendCategory.OTHER

    @TypeConverter
    fun fromPaymentType(paymentType: PaymentType): String = paymentType.name

    @TypeConverter
    fun toPaymentType(value: String): PaymentType =
        PaymentType.entries.firstOrNull { it.name == value } ?: PaymentType.UPI
}
