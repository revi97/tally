package com.rev.onenumber.util

import com.rev.onenumber.data.PaymentType
import com.rev.onenumber.data.SpendCategory
import com.rev.onenumber.data.SpendEntity
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class HistoryGroupingTest {
    private val istZone = ZoneId.of("Asia/Kolkata")

    @Test
    fun groupsSpendsIntoTodayYesterdayAndOlder() {
        val today = LocalDate.of(2026, 12, 16)
        val t1 = ZonedDateTime.of(2026, 12, 16, 13, 0, 0, 0, istZone).toInstant().toEpochMilli()
        val t2 = ZonedDateTime.of(2026, 12, 15, 19, 0, 0, 0, istZone).toInstant().toEpochMilli()
        val t3 = ZonedDateTime.of(2026, 12, 15, 10, 0, 0, 0, istZone).toInstant().toEpochMilli()
        val t4 = ZonedDateTime.of(2026, 12, 10, 8, 0, 0, 0, istZone).toInstant().toEpochMilli()

        val spends = listOf(
            SpendEntity(4L, 12_000L, SpendCategory.FOOD, PaymentType.UPI, t1),
            SpendEntity(3L, 9_000L, SpendCategory.TRAVEL, PaymentType.CASH, t2),
            SpendEntity(2L, 20_000L, SpendCategory.OTHER, PaymentType.DEBIT_CARD, t3),
            SpendEntity(1L, 50_000L, SpendCategory.SHOPPING, PaymentType.UPI, t4)
        )

        val groups = HistoryGrouping.groupByDay(spends, today, istZone)
        assertEquals(3, groups.size)
        assertEquals("Today", groups[0].header)
        assertEquals(1, groups[0].items.size)
        assertEquals("Yesterday", groups[1].header)
        assertEquals(2, groups[1].items.size)
        assertEquals("10 Dec", groups[2].header)
        assertEquals(1, groups[2].items.size)
    }
}
