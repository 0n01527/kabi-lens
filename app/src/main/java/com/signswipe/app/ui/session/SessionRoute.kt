package com.signswipe.app.ui.session

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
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
    state?.let { SessionScreen(it, vm::onAction, onClose = onClose) }
}
