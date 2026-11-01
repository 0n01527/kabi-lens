package com.signswipe.core.domain.scan

import java.time.LocalDate

/** v1.10 (FR-180): what the AI read on a photo, written for the learner's language. */
data class AiReading(
    val hangul: String,
    val romanization: String,
    val meaning: String,
    val explanation: String,
    /** v1.16 FR-203: every Korean text the AI saw in the photo, so a bundled sign next to the main one is found too. */
    val lines: List<String> = emptyList(),
)

/** Answer of the AI port. Only [Read] and [NoKorean] mean the service actually answered (and billed) the request. */
sealed interface ExplainResult {
    data class Read(val reading: AiReading) : ExplainResult
    data object NoKorean : ExplainResult
    data class Failed(val reason: Reason) : ExplainResult

    enum class Reason {
        /** No connection / timeout: nothing reached the service. */
        NETWORK,
        /** The key was refused (401/403). */
        KEY,
        /** The service is busy or its own quota is used up (429/5xx). */
        BUSY,
        /** The answer could not be understood. */
        BAD_ANSWER,
    }
}

/**
 * v1.10 FR-181: a day's AI use — how many requests reached the service today and the answers already given
 * (keyed by the normalised text the phone read), so the same sign never costs a second request.
 */
data class AiUsage(val day: LocalDate? = null, val used: Int = 0, val cache: Map<String, AiReading> = emptyMap())

/** FR-181: at most [LIMIT] AI requests per local day; cached answers are free. */
object AiQuota {
    const val LIMIT = 5
    /** Cached answers kept at most, oldest dropped first. */
    const val CACHE_MAX = 50

    fun today(u: AiUsage, today: LocalDate): AiUsage = if (u.day == today) u else u.copy(day = today, used = 0)

    fun remaining(u: AiUsage, today: LocalDate): Int = (LIMIT - today(u, today).used).coerceAtLeast(0)

    /** Cache key: only the Hangul the phone read, without spaces, plus the answer language. Blank when nothing was read. */
    fun cacheKey(lines: List<String>, langCode: String): String {
        val hangul = lines.joinToString("").filter { it in '가'..'힣' }
        return if (hangul.isEmpty()) "" else "$langCode:$hangul"
    }
}
