package com.lichsu.budget_tracker.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

data class DailyReminderSettings(
    val enabled: Boolean = false,
    val time: LocalTime = LocalTime.of(20, 0),
    val lastNotifiedDate: LocalDate? = null,
)

internal fun DailyReminderSettings.nextReminder(now: ZonedDateTime): Instant {
    val today = now.toLocalDate()
    val scheduledToday = today.atTime(time).atZone(now.zone)
    return if (today != lastNotifiedDate && scheduledToday.isAfter(now)) {
        scheduledToday.toInstant()
    } else {
        today.plusDays(1).atTime(time).atZone(now.zone).toInstant()
    }
}

internal fun DailyReminderSettings.isDue(now: ZonedDateTime, trigger: Instant): Boolean {
    val today = now.toLocalDate()
    return enabled && today != lastNotifiedDate && !trigger.isAfter(now.toInstant()) &&
        trigger == today.atTime(time).atZone(now.zone).toInstant()
}
