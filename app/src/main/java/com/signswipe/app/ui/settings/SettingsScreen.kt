package com.signswipe.app.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.signswipe.app.R
import com.signswipe.app.ui.common.asString
import com.signswipe.app.ui.components.Choice
import com.signswipe.app.ui.components.ChoiceDialog
import com.signswipe.app.ui.components.DialogButton
import com.signswipe.app.ui.components.PopDialog
import com.signswipe.app.ui.components.PopStyle
import com.signswipe.app.ui.components.SettingRow
import com.signswipe.app.ui.components.TopBar
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.navigation.LocalToast
import com.signswipe.app.ui.theme.Dimens
import com.signswipe.app.ui.theme.Palette
import com.signswipe.app.ui.theme.popShadow
import com.signswipe.core.application.SettingsChange
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.domain.model.Voice

/** Navigation out of the settings screen. */
data class SettingsNav(val topics: () -> Unit, val chart: () -> Unit, val tutorial: () -> Unit, val credits: () -> Unit, val home: () -> Unit = {})

@Composable
fun settingsViewModel(): SettingsViewModel {
    val c = LocalAppContainer.current
    return viewModel(
        factory = viewModelFactory {
            initializer { SettingsViewModel(c.settings, c.updateSettings, c.resetProgress, c.voices, c.pronounce, c.content.signs().firstOrNull()?.hangul ?: "안녕하세요") }
        },
    )
}

@Composable
fun SettingsRoute(nav: SettingsNav, vm: SettingsViewModel = settingsViewModel()) {
    val c = LocalAppContainer.current
    val state by vm.state.collectAsStateWithLifecycle()
    val toast = LocalToast.current
    val context = LocalContext.current
    LaunchedEffect(Unit) { vm.load() }
    LaunchedEffect(vm) { vm.effect.collect { if (it is SettingsEffect.Toast) toast.show(it.text.asString(context.resources)) } }
    // FR-89: Android 13+ asks for notification permission; if refused the toggle stays off.
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.change(SettingsChange.Reminder(true))
    }
    val reminderOn: () -> Unit = {
        val needs = Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needs) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else vm.change(SettingsChange.Reminder(true))
    }
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "1.0.0" }
    state?.let { SettingsScreen(it, c.content.languages(), version, vm::change, reminderOn, vm::resetProgress, nav) { AiSettingsSection() } }
}

