package com.signswipe.core.domain.model

import java.time.LocalDate

/** Study statistics (FR-39, FR-70). days = answers per calendar day, doneDays = days with a finished session. */
data class Stats(
    val streak: Int = 0,
    val lastDoneDay: LocalDate? = null,
    val sessions: Int = 0,
    val days: Map<LocalDate, Int> = emptyMap(),
    val doneDays: Set<LocalDate> = emptySet(),
) {
    fun answersOn(day: LocalDate): Int = days[day] ?: 0
}
