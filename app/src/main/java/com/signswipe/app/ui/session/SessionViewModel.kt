package com.signswipe.app.ui.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.signswipe.core.application.AnswerCard
import com.signswipe.core.application.FinishSession
import com.signswipe.core.application.GetActiveSession
import com.signswipe.core.application.PeekCard
import com.signswipe.core.application.SettingsChange
import com.signswipe.core.application.SettingsSource
import com.signswipe.core.application.UndoLastAnswer
import com.signswipe.core.application.UpdateSettings
import com.signswipe.core.domain.model.Answer
import com.signswipe.core.domain.model.CardKind
import com.signswipe.core.domain.model.EnterFrom
import com.signswipe.core.domain.model.Praise
import com.signswipe.core.domain.model.Session
import com.signswipe.core.domain.model.SessionResult
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.domain.model.Sign
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.domain.swipe.DeckStack
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

data class SessionCard(val sign: Sign, val kind: CardKind)

data class SessionUiState(
    val top: SessionCard,
    val behind: List<SessionCard>,
    val flipped: Boolean,
    val index: Int,
    val total: Int,
    val progress: Float,
    val combo: Int,
    val hintsLeft: Int,
    val canUndo: Boolean,
    val enterFrom: EnterFrom,
    val settings: Settings,
)

sealed interface SessionAction {
    data class Swiped(val answer: Answer) : SessionAction
    data object Flip : SessionAction
    data object Undo : SessionAction
    data object ToggleSound : SessionAction

    /** The answer sheet was closed (Got it / scrim / drag / back). */
    data object SheetClosed : SessionAction

    /** ☆ on the answer sheet. */
    data object ToggleSave : SessionAction

    /** Speak button on the card back or the sheet (manual play, FR-102). */
    data object Speak : SessionAction

    /** Voice switch (FR-101). */
    data class PickVoice(val voice: com.signswipe.core.domain.model.Voice) : SessionAction
}

/** SCR-22: the sign being explained and its ☆ state. */
data class SheetState(val sign: Sign, val saved: Boolean)

sealed interface SessionEffect {
    data class Praised(val praise: Praise) : SessionEffect
    data class OpenSheet(val id: SignId) : SessionEffect
    data class Finished(val result: SessionResult) : SessionEffect
    data object Undone : SessionEffect
    data class SoundChanged(val on: Boolean) : SessionEffect
    data class SavedChanged(val saved: Boolean) : SessionEffect

    /** No running session (e.g. it was discarded): leave the screen. */
    data object Missing : SessionEffect
}

/** In-memory hand-off of the last result to the result screen. */
class LastResult {
    var value: SessionResult? = null
}

