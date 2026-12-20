package br.com.contasalfa.tools

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

internal const val DEFAULT_REMINDER_MINUTE = 9 * 60
internal const val REMINDER_MINUTE_KEY = "reminderMinute"

internal fun reminderAt(date: LocalDate, minute: Int, now: ZonedDateTime): ZonedDateTime {
    require(minute in 0 until 1440)
    return date.atTime(LocalTime.of(minute / 60, minute % 60)).atZone(now.zone)
}

internal fun nextReminder(now: ZonedDateTime, minute: Int): ZonedDateTime {
    val today = reminderAt(now.toLocalDate(), minute, now)
    return if (today.isAfter(now)) today else reminderAt(now.toLocalDate().plusDays(1), minute, now)
}
