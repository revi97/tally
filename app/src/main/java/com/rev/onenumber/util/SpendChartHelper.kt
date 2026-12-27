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
        val windowStartMs = startDay.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val windowEndMs = today.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val bucketBounds = LongArray(daysCount + 1)
        for (i in 0..daysCount) {
            bucketBounds[i] = startDay.plusDays(i.toLong()).atStartOfDay(zoneId).toInstant().toEpochMilli()
        }
        val bucketTotals = LongArray(daysCount)

        for (item in spends) {
            if (item.entryType != EntryType.SPEND) continue
            if (localCurrencyCode != null && item.effectiveLocalCurrency.code != localCurrencyCode) continue
            val ts = item.timestampMillis
            if (ts < windowStartMs || ts >= windowEndMs) continue
            val idx = findBucketIndex(ts, bucketBounds)
            if (idx >= 0) {
                bucketTotals[idx] += item.amountPaise
            }
        }
        return (0 until daysCount).map { offset ->
            val day = startDay.plusDays(offset.toLong())
            SpendBar(
                label = day.dayOfMonth.toString(),
                fullLabel = day.format(dayFullFormatter),
                amountPaise = bucketTotals[offset]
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
        val bucketBounds = LongArray(monthsCount + 1)
        for (i in 0..monthsCount) {
            bucketBounds[i] = startMonth.plusMonths(i.toLong()).atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        }
        val windowStartMs = bucketBounds[0]
        val windowEndMs = bucketBounds[monthsCount]
        val bucketTotals = LongArray(monthsCount)

        for (item in spends) {
            if (item.entryType != EntryType.SPEND) continue
            if (localCurrencyCode != null && item.effectiveLocalCurrency.code != localCurrencyCode) continue
            val ts = item.timestampMillis
            if (ts < windowStartMs || ts >= windowEndMs) continue
            val idx = findBucketIndex(ts, bucketBounds)
            if (idx >= 0) {
                bucketTotals[idx] += item.amountPaise
            }
        }
        return (0 until monthsCount).map { offset ->
            val ym = startMonth.plusMonths(offset.toLong())
            SpendBar(
                label = ym.format(monthShortFormatter),
                fullLabel = ym.format(monthFullFormatter),
                amountPaise = bucketTotals[offset]
            )
        }
    }

    private fun findBucketIndex(ts: Long, bounds: LongArray): Int {
        var lo = 0
        var hi = bounds.size - 2
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (ts < bounds[mid]) {
                hi = mid - 1
            } else if (ts >= bounds[mid + 1]) {
                lo = mid + 1
            } else {
                return mid
            }
        }
        return -1
    }
}
