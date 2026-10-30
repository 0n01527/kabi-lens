package com.signswipe.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.signswipe.app.R
import com.signswipe.app.ui.common.UiText
import com.signswipe.core.application.Pronounce
import com.signswipe.core.application.ResetProgress
import com.signswipe.core.application.SettingsChange
import com.signswipe.core.application.SettingsSource
import com.signswipe.core.application.SettingsUpdate
import com.signswipe.core.application.UpdateSettings
import com.signswipe.core.domain.model.Category
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.domain.model.Voice
import com.signswipe.core.port.VoiceCatalog
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** One entry of the voice picker (FR-87: only voices with clips). */
data class VoiceRow(val voice: Voice, val speaker: String?)

data class SettingsUiState(val settings: Settings, val voice: VoiceRow, val voices: List<VoiceRow>)

sealed interface SettingsEffect {
    data class Toast(val text: UiText) : SettingsEffect
}

/** SCR-50 / SCR-52 (FR-80~89, 93). Every change goes through [UpdateSettings] and is saved at once. */
class SettingsViewModel(
    private val source: SettingsSource,
    private val update: UpdateSettings,
    private val reset: ResetProgress,
    private val catalog: VoiceCatalog,
    private val pronounce: Pronounce?,
    private val sampleText: String,
) : ViewModel() {
    private val _state = MutableStateFlow<SettingsUiState?>(null)
    val state: StateFlow<SettingsUiState?> = _state.asStateFlow()
    private val effects = Channel<SettingsEffect>(Channel.BUFFERED)
    val effect = effects.receiveAsFlow()

    private val voices = Voice.entries.filter { catalog.isAvailable(it) }.map { VoiceRow(it, catalog.speakerName(it)) }

    fun load() {
        viewModelScope.launch { publish(source.current()) }
    }

    fun change(c: SettingsChange) {
        viewModelScope.launch {
            when (val r = update(c)) {
                is SettingsUpdate.Saved -> {
                    publish(r.settings)
                    when (c) {
                        is SettingsChange.Reminder -> if (c.on) toastReminder(r.settings)
                        is SettingsChange.ReminderTime -> if (r.settings.reminder) toastReminder(r.settings)
                        // Hear the new voice/speed right away (HTML plays the first sign; respects the sound switch).
                        is SettingsChange.VoiceChoice, is SettingsChange.Rate -> pronounce?.invoke(sampleText, manual = false)
                        is SettingsChange.Age -> if (c.group != com.signswipe.core.domain.model.AgeGroup.UNSET) effects.send(SettingsEffect.Toast(UiText.res(R.string.age_applied)))
                        else -> Unit
                    }
                }
                SettingsUpdate.LastTopic -> effects.send(SettingsEffect.Toast(UiText.res(R.string.toast_oneTopic)))
                SettingsUpdate.Invalid -> Unit
            }
        }
    }

    fun toggleTopic(c: Category) = change(SettingsChange.ToggleTopic(c))

    /** DLG-02 confirmed (FR-93). */
    fun resetProgress() {
        viewModelScope.launch {
            reset()
            effects.send(SettingsEffect.Toast(UiText.res(R.string.toast_reset)))
        }
    }

    override fun onCleared() {
        pronounce?.stop() // the voice/speed preview must not outlive the screen
    }

    private suspend fun toastReminder(s: Settings) =
        effects.send(SettingsEffect.Toast(UiText.res(R.string.toast_reminder, "%02d:%02d".format(s.reminderTime.hour, s.reminderTime.minute))))

    private fun publish(s: Settings) {
        val eff = pronounce?.effectiveVoice(s.voice) ?: s.voice
        _state.value = SettingsUiState(s, VoiceRow(eff, catalog.speakerName(eff)), voices)
    }
}
