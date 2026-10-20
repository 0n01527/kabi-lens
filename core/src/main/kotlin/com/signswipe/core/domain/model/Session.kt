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
}
