package com.signswipe.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.signswipe.app.R
import com.signswipe.app.ui.components.DialogButton
import com.signswipe.app.ui.components.PopDialog
import com.signswipe.app.ui.components.PopStyle
import com.signswipe.app.ui.components.SettingRow
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.navigation.LocalToast
import com.signswipe.app.ui.theme.Dimens
import com.signswipe.app.ui.theme.Palette
import com.signswipe.core.application.AiStatus
import kotlinx.coroutines.launch

/**
 * v1.10 FR-182: "AI sign reading" — the learner's own Gemini key (masked, encrypted on the phone) and how many of
 * today's 5 readings are left. Without a key the AI is simply never called.
 */
@Composable
fun AiSettingsSection() {
    val c = LocalAppContainer.current
    val toast = LocalToast.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<AiStatus?>(null) }
    var editing by remember { mutableStateOf(false) }
    val done = stringResource(R.string.ai_keyDone)
    LaunchedEffect(Unit) { status = c.aiStatus() }
    val st = status ?: return
    SettingsHeader("✨", stringResource(R.string.ai_section))
    Column(Modifier.fillMaxWidth()) {
        SettingRow(stringResource(R.string.ai_key), modifier = Modifier.testTag("settings:aiKey"), icon = SettingIcons.aiKey, onClick = { editing = true }) {
            com.signswipe.app.ui.components.RowChevron(stringResource(if (st.hasKey) R.string.ai_keySaved else R.string.ai_keyNone))
        }
        Box(Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(1.dp).background(Palette.line))
        SettingRow(stringResource(R.string.ai_today), icon = SettingIcons.aiToday, onClick = {}) {
            Text(stringResource(R.string.ai_left, st.remaining), style = MaterialTheme.typography.bodyMedium, color = Palette.textSub, modifier = Modifier.testTag("settings:aiLeft"))
        }
        Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(Dimens.band).background(Palette.bg2))
    }
    if (editing) {
        var text by remember { mutableStateOf("") }
        var bad by remember { mutableStateOf(false) }
        fun close(saved: Boolean) {
            editing = false
            if (saved) scope.launch { status = c.aiStatus() }
        }
        PopDialog(
            title = stringResource(R.string.ai_key),
            onDismiss = { close(false) },
            buttons = buildList {
                add(DialogButton(stringResource(R.string.ai_keySave), PopStyle.Cyan) {
                    if (text.isNotBlank() && c.updateAiKey(text)) { toast.show(done); close(true) } else bad = true
                })
                if (st.hasKey) add(DialogButton(stringResource(R.string.ai_keyRemove), PopStyle.Danger) { c.updateAiKey(null); close(true) })
                add(DialogButton(stringResource(R.string.common_cancel), null) { close(false) })
            },
        ) {
            Column {
                Text(stringResource(R.string.ai_keyHint), style = MaterialTheme.typography.bodySmall, color = Palette.textSub)
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; bad = false },
                    singleLine = true,
                    isError = bad,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp).testTag("ai:keyField"),
                )
                // v1.13: a wrong key gets Kabi's confused face next to the message
                if (bad) Row(Modifier.padding(top = 6.dp).testTag("ai:keyBad"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.signswipe.app.ui.common.Kabi(com.signswipe.app.ui.common.KabiMood.CONFUSED, size = 36.dp)
                    Text(stringResource(R.string.ai_keyBad), style = MaterialTheme.typography.bodySmall, color = Palette.unknownDark)
                }
            }
        }
    }
}
