package com.signswipe.core.port

import com.signswipe.core.domain.model.Lang
import java.time.LocalTime

/** Per-app language of the platform (LR-01). current() is null when the app follows the system language. */
interface AppLocale {
    fun current(): Lang?
    fun apply(lang: Lang)
    fun deviceLanguageTags(): List<String>
}

/** Daily reminder scheduling (FR-89, FR-110~112). */
interface ReminderScheduler {
    fun schedule(at: LocalTime)
    fun cancel()
}

enum class SoundCue { KNOWN, UNKNOWN }

/** Haptic + short UI sounds after an answer (FR-29). */
interface Feedback {
    fun haptic()
    fun sound(cue: SoundCue)
}

/** Bundled pronunciation clips per voice (FR-100). Never streams. */
interface VoiceCatalog {
    /** The voice has at least one clip (otherwise its switch button is "not downloaded"). DEVICE is always available. */
    fun isAvailable(voice: com.signswipe.core.domain.model.Voice): Boolean

    fun has(voice: com.signswipe.core.domain.model.Voice, text: String): Boolean

    /** Speaker name shown under the voice button ("필재", "Kore"); null for the phone voice. */
    fun speakerName(voice: com.signswipe.core.domain.model.Voice): String? = null

    /** Model that generated the clips, for the credits ("gemini-3.1-flash-tts-preview"); null when unknown. */
    fun modelName(voice: com.signswipe.core.domain.model.Voice): String? = null
}

enum class PlayResult { COMPLETED, FAILED, STOPPED }

/** Plays one bundled clip and suspends until it ends. A new play or [stop] ends the current one with STOPPED. */
interface ClipPlayer {
    suspend fun play(voice: com.signswipe.core.domain.model.Voice, text: String, rate: Float): PlayResult
    fun stop()
}

/** The phone's own text-to-speech in Korean (FR-102/103). */
interface DeviceTts {
    suspend fun isKoreanAvailable(): Boolean
    suspend fun speak(text: String, rate: Float): PlayResult
    fun stop()
}
