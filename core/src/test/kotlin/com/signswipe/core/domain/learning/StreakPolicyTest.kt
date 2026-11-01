package com.signswipe.core.domain.learning

import com.signswipe.core.domain.model.Answer
import com.signswipe.core.domain.model.CardKind
import com.signswipe.core.domain.model.QueueItem
import com.signswipe.core.domain.model.Session
import com.signswipe.core.domain.model.SessionResult
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.domain.model.Stats
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StreakPolicyTest {
    private val today = LocalDate.of(2026, 10, 21)

    @Test fun `TC-T01 first ever session starts a streak`() {
        val c = StreakPolicy.complete(Stats(), today)
        assertEquals(1, c.stats.streak)
        assertTrue(c.streakUp)
        assertEquals(today, c.stats.lastDoneDay)
        assertEquals(setOf(today), c.stats.doneDays)
        assertEquals(1, c.stats.sessions)
    }

    @Test fun `TC-T02 yesterday then today continues the streak`() {
        val c = StreakPolicy.complete(Stats(streak = 4, lastDoneDay = today.minusDays(1), sessions = 9), today)
        assertEquals(5, c.stats.streak)
        assertEquals(10, c.stats.sessions)
    }

    @Test fun `TC-T03 a missed day restarts at one`() {
        assertEquals(1, StreakPolicy.complete(Stats(streak = 7, lastDoneDay = today.minusDays(2)), today).stats.streak)
    }

    @Test fun `TC-T04 a second session on the same day only counts the session`() {
        val start = Stats(streak = 3, lastDoneDay = today, sessions = 5, doneDays = setOf(today))
        val c = StreakPolicy.complete(start, today)
        assertFalse(c.streakUp)
        assertEquals(3, c.stats.streak)
        assertEquals(6, c.stats.sessions)
    }

    @Test fun `finish builds the result from the session`() {
        val session = Session(
            queue = listOf(QueueItem(SignId("a"), CardKind.NEW), QueueItem(SignId("b"), CardKind.NEW)),
            index = 2,
            results = mapOf(SignId("a") to Answer.KNOWN, SignId("b") to Answer.UNKNOWN),
            missed = listOf(SignId("b")),
            mastered = listOf(SignId("a")),
            best = 1,
        )
        val (r, stats) = StreakPolicy.finish(session, Stats(), today)
        assertEquals(SessionResult(read = 1, notYet = 1, mastered = 1, best = 1, missed = listOf(SignId("b")), streakUp = true, streak = 1), r)
        assertEquals(1, stats.sessions)
    }

    /**
     * QA Q-19: a card missed once and read on its second showing counted as "Can read", so the result said
     * "Not yet 0" while the same screen listed that card under "Review these".
     */
    @Test fun `Q-19 a card missed once counts as not yet even if read the second time`() {
        val a = SignId("a")
        val b = SignId("b")
        val session = Session(
            queue = listOf(QueueItem(a, CardKind.NEW), QueueItem(b, CardKind.NEW), QueueItem(b, CardKind.AGAIN)),
            index = 3,
            results = mapOf(a to Answer.KNOWN, b to Answer.KNOWN), // last answer per card
            missed = listOf(b),
        )
        val (r, _) = StreakPolicy.finish(session, Stats(), today)
        assertEquals(1, r.read)
        assertEquals(1, r.notYet)
        assertEquals(r.missed.size, r.notYet, "the tile matches the review list")
    }

    @Test fun `TC-T07 TC-T08 seventy percent is good, sixty-seven is not`() {
        val good = SessionResult(7, 3, 0, 0, emptyList(), false, 0)
        assertEquals(70, good.accuracy)
        assertTrue(good.good)
        val meh = SessionResult(6, 3, 0, 0, emptyList(), false, 0)
        assertEquals(67, meh.accuracy)
        assertFalse(meh.good)
    }

    @Test fun `TC-T09 no answers means zero percent without dividing by zero`() {
        val r = SessionResult(0, 0, 0, 0, emptyList(), false, 0)
        assertEquals(0, r.accuracy)
        assertFalse(r.good)
    }

    @Test fun `rounding is half up like Math round`() {
        assertEquals(83, SessionResult(5, 1, 0, 0, emptyList(), false, 0).accuracy) // 83.33
        assertEquals(88, SessionResult(7, 1, 0, 0, emptyList(), false, 0).accuracy) // 87.5
    }

    @Test fun `displayed streak drops to zero once a day is missed`() {
        val s = Stats(streak = 5, lastDoneDay = today.minusDays(1))
        assertEquals(5, StreakPolicy.displayStreak(s, today))
        assertEquals(5, StreakPolicy.displayStreak(s.copy(lastDoneDay = today), today))
        assertEquals(0, StreakPolicy.displayStreak(s.copy(lastDoneDay = today.minusDays(2)), today))
        assertEquals(0, StreakPolicy.displayStreak(Stats(), today))
    }
}
