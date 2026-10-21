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
