package com.rev.onenumber.util

import com.rev.onenumber.data.EntryType
import com.rev.onenumber.data.PaymentType
import com.rev.onenumber.data.SpendEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

enum class HistoryDateFilter(val label: String) {
    ALL("All dates"),
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    LAST_7_DAYS("Last 7 days"),
    THIS_MONTH("This month"),
    LAST_30_DAYS("Last 30 days"),
    CUSTOM("Custom range")
}

enum class HistorySortOrder(val label: String) {
    NEWEST_FIRST("Newest first"),
    OLDEST_FIRST("Oldest first"),
    HIGHEST_AMOUNT("Highest amount"),
    LOWEST_AMOUNT("Lowest amount");

    val isAmountSort: Boolean
        get() = this == HIGHEST_AMOUNT || this == LOWEST_AMOUNT
}

data class HistoryFilterState(
    val query: String = "",
    val dateFilter: HistoryDateFilter = HistoryDateFilter.ALL,
    val customStartDate: LocalDate? = null,
    val customEndDate: LocalDate? = null,
    val paymentFilter: PaymentType? = null,
    val sortOrder: HistorySortOrder = HistorySortOrder.NEWEST_FIRST
) {
    val hasNonDefaultFilters: Boolean
        get() = dateFilter != HistoryDateFilter.ALL ||
            paymentFilter != null ||
            sortOrder != HistorySortOrder.NEWEST_FIRST ||
            query.isNotBlank()

    fun dateChipLabel(): String {
        if (dateFilter != HistoryDateFilter.CUSTOM) return dateFilter.label
        val start = customStartDate ?: return "Custom range"
        val end = customEndDate ?: start
        return HistoryFilterHelper.formatRangeSummary(start, end)
    }
}

object HistoryFilterHelper {
    private val shortDateFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    private val fullYearDateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

    fun formatRangeSummary(start: LocalDate?, end: LocalDate?): String {
        if (start == null) return "Tap start & end date"
        val resolvedEnd = end ?: start
        val normalizedStart = if (start.isAfter(resolvedEnd)) resolvedEnd else start
        val normalizedEnd = if (start.isAfter(resolvedEnd)) start else resolvedEnd
        val days = ChronoUnit.DAYS.between(normalizedStart, normalizedEnd) + 1L
        val fmt = if (normalizedStart.year == normalizedEnd.year) shortDateFormatter else fullYearDateFormatter
        val rangeText = if (normalizedStart == normalizedEnd) {
            normalizedStart.format(fmt)
        } else {
            "${normalizedStart.format(fmt)} – ${normalizedEnd.format(fmt)}"
        }
        val dayNoun = if (days == 1L) "day" else "days"
        return "$rangeText · $days $dayNoun"
    }

    fun filterAndSort(
        spends: List<SpendEntity>,
        state: HistoryFilterState,
        today: LocalDate,
        zoneId: ZoneId
    ): List<SpendEntity> {
        val cleanQuery = state.query.trim().lowercase(Locale.US)
        val filtered = spends.filter { spend ->
            matchesQuery(spend, cleanQuery) &&
                matchesPayment(spend, state.paymentFilter) &&
                matchesDate(
                    date = DateTimeUtils.localDateOf(spend.timestampMillis, zoneId),
                    filter = state.dateFilter,
                    customStart = state.customStartDate,
                    customEnd = state.customEndDate,
                    today = today
                )
        }
        return sortEntries(filtered, state.sortOrder)
    }

    fun sortEntries(
        spends: List<SpendEntity>,
        sortOrder: HistorySortOrder
    ): List<SpendEntity> {
        return when (sortOrder) {
            HistorySortOrder.NEWEST_FIRST -> spends.sortedWith(
                compareByDescending<SpendEntity> { it.timestampMillis }
                    .thenByDescending { it.id }
            )
            HistorySortOrder.OLDEST_FIRST -> spends.sortedWith(
                compareBy<SpendEntity> { it.timestampMillis }
                    .thenBy { it.id }
            )
            HistorySortOrder.HIGHEST_AMOUNT -> spends.sortedWith(
                compareByDescending<SpendEntity> { it.amountPaise }
                    .thenByDescending { it.timestampMillis }
                    .thenByDescending { it.id }
            )
            HistorySortOrder.LOWEST_AMOUNT -> spends.sortedWith(
                compareBy<SpendEntity> { it.amountPaise }
                    .thenByDescending { it.timestampMillis }
                    .thenByDescending { it.id }
            )
        }
    }

    fun utcMillisToLocalDate(utcMillis: Long): LocalDate {
        return Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()
    }

    fun localDateToUtcMillis(date: LocalDate): Long {
        return date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }

    private fun matchesQuery(spend: SpendEntity, cleanQuery: String): Boolean {
        if (cleanQuery.isEmpty()) return true
        return spend.note.lowercase(Locale.US).contains(cleanQuery) ||
            spend.paymentType.label.lowercase(Locale.US).contains(cleanQuery) ||
            spend.effectiveLocalCurrency.code.lowercase(Locale.US).contains(cleanQuery) ||
            spend.effectiveEntryCurrency.code.lowercase(Locale.US).contains(cleanQuery) ||
            (spend.entryType == EntryType.ADD_MONEY && "money added".contains(cleanQuery))
    }

    private fun matchesPayment(spend: SpendEntity, paymentFilter: PaymentType?): Boolean {
        return paymentFilter == null || spend.paymentType == paymentFilter
    }

    private fun matchesDate(
        date: LocalDate,
        filter: HistoryDateFilter,
        customStart: LocalDate?,
        customEnd: LocalDate?,
        today: LocalDate
    ): Boolean {
        return when (filter) {
            HistoryDateFilter.ALL -> true
            HistoryDateFilter.TODAY -> date == today
            HistoryDateFilter.YESTERDAY -> date == today.minusDays(1)
            HistoryDateFilter.LAST_7_DAYS -> {
                val start = today.minusDays(6)
                !date.isBefore(start) && !date.isAfter(today)
            }
            HistoryDateFilter.THIS_MONTH -> {
                date.year == today.year && date.month == today.month
            }
            HistoryDateFilter.LAST_30_DAYS -> {
                val start = today.minusDays(29)
                !date.isBefore(start) && !date.isAfter(today)
            }
            HistoryDateFilter.CUSTOM -> {
                val start = customStart ?: return true
                val end = customEnd ?: start
                val normalizedStart = if (start.isAfter(end)) end else start
                val normalizedEnd = if (start.isAfter(end)) start else end
                !date.isBefore(normalizedStart) && !date.isAfter(normalizedEnd)
            }
        }
    }
}
