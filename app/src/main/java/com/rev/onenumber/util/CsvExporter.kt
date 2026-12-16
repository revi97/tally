package com.rev.onenumber.util

import com.rev.onenumber.data.AppCurrency
import com.rev.onenumber.data.EntryType
import com.rev.onenumber.data.SpendCategory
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
        sb.appendLine("id,type,date,time,currency,amount,amount_minor,category,payment_type")
        for (spend in spends) {
            val zoned = Instant.ofEpochMilli(spend.timestampMillis).atZone(zoneId)
            val date = zoned.toLocalDate().format(dateFormatter)
            val time = zoned.toLocalTime().format(timeFormatter)
            val amount = BigDecimal(spend.amountPaise).movePointLeft(2).toPlainString()
            val typeLabel = if (spend.entryType == EntryType.ADD_MONEY) "add_money" else "spend"
            val categoryLabel = when {
                spend.entryType == EntryType.ADD_MONEY -> "Money added"
                spend.category == SpendCategory.OTHER && spend.note.isNotBlank() -> "Other (${spend.note})"
                else -> spend.category.label
            }
            sb.append(spend.id)
                .append(',')
                .append(typeLabel)
                .append(',')
                .append(date)
                .append(',')
                .append(time)
                .append(',')
                .append(currency.code)
                .append(',')
                .append(amount)
                .append(',')
                .append(spend.amountPaise)
                .append(',')
                .append(escapeCsv(categoryLabel))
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
