package com.signswipe.core.domain.stats

import com.signswipe.core.domain.model.CardProgress
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.domain.model.Stats
import com.signswipe.core.fakes.TestSigns
import java.time.LocalDate
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** v1.11 FR-190/191: the progress page shows a study calendar and the top-3 signs instead of bars and topic rows. */
class StudyCalendarTest {
    private val today = LocalDate.of(2026, 10, 21) // Wednesday
    private val signs = TestSigns.many(10)

    @Test fun `FR-190 a Monday-first month with blanks before the 1st and each day's answers`() {
        val stats = Stats(days = mapOf(LocalDate.of(2026, 10, 5) to 4, today to 2), doneDays = setOf(LocalDate.of(2026, 10, 5)))
        val m = StudyCalendar.month(YearMonth.of(2026, 10), stats, today)
        assertEquals(3, m.leadingBlanks) // 2026-10-01 is a Thursday
        assertEquals(31, m.days.size)
        val d5 = m.days[4]
        assertEquals(4, d5.count)
        assertTrue(d5.done)
        assertTrue(d5.studied)
        val d21 = m.days[20]
        assertTrue(d21.isToday)
        assertTrue(d21.studied) // answered today but no finished session yet still counts as studied
        assertFalse(d21.done)
        assertTrue(m.days[21].isFuture)
        assertEquals(2, m.studiedDays)
    }

    @Test fun `FR-190 next month is not offered past today, earlier months are`() {
        val m = StudyCalendar.month(YearMonth.of(2026, 10), Stats(), today)
        assertFalse(m.hasNext)
        assertTrue(m.hasPrev)
        assertTrue(StudyCalendar.month(YearMonth.of(2026, 9), Stats(), today).hasNext)
        assertEquals(0, StudyCalendar.month(YearMonth.of(2026, 6), Stats(), today).leadingBlanks) // 2026-06-01 is a Monday
    }

    @Test fun `FR-191 top three by correct answers, ties to fewer misses, then content order`() {
        val p = mapOf(
            signs[0].id to CardProgress(seen = 3, known = 3),
            signs[1].id to CardProgress(seen = 9, known = 6, unknown = 3),
            signs[2].id to CardProgress(seen = 4, known = 3, unknown = 1),
            signs[3].id to CardProgress(seen = 1, known = 1),
            signs[4].id to CardProgress(seen = 2, known = 0, unknown = 2),
        )
        val top = StudyCalendar.podium(signs, p)
        assertEquals(listOf(signs[1].id, signs[0].id, signs[2].id), top.map { it.id })
        assertEquals(listOf(6, 3, 3), top.map { it.known })
    }

    @Test fun `FR-191 signs never answered right stay off the podium`() {
        val p = mapOf(SignId("s001") to CardProgress(seen = 2, unknown = 2))
        assertTrue(StudyCalendar.podium(signs, p).isEmpty())
        assertEquals(1, StudyCalendar.podium(signs, mapOf(signs[2].id to CardProgress(seen = 1, known = 1))).size)
    }

    @Test fun `FR-190 progress stats carry this month and the podium`() {
        val s = ProgressCalculator.compute(signs, mapOf(signs[0].id to CardProgress(seen = 1, known = 1)), Stats(days = mapOf(today to 1)), today)
        assertEquals(YearMonth.of(2026, 10), s.month.month)
        assertEquals(signs[0].id, s.podium.single().id)
    }
}
