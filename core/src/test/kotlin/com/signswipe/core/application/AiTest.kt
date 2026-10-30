package com.signswipe.core.application

import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.scan.AiQuota
import com.signswipe.core.domain.scan.AiReading
import com.signswipe.core.domain.scan.AiUsage
import com.signswipe.core.domain.scan.ExplainResult
import com.signswipe.core.fakes.FakeClock
import com.signswipe.core.port.AiKeyStore
import com.signswipe.core.port.AiUsageRepository
import com.signswipe.core.port.SignExplainer
import kotlinx.coroutines.test.runTest
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class AiTest {
    private class Keys(var k: String? = "AIzaTestKey_0123456789abcdef") : AiKeyStore {
        override fun get() = k
        override fun set(key: String) { k = key }
        override fun clear() { k = null }
    }
    private class Usage(var u: AiUsage = AiUsage()) : AiUsageRepository {
        override suspend fun load() = u
        override suspend fun save(usage: AiUsage) { u = usage }
    }
    private val reading = AiReading("하늘라면", "haneul ramyeon", "Sky Ramen", "A ramen shop.")
    private val clock = FakeClock(LocalDateTime.of(2026, 10, 31, 9, 0))
    private val keys = Keys()
    private val usage = Usage()
    private var calls = 0
    private var next: ExplainResult = ExplainResult.Read(reading)
    private val ai = ExplainWithAi(SignExplainer { _, _, _ -> calls++; next }, keys, usage, clock, StateLock())
    private val photo = byteArrayOf(1, 2, 3)

    @Test fun `FR-181 five requests a day, then the limit, and a new day starts again`() = runTest {
        val shops = listOf("가", "나", "다", "라", "마")
        repeat(5) { i -> assertEquals(4 - i, assertIs<AiAnswer.Read>(ai(photo, listOf("${shops[i]}게"), Lang.EN)).remaining) }
        assertEquals(AiAnswer.LimitReached, ai(photo, listOf("새 간판"), Lang.EN))
        assertEquals(5, calls)
        clock.advanceDays(1)
        assertIs<AiAnswer.Read>(ai(photo, listOf("새 간판"), Lang.EN))
        assertEquals(6, calls)
        assertEquals(1, usage.u.used)
    }

    @Test fun `FR-181 the same sign is answered from the cache without a request, even at the limit`() = runTest {
        ai(photo, listOf("하늘 라면"), Lang.EN)
        val again = assertIs<AiAnswer.Read>(ai(photo, listOf("하늘라면 "), Lang.EN))
        assertTrue(again.cached)
        assertEquals(1, calls)
        assertEquals(4, again.remaining)
        listOf("가", "나", "다", "라").forEach { ai(photo, listOf("${it}게"), Lang.EN) }
        assertTrue(assertIs<AiAnswer.Read>(ai(photo, listOf("하늘라면"), Lang.EN)).cached)
        // another language is another answer
        assertEquals(AiAnswer.LimitReached, ai(photo, listOf("하늘라면"), Lang.JA))
    }

    @Test fun `FR-181 a request counts only when the service answered`() = runTest {
        next = ExplainResult.Failed(ExplainResult.Reason.NETWORK)
        assertEquals(5, assertIs<AiAnswer.Failed>(ai(photo, listOf("가"), Lang.EN)).remaining)
        next = ExplainResult.Failed(ExplainResult.Reason.KEY)
        assertEquals(5, assertIs<AiAnswer.Failed>(ai(photo, listOf("가"), Lang.EN)).remaining)
        next = ExplainResult.NoKorean
        assertEquals(4, assertIs<AiAnswer.NoKorean>(ai(photo, emptyList(), Lang.EN)).remaining)
    }

    @Test fun `FR-182 without a key nothing is sent`() = runTest {
        keys.k = null
        assertEquals(AiAnswer.NoKey, ai(photo, listOf("가"), Lang.EN))
        assertEquals(0, calls)
        assertFalse(GetAiStatus(keys, usage, clock)().hasKey)
    }

    @Test fun `FR-182 keys are trimmed, junk is refused, blank removes the key`() {
        val update = UpdateAiKey(keys)
        assertTrue(update("  AIzaSyD-abcdefghijklmnopqrstuvw  "))
        assertEquals("AIzaSyD-abcdefghijklmnopqrstuvw", keys.k)
        assertFalse(update("hello"))
        assertFalse(update("AIza Sy abcdefghijklmnopqrstuvwxyz"))
        assertTrue(update(""))
        assertEquals(null, keys.k)
    }

    @Test fun `FR-181 cache key keeps only Hangul and the language, and the cache stays small`() {
        assertEquals("en:하늘라면", AiQuota.cacheKey(listOf("하늘 라면", "OPEN 24"), "en"))
        assertEquals("", AiQuota.cacheKey(listOf("SALE"), "en"))
        assertEquals(5, AiQuota.remaining(AiUsage(LocalDate.of(2026, 10, 30), 5), LocalDate.of(2026, 10, 31)))
    }
}
