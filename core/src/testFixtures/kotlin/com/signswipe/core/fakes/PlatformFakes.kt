package com.signswipe.core.fakes

import com.signswipe.core.domain.model.Lang
import com.signswipe.core.port.AppLocale
import com.signswipe.core.port.ReminderScheduler
import java.time.LocalTime

class FakeReminderScheduler : ReminderScheduler {
    val scheduled = mutableListOf<LocalTime>()
    var cancels = 0
    override fun schedule(at: LocalTime) { scheduled += at }
    override fun cancel() { cancels++ }
}

class FakeAppLocale(var lang: Lang? = null, var device: List<String> = listOf("en-US")) : AppLocale {
    val applied = mutableListOf<Lang>()
    override fun current() = lang
    override fun apply(lang: Lang) { applied += lang; this.lang = lang }
    override fun deviceLanguageTags() = device
}

class FakeFeedback : com.signswipe.core.port.Feedback {
    var haptics = 0
    val sounds = mutableListOf<com.signswipe.core.port.SoundCue>()
    override fun haptic() { haptics++ }
    override fun sound(cue: com.signswipe.core.port.SoundCue) { sounds += cue }
}

class FakeVoiceCatalog(private val files: Map<com.signswipe.core.domain.model.Voice, Set<String>> = emptyMap()) : com.signswipe.core.port.VoiceCatalog {
    override fun isAvailable(voice: com.signswipe.core.domain.model.Voice) =
        voice == com.signswipe.core.domain.model.Voice.DEVICE || files[voice].orEmpty().isNotEmpty()

    override fun has(voice: com.signswipe.core.domain.model.Voice, text: String) = text in files[voice].orEmpty()

    override fun speakerName(voice: com.signswipe.core.domain.model.Voice) = when (voice) {
        com.signswipe.core.domain.model.Voice.TYPECAST -> "필재"
        com.signswipe.core.domain.model.Voice.GEMINI -> "Kore"
        com.signswipe.core.domain.model.Voice.DEVICE -> null
    }
}

/** Records plays; [result] is returned unless [hold] keeps the play running until [stop]. */
class FakeClipPlayer(var result: com.signswipe.core.port.PlayResult = com.signswipe.core.port.PlayResult.COMPLETED) : com.signswipe.core.port.ClipPlayer {
    val plays = mutableListOf<Triple<com.signswipe.core.domain.model.Voice, String, Float>>()
    var stops = 0
    var hold: kotlinx.coroutines.CompletableDeferred<com.signswipe.core.port.PlayResult>? = null

    override suspend fun play(voice: com.signswipe.core.domain.model.Voice, text: String, rate: Float): com.signswipe.core.port.PlayResult {
        plays += Triple(voice, text, rate)
        val h = hold ?: return result
        current = h
        return try { h.await() } finally { current = null }
    }

    private var current: kotlinx.coroutines.CompletableDeferred<com.signswipe.core.port.PlayResult>? = null

    override fun stop() {
        stops++
        current?.complete(com.signswipe.core.port.PlayResult.STOPPED)
    }
}

class FakeDeviceTts(var korean: Boolean = true) : com.signswipe.core.port.DeviceTts {
    val spoken = mutableListOf<Pair<String, Float>>()
    var stops = 0
    override suspend fun isKoreanAvailable() = korean
    override suspend fun speak(text: String, rate: Float): com.signswipe.core.port.PlayResult {
        spoken += text to rate
        return com.signswipe.core.port.PlayResult.COMPLETED
    }

    override fun stop() { stops++ }
}
