package com.rev.onenumber.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "spends")
data class SpendEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val amountPaise: Long,
    val category: SpendCategory,
    val paymentType: PaymentType,
    val timestampMillis: Long,
    val entryType: EntryType = EntryType.SPEND,
    val note: String = ""
)
