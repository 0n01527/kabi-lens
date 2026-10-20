package com.signswipe.core.domain.reminder

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** FR-110~112: when the daily reminder fires next. */
object ReminderPolicy {
    /** Next occurrence of [at] strictly after [nowMillis] in [zone] (DST gaps are moved forward by java.time). */
    fun nextTrigger(nowMillis: Long, zone: ZoneId, at: LocalTime): ZonedDateTime {
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val today = ZonedDateTime.of(now.toLocalDate(), at, zone)
        return if (today.isAfter(now)) today else ZonedDateTime.of(now.toLocalDate().plusDays(1), at, zone)
    }

    /** FR-111: no reminder on a day the user already finished a session. */
    fun shouldNotify(lastDoneDay: LocalDate?, today: LocalDate): Boolean = lastDoneDay != today
}
