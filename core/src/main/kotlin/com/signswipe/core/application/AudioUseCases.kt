package com.signswipe.core.application

import com.signswipe.core.domain.model.Voice
import com.signswipe.core.port.AppFlagsRepository
import com.signswipe.core.port.ClipPlayer
import com.signswipe.core.port.DeviceTts
import com.signswipe.core.port.PlayResult
import com.signswipe.core.port.VoiceCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicLong

sealed interface PronounceResult {
    data class Played(val voice: Voice) : PronounceResult

    /** Manual play, no Korean TTS, first time: show DLG-03. */
    data object NeedsTtsInstall : PronounceResult

    /** Manual play, no Korean TTS, already warned: toast. */
    data object TtsUnavailable : PronounceResult

    /** Auto play with sound off, or auto play that could not be voiced (stays silent). */
    data object Skipped : PronounceResult

    /** A newer request took over before this one finished. */
    data object Interrupted : PronounceResult
}

/**
 * FR-100~104: selected voice clip → device TTS fallback; manual plays ignore the sound switch, auto plays need sound and auto-play on.
 * A new request stops the previous one. [playing] drives the pulsing speak button.
 */
class Pronounce(
    private val settings: SettingsSource,
    private val catalog: VoiceCatalog,
    private val clips: ClipPlayer,
    private val tts: DeviceTts,
    private val flags: AppFlagsRepository,
    private val lock: StateLock,
) {
    private val _playing = MutableStateFlow(false)
    val playing: StateFlow<Boolean> = _playing.asStateFlow()
    private val generation = AtomicLong(0)

    /** The voice actually used: the chosen one if it has clips, else the first that does (HTML `curVoice`). */
    fun effectiveVoice(selected: Voice): Voice =
        if (selected == Voice.DEVICE || catalog.isAvailable(selected)) selected else Voice.entries.first { it == Voice.DEVICE || catalog.isAvailable(it) }

    suspend operator fun invoke(text: String, manual: Boolean): PronounceResult {
        val s = settings.current()
        if (!manual && (!s.sound || !s.autoPlay)) return PronounceResult.Skipped
        val gen = generation.incrementAndGet()
        stopAll()
        try {
            val voice = effectiveVoice(s.voice)
            if (voice != Voice.DEVICE && catalog.has(voice, text)) {
                _playing.value = true
                when (clips.play(voice, text, s.rate)) {
                    PlayResult.COMPLETED -> return PronounceResult.Played(voice)
                    PlayResult.STOPPED -> return PronounceResult.Interrupted
                    PlayResult.FAILED -> if (generation.get() != gen) return PronounceResult.Interrupted // fall through to TTS
                }
            }
            if (!tts.isKoreanAvailable()) {
                if (!manual) return PronounceResult.Skipped
                return lock.write {
                    val f = flags.load()
                    if (f.ttsWarned) {
                        PronounceResult.TtsUnavailable
                    } else {
                        flags.save(f.copy(ttsWarned = true))
                        PronounceResult.NeedsTtsInstall
                    }
                }
            }
            if (generation.get() != gen) return PronounceResult.Interrupted
            _playing.value = true
            return when (tts.speak(text, s.rate)) {
                PlayResult.STOPPED -> PronounceResult.Interrupted
                else -> PronounceResult.Played(Voice.DEVICE)
            }
        } finally {
            if (generation.get() == gen) _playing.value = false
        }
    }

    fun stop() {
        generation.incrementAndGet()
        stopAll()
        _playing.value = false
    }

    private fun stopAll() {
        clips.stop()
        tts.stop()
    }
}