/** SCR-20/21 (FR-20~39a). Persists every change immediately through the use cases. */
class SessionViewModel(
    private val signs: List<Sign>,
    private val active: GetActiveSession,
    private val answer: AnswerCard,
    private val peek: PeekCard,
    private val undo: UndoLastAnswer,
    private val finish: FinishSession,
    private val settingsSource: SettingsSource,
    private val updateSettings: UpdateSettings,
    private val lastResult: LastResult,
    private val feedback: com.signswipe.core.port.Feedback? = null,
    private val signDetail: com.signswipe.core.application.GetSignDetail? = null,
    private val toggleSaved: com.signswipe.core.application.ToggleSaved? = null,
    pronounce: com.signswipe.core.application.Pronounce? = null,
    voices: com.signswipe.core.port.VoiceCatalog? = null,
) : ViewModel() {
    /** Audio for the card back and the sheet; null in tests that do not care. */
    val speaker: com.signswipe.app.ui.audio.Speaker? =
        if (pronounce != null && voices != null) com.signswipe.app.ui.audio.Speaker(pronounce, voices, updateSettings, viewModelScope) else null

    private val byId = signs.associateBy { it.id }
    private val _state = MutableStateFlow<SessionUiState?>(null)
    val state: StateFlow<SessionUiState?> = _state.asStateFlow()
    private val _sheet = MutableStateFlow<SheetState?>(null)
    val sheet: StateFlow<SheetState?> = _sheet.asStateFlow()
    private val effects = Channel<SessionEffect>(Channel.BUFFERED)
    val effect = effects.receiveAsFlow()
    private var settings: Settings? = null
    private var busy = false
    private var awaitingSheet = false
    private var finishAfterSheet = false

    fun load() {
        viewModelScope.launch {
            settings = settingsSource.current()
            val s = active()
            when {
                s != null -> publish(s)
                // The app was closed on the last answer sheet: show that session's result now.
                else -> finish()?.let { lastResult.value = it; effects.send(SessionEffect.Finished(it)) } ?: effects.send(SessionEffect.Missing)
            }
        }
    }

    fun onAction(a: SessionAction) {
        when (a) {
            is SessionAction.Swiped -> act { swipe(a.answer) }
            SessionAction.Flip -> act {
                peek()?.let { s ->
                    publish(s)
                    // FR-24: flipping to the back auto-plays after 0.3 s; flipping back cuts it.
                    val top = _state.value?.top?.sign
                    if (s.flipped && top != null) speaker?.speak(top.hangul, manual = false, delayMs = 300) else speaker?.stop()
                }
            }
            SessionAction.Speak -> {
                val text = _sheet.value?.sign?.hangul ?: _state.value?.top?.sign?.hangul
                if (text != null) speaker?.speak(text, manual = true)
            }
            is SessionAction.PickVoice -> act {
                val text = _sheet.value?.sign?.hangul ?: _state.value?.top?.sign?.hangul ?: return@act
                speaker?.pick(a.voice, text)?.let { saved ->
                    settings = saved
                    _state.value = _state.value?.copy(settings = saved)
                }
            }
            SessionAction.Undo -> act {
                undo()?.let {
                    speaker?.stop()
                    publish(it)
                    effects.send(SessionEffect.Undone)
                }
            }
            SessionAction.ToggleSound -> act {
                val on = !(settings?.sound ?: true)
                (updateSettings(SettingsChange.Sound(on)) as? com.signswipe.core.application.SettingsUpdate.Saved)?.let { settings = it.settings }
                _state.value = _state.value?.copy(settings = settings ?: return@act)
                effects.send(SessionEffect.SoundChanged(on))
            }
            SessionAction.SheetClosed -> act {
                if (!awaitingSheet) return@act
                awaitingSheet = false
                _sheet.value = null
                speaker?.stop()
                // Note: GetActiveSession discards finished sessions, so the finished case must not go through it.
                if (finishAfterSheet) finishNow() else active.invoke()?.let(::publish)
            }
            SessionAction.ToggleSave -> act {
                val sh = _sheet.value ?: return@act
                val now = toggleSaved?.invoke(sh.sign.id) ?: return@act
                if (_sheet.value?.sign?.id == sh.sign.id) _sheet.value = sh.copy(saved = now)
                effects.send(SessionEffect.SavedChanged(now))
            }
        }
    }

    private suspend fun swipe(a: Answer) {
        if (awaitingSheet) return
        val out = answer(a) ?: return
        speaker?.stop()
        // FR-29: haptic tick always, blip only with sound on.
        feedback?.haptic()
        if (settings?.sound == true) feedback?.sound(if (a == Answer.KNOWN) com.signswipe.core.port.SoundCue.KNOWN else com.signswipe.core.port.SoundCue.UNKNOWN)
        val missed = if (a == Answer.UNKNOWN) byId[out.answeredId] else null
        if (missed != null) {
            // FR-29/40: the answer sheet opens; the next card (or the result) follows when it closes.
            awaitingSheet = true
            finishAfterSheet = out.finished
            // v1.10.2 fix: keep the missed card on the deck under its sheet. Publishing the next card here showed the
            // next sign's photo (with its READ THIS box) above the answer, as if the sheet were explaining that photo.
            // The next card is published when the sheet closes (SheetClosed).
            _sheet.value = SheetState(missed, signDetail?.invoke(missed.id)?.progress?.saved ?: false)
            speaker?.speak(missed.hangul, manual = false, delayMs = 280) // FR-43
            effects.send(SessionEffect.OpenSheet(out.answeredId))
            return
        }
        if (out.finished) {
            finishNow()
        } else {
            publish(out.session)
            out.praise?.let { effects.send(SessionEffect.Praised(it)) }
        }
    }

    override fun onCleared() {
        speaker?.stop()
    }

    private suspend fun finishNow() {
        val r = finish() ?: return
        lastResult.value = r
        effects.send(SessionEffect.Finished(r))
    }

    /** Serialises user actions: a second tap while one is being saved is ignored. */
    private fun act(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                block()
            } finally {
                busy = false
            }
        }
    }

    private fun publish(s: Session) {
        val item = s.current ?: return
        val top = SessionCard(byId[item.id] ?: return, item.kind)
        val behind = s.queue.drop(s.index + 1).take(DeckStack.behindCount(s.remaining)).mapNotNull { q -> byId[q.id]?.let { SessionCard(it, q.kind) } }
        _state.value = SessionUiState(
            top, behind, s.flipped, s.index, s.queue.size, s.progressFraction, s.combo, s.hintsLeft, s.canUndo, s.enterFrom,
            settings ?: return,
        )
    }
}
