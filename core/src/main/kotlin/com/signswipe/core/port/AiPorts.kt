package com.signswipe.core.port

import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.scan.AiUsage
import com.signswipe.core.domain.scan.ExplainResult

/** v1.10 FR-180: reads a sign photo with a cloud AI. The photo is sent only when the learner asks. */
fun interface SignExplainer {
    suspend fun explain(jpeg: ByteArray, lang: Lang, key: String): ExplainResult
}

/** v1.10 FR-182: the learner's own AI key, kept encrypted on the phone (never in the app, never in git). */
interface AiKeyStore {
    fun get(): String?
    fun set(key: String)
    fun clear()
}

/** v1.10 FR-181: today's AI request count and cached answers. */
interface AiUsageRepository {
    suspend fun load(): AiUsage
    suspend fun save(usage: AiUsage)
}
