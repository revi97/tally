package com.rev.onenumber.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Staged transaction parsed offline from an incoming payment/bank notification.
 * Kept separate from [SpendEntity] until the user confirms it.
 */
@Entity(
    tableName = "captured_drafts",
    indices = [
        Index(value = ["timestampMillis"]),
        Index(value = ["fingerprint"], unique = true)
    ]
)
data class CapturedDraftEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val amountPaise: Long,
    @ColumnInfo(defaultValue = "INR")
    val currencyCode: String = "INR",
    val entryType: EntryType = EntryType.SPEND,
    val paymentType: PaymentType = PaymentType.UPI,
    val merchantNote: String = "",
    val sourceLabel: String = "",
    val fingerprint: String,
    val timestampMillis: Long
) {
    val effectiveCurrency: AppCurrency
        get() = AppCurrency.fromCode(currencyCode.ifBlank { "INR" })
}
