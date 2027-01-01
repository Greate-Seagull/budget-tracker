package com.lichsu.budget_tracker.domain

import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyReminderScheduleTest {
    private val settings = DailyReminderSettings(enabled = true)
    private val evening = ZonedDateTime.parse("2026-11-13T20:00+07:00[Asia/Ho_Chi_Minh]")

    @Test fun nextReminderUsesTodayBeforeTheChosenTime() {
        assertEquals(evening.toInstant(), settings.nextReminder(evening.minusMinutes(1)))
    }

    @Test fun nextReminderUsesTomorrowAtOrAfterTheChosenTime() {
        val tomorrow = evening.plusDays(1).toInstant()
        assertEquals(tomorrow, settings.nextReminder(evening))
        assertEquals(tomorrow, settings.nextReminder(evening.plusHours(1)))
    }

    @Test fun nextReminderKeepsTheLocalTimeWhenClocksChange() {
        val beforeChange = ZonedDateTime.parse("2026-03-07T21:00-05:00[America/New_York]")
        val expected = ZonedDateTime.parse("2026-03-08T20:00-04:00[America/New_York]")
        assertEquals(expected.toInstant(), settings.nextReminder(beforeChange))
    }

    @Test fun dueReminderCanArriveLateButAnOldScheduleIsIgnored() {
        val trigger = evening.toInstant()
        assertTrue(settings.isDue(evening.plusMinutes(40), trigger))
        assertFalse(settings.isDue(evening.minusMinutes(1), trigger))
        assertFalse(settings.isDue(evening.plusDays(1), trigger))
        assertFalse(settings.copy(time = evening.toLocalTime().plusHours(1)).isDue(evening, trigger))
    }

    @Test fun disabledOrAlreadyDeliveredReminderDoesNotNotify() {
        val trigger = evening.toInstant()
        val delivered = settings.copy(lastNotifiedDate = evening.toLocalDate())
        assertFalse(settings.copy(enabled = false).isDue(evening, trigger))
        assertFalse(delivered.isDue(evening, trigger))
        assertEquals(evening.plusDays(1).toInstant(), delivered.nextReminder(evening.minusHours(1)))
    }
}
