package com.signswipe.core.domain.learning

import com.signswipe.core.domain.model.CardProgress

/**
 * Leitner boxes 0..5 and their review intervals (FR-31~33).
 * Numbers are copied from the prototype: `INTERVAL={0:0,1:0,2:1,3:3,4:7,5:21}`, `DAY=864e5`.
 */
object LeitnerPolicy {
    const val DAY_MILLIS = 86_400_000L
    const val MAX_BOX = 5
    private val INTERVAL_DAYS = intArrayOf(0, 0, 1, 3, 7, 21)

    fun intervalDays(box: Int): Int = INTERVAL_DAYS[box]

    data class KnownResult(val progress: CardProgress, val newlyMastered: Boolean)

    /** FR-32: "I can read". Peeking keeps the box (and never masters). */
    fun known(p: CardProgress, peeked: Boolean, now: Long): KnownResult {
        var box = p.box
        var mastered = p.mastered
        var newlyMastered = false
        if (!peeked) {
            if (box >= MAX_BOX) {
                mastered = true
                newlyMastered = true
            } else {
                box++
            }
        }
        val next = now + intervalDays(box) * DAY_MILLIS
        return KnownResult(p.copy(box = box, mastered = mastered, next = next, seen = p.seen + 1, known = p.known + 1), newlyMastered)
    }

    /** FR-33: "Not yet". Back to box 1, due immediately. */
    fun unknown(p: CardProgress, now: Long): CardProgress =
        p.copy(box = 1, mastered = false, next = now, seen = p.seen + 1, unknown = p.unknown + 1)
}
