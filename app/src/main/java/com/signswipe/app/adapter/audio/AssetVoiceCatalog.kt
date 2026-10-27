package com.signswipe.app.adapter.audio

import android.content.res.AssetManager
import com.signswipe.core.domain.model.Voice
import com.signswipe.core.port.VoiceCatalog
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Reads `assets/voice/<voice>/manifest.json` ({"files": {"약국": "e0b1….mp3"}}) once per voice.
 * A missing or broken manifest just means the voice is not downloaded.
 *
 * Security (v1.3): voices are downloaded once on the developer's PC, sometimes over slow or unstable networks.
 * A cut-off or swapped file must never be played as if it were correct, so when the manifest carries
 * `"sha256": {"<file>": "<hex>"}` every clip is hashed once on first use and a clip whose hash does not match
 * is treated as missing — playback then falls back to the next voice / the phone's own TTS.
 */
class AssetVoiceCatalog(private val opener: (String) -> java.io.InputStream) : VoiceCatalog {
    constructor(assets: AssetManager) : this({ path: String -> assets.open(path) })

    private class Manifest(val files: Map<String, String>, val speaker: String?, val model: String? = null, val sha256: Map<String, String> = emptyMap())

    private val manifests = HashMap<Voice, Manifest>()

    @Synchronized
    private fun manifest(voice: Voice): Manifest = manifests.getOrPut(voice) {
        if (voice == Voice.DEVICE) return@getOrPut Manifest(emptyMap(), null)
        runCatching {
            val root = Json.parseToJsonElement(opener("voice/${voice.key}/manifest.json").bufferedReader().use { it.readText() }).jsonObject
            val files = (root["files"] as? JsonObject).orEmpty().mapNotNull { (k, v) ->
                runCatching { v.jsonPrimitive.content }.getOrNull()?.takeIf { it.isNotBlank() && '/' !in it }?.let { k to it }
            }.toMap()
            fun text(key: String) = runCatching { root[key]?.jsonPrimitive?.content }.getOrNull()?.takeIf { it.isNotBlank() }
            val hashes = (root["sha256"] as? JsonObject).orEmpty().mapNotNull { (k, v) ->
                runCatching { v.jsonPrimitive.content.lowercase() }.getOrNull()?.let { k to it }
            }.toMap()
            Manifest(files, text("voice"), text("model"), hashes)
        }.getOrDefault(Manifest(emptyMap(), null))
    }

    private fun files(voice: Voice) = manifest(voice).files

    private val verified = HashMap<String, Boolean>()

    /** True when the clip may be played: no hash list (older manifests), or its SHA-256 matches. */
    @Synchronized
    private fun intact(voice: Voice, file: String): Boolean {
        val expected = manifest(voice).sha256
        if (expected.isEmpty()) return true
        val want = expected[file] ?: return false
        return verified.getOrPut("${voice.key}/$file") {
            runCatching {
                val md = java.security.MessageDigest.getInstance("SHA-256")
                opener("voice/${voice.key}/$file").use { input ->
                    val buf = ByteArray(8192)
                    while (true) { val n = input.read(buf); if (n < 0) break; md.update(buf, 0, n) }
                }
                md.digest().joinToString("") { "%02x".format(it) } == want
            }.getOrDefault(false)
        }
    }

    override fun modelName(voice: Voice): String? = if (voice == Voice.DEVICE) null else manifest(voice).model

    override fun speakerName(voice: Voice): String? = when (voice) {
        Voice.DEVICE -> null
        Voice.TYPECAST -> manifest(voice).speaker ?: "필재"
        Voice.GEMINI -> manifest(voice).speaker ?: "Kore"
    }

    override fun isAvailable(voice: Voice) = voice == Voice.DEVICE || files(voice).isNotEmpty()

    override fun has(voice: Voice, text: String) = files(voice)[text]?.let { intact(voice, it) } ?: false

    /** Asset path of the clip, or null. */
    fun path(voice: Voice, text: String): String? = files(voice)[text]?.takeIf { intact(voice, it) }?.let { "voice/${voice.key}/$it" }
}
