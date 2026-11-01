package com.signswipe.app.adapter.ai

import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.scan.AiReading
import com.signswipe.core.domain.scan.ExplainResult
import com.signswipe.core.port.SignExplainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64

/** One HTTPS POST: returns the status code and body, or throws IOException when nothing reached the server. */
fun interface HttpPost {
    fun post(url: String, headers: Map<String, String>, body: String): Pair<Int, String>
}

/**
 * v1.10 FR-180: reads a sign photo with Google Gemini (a small, cheap "flash-lite" model).
 * The key goes in a header (never in the URL, so it never lands in logs); the photo is sent once and not stored.
 */
class GeminiSignExplainer(
    private val http: HttpPost = UrlConnectionPost(),
    private val model: String = MODEL,
) : SignExplainer {

    override suspend fun explain(jpeg: ByteArray, lang: Lang, key: String): ExplainResult = withContext(Dispatchers.IO) {
        val (code, body) = try {
            http.post("$ENDPOINT/$model:generateContent", mapOf("x-goog-api-key" to key, "Content-Type" to "application/json"), request(jpeg, lang))
        } catch (_: IOException) {
            return@withContext ExplainResult.Failed(ExplainResult.Reason.NETWORK)
        }
        when (code) {
            200 -> parse(body)
            400, 401, 403 -> if ("API_KEY" in body || code != 400) ExplainResult.Failed(ExplainResult.Reason.KEY) else ExplainResult.Failed(ExplainResult.Reason.BAD_ANSWER)
            429, in 500..599 -> ExplainResult.Failed(ExplainResult.Reason.BUSY)
            else -> ExplainResult.Failed(ExplainResult.Reason.BAD_ANSWER)
        }
    }

    internal fun request(jpeg: ByteArray, lang: Lang): String = buildJsonObject {
        put("contents", buildJsonArray {
            add(buildJsonObject {
                put("parts", buildJsonArray {
                    add(buildJsonObject { put("text", prompt(lang)) })
                    add(buildJsonObject {
                        put("inline_data", buildJsonObject {
                            put("mime_type", "image/jpeg")
                            put("data", Base64.getEncoder().encodeToString(jpeg))
                        })
                    })
                })
            })
        })
        put("generationConfig", buildJsonObject {
            put("responseMimeType", "application/json")
            put("temperature", 0.2)
            put("maxOutputTokens", 700)
        })
    }.toString()

    internal fun parse(body: String): ExplainResult = runCatching {
        val root = json.parseToJsonElement(body).jsonObject
        // v1.16: newer models may put a "thought" part first — use the answer parts only
        val text = root["candidates"]!!.jsonArray[0].jsonObject["content"]!!.jsonObject["parts"]!!.jsonArray
            .map { it.jsonObject }
            .filter { (it["thought"] as? JsonPrimitive)?.content != "true" }
            .joinToString("") { (it["text"] as? JsonPrimitive)?.content.orEmpty() }
        val o = json.parseToJsonElement(text.trim().removePrefix("```json").removePrefix("```").removeSuffix("```")).jsonObject
        fun s(k: String) = (o[k] as? JsonPrimitive)?.content?.trim().orEmpty()
        val found = (o["found"] as? JsonPrimitive)?.content != "false"
        val hangul = s("hangul").filter { it in '가'..'힣' || it == ' ' }.trim()
        if (!found || hangul.isEmpty()) ExplainResult.NoKorean
        else {
            // v1.16 FR-203: all Korean texts it saw (Hangul, digits, spaces; lines without Hangul dropped), at most 12
            val lines = (o["lines"] as? kotlinx.serialization.json.JsonArray).orEmpty()
                .mapNotNull { (it as? JsonPrimitive)?.content?.filter { c -> c in '가'..'힣' || c == ' ' || c.isDigit() }?.trim()?.takeIf { t -> t.any { c -> c in '가'..'힣' } }?.take(40) }
                .take(12)
            ExplainResult.Read(AiReading(hangul.take(40), s("romanization").take(60), s("meaning").take(80), s("explanation").take(300), lines))
        }
    }.getOrElse { ExplainResult.Failed(ExplainResult.Reason.BAD_ANSWER) }

    private fun prompt(lang: Lang): String {
        val language = when (lang) { Lang.JA -> "Japanese"; Lang.ZH -> "Simplified Chinese"; Lang.ZH_TW -> "Traditional Chinese as written in Taiwan"; Lang.KO -> "Korean"; else -> "English" }
        return """You help a foreign traveller read Korean street signs. Look at the photo and find the main Korean sign text.
Read the letters exactly as written; do not guess a word that is not there.
Reply only with JSON: {"found": true, "hangul": "<the main Korean text>", "lines": ["<every Korean text on the signs, exactly as written>"], "romanization": "<Revised Romanization>", "meaning": "<short meaning in $language>", "explanation": "<one or two short sentences in $language: what the place is and what to do there>"}.
If there is no Korean text, reply {"found": false}. Never add anything else."""
    }

    companion object {
        const val ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models"
        /** Small, cheap vision model; the "latest" alias keeps working when Google retires a version. */
        const val MODEL = "gemini-flash-lite-latest"
        private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    }
}

/** HTTPS only: any other scheme is refused before a socket is opened. */
class UrlConnectionPost(private val timeoutMs: Int = 20_000) : HttpPost {
    override fun post(url: String, headers: Map<String, String>, body: String): Pair<Int, String> {
        require(url.startsWith("https://")) { "HTTPS only" }
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.connectTimeout = timeoutMs
            c.readTimeout = timeoutMs
            c.doOutput = true
            c.useCaches = false
            headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
            c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            return code to text
        } finally {
            c.disconnect()
        }
    }
}
