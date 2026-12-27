package com.rev.onenumber.util

import com.rev.onenumber.data.EntryType
import com.rev.onenumber.data.PaymentType
import com.rev.onenumber.data.SpendCategory
import com.rev.onenumber.data.SpendEntity
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class HistoryFilterHelperTest {
    private val istZone = ZoneId.of("Asia/Kolkata")
    private val today = LocalDate.of(2026, 12, 27)

    private fun ts(date: LocalDate, hour: Int): Long =
        ZonedDateTime.of(date.year, date.monthValue, date.dayOfMonth, hour, 0, 0, 0, istZone)
            .toInstant()
            .toEpochMilli()

    private val sampleSpends = listOf(
        SpendEntity(
            id = 1L,
            amountPaise = 12_000L, // ₹ 120 today UPI
            category = SpendCategory.OTHER,
            paymentType = PaymentType.UPI,
            timestampMillis = ts(today, 10),
            note = "Coffee"
        ),
        SpendEntity(
            id = 2L,
            amountPaise = 95_000L, // ₹ 950 3 days ago Debit card
            category = SpendCategory.OTHER,
            paymentType = PaymentType.DEBIT_CARD,
            timestampMillis = ts(today.minusDays(3), 18),
            note = "Groceries"
        ),
        SpendEntity(
            id = 3L,
            amountPaise = 45_000L, // ₹ 450 12 days ago (this month, outside last 7 days) Cash
            category = SpendCategory.OTHER,
            paymentType = PaymentType.CASH,
            timestampMillis = ts(today.minusDays(12), 14),
            note = "Cab"
        ),
        SpendEntity(
            id = 4L,
            amountPaise = 200_000L, // ₹ 2,000 previous month Credit card
            category = SpendCategory.OTHER,
            paymentType = PaymentType.CREDIT_CARD,
            timestampMillis = ts(LocalDate.of(2026, 11, 20), 20),
            note = "Flight",
            entryType = EntryType.SPEND
        )
    )

    @Test
    fun dateFiltersTodayLast7DaysThisMonthAndCustomRange() {
        val onlyToday = HistoryFilterHelper.filterAndSort(
            spends = sampleSpends,
            state = HistoryFilterState(dateFilter = HistoryDateFilter.TODAY),
            today = today,
            zoneId = istZone
        )
        assertEquals(listOf(1L), onlyToday.map { it.id })

        val onlyYesterday = HistoryFilterHelper.filterAndSort(
            spends = sampleSpends,
            state = HistoryFilterState(dateFilter = HistoryDateFilter.YESTERDAY),
            today = today,
            zoneId = istZone
        )
        assertEquals(emptyList<Long>(), onlyYesterday.map { it.id })

        val last7 = HistoryFilterHelper.filterAndSort(
            spends = sampleSpends,
            state = HistoryFilterState(dateFilter = HistoryDateFilter.LAST_7_DAYS),
            today = today,
            zoneId = istZone
        )
        assertEquals(listOf(1L, 2L), last7.map { it.id })

        val thisMonth = HistoryFilterHelper.filterAndSort(
            spends = sampleSpends,
            state = HistoryFilterState(dateFilter = HistoryDateFilter.THIS_MONTH),
            today = today,
            zoneId = istZone
        )
        assertEquals(listOf(1L, 2L, 3L), thisMonth.map { it.id })

        val last30 = HistoryFilterHelper.filterAndSort(
            spends = sampleSpends,
            state = HistoryFilterState(dateFilter = HistoryDateFilter.LAST_30_DAYS),
            today = today,
            zoneId = istZone
        )
        assertEquals(listOf(1L, 2L, 3L), last30.map { it.id })

        val custom = HistoryFilterHelper.filterAndSort(
            spends = sampleSpends,
            state = HistoryFilterState(
                dateFilter = HistoryDateFilter.CUSTOM,
                customStartDate = today.minusDays(15),
                customEndDate = today.minusDays(2)
            ),
            today = today,
            zoneId = istZone
        )
        assertEquals(listOf(2L, 3L), custom.map { it.id })
    }

    @Test
    fun paymentTypeFilterIsolatesSelectedMethod() {
        val debitOnly = HistoryFilterHelper.filterAndSort(
            spends = sampleSpends,
            state = HistoryFilterState(paymentFilter = PaymentType.DEBIT_CARD),
            today = today,
            zoneId = istZone
        )
        assertEquals(listOf(2L), debitOnly.map { it.id })

        val creditOnly = HistoryFilterHelper.filterAndSort(
            spends = sampleSpends,
            state = HistoryFilterState(paymentFilter = PaymentType.CREDIT_CARD),
            today = today,
            zoneId = istZone
        )
        assertEquals(listOf(4L), creditOnly.map { it.id })
    }

    @Test
    fun sortOrdersSupportNewestOldestHighestAndLowest() {
        val newest = HistoryFilterHelper.filterAndSort(
            spends = sampleSpends,
            state = HistoryFilterState(sortOrder = HistorySortOrder.NEWEST_FIRST),
            today = today,
            zoneId = istZone
        )
        assertEquals(listOf(1L, 2L, 3L, 4L), newest.map { it.id })

        val oldest = HistoryFilterHelper.filterAndSort(
            spends = sampleSpends,
            state = HistoryFilterState(sortOrder = HistorySortOrder.OLDEST_FIRST),
            today = today,
            zoneId = istZone
        )
        assertEquals(listOf(4L, 3L, 2L, 1L), oldest.map { it.id })

        val highest = HistoryFilterHelper.filterAndSort(
            spends = sampleSpends,
            state = HistoryFilterState(sortOrder = HistorySortOrder.HIGHEST_AMOUNT),
            today = today,
            zoneId = istZone
        )
        assertEquals(listOf(4L, 2L, 3L, 1L), highest.map { it.id })

        val lowest = HistoryFilterHelper.filterAndSort(
            spends = sampleSpends,
            state = HistoryFilterState(sortOrder = HistorySortOrder.LOWEST_AMOUNT),
            today = today,
            zoneId = istZone
        )
        assertEquals(listOf(1L, 3L, 2L, 4L), lowest.map { it.id })
    }

    @Test
    fun combinedFiltersAndDateChipLabelWorkTogether() {
        val state = HistoryFilterState(
            query = "coffee",
            dateFilter = HistoryDateFilter.CUSTOM,
            customStartDate = today.minusDays(2),
            customEndDate = today,
            paymentFilter = PaymentType.UPI,
            sortOrder = HistorySortOrder.LOWEST_AMOUNT
        )
        assertEquals("25 Dec – 27 Dec · 3 days", state.dateChipLabel())
        assertEquals("27 Dec · 1 day", HistoryFilterHelper.formatRangeSummary(today, null))
        assertEquals("Tap start & end date", HistoryFilterHelper.formatRangeSummary(null, null))
        val result = HistoryFilterHelper.filterAndSort(sampleSpends, state, today, istZone)
        assertEquals(listOf(1L), result.map { it.id })
    }
}
