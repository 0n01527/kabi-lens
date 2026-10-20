package com.signswipe.core.domain.learning

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Calendar day of an instant in the device time zone (FR-39b). */
object DayKey {
    fun of(epochMillis: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()
}
