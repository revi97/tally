package com.rev.onenumber.util

import com.rev.onenumber.data.AppCurrency
import com.rev.onenumber.data.EntryType
import com.rev.onenumber.data.PaymentType
import com.rev.onenumber.data.SpendCategory
import com.rev.onenumber.data.SpendEntity
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class CsvParseResult(
    val entries: List<SpendEntity>,
    val skippedInvalidRows: Int = 0
)

object CsvImporter {
    private val supportedDateFormatters = listOf(
        DateTimeFormatter.ISO_LOCAL_DATE,
        DateTimeFormatter.ofPattern("yyyy/MM/dd", Locale.US),
        DateTimeFormatter.ofPattern("dd-MM-yyyy", Locale.US),
        DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.US),
        DateTimeFormatter.ofPattern("MM/dd/yyyy", Locale.US)
    )

    private val supportedTimeFormatters = listOf(
        DateTimeFormatter.ofPattern("HH:mm:ss", Locale.US),
        DateTimeFormatter.ofPattern("H:mm:ss", Locale.US),
        DateTimeFormatter.ofPattern("HH:mm", Locale.US),
        DateTimeFormatter.ofPattern("H:mm", Locale.US),
        DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("h:mm:ss a", Locale.ENGLISH)
    )

    fun parseCsv(
        rawCsv: String,
        defaultLocalCurrency: AppCurrency = AppCurrency.INR,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): CsvParseResult {
        val cleaned = rawCsv.removePrefix("\uFEFF")
        val rows = parseRfc4180Rows(cleaned)
        if (rows.size < 2) {
            return CsvParseResult(emptyList(), skippedInvalidRows = 0)
        }

        val headerIndex = rows[0].mapIndexed { index, name ->
            normalizeHeader(name) to index
        }.toMap()

        val dateCol = firstColumn(headerIndex, "date")
        val localAmountCol = firstColumn(headerIndex, "local_amount", "amount", "amount_inr")
        val minorAmountCol = firstColumn(headerIndex, "amount_minor", "local_amount_paise")
        val entryAmountCol = firstColumn(headerIndex, "entry_amount")
        if (dateCol == null || (localAmountCol == null && minorAmountCol == null && entryAmountCol == null)) {
            return CsvParseResult(emptyList(), skippedInvalidRows = rows.size - 1)
        }

        val typeCol = firstColumn(headerIndex, "type", "entry_type")
        val timeCol = firstColumn(headerIndex, "time")
        val localCurrCol = firstColumn(headerIndex, "local_currency", "currency")
        val entryCurrCol = firstColumn(headerIndex, "entry_currency")
        val rateCol = firstColumn(headerIndex, "exchange_rate", "rate")
        val paidForCol = firstColumn(headerIndex, "paid_for", "note", "description", "title")
        val paymentCol = firstColumn(headerIndex, "payment_type", "payment")
        val categoryCol = firstColumn(headerIndex, "category")

        val parsed = ArrayList<SpendEntity>(rows.size - 1)
        var skipped = 0

        for (i in 1 until rows.size) {
            val row = rows[i]
            if (row.all { it.isBlank() }) continue

            val date = cell(row, dateCol)?.let(::parseDate)
            if (date == null) {
                skipped++
                continue
            }

            val rawLocalPaise = localAmountCol?.let { col -> cell(row, col)?.let(::parseAmountToPaise) }
                ?: minorAmountCol?.let { col -> cell(row, col)?.trim()?.toLongOrNull()?.takeIf { it > 0L } }
            val rawEntryPaise = entryAmountCol?.let { col -> cell(row, col)?.let(::parseAmountToPaise) }
            val localPaise = rawLocalPaise ?: rawEntryPaise
            if (localPaise == null || localPaise <= 0L) {
                skipped++
                continue
            }
            val entryPaise = rawEntryPaise ?: localPaise

            val time = timeCol?.let { cell(row, it) }?.let(::parseTime) ?: LocalTime.NOON
            val timestampMillis = ZonedDateTime.of(date, time, zoneId).toInstant().toEpochMilli()

            val entryType = parseEntryType(typeCol?.let { cell(row, it) })
            val localCode = localCurrCol?.let { cell(row, it) }
                ?.trim()
                ?.uppercase(Locale.US)
                ?.takeIf { it.length == 3 }
                ?: defaultLocalCurrency.code
            val entryCode = entryCurrCol?.let { cell(row, it) }
                ?.trim()
                ?.uppercase(Locale.US)
                ?.takeIf { it.length == 3 }
                ?: localCode

            val rateText = rateCol?.let { cell(row, it) }?.trim()?.takeIf { it.isNotEmpty() } ?: "1"
            val rawCategory = categoryCol?.let { cell(row, it) }?.trim().orEmpty()
            val rawNote = paidForCol?.let { cell(row, it) }?.trim().orEmpty()
            val normalizedNote = if (paidForCol != null) {
                normalizeNote(rawNote, entryType)
            } else if (entryType == EntryType.SPEND) {
                extractPaidForFromLegacyCategory(rawCategory)
            } else {
                ""
            }
            val paymentType = parsePaymentType(paymentCol?.let { cell(row, it) })
            val category = parseCategory(rawCategory)

            parsed.add(
                SpendEntity(
                    id = 0L,
                    amountPaise = localPaise,
                    category = category,
                    paymentType = paymentType,
                    timestampMillis = timestampMillis,
                    entryType = entryType,
                    note = normalizedNote,
                    localCurrencyCode = localCode,
                    entryAmountPaise = entryPaise,
                    entryCurrencyCode = entryCode,
                    exchangeRateText = rateText
                )
            )
        }

        return CsvParseResult(entries = parsed, skippedInvalidRows = skipped)
    }

    private fun parseRfc4180Rows(input: String): List<List<String>> {
        val rows = ArrayList<List<String>>()
        var currentRow = ArrayList<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < input.length) {
            val ch = input[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < input.length && input[i + 1] == '"') {
                        field.append('"')
                        i += 2
                        continue
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                    }
                    '\r' -> {
                        if (i + 1 < input.length && input[i + 1] == '\n') {
                            i++
                        }
                        currentRow.add(field.toString())
                        field.setLength(0)
                        rows.add(currentRow)
                        currentRow = ArrayList()
                    }
                    '\n' -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                        rows.add(currentRow)
                        currentRow = ArrayList()
                    }
                    else -> field.append(ch)
                }
            }
            i++
        }

        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            rows.add(currentRow)
        }
        return rows
    }

    private fun normalizeHeader(name: String): String =
        name.trim().lowercase(Locale.US).replace(' ', '_')

    private fun firstColumn(headers: Map<String, Int>, vararg candidates: String): Int? {
        for (name in candidates) {
            headers[name]?.let { return it }
        }
        return null
    }

    private fun cell(row: List<String>, col: Int): String? {
        if (col < 0 || col >= row.size) return null
        return row[col]
    }

    private fun parseDate(raw: String): LocalDate? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        for (fmt in supportedDateFormatters) {
            val date = runCatching { LocalDate.parse(text, fmt) }.getOrNull()
            if (date != null) return date
        }
        return null
    }

    private fun parseTime(raw: String): LocalTime? {
        val text = raw.trim().uppercase(Locale.US)
        if (text.isEmpty()) return null
        for (fmt in supportedTimeFormatters) {
            val time = runCatching { LocalTime.parse(text, fmt) }.getOrNull()
            if (time != null) return time
        }
        return null
    }

    private fun parseAmountToPaise(raw: String): Long? {
        val clean = raw.trim()
            .replace(",", "")
            .replace(Regex("^[^0-9.-]+"), "")
        if (clean.isEmpty()) return null
        return try {
            val paise = BigDecimal(clean)
                .multiply(BigDecimal(100))
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
            if (paise > 0L) paise else null
        } catch (_: NumberFormatException) {
            null
        } catch (_: ArithmeticException) {
            null
        }
    }

    private fun parseEntryType(raw: String?): EntryType {
        val normalized = raw?.trim()?.lowercase(Locale.US).orEmpty()
        return when (normalized) {
            "add_money", "add", "credit", "income", "deposit" -> EntryType.ADD_MONEY
            else -> EntryType.SPEND
        }
    }

    private fun parsePaymentType(raw: String?): PaymentType {
        val normalized = raw?.trim()?.lowercase(Locale.US).orEmpty()
        return when {
            normalized == "upi" -> PaymentType.UPI
            normalized == "cash" -> PaymentType.CASH
            normalized == "credit card" || normalized == "credit_card" || normalized == "credit" -> PaymentType.CREDIT_CARD
            normalized == "debit card" || normalized == "debit_card" || normalized == "debit" || normalized == "card" -> PaymentType.DEBIT_CARD
            else -> PaymentType.UPI
        }
    }

    private fun parseCategory(raw: String?): SpendCategory {
        val normalized = raw?.trim()?.lowercase(Locale.US).orEmpty()
        return SpendCategory.entries.firstOrNull {
            it.label.lowercase(Locale.US) == normalized || it.name.lowercase(Locale.US) == normalized
        } ?: SpendCategory.OTHER
    }

    private fun extractPaidForFromLegacyCategory(rawCategory: String): String {
        if (rawCategory.isEmpty() || rawCategory.equals("Other", ignoreCase = true)) return ""
        val customOther = OTHER_CATEGORY_DETAIL_REGEX.matchEntire(rawCategory)
        if (customOther != null) {
            return customOther.groupValues[1].trim().take(60)
        }
        return rawCategory.take(60)
    }

    private val OTHER_CATEGORY_DETAIL_REGEX = Regex("^Other\\s*\\((.+)\\)$", RegexOption.IGNORE_CASE)

    private fun normalizeNote(raw: String, entryType: EntryType): String {
        if (entryType == EntryType.ADD_MONEY && raw.equals("Money added", ignoreCase = true)) {
            return ""
        }
        if (entryType == EntryType.SPEND && raw.equals("Spend", ignoreCase = true)) {
            return ""
        }
        return raw.take(60)
    }
}
