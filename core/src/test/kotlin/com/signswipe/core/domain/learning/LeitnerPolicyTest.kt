package com.signswipe.core.domain.learning

import com.signswipe.core.domain.model.CardProgress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LeitnerPolicyTest {
    private val now = 1_800_000_000_000L
    private val day = LeitnerPolicy.DAY_MILLIS

    @Test fun `TC-L01 new card known moves to box 1 due the same day`() {
        val r = LeitnerPolicy.known(CardProgress(), peeked = false, now = now)
        assertEquals(1, r.progress.box)
        assertEquals(now, r.progress.next)
        assertEquals(1, r.progress.seen)
        assertEquals(1, r.progress.known)
        assertFalse(r.newlyMastered)
    }

    @Test fun `TC-L02 TC-L03 intervals follow the prototype table`() {
        val expected = mapOf(1 to 1, 2 to 3, 3 to 7, 4 to 21) // from box -> days after moving up
        expected.forEach { (from, days) ->
            val r = LeitnerPolicy.known(CardProgress(box = from), peeked = false, now = now)
            assertEquals(from + 1, r.progress.box)
            assertEquals(now + days * day, r.progress.next, "from box $from")
        }
    }

    @Test fun `interval table matches HTML INTERVAL`() {
        assertEquals(listOf(0, 0, 1, 3, 7, 21), (0..5).map { LeitnerPolicy.intervalDays(it) })
    }

    @Test fun `TC-L04 box 5 known without peeking masters the card`() {
        val r = LeitnerPolicy.known(CardProgress(box = 5, seen = 5, known = 5), peeked = false, now = now)
        assertTrue(r.progress.mastered)
        assertTrue(r.newlyMastered)
        assertEquals(5, r.progress.box)
        assertEquals(now + 21 * day, r.progress.next)
    }

    @Test fun `mastered card known again is reported to the session mastered list like the prototype`() {
        val r = LeitnerPolicy.known(CardProgress(box = 5, mastered = true), peeked = false, now = now)
        assertTrue(r.progress.mastered)
        assertTrue(r.newlyMastered) // HTML pushes to the session mastered list whenever box>=5 and not peeked
    }

    @Test fun `TC-L05 peeked known keeps the box`() {
        val r = LeitnerPolicy.known(CardProgress(box = 3, seen = 2, known = 1), peeked = true, now = now)
        assertEquals(3, r.progress.box)
        assertEquals(now + 3 * day, r.progress.next)
        assertEquals(2, r.progress.known)
        assertEquals(3, r.progress.seen)
        assertFalse(r.newlyMastered)
    }

    @Test fun `peeked known at box 5 does not master`() {
        val r = LeitnerPolicy.known(CardProgress(box = 5), peeked = true, now = now)
        assertFalse(r.progress.mastered)
        assertFalse(r.newlyMastered)
    }

    @Test fun `TC-L06 unknown resets to box 1 due now`() {
        val p = LeitnerPolicy.unknown(CardProgress(box = 4, next = now + 99, seen = 4, unknown = 1), now = now)
        assertEquals(1, p.box)
        assertEquals(now, p.next)
        assertEquals(2, p.unknown)
        assertEquals(5, p.seen)
    }

    @Test fun `TC-L07 unknown un-masters the card`() {
        val p = LeitnerPolicy.unknown(CardProgress(box = 5, mastered = true), now = now)
        assertFalse(p.mastered)
        assertEquals(1, p.box)
    }

    @Test fun `saved flag is never touched by answers`() {
        val saved = CardProgress(saved = true, savedAt = 42)
        assertTrue(LeitnerPolicy.known(saved, false, now).progress.saved)
        assertEquals(42, LeitnerPolicy.unknown(saved, now).savedAt)
    }

    @Test fun `due means seen, not mastered, next reached`() {
        assertFalse(CardProgress().isDue(now))
        assertTrue(CardProgress(seen = 1, next = now).isDue(now))
        assertFalse(CardProgress(seen = 1, next = now + 1).isDue(now))
        assertFalse(CardProgress(seen = 1, next = 0, mastered = true).isDue(now))
    }
}
