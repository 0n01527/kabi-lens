package com.signswipe.core.domain.learning

import com.signswipe.core.domain.model.CardKind
import com.signswipe.core.domain.model.CardProgress
import com.signswipe.core.domain.model.Category
import com.signswipe.core.domain.model.QueueItem
import com.signswipe.core.domain.model.SessionMode
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.fakes.IdentityShuffle
import com.signswipe.core.fakes.SeededRandom
import com.signswipe.core.fakes.TestSigns
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class QueueBuilderTest {
    private val now = 1_800_000_000_000L
    private val builder = QueueBuilder(IdentityShuffle)
    private fun id(s: String) = SignId(s)
    private fun ids(q: List<QueueItem>) = q.map { it.id.value }

    @Test fun `TC-L08 at most ten new cards per session`() {
        val signs = TestSigns.many(20)
        val q = builder.build(SessionMode.Normal, signs, emptyMap(), emptySet(), size = 15, now = now)
        assertEquals(10, q.size)
        assertTrue(q.all { it.kind == CardKind.NEW })
    }

    @Test fun `TC-L09 reviews first by next time, then new by difficulty and id`() {
        val signs = listOf(
            TestSigns.sign("a", difficulty = 3), TestSigns.sign("b", difficulty = 1), TestSigns.sign("c", difficulty = 2),
            TestSigns.sign("r1"), TestSigns.sign("r2"), TestSigns.sign("r3"), TestSigns.sign("d", difficulty = 1),
        )
        val progress = mapOf(
            id("r1") to CardProgress(box = 2, seen = 1, next = now - 10),
            id("r2") to CardProgress(box = 2, seen = 1, next = now - 30),
            id("r3") to CardProgress(box = 2, seen = 1, next = now - 20),
        )
        val q = builder.build(SessionMode.Normal, signs, progress, emptySet(), size = 5, now = now)
        assertEquals(listOf("r2", "r3", "r1", "b", "d"), ids(q))
        assertEquals(listOf(CardKind.REVIEW, CardKind.REVIEW, CardKind.REVIEW, CardKind.NEW, CardKind.NEW), q.map { it.kind })
    }

    @Test fun `TC-L10 reviews fill the whole session`() {
        val signs = TestSigns.many(14)
        val progress = signs.take(12).associate { it.id to CardProgress(box = 1, seen = 1, next = now) }
        val q = builder.build(SessionMode.Normal, signs, progress, emptySet(), size = 10, now = now)
        assertEquals(10, q.size)
        assertTrue(q.all { it.kind == CardKind.REVIEW })
    }

    @Test fun `TC-L11 future and mastered cards are excluded`() {
        val signs = listOf(TestSigns.sign("f"), TestSigns.sign("m"), TestSigns.sign("n"))
        val progress = mapOf(
            id("f") to CardProgress(box = 3, seen = 2, next = now + 1),
            id("m") to CardProgress(box = 5, seen = 6, next = 0, mastered = true),
        )
        assertEquals(listOf("n"), ids(builder.build(SessionMode.Normal, signs, progress, emptySet(), 10, now)))
    }

    @Test fun `TC-L12 active topics limit the pool, empty means all`() {
        val signs = TestSigns.many(14)
        val food = builder.build(SessionMode.Normal, signs, emptyMap(), setOf(Category.FOOD), 10, now)
        assertTrue(food.isNotEmpty() && food.all { s -> signs.first { it.id == s.id }.category == Category.FOOD })
        assertEquals(10, builder.build(SessionMode.Normal, signs, emptyMap(), emptySet(), 10, now).size)
    }

    @Test fun `TC-L13 topic study ignores the topics setting`() {
        val signs = TestSigns.many(14)
        val q = builder.build(SessionMode.Topic(Category.HEALTH), signs, emptyMap(), setOf(Category.FOOD), 10, now)
        assertTrue(q.isNotEmpty() && q.all { s -> signs.first { it.id == s.id }.category == Category.HEALTH })
    }

    @Test fun `TC-L14 practice uses seen cards only, shuffled, as reviews`() {
        val signs = TestSigns.many(10)
        val progress = signs.take(4).associate { it.id to CardProgress(box = 5, seen = 3, mastered = true) }
        val q = QueueBuilder(SeededRandom(7)).build(SessionMode.Practice, signs, progress, emptySet(), 10, now)
        assertEquals(4, q.size)
        assertEquals(signs.take(4).map { it.id }.toSet(), q.map { it.id }.toSet())
        assertTrue(q.all { it.kind == CardKind.REVIEW })
    }

    @Test fun `practice respects the active topics and the session size`() {
        val signs = TestSigns.many(20)
        val progress = signs.associate { it.id to CardProgress(box = 2, seen = 1, next = now + 99) }
        assertEquals(5, builder.build(SessionMode.Practice, signs, progress, emptySet(), 5, now).size)
        val food = builder.build(SessionMode.Practice, signs, progress, setOf(Category.FOOD), 15, now)
        assertTrue(food.all { s -> signs.first { it.id == s.id }.category == Category.FOOD })
    }

    @Test fun `TC-L15 saved practice uses the given ids in any topic, unseen ones are NEW`() {
        val signs = TestSigns.many(10)
        val chosen = listOf(signs[0].id, signs[3].id, signs[6].id)
        val progress = mapOf(signs[0].id to CardProgress(seen = 2, box = 2), signs[3].id to CardProgress(seen = 1, box = 1))
        val q = builder.build(SessionMode.Saved(chosen), signs, progress, setOf(Category.SIGHTS), 10, now)
        assertEquals(chosen.toSet(), q.map { it.id }.toSet())
        assertEquals(CardKind.NEW, q.first { it.id == signs[6].id }.kind)
        assertEquals(CardKind.REVIEW, q.first { it.id == signs[0].id }.kind)
    }

    @Test fun `TC-L16 nothing to study gives an empty queue`() {
        val signs = TestSigns.many(3)
        val progress = signs.associate { it.id to CardProgress(box = 5, seen = 6, mastered = true) }
        assertTrue(builder.build(SessionMode.Normal, signs, progress, emptySet(), 10, now).isEmpty())
        assertTrue(builder.build(SessionMode.Practice, signs, emptyMap(), emptySet(), 10, now).isEmpty())
    }

    @Test fun `TC-L17 equal difficulty is ordered by id`() {
        val signs = listOf(TestSigns.sign("s09"), TestSigns.sign("s02"), TestSigns.sign("s05"))
        assertEquals(listOf("s02", "s05", "s09"), ids(builder.build(SessionMode.Normal, signs, emptyMap(), emptySet(), 10, now)))
    }

    @Test fun `seeded shuffle is deterministic and a permutation`() {
        val r = SeededRandom(3)
        val a = r.shuffle((1..10).toList())
        assertEquals((1..10).toSet(), a.toSet())
        assertEquals(a, SeededRandom(3).shuffle((1..10).toList()))
    }

    @Test fun `review fix - zero or negative size never throws`() {
        val signs = TestSigns.many(5)
        assertTrue(builder.build(SessionMode.Normal, signs, emptyMap(), emptySet(), 0, now).isEmpty())
        assertTrue(builder.build(SessionMode.Practice, signs, emptyMap(), emptySet(), -3, now).isEmpty())
    }

    @Test fun `FR-131 course session walks every course stop in course order`() {
        val signs = listOf(
            TestSigns.sign("x", category = Category.FOOD), TestSigns.sign("l1", category = Category.LOCAL, difficulty = 3),
            TestSigns.sign("l2", category = Category.LOCAL, difficulty = 1), TestSigns.sign("t1", category = Category.TRANSPORT),
        )
        val progress = mapOf(id("t1") to CardProgress(box = 2, seen = 1, next = now - 5))
        val mode = SessionMode.Course("busan", listOf(id("l1"), id("l2"), id("t1")))
        // active topics are ignored for a course (FOOD only would otherwise hide the LOCAL signs)
        val q = builder.build(mode, signs, progress, setOf(Category.FOOD), size = 10, now = now)
        assertEquals(listOf("l1", "l2", "t1"), ids(q))
        assertEquals(listOf(CardKind.NEW, CardKind.NEW, CardKind.REVIEW), q.map { it.kind })
    }

    @Test fun `FR-131 a 12-stop course is not cut at 10 new cards, and already learned stops stay on the walk`() {
        val signs = (1..12).map { TestSigns.sign("c$it", category = Category.LOCAL) }
        val progress = mapOf(id("c5") to CardProgress(box = 4, seen = 3, next = now + 100_000))
        val q = builder.build(SessionMode.Course("jeju", signs.map { it.id }), signs, progress, emptySet(), size = 10, now = now)
        assertEquals((1..12).map { "c$it" }, ids(q))
        assertEquals(CardKind.REVIEW, q[4].kind)
    }
}

