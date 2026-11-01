package com.signswipe.core.domain.stats

import com.signswipe.core.domain.learning.QueueBuilder
import com.signswipe.core.domain.learning.Shuffler
import com.signswipe.core.domain.learning.StreakPolicy
import com.signswipe.core.domain.model.CardProgress
import com.signswipe.core.domain.model.Category
import com.signswipe.core.domain.model.Session
import com.signswipe.core.domain.model.SessionMode
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.domain.model.Sign
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.domain.model.Stats
import java.time.LocalDate
import kotlin.math.roundToInt

/** TODAY (QA Q-17): today's session is done but there is more to learn. */
enum class Greeting { FIRST, BACK, TODAY, DONE }

/** Hero card state (FR-14). */
sealed interface HeroMode {
    data class Start(val cards: Int, val reviews: Int, val news: Int, val minutes: Int) : HeroMode
    data class Continue(val cardsLeft: Int) : HeroMode
    data object Practice : HeroMode
}

data class WeekDay(val date: LocalDate, val done: Boolean, val isToday: Boolean)

/** mastered / learning / new over all signs (FR-15). */
data class Overall(val mastered: Int, val learning: Int, val fresh: Int) {
    val studied: Int get() = mastered + learning
}

data class HomeSummary(
    val greeting: Greeting,
    val streak: Int,
    val week: List<WeekDay>,
    val hero: HeroMode,
    val doneToday: Boolean,
    val previews: List<SignId>,
    val overall: Overall,
    val topicTiles: List<Category>,
)

/** Port of the prototype's `counts`, `overall` and the home view (FR-10~16). */
object HomeSummaryCalculator {
    /** FR-14: minutes ≈ cards × 0.3 (at least 1). */
    fun minutesFor(cards: Int): Int = maxOf(1, (cards * 0.3).roundToInt())

    fun overall(signs: List<Sign>, progress: Map<SignId, CardProgress>): Overall {
        var m = 0; var l = 0; var n = 0
        signs.forEach { s ->
            val p = progress[s.id]
            when {
                p == null || !p.isSeen -> n++
                p.mastered -> m++
                else -> l++
            }
        }
        return Overall(m, l, n)
    }

    /** Monday-first week containing [today] (FR-12). */
    fun week(today: LocalDate, doneDays: Set<LocalDate>): List<WeekDay> {
        val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
        return (0..6).map { k -> monday.plusDays(k.toLong()).let { WeekDay(it, it in doneDays, it == today) } }
    }

    fun compute(
        signs: List<Sign>,
        progress: Map<SignId, CardProgress>,
        stats: Stats,
        settings: Settings,
        session: Session?,
        now: Long,
        today: LocalDate,
        shuffler: Shuffler,
    ): HomeSummary {
        val topics = settings.topics.ifEmpty { Category.entries.toSet() }
        val pool = signs.filter { it.category in topics }
        val due = pool.count { (progress[it.id] ?: CardProgress()).isDue(now) }
        val unseen = pool.count { !(progress[it.id]?.isSeen ?: false) }
        val newc = minOf(QueueBuilder.MAX_NEW_PER_SESSION, unseen)
        val size = settings.sessionSize
        val total = minOf(size, due + minOf(newc, maxOf(0, size - due)))
        val allDone = due == 0 && newc == 0

        val greeting = when {
            allDone -> Greeting.DONE
            stats.lastDoneDay == today -> Greeting.TODAY
            stats.sessions > 0 -> Greeting.BACK
            else -> Greeting.FIRST
        }
        val hero = when {
            allDone -> HeroMode.Practice
            session != null -> HeroMode.Continue(session.remaining)
            else -> HeroMode.Start(total, due, newc, minutesFor(total))
        }
        val upcoming = session?.queue?.drop(session.index)?.map { it.id }
            ?: QueueBuilder(shuffler).build(SessionMode.Normal, signs, progress, settings.topics, size, now).map { it.id }
        val previews = upcoming.take(3).takeIf { it.size == 3 } ?: shuffler.shuffle(signs).take(3).map { it.id }

        return HomeSummary(
            greeting = greeting,
            streak = StreakPolicy.displayStreak(stats, today),
            week = week(today, stats.doneDays),
            hero = hero,
            doneToday = stats.lastDoneDay == today,
            previews = previews,
            overall = overall(signs, progress),
            topicTiles = Category.entries.toList(), // v1.11: all topics (the Progress topic list was removed)
        )
    }
}
