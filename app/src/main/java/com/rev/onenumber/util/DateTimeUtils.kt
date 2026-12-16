package com.rev.onenumber.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object DateTimeUtils {
    private val sameYearFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    private val otherYearFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
    private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)

    fun startOfTodayMillis(date: LocalDate, zoneId: ZoneId): Long {
        return date.atStartOfDay(zoneId).toInstant().toEpochMilli()
    }

    fun startOfMonthMillis(date: LocalDate, zoneId: ZoneId): Long {
        return date.withDayOfMonth(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
    }

    fun localDateOf(timestampMillis: Long, zoneId: ZoneId): LocalDate {
        return Instant.ofEpochMilli(timestampMillis).atZone(zoneId).toLocalDate()
    }

    fun formatGroupHeader(
        date: LocalDate,
        today: LocalDate
    ): String {
        return when (date) {
            today -> "Today"
            today.minusDays(1) -> "Yesterday"
            else -> {
                if (date.year == today.year) {
                    date.format(sameYearFormatter)
                } else {
                    date.format(otherYearFormatter)
                }
            }
        }
    }

    fun formatTime(timestampMillis: Long, zoneId: ZoneId): String {
        return Instant.ofEpochMilli(timestampMillis).atZone(zoneId).format(timeFormatter)
    }
}
