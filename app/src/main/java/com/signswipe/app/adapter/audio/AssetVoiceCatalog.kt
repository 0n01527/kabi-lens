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
 */
class AssetVoiceCatalog(private val assets: AssetManager) : VoiceCatalog {
    private class Manifest(val files: Map<String, String>, val speaker: String?, val model: String? = null)

    private val manifests = HashMap<Voice, Manifest>()

    @Synchronized
    private fun manifest(voice: Voice): Manifest = manifests.getOrPut(voice) {
        if (voice == Voice.DEVICE) return@getOrPut Manifest(emptyMap(), null)
        runCatching {
            val root = Json.parseToJsonElement(assets.open("voice/${voice.key}/manifest.json").bufferedReader().use { it.readText() }).jsonObject
            val files = (root["files"] as? JsonObject).orEmpty().mapNotNull { (k, v) ->
                runCatching { v.jsonPrimitive.content }.getOrNull()?.takeIf { it.isNotBlank() && '/' !in it }?.let { k to it }
            }.toMap()
            fun text(key: String) = runCatching { root[key]?.jsonPrimitive?.content }.getOrNull()?.takeIf { it.isNotBlank() }
            Manifest(files, text("voice"), text("model"))
        }.getOrDefault(Manifest(emptyMap(), null))
    }

    private fun files(voice: Voice) = manifest(voice).files

    override fun modelName(voice: Voice): String? = if (voice == Voice.DEVICE) null else manifest(voice).model

    override fun speakerName(voice: Voice): String? = when (voice) {
        Voice.DEVICE -> null
        Voice.TYPECAST -> manifest(voice).speaker ?: "필재"
        Voice.GEMINI -> manifest(voice).speaker ?: "Kore"
    }

    override fun isAvailable(voice: Voice) = voice == Voice.DEVICE || files(voice).isNotEmpty()

    override fun has(voice: Voice, text: String) = files(voice).containsKey(text)

    /** Asset path of the clip, or null. */
    fun path(voice: Voice, text: String): String? = files(voice)[text]?.let { "voice/${voice.key}/$it" }
}
