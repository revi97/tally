package com.rev.onenumber.util

import com.rev.onenumber.data.AppCurrency
import com.rev.onenumber.data.EntryType
import com.rev.onenumber.data.SpendEntity
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object CsvExporter {
    private val dateFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.US)

    fun buildCsv(
        spends: List<SpendEntity>,
        currency: AppCurrency = AppCurrency.INR,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val sb = StringBuilder()
        sb.appendLine(
            "id,type,date,time,local_currency,local_amount,entry_currency,entry_amount,exchange_rate,paid_for,payment_type"
        )
        for (spend in spends) {
            val zoned = Instant.ofEpochMilli(spend.timestampMillis).atZone(zoneId)
            val date = zoned.toLocalDate().format(dateFormatter)
            val time = zoned.toLocalTime().format(timeFormatter)
            val localCode = spend.localCurrencyCode.ifBlank { currency.code }
            val entryCode = spend.entryCurrencyCode.ifBlank { localCode }
            val localAmount = BigDecimal(spend.amountPaise).movePointLeft(2).toPlainString()
            val entryAmountPaise = if (spend.entryAmountPaise > 0L) spend.entryAmountPaise else spend.amountPaise
            val entryAmount = BigDecimal(entryAmountPaise).movePointLeft(2).toPlainString()
            val rate = spend.exchangeRateText.ifBlank { "1" }
            val typeLabel = if (spend.entryType == EntryType.ADD_MONEY) "add_money" else "spend"
            val paidForLabel = when {
                spend.entryType == EntryType.ADD_MONEY -> "Money added"
                spend.note.isNotBlank() -> spend.note
                else -> "Spend"
            }
            sb.append(spend.id)
                .append(',')
                .append(typeLabel)
                .append(',')
                .append(date)
                .append(',')
                .append(time)
                .append(',')
                .append(localCode)
                .append(',')
                .append(localAmount)
                .append(',')
                .append(entryCode)
                .append(',')
                .append(entryAmount)
                .append(',')
                .append(escapeCsv(rate))
                .append(',')
                .append(escapeCsv(paidForLabel))
                .append(',')
                .append(escapeCsv(spend.paymentType.label))
                .append('\n')
        }
        return sb.toString()
    }

    private fun escapeCsv(value: String): String {
        return if (value.contains(',') || value.contains('"') || value.contains('\n')) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }
}
