package com.signswipe.core.domain.learning

import com.signswipe.core.domain.model.Answer
import com.signswipe.core.domain.model.CardKind
import com.signswipe.core.domain.model.CardProgress
import com.signswipe.core.domain.model.QueueItem
import com.signswipe.core.domain.model.Session
import com.signswipe.core.domain.model.SessionMode
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.domain.model.Stats
import com.signswipe.core.fakes.SeededRandom
import com.signswipe.core.fakes.TestSigns
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertTrue

/** NFR-01 stand-in for a macro benchmark: the pure learning logic must stay far below a frame (avg < 1 ms). */
class PerformanceTest {
    private fun avgMicros(times: Int, block: () -> Unit): Double {
        repeat(200) { block() } // warm-up (JIT)
        val start = System.nanoTime()
        repeat(times) { block() }
        return (System.nanoTime() - start) / 1_000.0 / times
    }

    @Test fun `building a queue from 200 signs takes under 1 ms`() {
        val signs = TestSigns.many(200)
        val progress = signs.filterIndexed { i, _ -> i % 3 == 0 }.associate { it.id to CardProgress(box = 2, next = 0, seen = 3, known = 2, unknown = 1) }
        val qb = QueueBuilder(SeededRandom(7))
        val us = avgMicros(2_000) { qb.build(SessionMode.Normal, signs, progress, emptySet(), 15, 1_000_000) }
        assertTrue(us < 1_000, "queue build took $us µs")
    }

    @Test fun `answering a card takes under 1 ms`() {
        val s = Session(queue = (1..15).map { QueueItem(SignId("s%02d".format(it)), CardKind.NEW) })
        val us = avgMicros(5_000) { SessionEngine.answer(s, CardProgress(), Stats(), Answer.UNKNOWN, 1_000_000, LocalDate.of(2026, 10, 21)) }
        assertTrue(us < 1_000, "answer took $us µs")
    }
}
