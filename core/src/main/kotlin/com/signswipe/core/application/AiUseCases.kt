package com.signswipe.core.application

import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.scan.AiQuota
import com.signswipe.core.domain.scan.AiReading
import com.signswipe.core.domain.scan.ExplainResult
import com.signswipe.core.port.AiKeyStore
import com.signswipe.core.port.AiUsageRepository
import com.signswipe.core.port.Clock
import com.signswipe.core.port.SignExplainer
import com.signswipe.core.port.today

/** Outcome of an "Ask AI" tap (FR-180~182). */
sealed interface AiAnswer {
    /** [cached] = answered from today's cache, no request was made. */
    data class Read(
        val reading: AiReading,
        val remaining: Int,
        val cached: Boolean,
        /** v1.16 FR-203: bundled signs whose letters the AI read on the photo (a second, independent reading). */
        val matches: List<com.signswipe.core.domain.scan.ScanMatch> = emptyList(),
    ) : AiAnswer
    data class NoKorean(val remaining: Int) : AiAnswer
    data object NoKey : AiAnswer
    data object LimitReached : AiAnswer
    data class Failed(val reason: ExplainResult.Reason, val remaining: Int) : AiAnswer
}

/**
 * FR-180~182: asks the AI to read a photo, at most [AiQuota.LIMIT] times a day.
 * Saves credits three ways: the free on-device OCR runs first (the UI offers AI only when no bundled sign matched),
 * the same text is answered from the cache, and a request counts only when the service really answered.
 */
class ExplainWithAi(
    private val explainer: SignExplainer,
    private val keys: AiKeyStore,
    private val usage: AiUsageRepository,
    private val clock: Clock,
    private val lock: StateLock,
    /** v1.16 FR-203: when given, the AI's reading is matched against the bundled signs (verbatim hits only). */
    private val content: com.signswipe.core.port.ContentRepository? = null,
) {
    private fun signsIn(r: AiReading) = content?.let { c ->
        com.signswipe.core.domain.scan.SignMatcher.match(listOf(r.hangul) + r.lines, c.signs()).filter { it.exact }
    }.orEmpty()

    suspend operator fun invoke(jpeg: ByteArray, ocrLines: List<String>, lang: Lang): AiAnswer {
        val key = keys.get()?.takeIf { it.isNotBlank() } ?: return AiAnswer.NoKey
        val today = clock.today()
        val cacheKey = AiQuota.cacheKey(ocrLines, lang.code)
        val before = lock.write { AiQuota.today(usage.load(), today).also { usage.save(it) } }
        if (cacheKey.isNotEmpty()) before.cache[cacheKey]?.let { return AiAnswer.Read(it, AiQuota.remaining(before, today), cached = true, matches = signsIn(it)) }
        if (AiQuota.remaining(before, today) == 0) return AiAnswer.LimitReached

        val result = explainer.explain(jpeg, lang, key)
        val billed = result is ExplainResult.Read || result is ExplainResult.NoKorean
        val after = lock.write {
            val u = AiQuota.today(usage.load(), today)
            if (!billed) return@write u
            val cache = if (result is ExplainResult.Read && cacheKey.isNotEmpty()) (u.cache + (cacheKey to result.reading)).entries.toList().takeLast(AiQuota.CACHE_MAX).associate { it.key to it.value } else u.cache
            u.copy(used = u.used + 1, cache = cache).also { usage.save(it) }
        }
        val left = AiQuota.remaining(after, today)
        return when (result) {
            is ExplainResult.Read -> AiAnswer.Read(result.reading, left, cached = false, matches = signsIn(result.reading))
            ExplainResult.NoKorean -> AiAnswer.NoKorean(left)
            is ExplainResult.Failed -> AiAnswer.Failed(result.reason, left)
        }
    }
}

/** FR-181/182: what the scan and settings screens show — whether a key is set and how many requests are left today. */
data class AiStatus(val hasKey: Boolean, val remaining: Int, val limit: Int = AiQuota.LIMIT)

class GetAiStatus(private val keys: AiKeyStore, private val usage: AiUsageRepository, private val clock: Clock) {
    suspend operator fun invoke(): AiStatus = AiStatus(!keys.get().isNullOrBlank(), AiQuota.remaining(usage.load(), clock.today()))
}

/** FR-182: save or remove the learner's key. A key is trimmed; obviously wrong input is refused before any request. */
class UpdateAiKey(private val keys: AiKeyStore) {
    operator fun invoke(key: String?): Boolean {
        val k = key?.trim().orEmpty()
        if (k.isEmpty()) { keys.clear(); return true }
        if (k.length !in 20..100 || k.any { it.isWhitespace() }) return false
        keys.set(k)
        return true
    }
}
