package com.signswipe.core.domain.learning

import com.signswipe.core.domain.model.Answer
import com.signswipe.core.domain.model.CardKind
import com.signswipe.core.domain.model.CardProgress
import com.signswipe.core.domain.model.EnterFrom
import com.signswipe.core.domain.model.Praise
import com.signswipe.core.domain.model.QueueItem
import com.signswipe.core.domain.model.Session
import com.signswipe.core.domain.model.Stats
import com.signswipe.core.domain.model.UndoRecord
import java.time.LocalDate

/**
 * Applies answers to a session (FR-32~34). Port of the prototype's `commitSwipe` (and `undo` in Phase 6).
 * Pure: takes values, returns new values.
 */
object SessionEngine {
    /** "Not yet" cards come back 5 cards later: inserted at index + 6 (HTML `s.i+6`). FR-33. */
    const val REINSERT_OFFSET = 6

    /** A card is shown at most twice per session. */
    const val MAX_APPEARANCES = 2

    data class Transition(
        val session: Session,
        val progress: CardProgress,
        val stats: Stats,
        val praise: Praise?,
    ) {
        val finished: Boolean get() = session.isFinished
    }

    fun answer(session: Session, progress: CardProgress, stats: Stats, answer: Answer, now: Long, today: LocalDate): Transition {
        // A late second tap after the last card must not crash: answering a finished session is a no-op.
        val item = session.current ?: return Transition(session, progress, stats, null)
        val id = item.id
        val peeked = session.flipped
        val seenCount = session.seenCount + (id to (session.seenCount[id] ?: 0) + 1)
        var queue = session.queue
        var missed = session.missed
        var mastered = session.mastered
        var insertAt = -1
        var missedAdded = false
        var masteredAdded = false
        val newProgress: CardProgress
        var combo = session.combo
        var best = session.best

        when (answer) {
            Answer.KNOWN -> {
                val r = LeitnerPolicy.known(progress, peeked, now)
                newProgress = r.progress
                if (r.newlyMastered) {
                    mastered = mastered + id
                    masteredAdded = true
                }
                combo = if (peeked) 0 else combo + 1
                best = maxOf(best, combo)
            }
            Answer.UNKNOWN -> {
                newProgress = LeitnerPolicy.unknown(progress, now)
                combo = 0
                if ((seenCount[id] ?: 0) < MAX_APPEARANCES) {
                    insertAt = minOf(session.index + REINSERT_OFFSET, queue.size)
                    queue = queue.toMutableList().apply { add(insertAt, QueueItem(id, CardKind.AGAIN)) }
                }
                if (id !in missed) {
                    missed = missed + id
                    missedAdded = true
                }
            }
        }

        val record = UndoRecord(
            index = session.index, id = id, snapshot = progress, insertAt = insertAt, previousResult = session.results[id],
            missedAdded = missedAdded, masteredAdded = masteredAdded, day = today, answer = answer,
            combo = session.combo, best = session.best,
        )
        val next = session.copy(
            queue = queue,
            index = session.index + 1,
            flipped = false,
            results = session.results + (id to answer),
            seenCount = seenCount,
            missed = missed,
            mastered = mastered,
            last = record,
            hintsLeft = (session.hintsLeft - 1).coerceAtLeast(0),
            combo = combo,
            best = best,
            enterFrom = EnterFrom.BEHIND,
        )
        val newStats = stats.copy(days = stats.days + (today to stats.answersOn(today) + 1))
        val praise = if (answer == Answer.KNOWN && !peeked) praiseFor(combo) else null
        return Transition(next, newProgress, newStats, praise)
    }

    /** HTML: `combo>=3 && combo%3===0` → combo flash, else message `combo%3`. */
    fun praiseFor(combo: Int): Praise = if (combo >= 3 && combo % 3 == 0) Praise.Combo(combo) else Praise.Message(combo % 3)

    /** FR-24: flip the top card (peek). */
    fun flip(session: Session): Session = if (session.isFinished) session else session.copy(flipped = !session.flipped)
}
