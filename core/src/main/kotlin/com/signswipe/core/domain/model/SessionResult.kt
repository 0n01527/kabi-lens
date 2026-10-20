package com.signswipe.core.domain.model

/** Data for the result screen (FR-50~53). */
data class SessionResult(
    val read: Int,
    val notYet: Int,
    val mastered: Int,
    val best: Int,
    val missed: List<SignId>,
    val streakUp: Boolean,
    val streak: Int,
) {
    /** Rounded percentage; 0 when nothing was answered (no division by zero). */
    val accuracy: Int get() = Math.round(read * 100f / maxOf(1, read + notYet))

    /** FR-50: 70% or more is a "good" session (confetti). */
    val good: Boolean get() = accuracy >= GOOD_THRESHOLD

    companion object {
        const val GOOD_THRESHOLD = 70
    }
}
