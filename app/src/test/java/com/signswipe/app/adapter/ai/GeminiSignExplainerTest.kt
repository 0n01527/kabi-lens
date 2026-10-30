package com.signswipe.app.adapter.ai

import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.scan.ExplainResult
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class GeminiSignExplainerTest {
    private var url = ""
    private var headers = emptyMap<String, String>()
    private var sent = ""
    private fun gemini(code: Int, body: String) = GeminiSignExplainer({ u, h, b -> url = u; headers = h; sent = b; code to body })
    private fun answer(json: String) = """{"candidates":[{"content":{"parts":[{"text":${kotlinx.serialization.json.JsonPrimitive(json)}}]}}]}"""
    private val key = "test-key-0123456789abcdefghij"

    @Test fun `FR-180 a sign is read, the key goes in a header and never in the URL`() = runTest {
        val r = gemini(200, answer("""{"found":true,"hangul":"하늘 라면","romanization":"haneul ramyeon","meaning":"Sky Ramen","explanation":"A ramen shop."}"""))
            .explain(byteArrayOf(1, 2, 3), Lang.JA, key)
        val reading = assertIs<ExplainResult.Read>(r).reading
        assertEquals("하늘 라면", reading.hangul)
        assertEquals("Sky Ramen", reading.meaning)
        assertTrue(url.startsWith("https://generativelanguage.googleapis.com/") && key !in url)
        assertEquals(key, headers["x-goog-api-key"])
        assertTrue("Japanese" in sent && "AQID" in sent, "prompt language and the photo (base64) are sent")
    }

    @Test fun `FR-180 no Korean, refused key, busy service, no connection and junk are told apart`() = runTest {
        assertEquals(ExplainResult.NoKorean, gemini(200, answer("""{"found":false}""")).explain(byteArrayOf(), Lang.EN, key))
        assertEquals(ExplainResult.NoKorean, gemini(200, answer("""{"found":true,"hangul":"SALE"}""")).explain(byteArrayOf(), Lang.EN, key))
        assertEquals(ExplainResult.Failed(ExplainResult.Reason.KEY), gemini(400, """{"error":{"status":"INVALID_ARGUMENT","details":[{"reason":"API_KEY_INVALID"}]}}""").explain(byteArrayOf(), Lang.EN, key))
        assertEquals(ExplainResult.Failed(ExplainResult.Reason.KEY), gemini(403, "{}").explain(byteArrayOf(), Lang.EN, key))
        assertEquals(ExplainResult.Failed(ExplainResult.Reason.BUSY), gemini(429, "{}").explain(byteArrayOf(), Lang.EN, key))
        assertEquals(ExplainResult.Failed(ExplainResult.Reason.BUSY), gemini(503, "{}").explain(byteArrayOf(), Lang.EN, key))
        assertEquals(ExplainResult.Failed(ExplainResult.Reason.BAD_ANSWER), gemini(200, "not json").explain(byteArrayOf(), Lang.EN, key))
        val offline = GeminiSignExplainer({ _, _, _ -> throw IOException("offline") })
        assertEquals(ExplainResult.Failed(ExplainResult.Reason.NETWORK), offline.explain(byteArrayOf(), Lang.EN, key))
    }

    @Test fun `SEC-05 the HTTP client refuses anything but HTTPS`() {
        val e = runCatching { UrlConnectionPost().post("http://example.com", emptyMap(), "") }.exceptionOrNull()
        assertIs<IllegalArgumentException>(e)
        assertFalse(GeminiSignExplainer.ENDPOINT.startsWith("http:"))
    }
}
