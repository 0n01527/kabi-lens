package com.signswipe.core.domain.stats

import com.signswipe.core.domain.learning.StreakPolicy
import com.signswipe.core.domain.model.CardProgress
import com.signswipe.core.domain.model.Category
import com.signswipe.core.domain.model.Sign
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.domain.model.Stats
import java.time.LocalDate

data class DayBar(val date: LocalDate, val count: Int, val isToday: Boolean, val height: Float)

data class TopicProgress(val category: Category, val total: Int, val mastered: Int, val learning: Int) {
    val masteredFraction: Float get() = mastered.toFloat() / total
    val learningFraction: Float get() = learning.toFloat() / total
}

data class ProgressStats(
    val streak: Int,
    val studied: Int,
    val mastered: Int,
    val week: List<DayBar>,
    val topics: List<TopicProgress>,
    /** v1.11 FR-190: the study calendar (this month unless another is asked for). */
    val month: CalendarMonth,
    /** v1.11 FR-191: the three signs answered right most often. */
    val podium: List<PodiumEntry> = emptyList(),
) {
    val isEmpty: Boolean get() = studied == 0
}

/** Port of the prototype's progress view (FR-70~73). */
object ProgressCalculator {
    fun compute(
        signs: List<Sign>,
        progress: Map<SignId, CardProgress>,
        stats: Stats,
        today: LocalDate,
        month: java.time.YearMonth = java.time.YearMonth.from(today),
    ): ProgressStats {
        val o = HomeSummaryCalculator.overall(signs, progress)
        val days = (6 downTo 0).map { k -> today.minusDays(k.toLong()) }
        val counts = days.map { stats.answersOn(it) }
        val max = maxOf(5, counts.maxOrNull() ?: 0) // HTML: Math.max(5, ...)
        val week = days.mapIndexed { i, d -> DayBar(d, counts[i], d == today, counts[i].toFloat() / max) }
        val topics = Category.entries.mapNotNull { c ->
            val all = signs.filter { it.category == c }
            if (all.isEmpty()) return@mapNotNull null
            val m = all.count { progress[it.id]?.mastered == true }
            val l = all.count { val p = progress[it.id]; p != null && p.isSeen && !p.mastered }
            TopicProgress(c, all.size, m, l)
        }
        return ProgressStats(
            StreakPolicy.displayStreak(stats, today), o.studied, o.mastered, week, topics,
            StudyCalendar.month(month, stats, today), StudyCalendar.podium(signs, progress),
        )
    }
}
