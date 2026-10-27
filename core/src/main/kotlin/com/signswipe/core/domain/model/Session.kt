package com.signswipe.core.domain.model

/** Kind badge on a card: NEW, REVIEW, AGAIN (re-inserted after "Not yet"). FR-22. */
enum class CardKind { NEW, REVIEW, AGAIN }

data class QueueItem(val id: SignId, val kind: CardKind)

/** What kind of session to build (FR-35, FR-36). */
sealed interface SessionMode {
    /** Daily session from the active topics. */
    data object Normal : SessionMode

    /** One topic only (home topic tiles, progress topic rows). */
    data class Topic(val category: Category) : SessionMode

    /** "Practice anyway": seen cards, shuffled. */
    data object Practice : SessionMode

    /** "Practice these": the given saved signs, shuffled, any topic. */
    data class Saved(val ids: List<SignId>) : SessionMode

    /**
     * v1.3 (FR-131): a regional course — only the course's signs, any topic. Due cards come first like a
     * normal session; new cards keep the course order (specialties first, then the signs seen on the way).
     */
    data class Course(val courseId: String, val ids: List<SignId>) : SessionMode
}

enum class Answer { KNOWN, UNKNOWN }

/** Direction a card re-enters from after Undo (FR-38). */
enum class EnterFrom { BEHIND, LEFT, RIGHT }

/** Everything needed to revert the last answer (one step only). */
data class UndoRecord(
    val index: Int,
    val id: SignId,
    val snapshot: CardProgress,
    val insertAt: Int,
    val previousResult: Answer?,
    val missedAdded: Boolean,
    val masteredAdded: Boolean,
    val day: java.time.LocalDate,
    val answer: Answer,
    val combo: Int,
    val best: Int,
)

/** A running session (FR-20~39a). Immutable; [com.signswipe.core.domain.learning.SessionEngine] produces new values. */
data class Session(
    val queue: List<QueueItem>,
    val index: Int = 0,
    val flipped: Boolean = false,
    val results: Map<SignId, Answer> = emptyMap(),
    val seenCount: Map<SignId, Int> = emptyMap(),
    val missed: List<SignId> = emptyList(),
    val mastered: List<SignId> = emptyList(),
    val last: UndoRecord? = null,
    val hintsLeft: Int = HINT_CARDS,
    val combo: Int = 0,
    val best: Int = 0,
    val enterFrom: EnterFrom = EnterFrom.BEHIND,
) {
    val current: QueueItem? get() = queue.getOrNull(index)
    val isFinished: Boolean get() = index >= queue.size
    val remaining: Int get() = (queue.size - index).coerceAtLeast(0)
    val canUndo: Boolean get() = last != null

    /** Progress bar fraction, at least 4% so the bar is visible (HTML `Math.max(4, i/total*100)`). FR-20. */
    val progressFraction: Float get() = if (queue.isEmpty()) 0f else maxOf(0.04f, index.toFloat() / queue.size)

    companion object {
        /** FR-28: the gesture hint is shown for the first three cards. */
        const val HINT_CARDS = 3
    }
}

/** Feedback after an unpeeked "I can read" (FR-29). */
sealed interface Praise {
    /** index into session.flash.0..2 ("Nice!", "Great!", "You got it!") — same as the prototype `combo % 3`. */
    data class Message(val index: Int) : Praise

    /** "⚡ n in a row!" every third correct answer in a row. */
    data class Combo(val count: Int) : Praise
}