class QueueBuilderAgeTest {
    private val now = 1_800_000_000_000L
    private val builder = QueueBuilder(IdentityShuffle)

    @Test fun `FR-171 signs picked for the age range come first, in the profile order, then the usual order`() {
        val signs = listOf(TestSigns.sign("a", difficulty = 1), TestSigns.sign("b", difficulty = 1), TestSigns.sign("c", difficulty = 3), TestSigns.sign("d", difficulty = 2))
        val q = builder.build(SessionMode.Normal, signs, emptyMap(), emptySet(), size = 10, now = now, focus = listOf(SignId("c"), SignId("d")))
        assertEquals(listOf("c", "d", "a", "b"), q.map { it.id.value })
    }

    @Test fun `FR-171 reviews are never reordered by age, and an empty focus keeps the old order`() {
        val signs = listOf(TestSigns.sign("a", difficulty = 1), TestSigns.sign("r"), TestSigns.sign("c", difficulty = 3))
        val progress = mapOf(SignId("r") to CardProgress(box = 2, seen = 1, next = now - 5))
        val q = builder.build(SessionMode.Normal, signs, progress, emptySet(), size = 10, now = now, focus = listOf(SignId("c")))
        assertEquals(listOf("r", "c", "a"), q.map { it.id.value })
        assertEquals(listOf("r", "a", "c"), builder.build(SessionMode.Normal, signs, progress, emptySet(), size = 10, now = now).map { it.id.value })
    }
}
