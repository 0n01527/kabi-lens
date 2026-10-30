package com.signswipe.core.domain.learning

import com.signswipe.core.domain.model.CardKind
import com.signswipe.core.domain.model.CardProgress
import com.signswipe.core.domain.model.Category
import com.signswipe.core.domain.model.QueueItem
import com.signswipe.core.domain.model.SessionMode
import com.signswipe.core.domain.model.Sign
import com.signswipe.core.domain.model.SignId

/**
 * Builds the card queue for a session (FR-35, FR-36). Port of the prototype's `buildQueue`.
 * Shuffling is injected through the domain-level [Shuffler]; the RandomSource port extends it.
 */
class QueueBuilder(private val shuffle: Shuffler) {

    fun build(
        mode: SessionMode,
        signs: List<Sign>,
        progress: Map<SignId, CardProgress>,
        activeTopics: Set<Category>,
        size: Int,
        now: Long,
        focus: List<SignId> = emptyList(),
    ): List<QueueItem> {
        if (size <= 0) return emptyList()
        val p = { s: Sign -> progress[s.id] ?: CardProgress() }
        val topics: Set<Category> = when (mode) {
            is SessionMode.Topic -> setOf(mode.category)
            is SessionMode.Saved, is SessionMode.Course -> Category.entries.toSet()
            else -> activeTopics.ifEmpty { Category.entries.toSet() }
        }
        var pool = signs.filter { it.category in topics }
        val courseOrder = (mode as? SessionMode.Course)?.ids?.withIndex()?.associate { (i, id) -> id to i }
        if (courseOrder != null) pool = pool.filter { it.id in courseOrder }

        if (courseOrder != null) {
            // A course is a walk: every stop in the order you meet it on the street, not capped at 10 (FR-131).
            return pool.sortedBy { courseOrder.getValue(it.id) }.map { QueueItem(it.id, if (p(it).isSeen) CardKind.REVIEW else CardKind.NEW) }
        }

        if (mode is SessionMode.Saved || mode is SessionMode.Practice) {
            if (mode is SessionMode.Saved) pool = pool.filter { it.id in mode.ids.toSet() }
            val source = if (mode is SessionMode.Practice) pool.filter { p(it).isSeen } else pool
            return shuffle.shuffle(source).take(size).map { QueueItem(it.id, if (p(it).isSeen) CardKind.REVIEW else CardKind.NEW) }
        }

        val due = pool.filter { p(it).isDue(now) }.sortedBy { p(it).next }
        // v1.9 FR-171: signs picked for the learner's age range come first (in the profile's order), then the usual
        // easiest-first order. Reviews are never reordered: the forgetting curve wins over recommendations.
        val rank = focus.withIndex().associate { (i, id) -> id to i }
        val fresh = pool.filter { !p(it).isSeen }
            .sortedWith(compareBy<Sign> { rank[it.id] ?: Int.MAX_VALUE }.thenBy { it.difficulty }.thenBy { it.id.value })
        val queue = due.take(size).map { QueueItem(it.id, CardKind.REVIEW) }.toMutableList()
        val room = (size - queue.size).coerceIn(0, MAX_NEW_PER_SESSION)
        fresh.take(room).forEach { queue += QueueItem(it.id, CardKind.NEW) }
        return queue
    }

    companion object {
        /** FR-35: new cards per session are capped at 10. */
        const val MAX_NEW_PER_SESSION = 10
    }
}

/** Minimal shuffle capability the domain needs; the RandomSource port extends it. */
interface Shuffler {
    fun <T> shuffle(list: List<T>): List<T>
}
