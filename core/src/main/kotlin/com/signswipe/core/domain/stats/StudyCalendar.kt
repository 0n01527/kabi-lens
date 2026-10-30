package com.signswipe.core.domain.stats

import com.signswipe.core.domain.model.CardProgress
import com.signswipe.core.domain.model.Sign
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.domain.model.Stats
import java.time.LocalDate
import java.time.YearMonth

/** One calendar cell. studied = answered at least one card that day; done = finished a session (streak day). */
data class CalendarDay(val date: LocalDate, val count: Int, val done: Boolean, val isToday: Boolean, val isFuture: Boolean) {
    val studied: Boolean get() = count > 0 || done
}

/** v1.11 FR-190: a Monday-first month. leadingBlanks = empty cells before the 1st. */
data class CalendarMonth(
    val month: YearMonth,
    val leadingBlanks: Int,
    val days: List<CalendarDay>,
    val hasPrev: Boolean,
    val hasNext: Boolean,
) {
    val studiedDays: Int get() = days.count { it.studied }
}

/** v1.11 FR-191: a podium place — the sign and how often it was answered right. */
data class PodiumEntry(val id: SignId, val known: Int, val seen: Int)

object StudyCalendar {
    /** The calendar never goes past the current month; earlier months stay reachable (data is kept per day). */
    fun month(month: YearMonth, stats: Stats, today: LocalDate): CalendarMonth {
        val first = month.atDay(1)
        val days = (1..month.lengthOfMonth()).map { d ->
            val date = month.atDay(d)
            CalendarDay(date, stats.answersOn(date), date in stats.doneDays, date == today, date.isAfter(today))
        }
        return CalendarMonth(month, first.dayOfWeek.value - 1, days, hasPrev = true, hasNext = month.isBefore(YearMonth.from(today)))
    }

    /** Top 3 by correct answers; ties go to fewer misses, then content order. Signs never answered right are left out. */
    fun podium(signs: List<Sign>, progress: Map<SignId, CardProgress>, size: Int = 3): List<PodiumEntry> {
        val order = signs.withIndex().associate { it.value.id to it.index }
        return progress.entries
            .filter { it.value.known > 0 && it.key in order }
            .sortedWith(compareByDescending<Map.Entry<SignId, CardProgress>> { it.value.known }.thenBy { it.value.unknown }.thenBy { order.getValue(it.key) })
            .take(size)
            .map { PodiumEntry(it.key, it.value.known, it.value.seen) }
    }
}