private enum class Picker { LANG, SIZE, VOICE, RATE, TIME, AGE }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SettingsScreen(
    s: SettingsUiState,
    languages: List<Lang>,
    version: String,
    onChange: (SettingsChange) -> Unit,
    onReminderOn: () -> Unit,
    onReset: () -> Unit,
    nav: SettingsNav,
    ai: @Composable () -> Unit = {},
) {
    val st = s.settings
    var picker by rememberSaveable { mutableStateOf<Picker?>(null) }
    var resetOpen by rememberSaveable { mutableStateOf(false) }
    var devOpen by rememberSaveable { mutableStateOf(false) }
    val chevron: @Composable (String?) -> Unit = { v ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (v != null) Text(v, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp), color = Palette.textSub, maxLines = 1)
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Palette.textSub, modifier = Modifier.size(22.dp))
        }
    }
    Column(Modifier.fillMaxSize().testTag("settings:content")) {
        TopBar(stringResource(R.string.settings_title))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Header(stringResource(R.string.settings_learning))
            Group {
                SettingRow(stringResource(R.string.settings_language), onClick = { picker = Picker.LANG }) { chevron(langLabel(st.lang)) }
                Divider()
                // v1.6 FR-150: the colour theme follows the language; the row shows which one and opens the language choice.
                val theme = com.signswipe.app.ui.theme.Palette.theme // the theme actually on screen
                SettingRow(stringResource(R.string.settings_theme), modifier = Modifier.testTag("settings:theme"), onClick = { picker = Picker.LANG }) {
                    androidx.compose.foundation.layout.Box(
                        Modifier.size(18.dp).background(theme.brand, androidx.compose.foundation.shape.CircleShape)
                            .border(1.5.dp, theme.outline, androidx.compose.foundation.shape.CircleShape),
                    )
                    chevron(themeLabel(theme))
                }
                Divider()
                // v1.9 FR-170: age range for recommendations
                SettingRow(stringResource(R.string.settings_age), modifier = Modifier.testTag("settings:age"), onClick = { picker = Picker.AGE }) { chevron(com.signswipe.app.ui.common.ageLabel(st.ageGroup)) }
                Divider()
                SettingRow(stringResource(R.string.settings_size), onClick = { picker = Picker.SIZE }) { chevron("${st.sessionSize}") }
                Divider()
                SettingRow(stringResource(R.string.settings_target), toggle = st.highlight, onClick = { onChange(SettingsChange.Highlight(!st.highlight)) })
                Divider()
                SettingRow(stringResource(R.string.settings_reading), toggle = st.showReading, onClick = { onChange(SettingsChange.ShowReading(!st.showReading)) })
                Divider()
                SettingRow(stringResource(R.string.settings_topics), onClick = nav.topics) {
                    chevron(if (st.topics.isEmpty()) stringResource(R.string.settings_topicsAll) else stringResource(R.string.settings_topicsN, st.topics.size))
                }
            }
            Header(stringResource(R.string.settings_sound))
            Group {
                SettingRow(stringResource(R.string.settings_soundFx), toggle = st.sound, onClick = { onChange(SettingsChange.Sound(!st.sound)) })
                Divider()
                SettingRow(stringResource(R.string.settings_auto), toggle = st.autoPlay, onClick = { onChange(SettingsChange.AutoPlay(!st.autoPlay)) })
                Divider()
                SettingRow(stringResource(R.string.settings_voice), onClick = { picker = Picker.VOICE }) { chevron(voiceLabel(s.voice)) }
                Divider()
                SettingRow(stringResource(R.string.settings_rate), onClick = { picker = Picker.RATE }) { chevron("${rateText(st.rate)}x") }
            }
            ai() // v1.10 FR-182: AI sign reading (key + today's count)
            Header(stringResource(R.string.settings_reminder))
            Group {
                SettingRow(stringResource(R.string.settings_dailyReminder), toggle = st.reminder, onClick = {
                    if (st.reminder) onChange(SettingsChange.Reminder(false)) else onReminderOn()
                })
                Divider()
                SettingRow(stringResource(R.string.settings_reminderTime), enabled = st.reminder, onClick = { picker = Picker.TIME }, modifier = Modifier.testTag("row:time")) {
                    chevron(timeText(st))
                }
            }
            Header(stringResource(R.string.settings_help))
            Group {
                SettingRow(stringResource(R.string.settings_chart), onClick = nav.chart) { chevron(null) }
                Divider()
                SettingRow(stringResource(R.string.settings_tutorial), onClick = nav.tutorial) { chevron(null) }
            }
            Header(stringResource(R.string.settings_about))
            Group {
                SettingRow(stringResource(R.string.settings_credits), onClick = nav.credits) { chevron(null) }
                Divider()
                SettingRow(stringResource(R.string.settings_reset), danger = true, onClick = { resetOpen = true }) { chevron(null) }
                Divider()
                // Long-press opens the developer menu in debug builds (FR-124).
                val versionRow = if (com.signswipe.app.dev.DevTools.ENABLED) {
                    Modifier.combinedClickable(onClick = {}, onLongClick = { devOpen = true }).testTag("row:version")
                } else {
                    Modifier
                }
                Row(Modifier.fillMaxWidth().then(versionRow).height(56.dp).padding(horizontal = 16.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.settings_version), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Text(version, style = MaterialTheme.typography.bodyMedium, color = Palette.textSub)
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
    val cancel = stringResource(R.string.common_cancel)
    when (picker) {
        Picker.LANG -> ChoiceDialog(stringResource(R.string.settings_language), languages.map { Choice(langLabel(it), it) }, st.lang, cancel, { picker = null; onChange(SettingsChange.Language(it)) }, { picker = null })
        Picker.AGE -> ChoiceDialog(
            stringResource(R.string.settings_age),
            com.signswipe.core.domain.model.AgeGroup.entries.map { Choice(com.signswipe.app.ui.common.ageLabel(it), it) },
            st.ageGroup, cancel, { picker = null; onChange(SettingsChange.Age(it)) }, { picker = null },
        )
        Picker.SIZE -> ChoiceDialog(stringResource(R.string.settings_size), Settings.SIZES.map { Choice("$it", it) }, st.sessionSize, cancel, { picker = null; onChange(SettingsChange.SessionSize(it)) }, { picker = null })
        Picker.VOICE -> ChoiceDialog(stringResource(R.string.settings_voice), s.voices.map { Choice(voiceLabel(it), it.voice) }, s.voice.voice, cancel, { picker = null; onChange(SettingsChange.VoiceChoice(it)) }, { picker = null })
        Picker.RATE -> ChoiceDialog(
            stringResource(R.string.settings_rate),
            listOf(Choice(stringResource(R.string.rate_slow), 0.5f), Choice(stringResource(R.string.rate_relaxed), 0.75f), Choice(stringResource(R.string.rate_natural), 1.0f)),
            Settings.RATES.minBy { kotlin.math.abs(it - st.rate) }, cancel, { picker = null; onChange(SettingsChange.Rate(it)) }, { picker = null },
        )
        Picker.TIME -> ChoiceDialog(
            stringResource(R.string.settings_reminderTime), Settings.REMINDER_TIMES.map { Choice("%02d:%02d".format(it.hour, it.minute), it) }, st.reminderTime, cancel,
            { picker = null; onChange(SettingsChange.ReminderTime(it)) }, { picker = null },
        )
        null -> Unit
    }
    if (devOpen) com.signswipe.app.dev.DevTools.Menu(onClose = { devOpen = false }, onSampleLoaded = nav.home)
    if (resetOpen) {
        // DLG-02 (FR-93): saved ☆ signs stay.
        PopDialog(
            title = stringResource(R.string.dlg_reset_title),
            body = stringResource(R.string.dlg_reset_body),
            onDismiss = { resetOpen = false },
            buttons = listOf(
                DialogButton(stringResource(R.string.dlg_reset_reset), PopStyle.Danger) { resetOpen = false; onReset() },
                DialogButton(cancel, null) { resetOpen = false },
            ),
        )
    }
}

@Composable
private fun themeLabel(t: com.signswipe.app.ui.theme.LangTheme) = stringResource(
    when (t) {
        com.signswipe.app.ui.theme.LangTheme.SAKURA -> R.string.theme_sakura
        com.signswipe.app.ui.theme.LangTheme.LANTERN -> R.string.theme_lantern
        else -> R.string.theme_sky
    },
)

@Composable
private fun langLabel(l: Lang) = when (l) {
    Lang.JA -> stringResource(R.string.lang_ja)
    Lang.ZH -> stringResource(R.string.lang_zh)
    else -> stringResource(R.string.lang_en)
}

@Composable
private fun voiceLabel(v: VoiceRow): String {
    val name = stringResource(
        when (v.voice) {
            Voice.TYPECAST -> R.string.voice_typecast
            Voice.GEMINI -> R.string.voice_gemini
            Voice.DEVICE -> R.string.voice_device
        },
    )
    return "$name · ${com.signswipe.app.ui.common.speakerLabel(v.speaker) ?: stringResource(R.string.voice_deviceSub)}"
}

private fun rateText(r: Float) = if (r == 1f) "1.0" else r.toString().trimEnd('0').trimEnd('.')

private fun timeText(s: Settings) = "%02d:%02d".format(s.reminderTime.hour, s.reminderTime.minute)

@Composable
private fun Header(text: String) = Text(
    text,
    style = MaterialTheme.typography.labelMedium,
    color = Palette.textSub,
    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 6.dp).semantics { heading() },
)

@Composable
private fun Group(content: @Composable () -> Unit) {
    // v1.8 (KakaoTalk "More"): plain rows on the white page, each group closed by an 8dp grey band.
    Column(Modifier.fillMaxWidth()) {
        content()
        Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(Dimens.band).background(Palette.bg2))
    }
}

@Composable
private fun Divider() = Box(Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(1.dp).background(Palette.line))
