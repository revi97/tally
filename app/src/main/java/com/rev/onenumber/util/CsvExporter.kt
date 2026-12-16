package com.rev.onenumber.util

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
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val sb = StringBuilder()
        sb.appendLine("id,date,time,amount_inr,amount_paise,category,payment_type")
        for (spend in spends) {
            val zoned = Instant.ofEpochMilli(spend.timestampMillis).atZone(zoneId)
            val date = zoned.toLocalDate().format(dateFormatter)
            val time = zoned.toLocalTime().format(timeFormatter)
            val amountInr = BigDecimal(spend.amountPaise).movePointLeft(2).toPlainString()
            sb.append(spend.id)
                .append(',')
                .append(date)
                .append(',')
                .append(time)
                .append(',')
                .append(amountInr)
                .append(',')
                .append(spend.amountPaise)
                .append(',')
                .append(escapeCsv(spend.category.label))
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
