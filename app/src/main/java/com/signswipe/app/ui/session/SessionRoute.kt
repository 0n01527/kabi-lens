package com.signswipe.app.ui.session

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.signswipe.app.ui.navigation.LocalAppContainer

@Composable
fun SessionRoute(onFinished: () -> Unit, onClose: () -> Unit) {
    val c = LocalAppContainer.current
    val vm: SessionViewModel = viewModel(factory = viewModelFactory {
        initializer {
            SessionViewModel(c.content.signs(), c.activeSession, c.answerCard, c.peekCard, c.undo, c.finishSession, c.settings, c.updateSettings, c.lastResult)
        }
    })
    val state by vm.state.collectAsStateWithLifecycle()
    val finished by rememberUpdatedState(onFinished)
    val close by rememberUpdatedState(onClose)
    LaunchedEffect(Unit) { vm.load() }
    LaunchedEffect(vm) {
        vm.effect.collect { e ->
            when (e) {
                is SessionEffect.Finished -> finished()
                SessionEffect.Missing -> close()
                else -> Unit // praise, sheet, toasts: Phase 17/18
            }
        }
    }
    val deck = rememberDeckController()
    val scope = rememberCoroutineScope()
    state?.let { st ->
        val v = deck.visuals
        SessionScreen(
            st,
            onAction = { a ->
                // Buttons fly the card exactly like a swipe before the answer is committed.
                if (a is SessionAction.Swiped) scope.launch { commit(deck, a.answer) { vm.onAction(SessionAction.Swiped(it)) } } else vm.onAction(a)
            },
            onClose = onClose,
            buttonScale = ButtonScale(no = v.noScale, yes = v.yesScale),
            deck = { GestureDeck(st, deck, onAnswer = { vm.onAction(SessionAction.Swiped(it)) }, onFlip = { vm.onAction(SessionAction.Flip) }) },
        )
    }
}
