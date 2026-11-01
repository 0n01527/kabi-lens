package com.signswipe.core.domain.stats

import com.signswipe.core.domain.model.CardKind
import com.signswipe.core.domain.model.CardProgress
import com.signswipe.core.domain.model.Category
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.QueueItem
import com.signswipe.core.domain.model.Session
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.domain.model.Stats
import com.signswipe.core.fakes.IdentityShuffle
import com.signswipe.core.fakes.TestSigns
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StatsCalculatorsTest {
    private val now = 1_800_000_000_000L
    private val today = LocalDate.of(2026, 10, 21) // Wednesday
    private val signs = TestSigns.many(20)
    private val settings = Settings(lang = Lang.EN)
    private fun home(progress: Map<SignId, CardProgress> = emptyMap(), stats: Stats = Stats(), session: Session? = null, s: Settings = settings) =
        HomeSummaryCalculator.compute(signs, progress, stats, s, session, now, today, IdentityShuffle)

    @Test fun `TC-T10 three reviews and many new cards`() {
        val progress = signs.take(3).associate { it.id to CardProgress(box = 1, seen = 1, next = now) }
        val h = home(progress, Stats(sessions = 1))
        assertEquals(HeroMode.Start(cards = 10, reviews = 3, news = 10, minutes = 3), h.hero)
        assertEquals(Greeting.BACK, h.greeting)
    }

    @Test fun `TC-T11 nothing due or new shows Practice and All caught up`() {
        val progress = signs.associate { it.id to CardProgress(box = 3, seen = 2, next = now + 1) }
        val h = home(progress)
        assertEquals(HeroMode.Practice, h.hero)
        assertEquals(Greeting.DONE, h.greeting)
    }

    /** QA Q-17: after today's session the home showed DONE TODAY and still asked "Ready for today's signs?". */
    @Test fun `Q-17 finished today but more to learn greets with today done`() {
        val h = home(stats = Stats(sessions = 1, lastDoneDay = today))
        assertTrue(h.doneToday)
        assertEquals(Greeting.TODAY, h.greeting)
    }

    @Test fun `Q-17 nothing left at all still says all caught up even when done today`() {
        val progress = signs.associate { it.id to CardProgress(box = 3, seen = 2, next = now + 1) }
        assertEquals(Greeting.DONE, home(progress, Stats(sessions = 1, lastDoneDay = today)).greeting)
    }

    @Test fun `first visit greeting`() {
        assertEquals(Greeting.FIRST, home().greeting)
    }

    @Test fun `TC-T12 a running session shows Continue with cards left and previews the next cards`() {
        val q = signs.take(6).map { QueueItem(it.id, CardKind.NEW) }
        val h = home(session = Session(q, index = 2))
        assertEquals(HeroMode.Continue(4), h.hero)
        assertEquals(q.drop(2).take(3).map { it.id }, h.previews)
    }

    @Test fun `previews fall back to three signs when fewer than three are queued`() {
        val q = listOf(QueueItem(signs[0].id, CardKind.NEW))
        assertEquals(3, home(session = Session(q)).previews.size)
    }

    @Test fun `start count respects a small session size`() {
        val h = home(s = settings.copy(sessionSize = 5))
        assertEquals(HeroMode.Start(5, 0, 10, 2), h.hero) // round(1.5) = 2 like Math.round
    }

    @Test fun `minutes is at least one`() {
        assertEquals(1, HomeSummaryCalculator.minutesFor(1))
        assertEquals(5, HomeSummaryCalculator.minutesFor(15)) // 4.5 → 5
    }

    @Test fun `TC-T13 week starts on Monday and marks today and done days`() {
        val w = HomeSummaryCalculator.week(today, setOf(today.minusDays(1)))
        assertEquals(DayOfWeek.MONDAY, w.first().date.dayOfWeek)
        assertEquals(7, w.size)
        assertTrue(w[2].isToday)
        assertTrue(w[1].done)
        assertFalse(w[2].done)
        assertEquals(DayOfWeek.MONDAY, HomeSummaryCalculator.week(LocalDate.of(2026, 10, 26), emptySet()).first().date.dayOfWeek)
        assertTrue(HomeSummaryCalculator.week(LocalDate.of(2026, 10, 25), emptySet()).last().isToday) // Sunday
    }

    @Test fun `done today badge and broken streak`() {
        val h = home(stats = Stats(streak = 4, lastDoneDay = today, doneDays = setOf(today)))
        assertTrue(h.doneToday)
        assertEquals(4, h.streak)
        assertEquals(0, home(stats = Stats(streak = 4, lastDoneDay = today.minusDays(3))).streak)
    }

    @Test fun `overall counts mastered, learning and new over all signs`() {
        val progress = mapOf(signs[0].id to CardProgress(box = 5, seen = 5, mastered = true), signs[1].id to CardProgress(box = 1, seen = 1), signs[2].id to CardProgress(saved = true))
        assertEquals(Overall(1, 1, 18), home(progress).overall)
    }

    @Test fun `topic tiles are every topic`() {
        assertEquals(Category.entries, home().topicTiles) // v1.11: every topic on home — Progress no longer lists them
    }

    @Test fun `TC-T14 week bars scale by max of five and the busiest day`() {
        val counts = listOf(0, 3, 0, 8, 0, 0, 2)
        val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
        val stats = Stats(days = days.zip(counts).toMap())
        val p = ProgressCalculator.compute(signs, mapOf(signs[0].id to CardProgress(seen = 1, box = 1)), stats, today)
        assertEquals(counts, p.week.map { it.count })
        assertEquals(1f, p.week[3].height)
        assertEquals(3f / 8f, p.week[1].height)
        assertTrue(p.week.last().isToday)
        val quiet = ProgressCalculator.compute(signs, emptyMap(), Stats(days = mapOf(today to 2)), today)
        assertEquals(2f / 5f, quiet.week.last().height)
    }

    @Test fun `TC-T15 topic progress fractions`() {
        val food = signs.filter { it.category == Category.FOOD }
        val progress = mapOf(food[0].id to CardProgress(box = 5, seen = 5, mastered = true), food[1].id to CardProgress(box = 1, seen = 1))
        val p = ProgressCalculator.compute(signs, progress, Stats(), today)
        val t = p.topics.first { it.category == Category.FOOD }
        assertEquals(food.size, t.total)
        assertEquals(1, t.mastered)
        assertEquals(1, t.learning)
        assertFalse(p.isEmpty)
        assertTrue(ProgressCalculator.compute(signs, emptyMap(), Stats(), today).isEmpty)
    }

    @Test fun `topics without signs are hidden`() {
        val onlyFood = listOf(TestSigns.sign("a", category = Category.FOOD))
        assertEquals(listOf(Category.FOOD), ProgressCalculator.compute(onlyFood, emptyMap(), Stats(), today).topics.map { it.category })
    }

    private val ko = listOf(TestSigns.sign("a", hangul = "카페"), TestSigns.sign("b", hangul = "약국", category = Category.HEALTH), TestSigns.sign("c", hangul = "김밥"))

    @Test fun `TC-V01 recent sort`() {
        val p = mapOf(SignId("a") to CardProgress(saved = true, savedAt = 1), SignId("b") to CardProgress(saved = true, savedAt = 3), SignId("c") to CardProgress(saved = true, savedAt = 2))
        assertEquals(listOf("b", "c", "a"), SavedQuery.query(ko, p, null, SavedSort.RECENT).items.map { it.id.value })
    }

    @Test fun `TC-V02 Hangul order`() {
        val p = ko.associate { it.id to CardProgress(saved = true) }
        assertEquals(listOf("김밥", "약국", "카페"), SavedQuery.query(ko, p, null, SavedSort.AZ).items.map { it.hangul })
    }

    @Test fun `TC-V03 hardest first with Hangul tie-break`() {
        val p = mapOf(SignId("a") to CardProgress(saved = true, unknown = 1), SignId("b") to CardProgress(saved = true, unknown = 4), SignId("c") to CardProgress(saved = true, unknown = 1))
        assertEquals(listOf("약국", "김밥", "카페"), SavedQuery.query(ko, p, null, SavedSort.HARD).items.map { it.hangul })
    }

    @Test fun `TC-V04 topic filter with no match keeps anySaved`() {
        val p = mapOf(SignId("b") to CardProgress(saved = true))
        val r = SavedQuery.query(ko, p, Category.FOOD, SavedSort.RECENT)
        assertTrue(r.items.isEmpty())
        assertTrue(r.anySaved)
        assertFalse(SavedQuery.query(ko, emptyMap(), null, SavedSort.RECENT).anySaved)
    }

    @Test fun `TC-V05 TC-V06 next review labels`() {
        val z = ZoneId.of("Asia/Seoul")
        val s = signs[0]
        assertEquals(NextReview.NotStudied, SignDetailCalculator.compute(s, null, now, z).next)
        assertEquals(NextReview.Today, SignDetailCalculator.compute(s, CardProgress(seen = 1, box = 1, next = now), now, z).next)
        assertEquals(NextReview.Mastered, SignDetailCalculator.compute(s, CardProgress(seen = 6, box = 5, mastered = true), now, z).next)
        val later = SignDetailCalculator.compute(s, CardProgress(seen = 1, box = 3, next = now + 3 * 86_400_000L), now, z).next
        assertTrue(later is NextReview.On)
    }
}
