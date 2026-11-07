package com.signswipe.app.testing

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.signswipe.app.di.AppContainer
import com.signswipe.app.di.Overrides
import com.signswipe.core.domain.model.AppFlags
import com.signswipe.core.fakes.FakeAppLocale
import com.signswipe.core.fakes.FakeClock
import com.signswipe.core.fakes.FakeReminderScheduler
import com.signswipe.core.fakes.IdentityShuffle
import com.signswipe.core.fakes.InMemoryAppFlagsRepository
import com.signswipe.core.fakes.InMemoryProgressRepository
import com.signswipe.core.fakes.InMemorySessionRepository
import com.signswipe.core.fakes.InMemorySettingsRepository
import com.signswipe.core.fakes.InMemoryStatsRepository
import java.time.LocalDateTime

/** An AppContainer over real bundled content and in-memory state (no files), for UI tests. */
class TestContainer(onboardingDone: Boolean = true, splashMillis: Long = 1_000) {
    val clock = FakeClock(LocalDateTime.of(2026, 10, 21, 9, 0))
    val settings = InMemorySettingsRepository()
    val progress = InMemoryProgressRepository()
    val stats = InMemoryStatsRepository()
    val session = InMemorySessionRepository()
    val flags = InMemoryAppFlagsRepository(AppFlags(onboardingDone = onboardingDone))
    val locale = FakeAppLocale()
    val reminders = FakeReminderScheduler()
    val feedback = com.signswipe.core.fakes.FakeFeedback()
    val voices = com.signswipe.core.fakes.FakeVoiceCatalog(mapOf(com.signswipe.core.domain.model.Voice.GEMINI to setOf("약국", "화장실", "편의점", "명동역", "냉면")))
    val clips = com.signswipe.core.fakes.FakeClipPlayer()
    val tts = com.signswipe.core.fakes.FakeDeviceTts()
    /** What the fake camera OCR "reads" next (v1.5 FR-140). */
    var ocrLines: List<String> = emptyList()
    var ocrFails = false
    /** v1.17 FR-204: lines with their place on the photo; when set they win over [ocrLines]. */
    var ocrBoxes: List<com.signswipe.core.domain.scan.OcrLine>? = null
    val textReader = object : com.signswipe.app.adapter.ocr.TextReader {
        override suspend fun read(bitmap: android.graphics.Bitmap, rotationDegrees: Int): List<String> =
            readLines(bitmap, rotationDegrees).map { it.text }
        override suspend fun readLines(bitmap: android.graphics.Bitmap, rotationDegrees: Int): List<com.signswipe.core.domain.scan.OcrLine> =
            if (ocrFails) error("ocr failed") else ocrBoxes ?: ocrLines.map { com.signswipe.core.domain.scan.OcrLine(it) }
    }
    // v1.10 AI fakes: no real key store (Robolectric has no Android Keystore) and no network.
    val aiKeys = FakeAiKeys()
    val aiUsage = FakeAiUsage()
    var aiResult: com.signswipe.core.domain.scan.ExplainResult = com.signswipe.core.domain.scan.ExplainResult.NoKorean
    var aiCalls = 0
    val container = AppContainer(
        ApplicationProvider.getApplicationContext<Context>(),
        Overrides(
            clock = clock, random = IdentityShuffle, settings = settings, progress = progress, stats = stats, session = session,
            flags = flags, appLocale = locale, reminders = reminders, splashMillis = splashMillis, feedback = feedback,
            voices = voices, clips = clips, tts = tts, textReader = textReader,
            explainer = { _, _, _ -> aiCalls++; aiResult }, aiKeys = aiKeys, aiUsage = aiUsage,
        ),
    )
}

class FakeAiKeys : com.signswipe.core.port.AiKeyStore {
    var key: String? = null
    override fun get() = key
    override fun set(key: String) { this.key = key }
    override fun clear() { key = null }
}

class FakeAiUsage : com.signswipe.core.port.AiUsageRepository {
    var usage = com.signswipe.core.domain.scan.AiUsage()
    override suspend fun load() = usage
    override suspend fun save(usage: com.signswipe.core.domain.scan.AiUsage) { this.usage = usage }
}
