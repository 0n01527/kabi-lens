package com.signswipe.app.ui.audio

import com.signswipe.core.application.Pronounce
import com.signswipe.core.application.PronounceResult
import com.signswipe.core.application.SettingsChange
import com.signswipe.core.application.SettingsUpdate
import com.signswipe.core.application.UpdateSettings
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.domain.model.Voice
import com.signswipe.core.port.VoiceCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

sealed interface SpeakerEvent {
    /** DLG-03 (first manual play without a Korean voice). */
    data object NeedsTtsInstall : SpeakerEvent

    /** toast.noKoVoice */
    data object TtsUnavailable : SpeakerEvent
}

/** One button of the voice switch (FR-101). */
data class VoiceOption(val voice: Voice, val available: Boolean, val speaker: String?)

/**
 * Screen-side helper around [Pronounce] for SCR-21/22/31: one play at a time per screen, auto-play delays,
 * the voice switch and the DLG-03/toast events. Lives in a ViewModel's scope.
 */
class Speaker(
    private val pronounce: Pronounce,
    private val catalog: VoiceCatalog,
    private val updateSettings: UpdateSettings,
    private val scope: CoroutineScope,
) {
    val playing: StateFlow<Boolean> = pronounce.playing
    private val events = Channel<SpeakerEvent>(Channel.BUFFERED)
    val event = events.receiveAsFlow()
    private var job: Job? = null

    val options: List<VoiceOption> by lazy { Voice.entries.map { VoiceOption(it, catalog.isAvailable(it), catalog.speakerName(it)) } }

    fun effective(selected: Voice): Voice = pronounce.effectiveVoice(selected)

    /** Manual plays ignore the sound switch; auto plays (with [delayMs]: 300 flip / 280 sheet) respect it. */
    fun speak(text: String, manual: Boolean, delayMs: Long = 0) {
        job?.cancel()
        job = scope.launch {
            if (delayMs > 0) delay(delayMs)
            when (pronounce(text, manual)) {
                PronounceResult.NeedsTtsInstall -> events.send(SpeakerEvent.NeedsTtsInstall)
                PronounceResult.TtsUnavailable -> events.send(SpeakerEvent.TtsUnavailable)
                else -> Unit
            }
        }
    }

    /** FR-101: save the choice at once, then play [text] with it. Returns the saved settings (null if not possible). */
    suspend fun pick(voice: Voice, text: String): Settings? {
        if (!catalog.isAvailable(voice)) return null
        val saved = (updateSettings(SettingsChange.VoiceChoice(voice)) as? SettingsUpdate.Saved)?.settings ?: return null
        speak(text, manual = true)
        return saved
    }

    /** Leaving the card/screen: cut any sound and pending auto play. */
    fun stop() {
        job?.cancel()
        job = null
        pronounce.stop()
    }
}
