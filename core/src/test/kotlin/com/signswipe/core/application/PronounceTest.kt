package com.signswipe.core.application

import com.signswipe.core.domain.model.AppFlags
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.domain.model.Voice
import com.signswipe.core.fakes.FakeClipPlayer
import com.signswipe.core.fakes.FakeDeviceTts
import com.signswipe.core.fakes.FakeVoiceCatalog
import com.signswipe.core.fakes.InMemoryAppFlagsRepository
import com.signswipe.core.fakes.InMemorySettingsRepository
import com.signswipe.core.port.PlayResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PronounceTest {
    private val settingsRepo = InMemorySettingsRepository()
    private val flags = InMemoryAppFlagsRepository()
    private val clips = FakeClipPlayer()
    private val tts = FakeDeviceTts()
    private fun pronounce(
        voice: Voice = Voice.GEMINI,
        sound: Boolean = true,
        catalog: FakeVoiceCatalog = FakeVoiceCatalog(mapOf(Voice.GEMINI to setOf("약국"), Voice.TYPECAST to setOf("화장실"))),
    ): Pronounce {
        settingsRepo.value = Settings(lang = Lang.EN, voice = voice, sound = sound, rate = 0.75f)
        return Pronounce(SettingsSource(settingsRepo) { Lang.EN }, catalog, clips, tts, flags, StateLock())
    }

    @Test fun `TC-P01 chosen voice lacks the word - device TTS, not the other voice`() = runTest {
        val p = pronounce(Voice.TYPECAST)
        assertEquals(PronounceResult.Played(Voice.DEVICE), p("약국", manual = true))
        assertTrue(clips.plays.isEmpty())
        assertEquals(listOf("약국" to 0.75f), tts.spoken)
    }

    @Test fun `TC-P02 chosen voice has the clip`() = runTest {
        val p = pronounce(Voice.GEMINI)
        assertEquals(PronounceResult.Played(Voice.GEMINI), p("약국", manual = true))
        assertEquals(listOf(Triple(Voice.GEMINI, "약국", 0.75f)), clips.plays)
        assertTrue(tts.spoken.isEmpty())
    }

    @Test fun `TC-P03 a failing clip falls back to TTS`() = runTest {
        clips.result = PlayResult.FAILED
        val p = pronounce(Voice.GEMINI)
        assertEquals(PronounceResult.Played(Voice.DEVICE), p("약국", manual = true))
        assertEquals(1, tts.spoken.size)
    }

    @Test fun `TC-P04 TC-P05 no Korean TTS - dialog once, then toast`() = runTest {
        tts.korean = false
        val p = pronounce(Voice.DEVICE)
        assertEquals(PronounceResult.NeedsTtsInstall, p("약국", manual = true))
        assertTrue(flags.load().ttsWarned)
        assertEquals(PronounceResult.TtsUnavailable, p("약국", manual = true))
    }

    @Test fun `no Korean TTS on auto play stays silent and does not use up the warning`() = runTest {
        tts.korean = false
        val p = pronounce(Voice.DEVICE)
        assertEquals(PronounceResult.Skipped, p("약국", manual = false))
        assertEquals(AppFlags(), flags.load())
    }

    @Test fun `TC-P06 sound off skips auto play`() = runTest {
        val p = pronounce(sound = false)
        assertEquals(PronounceResult.Skipped, p("약국", manual = false))
        assertTrue(clips.plays.isEmpty() && tts.spoken.isEmpty())
    }

    @Test fun `auto play off skips auto play but not a tap`() = runTest {
        val p = pronounce()
        settingsRepo.value = settingsRepo.value!!.copy(autoPlay = false)
        assertEquals(PronounceResult.Skipped, p("약국", manual = false))
        assertEquals(PronounceResult.Played(Voice.GEMINI), p("약국", manual = true))
    }

    @Test fun `TC-P07 sound off still plays on a tap`() = runTest {
        val p = pronounce(sound = false)
        assertEquals(PronounceResult.Played(Voice.GEMINI), p("약국", manual = true))
    }

    @Test fun `TC-P08 a new request stops the one playing`() = runTest {
        val p = pronounce(Voice.GEMINI)
        clips.hold = CompletableDeferred()
        val first = async { p("약국", manual = true) }
        testScheduler.runCurrent()
        assertTrue(p.playing.value)
        clips.hold = null
        val second = p("약국", manual = true)
        assertEquals(PronounceResult.Interrupted, first.await())
        assertEquals(PronounceResult.Played(Voice.GEMINI), second)
        assertTrue(clips.stops >= 1 && tts.stops >= 1)
        assertFalse(p.playing.value)
    }

    @Test fun `playing is on only while sounding`() = runTest {
        val p = pronounce(Voice.GEMINI)
        val hold = CompletableDeferred<PlayResult>()
        clips.hold = hold
        val job = async { p("약국", manual = true) }
        testScheduler.runCurrent()
        assertTrue(p.playing.value)
        hold.complete(PlayResult.COMPLETED)
        job.await()
        assertFalse(p.playing.value)
    }

    @Test fun `stop silences and clears playing`() = runTest {
        val p = pronounce(Voice.GEMINI)
        clips.hold = CompletableDeferred()
        val job = async { p("약국", manual = true) }
        testScheduler.runCurrent()
        p.stop()
        assertEquals(PronounceResult.Interrupted, job.await())
        assertFalse(p.playing.value)
    }

    @Test fun `an unavailable chosen voice falls back to the first voice with clips`() {
        val p = pronounce(catalog = FakeVoiceCatalog(mapOf(Voice.GEMINI to setOf("약국"))))
        assertEquals(Voice.GEMINI, p.effectiveVoice(Voice.TYPECAST))
        assertEquals(Voice.DEVICE, pronounce(catalog = FakeVoiceCatalog()).effectiveVoice(Voice.GEMINI))
        assertEquals(Voice.DEVICE, p.effectiveVoice(Voice.DEVICE))
    }
}
