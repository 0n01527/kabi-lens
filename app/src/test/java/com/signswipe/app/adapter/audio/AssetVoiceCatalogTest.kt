package com.signswipe.app.adapter.audio

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.adapter.content.AssetContentRepository
import com.signswipe.core.domain.model.Voice
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AssetVoiceCatalogTest {
    private val assets = ApplicationProvider.getApplicationContext<Context>().assets
    private val catalog = AssetVoiceCatalog(assets)

    @Test fun `TC-A09 Gemini manifest has 약국 and the file is bundled`() {
        assertTrue(catalog.has(Voice.GEMINI, "약국"))
        val path = assertNotNull(catalog.path(Voice.GEMINI, "약국"))
        assets.open(path).use { assertTrue(it.read() >= 0) }
        assertEquals("Kore", catalog.speakerName(Voice.GEMINI))
    }

    @Test fun `every sign has a Gemini clip`() {
        val missing = AssetContentRepository(assets).signs().map { it.hangul }.filterNot { catalog.has(Voice.GEMINI, it) }
        assertEquals(emptyList(), missing)
    }

    @Test fun `a voice without a manifest is simply not downloaded`() {
        // Typecast clips come from tools/download_voices.bat on the developer machine.
        if (!catalog.isAvailable(Voice.TYPECAST)) {
            assertFalse(catalog.has(Voice.TYPECAST, "약국"))
            assertNull(catalog.path(Voice.TYPECAST, "약국"))
        }
        assertEquals("필재", catalog.speakerName(Voice.TYPECAST))
        assertTrue(catalog.isAvailable(Voice.DEVICE))
        assertFalse(catalog.has(Voice.DEVICE, "약국"))
    }

    @Test fun `SEC-02 a clip that was cut off or swapped is never played (falls back to the next voice)`() {
        val good = "intact clip".toByteArray()
        val hash = java.security.MessageDigest.getInstance("SHA-256").digest(good).joinToString("") { "%02x".format(it) }
        val manifest = """{"files":{"약국":"a.mp3","화장실":"b.mp3","편의점":"c.mp3"},"sha256":{"a.mp3":"$hash","b.mp3":"$hash"}}"""
        val files = mapOf(
            "voice/gemini/manifest.json" to manifest.toByteArray(),
            "voice/gemini/a.mp3" to good,
            "voice/gemini/b.mp3" to good.copyOf(4), // download cut off half-way
            "voice/gemini/c.mp3" to good,           // not listed in the hash table
        )
        val tampered = AssetVoiceCatalog { p -> java.io.ByteArrayInputStream(files[p] ?: throw java.io.FileNotFoundException(p)) }
        assertTrue(tampered.has(Voice.GEMINI, "약국"))
        assertFalse(tampered.has(Voice.GEMINI, "화장실"))
        assertNull(tampered.path(Voice.GEMINI, "화장실"))
        assertFalse(tampered.has(Voice.GEMINI, "편의점"))
    }

    @Test fun `SEC-02 bundled Gemini manifest carries a SHA-256 for every clip`() {
        val root = assets.open("voice/gemini/manifest.json").bufferedReader().use { it.readText() }
        val json = kotlinx.serialization.json.Json.parseToJsonElement(root).jsonObject
        val files = json.getValue("files").jsonObject.values.map { it.jsonPrimitive.content }.toSet()
        val hashes = json.getValue("sha256").jsonObject.keys
        assertEquals(files, hashes)
    }
}
