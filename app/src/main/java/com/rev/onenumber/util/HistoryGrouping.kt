package com.rev.onenumber.util

import com.rev.onenumber.data.SpendEntity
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
        for (spend in spends) {
            val date = DateTimeUtils.localDateOf(spend.timestampMillis, zoneId)
            grouped.getOrPut(date) { mutableListOf() }.add(spend)
        }
        return grouped.entries.map { (date, list) ->
            HistoryDayGroup(
                header = DateTimeUtils.formatGroupHeader(date, today),
                items = list
            )
        }
    }
}
