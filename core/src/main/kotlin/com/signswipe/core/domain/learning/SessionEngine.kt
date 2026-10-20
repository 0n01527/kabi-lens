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

    data class UndoResult(val session: Session, val id: com.signswipe.core.domain.model.SignId, val progress: CardProgress, val stats: Stats)

    /**
     * FR-38: revert the last answer (one step only). Port of the prototype's `undo`.
     * Returns null when there is nothing to undo.
     */
    fun undo(session: Session, stats: Stats): UndoResult? {
        val r = session.last ?: return null
        val queue = if (r.insertAt >= 0 && r.insertAt < session.queue.size) session.queue.toMutableList().apply { removeAt(r.insertAt) } else session.queue
        val results = if (r.previousResult == null) session.results - r.id else session.results + (r.id to r.previousResult)
        val missed = if (r.missedAdded) session.missed - r.id else session.missed
        val mastered = if (r.masteredAdded) {
            val i = session.mastered.lastIndexOf(r.id)
            if (i >= 0) session.mastered.toMutableList().apply { removeAt(i) } else session.mastered
        } else {
            session.mastered
        }
        val count = (session.seenCount[r.id] ?: 1) - 1
        val seenCount = if (count <= 0) session.seenCount - r.id else session.seenCount + (r.id to count)
        val restored = session.copy(
            queue = queue,
            index = r.index,
            flipped = false,
            results = results,
            seenCount = seenCount,
            missed = missed,
            mastered = mastered,
            last = null,
            combo = r.combo,
            best = r.best,
            enterFrom = if (r.answer == Answer.KNOWN) EnterFrom.RIGHT else EnterFrom.LEFT,
        )
        // HTML: days[L.day] = max(0, (days[L.day] || 1) - 1)
        val dayCount = ((stats.days[r.day] ?: 1) - 1).coerceAtLeast(0)
        val newStats = stats.copy(days = stats.days + (r.day to dayCount))
        return UndoResult(restored, r.id, r.snapshot, newStats)
    }

    /** FR-24: flip the top card (peek). */
    fun flip(session: Session): Session = if (session.isFinished) session else session.copy(flipped = !session.flipped)
}
