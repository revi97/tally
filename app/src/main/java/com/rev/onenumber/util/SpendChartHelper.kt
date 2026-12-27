package com.rev.onenumber.util

import com.rev.onenumber.data.EntryType
import com.rev.onenumber.data.SpendEntity
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class SpendBar(
    val label: String,
    val fullLabel: String,
    val amountPaise: Long
)

object SpendChartHelper {
    private val dayFullFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    private val monthShortFormatter = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)
    private val monthFullFormatter = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)

    fun buildDailyBars(
        spends: List<SpendEntity>,
        today: LocalDate,
        daysCount: Int = 14,
        zoneId: ZoneId = ZoneId.systemDefault(),
        localCurrencyCode: String? = null
    ): List<SpendBar> {
        val startDay = today.minusDays((daysCount - 1).toLong())
        val totalsByDay = HashMap<LocalDate, Long>()
        for (item in spends) {
            if (item.entryType != EntryType.SPEND) continue
            if (localCurrencyCode != null && item.effectiveLocalCurrency.code != localCurrencyCode) continue
            val day = DateTimeUtils.localDateOf(item.timestampMillis, zoneId)
            if (!day.isBefore(startDay) && !day.isAfter(today)) {
                totalsByDay[day] = (totalsByDay[day] ?: 0L) + item.amountPaise
            }
        }
        return (0 until daysCount).map { offset ->
            val day = startDay.plusDays(offset.toLong())
            SpendBar(
                label = day.dayOfMonth.toString(),
                fullLabel = day.format(dayFullFormatter),
                amountPaise = totalsByDay[day] ?: 0L
            )
        }
    }

    fun buildMonthlyBars(
        spends: List<SpendEntity>,
        today: LocalDate,
        monthsCount: Int = 6,
        zoneId: ZoneId = ZoneId.systemDefault(),
        localCurrencyCode: String? = null
    ): List<SpendBar> {
        val currentMonth = YearMonth.from(today)
        val startMonth = currentMonth.minusMonths((monthsCount - 1).toLong())
        val totalsByMonth = HashMap<YearMonth, Long>()
        for (item in spends) {
            if (item.entryType != EntryType.SPEND) continue
            if (localCurrencyCode != null && item.effectiveLocalCurrency.code != localCurrencyCode) continue
            val ym = YearMonth.from(DateTimeUtils.localDateOf(item.timestampMillis, zoneId))
            if (!ym.isBefore(startMonth) && !ym.isAfter(currentMonth)) {
                totalsByMonth[ym] = (totalsByMonth[ym] ?: 0L) + item.amountPaise
            }
        }
        return (0 until monthsCount).map { offset ->
            val ym = startMonth.plusMonths(offset.toLong())
            SpendBar(
                label = ym.format(monthShortFormatter),
                fullLabel = ym.format(monthFullFormatter),
                amountPaise = totalsByMonth[ym] ?: 0L
            )
        }
    }
}
