package com.rev.onenumber.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "spends",
    indices = [
        Index(value = ["timestampMillis"]),
        Index(value = ["entryType", "localCurrencyCode"])
    ]
)
data class SpendEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val amountPaise: Long,
    val category: SpendCategory = SpendCategory.OTHER,
    val paymentType: PaymentType,
    val timestampMillis: Long,
    val entryType: EntryType = EntryType.SPEND,
    val note: String = "",
    @ColumnInfo(defaultValue = "INR")
    val localCurrencyCode: String = "INR",
    @ColumnInfo(defaultValue = "0")
    val entryAmountPaise: Long = 0L,
    @ColumnInfo(defaultValue = "")
    val entryCurrencyCode: String = "",
    @ColumnInfo(defaultValue = "")
    val exchangeRateText: String = ""
) {
    val effectiveLocalCurrency: AppCurrency
        get() = AppCurrency.fromCode(localCurrencyCode.ifBlank { "INR" })

    val effectiveEntryCurrency: AppCurrency
        get() = AppCurrency.fromCode(entryCurrencyCode.ifBlank { localCurrencyCode.ifBlank { "INR" } })

    val effectiveEntryAmountPaise: Long
        get() = if (entryAmountPaise > 0L) entryAmountPaise else amountPaise

    val hasDifferentEntryCurrency: Boolean
        get() = effectiveEntryCurrency.code != effectiveLocalCurrency.code
}
