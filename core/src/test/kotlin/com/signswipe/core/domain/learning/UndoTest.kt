package com.signswipe.core.domain.learning

import com.signswipe.core.domain.model.Answer
import com.signswipe.core.domain.model.CardKind
import com.signswipe.core.domain.model.CardProgress
import com.signswipe.core.domain.model.EnterFrom
import com.signswipe.core.domain.model.QueueItem
import com.signswipe.core.domain.model.Session
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.domain.model.Stats
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UndoTest {
    private val now = 1_800_000_000_000L
    private val today = LocalDate.of(2026, 10, 21)
    private val s1 = SignId("s1")
    private fun session(n: Int) = Session(queue = (1..n).map { QueueItem(SignId("s$it"), CardKind.NEW) })
    private fun answer(s: Session, a: Answer, p: CardProgress = CardProgress(), st: Stats = Stats(), day: LocalDate = today) =
        SessionEngine.answer(s, p, st, a, now, day)

    @Test fun `TC-U01 nothing to undo`() {
        val s = session(3)
        assertNull(SessionEngine.undo(s, Stats()))
        assertFalse(s.canUndo)
    }

    @Test fun `TC-U02 undo known restores progress, position and enters from the right`() {
        val before = CardProgress(box = 2, seen = 3, known = 2, next = 7)
        val t = answer(session(3), Answer.KNOWN, before)
        val u = SessionEngine.undo(t.session, t.stats)!!
        assertEquals(before, u.progress)
        assertEquals(s1, u.id)
        assertEquals(0, u.session.index)
        assertEquals(EnterFrom.RIGHT, u.session.enterFrom)
        assertTrue(u.session.results.isEmpty())
        assertTrue(u.session.seenCount.isEmpty())
    }

    @Test fun `TC-U03 undo not-yet removes the re-inserted card and the missed entry`() {
        val t = answer(session(10), Answer.UNKNOWN)
        assertEquals(11, t.session.queue.size)
        val u = SessionEngine.undo(t.session, t.stats)!!
        assertEquals(session(10).queue, u.session.queue)
        assertTrue(u.session.missed.isEmpty())
        assertEquals(EnterFrom.LEFT, u.session.enterFrom)
    }

    @Test fun `TC-U04 undo removes a fresh mastery`() {
        val t = answer(session(3), Answer.KNOWN, CardProgress(box = 5, seen = 5, known = 5))
        assertEquals(listOf(s1), t.session.mastered)
        val u = SessionEngine.undo(t.session, t.stats)!!
        assertTrue(u.session.mastered.isEmpty())
        assertFalse(u.progress.mastered)
    }

    @Test fun `TC-U05 undoing a second appearance restores the first result`() {
        val first = answer(session(3), Answer.UNKNOWN).session.copy(index = 3) // s1 AGAIN at the end
        val second = answer(first, Answer.KNOWN)
        val u = SessionEngine.undo(second.session, second.stats)!!
        assertEquals(Answer.UNKNOWN, u.session.results[s1])
        assertEquals(1, u.session.seenCount[s1])
        assertEquals(listOf(s1), u.session.missed) // added by the first answer, kept
    }

    @Test fun `TC-U06 only one step`() {
        val t = answer(session(3), Answer.KNOWN)
        val u = SessionEngine.undo(t.session, t.stats)!!
        assertNull(SessionEngine.undo(u.session, u.stats))
    }

    @Test fun `TC-U07 today's answer count goes back down but never below zero`() {
        val t = answer(session(3), Answer.KNOWN, st = Stats(days = mapOf(today to 4)))
        assertEquals(5, t.stats.answersOn(today))
        assertEquals(4, SessionEngine.undo(t.session, t.stats)!!.stats.answersOn(today))
        assertEquals(0, SessionEngine.undo(t.session, Stats())!!.stats.answersOn(today))
    }

    @Test fun `TC-U08 combo and best are restored`() {
        val t = answer(session(3).copy(combo = 2, best = 2), Answer.KNOWN)
        assertEquals(3, t.session.best)
        val u = SessionEngine.undo(t.session, t.stats)!!
        assertEquals(2, u.session.combo)
        assertEquals(2, u.session.best)
    }

    @Test fun `TC-U09 undo after midnight decrements the day the answer was counted on`() {
        val t = answer(session(3), Answer.KNOWN, st = Stats(days = mapOf(today to 1)))
        val tomorrow = today.plusDays(1)
        val stats = t.stats.copy(days = t.stats.days + (tomorrow to 3))
        val u = SessionEngine.undo(t.session, stats)!!
        assertEquals(1, u.stats.answersOn(today))
        assertEquals(3, u.stats.answersOn(tomorrow))
    }

    @Test fun `undo after a peeked answer starts face up`() {
        val t = answer(session(3).copy(flipped = true), Answer.KNOWN)
        assertFalse(SessionEngine.undo(t.session, t.stats)!!.session.flipped)
    }

    @Test fun `undo of the last card un-finishes the session`() {
        val t = answer(session(1), Answer.KNOWN)
        assertTrue(t.finished)
        val u = SessionEngine.undo(t.session, t.stats)!!
        assertFalse(u.session.isFinished)
    }
}
