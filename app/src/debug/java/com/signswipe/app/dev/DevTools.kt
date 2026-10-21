package com.signswipe.app.dev

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import com.signswipe.app.ui.components.DialogButton
import com.signswipe.app.ui.components.PopDialog
import com.signswipe.app.ui.components.PopStyle
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.navigation.LocalToast
import kotlinx.coroutines.launch

/**
 * FR-124 developer menu — debug builds only (this source set is not part of release builds).
 * Opened by long-pressing "Version" in settings. Same tools as the HTML prototype panel.
 */
object DevTools {
    const val ENABLED = true

    @Composable
    fun Menu(onClose: () -> Unit, onSampleLoaded: () -> Unit) {
        val c = LocalAppContainer.current
        val toast = LocalToast.current
        val scope = rememberCoroutineScope()
        PopDialog(
            title = "Developer tools",
            body = "Debug build only. Day offset: +${c.devClock.offsetDays}",
            onDismiss = onClose,
            buttons = listOf(
                DialogButton("Next day ⏭", PopStyle.Cyan) {
                    c.devClock.nextDay()
                    toast.show("Moved to the next day (+${c.devClock.offsetDays})")
                    onClose()
                },
                DialogButton("Sample progress", PopStyle.Mint) {
                    scope.launch {
                        c.loadSampleProgress()
                        toast.show("Sample progress loaded")
                        onClose()
                        onSampleLoaded()
                    }
                },
                DialogButton("Close", null, onClose),
            ),
        )
    }
}
