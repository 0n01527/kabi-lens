package com.signswipe.core.domain.model

/** Learning state of one sign (FR-30). Immutable; change with copy. */
data class CardProgress(
    val box: Int = 0,
    val next: Long = 0,
    val seen: Int = 0,
    val known: Int = 0,
    val unknown: Int = 0,
    val mastered: Boolean = false,
    val saved: Boolean = false,
    val savedAt: Long = 0,
) {
    init {
        require(box in 0..5) { "box must be 0..5 (was $box)" }
    }

    val isSeen: Boolean get() = seen > 0

    /** Review is due: seen before, not mastered, and the next review time has come (HTML `counts`). */
    fun isDue(now: Long): Boolean = isSeen && !mastered && next <= now

    /** Accuracy 0..100 (rounded), 0 when never seen. FR-63. */
    val accuracyPercent: Int get() = if (seen == 0) 0 else Math.round(known * 100f / seen)
}
