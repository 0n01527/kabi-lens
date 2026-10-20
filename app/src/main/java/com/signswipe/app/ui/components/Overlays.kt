package com.signswipe.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.signswipe.app.ui.theme.Dimens
import com.signswipe.app.ui.theme.Palette
import com.signswipe.app.ui.theme.popShadow
import kotlinx.coroutines.delay

/** Toast state shared through the screen tree (FR-123). Showing a new message replaces the current one. */
@Stable
class ToastState {
    var message by mutableStateOf<String?>(null)
        private set
    var id by mutableLongStateOf(0L)
        private set

    fun show(text: String) {
        message = text
        id++
    }

    fun dismiss() { message = null }

    companion object {
        const val DURATION_MS = 1_800L
    }
}

/** `.toast`: dark pill above [bottomPadding]; disappears after 1.8 s. */
@Composable
fun BoxScope.ToastHost(state: ToastState, bottomPadding: Dp) {
    val msg = state.message
    LaunchedEffect(state.id) {
        if (state.message != null) {
            delay(ToastState.DURATION_MS)
            state.dismiss()
        }
    }
    AnimatedVisibility(
        visible = msg != null,
        enter = fadeIn() + slideInVertically { it / 3 },
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = bottomPadding),
    ) {
        Text(
            msg.orEmpty(),
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.surface,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .semantics { liveRegion = LiveRegionMode.Polite }
                .background(Palette.ink, RoundedCornerShape(50))
                .padding(horizontal = 18.dp, vertical = 13.dp),
        )
    }
}

data class DialogButton(val label: String, val style: PopStyle? = PopStyle.Cyan, val onClick: () -> Unit)

/** `.dialog`: title, body, stacked buttons (style null = text button). */
@Composable
fun PopDialog(
    title: String,
    onDismiss: () -> Unit,
    body: String? = null,
    buttons: List<DialogButton> = emptyList(),
    content: @Composable () -> Unit = {},
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .popShadow(Dimens.popMd, 22.dp)
                .background(Palette.surface, RoundedCornerShape(22.dp))
                .border(3.dp, Palette.ink, RoundedCornerShape(22.dp))
                .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            if (body != null) Text(body, style = MaterialTheme.typography.bodyLarge, color = Palette.textSub)
            content()
            Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                buttons.forEach { b ->
                    if (b.style == null) TextAction(b.label, b.onClick, color = Palette.brandDark) else PopButton(b.label, b.onClick, style = b.style)
                }
            }
        }
    }
}

data class Choice<T>(val label: String, val value: T)

/** Choice dialog: option rows with a check on the current value, plus Cancel. Picking applies and closes. */
@Composable
fun <T> ChoiceDialog(title: String, options: List<Choice<T>>, selected: T, cancelLabel: String, onPick: (T) -> Unit, onDismiss: () -> Unit) {
    PopDialog(title = title, onDismiss = onDismiss, buttons = listOf(DialogButton(cancelLabel, style = null, onClick = onDismiss))) {
        options.forEach { o ->
            val on = o.value == selected
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .padding(top = 8.dp)
                    .popShadow(Dimens.popSm, 14.dp)
                    .background(if (on) Palette.knownSoft else Palette.surface, RoundedCornerShape(14.dp))
                    .border(Dimens.borderThin, Palette.ink, RoundedCornerShape(14.dp))
                    .selectable(selected = on, role = Role.RadioButton, onClick = { onPick(o.value) })
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(o.label, style = MaterialTheme.typography.titleSmall, color = if (on) Palette.knownText else Palette.ink, modifier = Modifier.weight(1f))
                if (on) Icon(Icons.Rounded.Check, contentDescription = null, tint = Palette.knownText)
            }
        }
    }
}

/** `.topbar`: large title + trailing actions. */
@Composable
fun TopBar(title: String, modifier: Modifier = Modifier, actions: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f), maxLines = 1)
        actions()
    }
}

/** `.topbar.back`: back button + title. */
@Composable
fun BackBar(title: String, backLabel: String, onBack: () -> Unit, modifier: Modifier = Modifier, actions: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 4.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        PopIconButton(Icons.AutoMirrored.Rounded.ArrowBack, backLabel, onBack)
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).padding(start = 6.dp), maxLines = 1)
        actions()
    }
}

/** Unused spacer helper kept small to avoid importing foundation everywhere. */
@Composable
fun Dot(size: Dp, modifier: Modifier = Modifier) = Box(modifier.size(size))

@Suppress("unused")
private fun Modifier.clickableNoRipple(onClick: () -> Unit) = clickable(onClick = onClick)
