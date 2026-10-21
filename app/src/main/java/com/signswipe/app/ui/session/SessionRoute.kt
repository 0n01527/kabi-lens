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
                c.feedback,
            )
        }
    })
    val state by vm.state.collectAsStateWithLifecycle()
    val finished by rememberUpdatedState(onFinished)
    val close by rememberUpdatedState(onClose)
    val toast = LocalToast.current
    val res = LocalContext.current.resources
    var quitOpen by rememberSaveable { mutableStateOf(false) }
    var praise by remember { mutableStateOf<PraiseShot?>(null) }
    LaunchedEffect(Unit) { vm.load() }
    LaunchedEffect(vm) {
        vm.effect.collect { e ->
            when (e) {
                is SessionEffect.Finished -> finished()
                SessionEffect.Missing -> close()
                is SessionEffect.Praised -> praise = PraiseShot(praiseText(res, e.praise), (praise?.id ?: 0) + 1)
                SessionEffect.Undone -> toast.show(res.getString(R.string.toast_undone))
                is SessionEffect.SoundChanged -> toast.show(res.getString(if (e.on) R.string.toast_soundOn else R.string.toast_soundOff))
                // The answer sheet arrives in Phase 18; until then the flow just moves on.
                is SessionEffect.OpenSheet -> vm.onAction(SessionAction.SheetClosed)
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
                .onPreviewKeyEvent { ev -> !quitOpen && SessionKeys.handle(ev, fly) { vm.onAction(it) } },
        ) {
            SessionScreen(
                st,
                onAction = { a ->
                    // Buttons fly the card exactly like a swipe before the answer is committed.
                    if (a is SessionAction.Swiped) fly(a.answer) else vm.onAction(a)
                },
                onClose = { quitOpen = true },
                buttonScale = ButtonScale(no = v.noScale, yes = v.yesScale),
                deck = { GestureDeck(st, deck, onAnswer = { vm.onAction(SessionAction.Swiped(it)) }, onFlip = { vm.onAction(SessionAction.Flip) }) },
            )
            PraiseFlash(praise)
        }
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    }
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
