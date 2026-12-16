package com.rev.onenumber.reminder

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderSchedulerTest {
    private val istZone = ZoneId.of("Asia/Kolkata")

    @Test
    fun schedulesSameDayWhenBefore9Pm() {
        val now = ZonedDateTime.of(2026, 12, 16, 19, 30, 0, 0, istZone)
        val delay = ReminderScheduler.calculateInitialDelayToNext9Pm(now)
        assertEquals(90L, delay.toMinutes())
    }

    @Test
    fun schedulesNextDayWhenAfter9Pm() {
        val now = ZonedDateTime.of(2026, 12, 16, 21, 15, 0, 0, istZone)
        val delay = ReminderScheduler.calculateInitialDelayToNext9Pm(now)
        assertEquals(23L * 60L + 45L, delay.toMinutes())
    }
}
