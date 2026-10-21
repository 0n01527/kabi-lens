package com.signswipe.app.adapter.audio

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.adapter.content.AssetContentRepository
import com.signswipe.core.domain.model.Voice
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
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
}
