package com.rev.onenumber.util

import com.rev.onenumber.data.SpendEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class HistoryDayGroup(
    val header: String,
    val items: List<SpendEntity>
)

object HistoryGrouping {
    fun groupByDay(
        spends: List<SpendEntity>,
        today: LocalDate,
        zoneId: ZoneId
    ): List<HistoryDayGroup> {
        if (spends.isEmpty()) return emptyList()
        val grouped = LinkedHashMap<LocalDate, MutableList<SpendEntity>>()
        // Reuse the previous item's [dayStart, dayEnd) range because adjacent rows usually share a day.
        var cachedDate: LocalDate? = null
        var cachedStartMillis = Long.MIN_VALUE
        var cachedEndMillis = Long.MIN_VALUE
        var cachedBucket: MutableList<SpendEntity>? = null

        for (spend in spends) {
            val ts = spend.timestampMillis
            if (cachedBucket != null && ts in cachedStartMillis until cachedEndMillis) {
                cachedBucket.add(spend)
                continue
            }
            val date = Instant.ofEpochMilli(ts).atZone(zoneId).toLocalDate()
            cachedDate = date
            cachedStartMillis = date.atStartOfDay(zoneId).toInstant().toEpochMilli()
            cachedEndMillis = date.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
            val bucket = grouped.getOrPut(date) { mutableListOf() }
            cachedBucket = bucket
            bucket.add(spend)
        }
        return grouped.entries.map { (date, list) ->
            HistoryDayGroup(
                header = DateTimeUtils.formatGroupHeader(date, today),
                items = list
            )
        }
    }
}
