package com.signswipe.core.domain.learning

import com.signswipe.core.domain.model.Answer
import com.signswipe.core.domain.model.CardKind
import com.signswipe.core.domain.model.CardProgress
import com.signswipe.core.domain.model.Praise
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

class SessionEngineTest {
    private val now = 1_800_000_000_000L
    private val today = LocalDate.of(2026, 10, 21)
    private fun session(n: Int, index: Int = 0) = Session(queue = (1..n).map { QueueItem(SignId("s$it"), CardKind.NEW) }, index = index)
    private fun step(s: Session, a: Answer, p: CardProgress = CardProgress(), st: Stats = Stats()) = SessionEngine.answer(s, p, st, a, now, today)
    private fun ids(s: Session) = s.queue.map { it.id.value }

    @Test fun `TC-S01 not-yet card is re-inserted five cards later as AGAIN`() {
        val t = step(session(10, index = 2), Answer.UNKNOWN)
        assertEquals(11, t.session.queue.size)
        assertEquals(QueueItem(SignId("s3"), CardKind.AGAIN), t.session.queue[8])
        assertEquals(3, t.session.index)
    }

    @Test fun `TC-S02 re-insertion never goes past the end`() {
        val t = step(session(10, index = 8), Answer.UNKNOWN)
        assertEquals("s9", ids(t.session).last())
        assertEquals(11, t.session.queue.size)
    }

    @Test fun `TC-S03 a card is shown at most twice`() {
        val first = step(session(3), Answer.UNKNOWN).session // s1 again at index 3
        val atAgain = first.copy(index = 3)
        val second = step(atAgain, Answer.UNKNOWN).session
        assertEquals(4, second.queue.size)
        assertEquals(2, second.seenCount[SignId("s1")])
    }

    @Test fun `TC-S04 a card enters the missed list once`() {
        val s1 = step(session(3), Answer.UNKNOWN).session
        val s2 = step(s1.copy(index = 3), Answer.UNKNOWN).session
        assertEquals(listOf(SignId("s1")), s2.missed)
        assertFalse(s2.last!!.missedAdded)
    }

    @Test fun `TC-S05 result is the last answer for a repeated card`() {
        val s1 = step(session(3), Answer.UNKNOWN).session
        val s2 = step(s1.copy(index = 3), Answer.KNOWN).session
        assertEquals(Answer.KNOWN, s2.results[SignId("s1")])
        assertEquals(Answer.UNKNOWN, s2.last!!.previousResult)
    }

    @Test fun `TC-S06 unpeeked known builds the combo and praises every third`() {
        var s = session(5).copy(combo = 2, best = 2)
        val t = step(s, Answer.KNOWN)
        assertEquals(3, t.session.combo)
        assertEquals(3, t.session.best)
        assertEquals(Praise.Combo(3), t.praise)
    }

    @Test fun `TC-S07 peeked known resets the combo and gives no praise`() {
        val t = step(session(5).copy(combo = 2, flipped = true), Answer.KNOWN)
        assertEquals(0, t.session.combo)
        assertNull(t.praise)
        assertFalse(t.session.flipped)
    }

    @Test fun `TC-S08 not yet resets combo but keeps best`() {
        val t = step(session(5).copy(combo = 4, best = 4), Answer.UNKNOWN)
        assertEquals(0, t.session.combo)
        assertEquals(4, t.session.best)
        assertNull(t.praise)
    }

    @Test fun `TC-S09 hints count down to zero and stop`() {
        var s = session(6)
        repeat(5) { s = step(s, Answer.KNOWN).session }
        assertEquals(0, s.hintsLeft)
    }

    @Test fun `TC-S10 answering the last card finishes the session`() {
        val t = step(session(2, index = 1), Answer.KNOWN)
        assertTrue(t.finished)
        assertNull(t.session.current)
    }

    @Test fun `TC-S11 every answer counts toward today`() {
        val t = step(session(3), Answer.KNOWN, st = Stats(days = mapOf(today to 4)))
        assertEquals(5, t.stats.answersOn(today))
    }

    @Test fun `TC-S12 the next card starts face up`() {
        val t = step(session(3).copy(flipped = true), Answer.UNKNOWN)
        assertFalse(t.session.flipped)
    }

    @Test fun `TC-S13 praise rotates exactly like the prototype`() {
        assertEquals(listOf(Praise.Message(1), Praise.Message(2), Praise.Combo(3), Praise.Message(1), Praise.Message(2), Praise.Combo(6)), (1..6).map { SessionEngine.praiseFor(it) })
    }

    @Test fun `known updates progress through the Leitner policy`() {
        val t = step(session(3), Answer.KNOWN, p = CardProgress(box = 5, seen = 5, known = 5))
        assertTrue(t.progress.mastered)
        assertEquals(listOf(SignId("s1")), t.session.mastered)
        assertTrue(t.session.last!!.masteredAdded)
    }

    @Test fun `undo record keeps the pre-answer snapshot`() {
        val before = CardProgress(box = 2, seen = 1, known = 1, next = 5)
        val t = step(session(3).copy(combo = 1, best = 2), Answer.UNKNOWN, p = before)
        val r = t.session.last!!
        assertEquals(before, r.snapshot)
        assertEquals(0, r.index)
        assertEquals(today, r.day)
        assertEquals(1, r.combo)
        assertEquals(2, r.best)
        assertEquals(3, r.insertAt) // index 0 + 6 clamped to the old queue size 3
        assertEquals(CardKind.AGAIN, t.session.queue[3].kind)
    }

    @Test fun `flip toggles and is ignored on a finished session`() {
        val s = session(2)
        assertTrue(SessionEngine.flip(s).flipped)
        assertFalse(SessionEngine.flip(SessionEngine.flip(s)).flipped)
        val done = s.copy(index = 2)
        assertEquals(done, SessionEngine.flip(done))
    }

    @Test fun `progress bar shows at least four percent`() {
        assertEquals(0.04f, session(10).progressFraction)
        assertEquals(0.5f, session(10, index = 5).progressFraction)
    }

    @Test fun `review fix - answering a finished session is a no-op`() {
        val done = session(2, index = 2)
        val t = step(done, Answer.KNOWN, st = Stats(days = mapOf(today to 3)))
        assertEquals(done, t.session)
        assertEquals(3, t.stats.answersOn(today))
        assertNull(t.praise)
    }
}
