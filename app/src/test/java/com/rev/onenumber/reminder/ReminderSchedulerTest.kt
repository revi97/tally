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

    @Test
    fun schedulesCustomReminderTimeSameDayAndNextDay() {
        val morning = ZonedDateTime.of(2026, 12, 16, 7, 15, 0, 0, istZone)
        assertEquals(
            75L,
            ReminderScheduler.calculateInitialDelayToNext(morning, hour = 8, minute = 30).toMinutes()
        )

        val evening = ZonedDateTime.of(2026, 12, 16, 22, 0, 0, 0, istZone)
        assertEquals(
            10L * 60L + 30L,
            ReminderScheduler.calculateInitialDelayToNext(evening, hour = 8, minute = 30).toMinutes()
        )
    }
}
