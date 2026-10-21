package com.signswipe.app.ui.session

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.signswipe.app.R
import com.signswipe.app.ui.components.DialogButton
import com.signswipe.app.ui.components.PopDialog
import com.signswipe.app.ui.components.PopStyle
import com.signswipe.app.ui.answer.AnswerSheet
import com.signswipe.app.ui.audio.SpeakButton
import com.signswipe.app.ui.audio.Speaker
import com.signswipe.app.ui.audio.TtsMissingDialog
import com.signswipe.app.ui.audio.VoiceSwitch
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import com.signswipe.app.ui.answer.FullPhoto
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.navigation.LocalToast
import com.signswipe.core.domain.model.Answer
import com.signswipe.core.domain.model.Praise
import kotlinx.coroutines.launch

@Composable
fun SessionRoute(onFinished: () -> Unit, onClose: () -> Unit) {
    val c = LocalAppContainer.current
    val vm: SessionViewModel = viewModel(factory = viewModelFactory {
        initializer {
            SessionViewModel(
                c.content.signs(), c.activeSession, c.answerCard, c.peekCard, c.undo, c.finishSession, c.settings, c.updateSettings, c.lastResult,
                c.feedback, c.signDetail, c.toggleSaved, c.pronounce, c.voices,
            )
        }
    })
    val state by vm.state.collectAsStateWithLifecycle()
    val sheet by vm.sheet.collectAsStateWithLifecycle()
    var photoOpen by rememberSaveable { mutableStateOf(false) }
    val finished by rememberUpdatedState(onFinished)
    val close by rememberUpdatedState(onClose)
    val toast = LocalToast.current
    val res = LocalContext.current.resources
    var quitOpen by rememberSaveable { mutableStateOf(false) }
    var praise by remember { mutableStateOf<PraiseShot?>(null) }
    var ttsDialog by rememberSaveable { mutableStateOf(false) }
    val speaker = vm.speaker
    val playing by (speaker?.playing ?: NotPlaying).collectAsStateWithLifecycle()
    if (speaker != null) {
        LaunchedEffect(speaker) {
            speaker.event.collect { e ->
                when (e) {
                    com.signswipe.app.ui.audio.SpeakerEvent.NeedsTtsInstall -> ttsDialog = true
                    com.signswipe.app.ui.audio.SpeakerEvent.TtsUnavailable -> toast.show(res.getString(R.string.toast_noKoVoice))
                }
            }
        }
    }
    LaunchedEffect(Unit) { vm.load() }
    LaunchedEffect(vm) {
        vm.effect.collect { e ->
            when (e) {
                is SessionEffect.Finished -> finished()
                SessionEffect.Missing -> close()
                is SessionEffect.Praised -> praise = PraiseShot(praiseText(res, e.praise), (praise?.id ?: 0) + 1)
                SessionEffect.Undone -> toast.show(res.getString(R.string.toast_undone))
                is SessionEffect.SoundChanged -> toast.show(res.getString(if (e.on) R.string.toast_soundOn else R.string.toast_soundOff))
                is SessionEffect.SavedChanged -> toast.show(res.getString(if (e.saved) R.string.toast_saved else R.string.toast_unsaved))
                is SessionEffect.OpenSheet -> Unit // the sheet follows vm.sheet; audio auto-play hooks in here (Phase 19)
            }
        }
    }
    // DLG-01 (FR-38): system back asks before leaving, like the close button.
    BackHandler(enabled = !quitOpen) { quitOpen = true }

    val deck = rememberDeckController()
    val scope = rememberCoroutineScope()
    val fly: (Answer) -> Unit = { a -> scope.launch { commit(deck, a) { vm.onAction(SessionAction.Swiped(it)) } } }
    val focus = remember { FocusRequester() }
    state?.let { st ->
        val v = deck.visuals
        Box(
            Modifier
                .fillMaxSize()
                .focusRequester(focus)
                .focusable()
                .onPreviewKeyEvent { ev ->
                    when {
                        quitOpen || photoOpen || ttsDialog -> false
                        // HTML: Enter/Escape close the answer sheet; other keys wait until it is closed.
                        sheet != null -> SessionKeys.handleSheet(ev) { vm.onAction(SessionAction.SheetClosed) }
                        else -> SessionKeys.handle(ev, fly) { vm.onAction(it) }
                    }
                },
        ) {
            SessionScreen(
                st,
                onAction = { a ->
                    // Buttons fly the card exactly like a swipe before the answer is committed.
                    if (a is SessionAction.Swiped) fly(a.answer) else vm.onAction(a)
                },
                onClose = { quitOpen = true },
                buttonScale = ButtonScale(no = v.noScale, yes = v.yesScale),
                deck = {
                    GestureDeck(
                        st, deck, onAnswer = { vm.onAction(SessionAction.Swiped(it)) }, onFlip = { vm.onAction(SessionAction.Flip) },
                        backAudio = { if (speaker != null) AudioControls(speaker, st.settings.voice, playing, vm::onAction) },
                    )
                },
            )
            PraiseFlash(praise)
            sheet?.let { sh ->
                AnswerSheet(
                    sh.sign, sh.saved, st.settings.showReading,
                    onClose = { vm.onAction(SessionAction.SheetClosed) },
                    onToggleSave = { vm.onAction(SessionAction.ToggleSave) },
                    onOpenPhoto = { photoOpen = true },
                    speak = { if (speaker != null) SpeakButton(playing, { vm.onAction(SessionAction.Speak) }, small = true) },
                    voices = {
                        if (speaker != null) {
                            VoiceSwitch(speaker.options, speaker.effective(st.settings.voice), { vm.onAction(SessionAction.PickVoice(it)) }, center = false)
                        }
                    },
                )
                if (photoOpen) FullPhoto(sh.sign) { photoOpen = false }
            }
        }
        LaunchedEffect(sheet == null) { if (sheet == null) photoOpen = false }
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    }
    if (ttsDialog) TtsMissingDialog(onDismiss = { ttsDialog = false })
    if (quitOpen) {
        PopDialog(
            title = stringResource(R.string.dlg_quit_title),
            body = stringResource(R.string.dlg_quit_body),
            onDismiss = { quitOpen = false },
            buttons = listOf(
                DialogButton(stringResource(R.string.dlg_quit_keep), PopStyle.Cyan) { quitOpen = false },
                DialogButton(stringResource(R.string.dlg_quit_quit), null) {
                    quitOpen = false
                    close()
                },
            ),
        )
    }
}

private val NotPlaying = kotlinx.coroutines.flow.MutableStateFlow(false)

/** Card back: big speak button over the voice switch (SCR-21). */
@Composable
private fun AudioControls(speaker: Speaker, selected: com.signswipe.core.domain.model.Voice, playing: Boolean, act: (SessionAction) -> Unit) {
    androidx.compose.foundation.layout.Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
        SpeakButton(playing, { act(SessionAction.Speak) })
        VoiceSwitch(speaker.options, speaker.effective(selected), { act(SessionAction.PickVoice(it)) }, Modifier.padding(top = 14.dp))
    }
}

fun praiseText(res: android.content.res.Resources, p: Praise): String = when (p) {
    is Praise.Combo -> res.getString(R.string.session_combo, p.count)
    is Praise.Message -> res.getString(
        when (p.index.mod(3)) {
            0 -> R.string.session_flash_0
            1 -> R.string.session_flash_1
            else -> R.string.session_flash_2
        },
    )
}
