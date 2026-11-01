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
import androidx.compose.material.icons.rounded.*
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

/** QA Q-06: what happens after Android answers the notification permission request. */
internal enum class ReminderNext { ENABLE, NOTHING, OPEN_SETTINGS }

internal fun afterNotificationRequest(granted: Boolean, canAskAgain: Boolean): ReminderNext =
    when {
        granted -> ReminderNext.ENABLE
        canAskAgain -> ReminderNext.NOTHING // a first "Don't allow" is respected quietly
        else -> ReminderNext.OPEN_SETTINGS // Android won't ask again: only the phone settings can turn it on
    }

@Composable
fun SettingsRoute(nav: SettingsNav, vm: SettingsViewModel = settingsViewModel()) {
    val c = LocalAppContainer.current
    val state by vm.state.collectAsStateWithLifecycle()
    val toast = LocalToast.current
    val context = LocalContext.current
    LaunchedEffect(Unit) { vm.load() }
    // v1.15 FR-201: Kabi's outfit and the other seasonal touches follow the toggle right away
    LaunchedEffect(state?.settings?.seasonal) { c.refreshSeason() }
    LaunchedEffect(vm) { vm.effect.collect { if (it is SettingsEffect.Toast) toast.show(it.text.asString(context.resources)) } }
    // FR-89: Android 13+ asks for notification permission; if refused the toggle stays off.
    var notifOff by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val activity = context as? android.app.Activity
        val canAskAgain = activity?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) ?: true
        when (afterNotificationRequest(granted, canAskAgain)) {
            ReminderNext.ENABLE -> vm.change(SettingsChange.Reminder(true))
            ReminderNext.OPEN_SETTINGS -> notifOff = true
            ReminderNext.NOTHING -> Unit
        }
    }
    if (notifOff) NotificationsOffDialog(
        onOpen = {
            notifOff = false
            context.startActivity(
                android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        },
        onDismiss = { notifOff = false },
    )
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
    val chevron: @Composable (String?) -> Unit = { v -> com.signswipe.app.ui.components.RowChevron(v) }
    Column(Modifier.fillMaxSize().testTag("settings:content")) {
        TopBar(stringResource(R.string.settings_title))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Header("📚", stringResource(R.string.settings_learning))
            Group {
                SettingRow(stringResource(R.string.settings_language), icon = SettingIcons.language, onClick = { picker = Picker.LANG }) { chevron(langLabel(st.lang)) }
                Divider()
                // v1.6 FR-150: the colour theme follows the language; the row shows which one and opens the language choice.
                val theme = com.signswipe.app.ui.theme.Palette.theme // the theme actually on screen
                SettingRow(stringResource(R.string.settings_theme), icon = SettingIcons.theme, modifier = Modifier.testTag("settings:theme"), onClick = { picker = Picker.LANG }) {
                    androidx.compose.foundation.layout.Box(
                        Modifier.size(18.dp).background(theme.brand, androidx.compose.foundation.shape.CircleShape)
                            .border(1.5.dp, theme.outline, androidx.compose.foundation.shape.CircleShape),
                    )
                    chevron(themeLabel(theme))
                }
                Divider()
                // v1.9 FR-170: age range for recommendations
                SettingRow(stringResource(R.string.settings_age), icon = SettingIcons.age, modifier = Modifier.testTag("settings:age"), onClick = { picker = Picker.AGE }) { chevron(com.signswipe.app.ui.common.ageLabel(st.ageGroup)) }
                Divider()
                SettingRow(stringResource(R.string.settings_size), icon = SettingIcons.size, onClick = { picker = Picker.SIZE }) { chevron("${st.sessionSize}") }
                Divider()
                SettingRow(stringResource(R.string.settings_target), icon = SettingIcons.target, toggle = st.highlight, onClick = { onChange(SettingsChange.Highlight(!st.highlight)) })
                Divider()
                SettingRow(stringResource(R.string.settings_reading), icon = SettingIcons.reading, toggle = st.showReading, onClick = { onChange(SettingsChange.ShowReading(!st.showReading)) })
                Divider()
                // v1.15 FR-201: seasonal touches (Kabi's outfit, confetti, calendar, home row) — on by default, separate from the language theme
                SettingRow(stringResource(R.string.settings_seasonal), icon = SettingIcons.seasonal, modifier = Modifier.testTag("settings:seasonal"), toggle = st.seasonal, onClick = { onChange(SettingsChange.Seasonal(!st.seasonal)) })
                Divider()
                SettingRow(stringResource(R.string.settings_topics), icon = SettingIcons.topics, onClick = nav.topics) {
                    chevron(if (st.topics.isEmpty()) stringResource(R.string.settings_topicsAll) else stringResource(R.string.settings_topicsN, st.topics.size))
                }
            }
            Header("🔊", stringResource(R.string.settings_sound))
            Group {
                SettingRow(stringResource(R.string.settings_soundFx), icon = SettingIcons.soundFx, toggle = st.sound, onClick = { onChange(SettingsChange.Sound(!st.sound)) })
                Divider()
                SettingRow(stringResource(R.string.settings_auto), icon = SettingIcons.auto, toggle = st.autoPlay, onClick = { onChange(SettingsChange.AutoPlay(!st.autoPlay)) })
                Divider()
                SettingRow(stringResource(R.string.settings_voice), icon = SettingIcons.voice, onClick = { picker = Picker.VOICE }) { chevron(voiceLabel(s.voice)) }
                Divider()
                SettingRow(stringResource(R.string.settings_rate), icon = SettingIcons.rate, onClick = { picker = Picker.RATE }) { chevron("${rateText(st.rate)}x") }
            }
            ai() // v1.10 FR-182: AI sign reading (key + today's count)
            Header("⏰", stringResource(R.string.settings_reminder))
            Group {
                SettingRow(stringResource(R.string.settings_dailyReminder), icon = SettingIcons.reminder, toggle = st.reminder, onClick = {
                    if (st.reminder) onChange(SettingsChange.Reminder(false)) else onReminderOn()
                })
                Divider()
                SettingRow(stringResource(R.string.settings_reminderTime), icon = SettingIcons.time, enabled = st.reminder, onClick = { picker = Picker.TIME }, modifier = Modifier.testTag("row:time")) {
                    chevron(timeText(st))
                }
            }
            Header("💡", stringResource(R.string.settings_help))
            Group {
                SettingRow(stringResource(R.string.settings_chart), icon = SettingIcons.chart, onClick = nav.chart) { chevron(null) }
                Divider()
                SettingRow(stringResource(R.string.settings_tutorial), icon = SettingIcons.tutorial, onClick = nav.tutorial) { chevron(null) }
            }
            Header("ℹ️", stringResource(R.string.settings_about))
            AboutKabi() // v1.13: who the app is — Kabi, the full name and the tagline
            Group {
                SettingRow(stringResource(R.string.settings_credits), icon = SettingIcons.credits, onClick = nav.credits) { chevron(null) }
                Divider()
                SettingRow(stringResource(R.string.settings_reset), icon = SettingIcons.reset, danger = true, onClick = { resetOpen = true }) { chevron(null) }
                Divider()
                // Long-press opens the developer menu in debug builds (FR-124).
                val versionRow = if (com.signswipe.app.dev.DevTools.ENABLED) {
                    Modifier.combinedClickable(onClick = {}, onLongClick = { devOpen = true }).testTag("row:version")
                } else {
                    Modifier
                }
                // v1.11: same gutter, icon and text style as the other rows, so the version lines up with them
                Row(
                    Modifier.fillMaxWidth().then(versionRow).height(56.dp).padding(horizontal = Dimens.gutter).semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    com.signswipe.app.ui.components.RowIconBadge(SettingIcons.version)
                    Text(stringResource(R.string.settings_version), style = MaterialTheme.typography.bodyMedium, color = Palette.ink, modifier = Modifier.weight(1f))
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
        com.signswipe.app.ui.theme.LangTheme.JADE -> R.string.theme_jade
        else -> R.string.theme_sky
    },
)

@Composable
private fun langLabel(l: Lang) = when (l) {
    Lang.JA -> stringResource(R.string.lang_ja)
    Lang.ZH -> stringResource(R.string.lang_zh)
    Lang.ZH_TW -> stringResource(R.string.lang_zhTW)
    Lang.KO -> stringResource(R.string.lang_ko)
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

/** v1.11 (expert review): each chapter opens with an emoji and a bold title, so the groups read apart at a glance. */
@Composable
fun SettingsHeader(emoji: String, text: String) = Row(
    Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 6.dp).semantics(mergeDescendants = true) { heading() },
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
) {
    // v1.14.1 (expert): the chapter title (Learning, Sound …) is clearly the biggest; the rows inside are smaller
    Text(emoji, fontSize = 22.sp)
    Text(text, style = MaterialTheme.typography.headlineSmall, color = Palette.ink)
}

@Composable
private fun Header(emoji: String, text: String) = SettingsHeader(emoji, text)

/** v1.11: one colour per row, iOS-Settings style; white glyphs on the colour keep 4.5:1+ at 18dp. */
object SettingIcons {
    private fun c(hex: Long) = androidx.compose.ui.graphics.Color(hex)
    val language = com.signswipe.app.ui.components.RowIcon(Icons.Rounded.Language, c(0xFF1B64DA))
    val theme = com.signswipe.app.ui.components.RowIcon(Icons.Rounded.Palette, c(0xFFC2416B))
    val age = com.signswipe.app.ui.components.RowIcon(Icons.Rounded.Cake, c(0xFFC2410C))
    val size = com.signswipe.app.ui.components.RowIcon(Icons.Rounded.Style, c(0xFF5B4FCF))
    val target = com.signswipe.app.ui.components.RowIcon(Icons.Rounded.CropFree, c(0xFF0E7490))
    val reading = com.signswipe.app.ui.components.RowIcon(Icons.Rounded.Translate, c(0xFF0B7A55))
    val topics = com.signswipe.app.ui.components.RowIcon(Icons.Rounded.Category, c(0xFF15803D))
    val seasonal = com.signswipe.app.ui.components.RowIcon(Icons.Rounded.LocalFlorist, c(0xFFE8487A))
    val soundFx = com.signswipe.app.ui.components.RowIcon(Icons.Rounded.MusicNote, c(0xFFDC2626))
    val auto = com.signswipe.app.ui.components.RowIcon(Icons.Rounded.PlayCircle, c(0xFF7C3AED))
    val voice = com.signswipe.app.ui.components.RowIcon(Icons.Rounded.RecordVoiceOver, c(0xFFB45309))
    val rate = com.signswipe.app.ui.components.RowIcon(Icons.Rounded.Speed, c(0xFF475569))
    val aiKey = com.signswipe.app.ui.components.RowIcon(Icons.Rounded.Key, c(0xFF6D28D9))
    val aiToday = com.signswipe.app.ui.components.RowIcon(Icons.Rounded.AutoAwesome, c(0xFF9333EA))
    val reminder = com.signswipe.app.ui.components.RowIcon(Icons.Rounded.Notifications, c(0xFFDC2626))
    val time = com.signswipe.app.ui.components.RowIcon(Icons.Rounded.Schedule, c(0xFFC2410C))
    val chart = com.signswipe.app.ui.components.RowIcon(Icons.Rounded.GridView, c(0xFF1B64DA))
    val tutorial = com.signswipe.app.ui.components.RowIcon(Icons.Rounded.School, c(0xFF15803D))
    val credits = com.signswipe.app.ui.components.RowIcon(Icons.Rounded.PhotoLibrary, c(0xFF475569))
    val reset = com.signswipe.app.ui.components.RowIcon(Icons.Rounded.RestartAlt, c(0xFFB91C1C))
    val version = com.signswipe.app.ui.components.RowIcon(Icons.Rounded.Info, c(0xFF64748B))
}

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

/** v1.13: the About block opens with Kabi (default face), "Kabi Lens" and the tagline. */
@Composable
private fun AboutKabi() {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Dimens.gutter, vertical = 8.dp).semantics(mergeDescendants = true) {}.testTag("settings:kabi"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        com.signswipe.app.ui.common.Kabi(com.signswipe.app.ui.common.KabiMood.DEFAULT, size = 64.dp)
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.app_fullName), style = MaterialTheme.typography.titleMedium, color = Palette.ink)
            Text(stringResource(R.string.kabi_name), style = MaterialTheme.typography.bodySmall, color = Palette.textSub)
            Text(stringResource(R.string.app_tagline), style = MaterialTheme.typography.bodySmall, color = Palette.textSub)
        }
    }
}

/** QA Q-06: notifications are blocked for good, so point the learner to the phone settings. */
@Composable
internal fun NotificationsOffDialog(onOpen: () -> Unit, onDismiss: () -> Unit) = com.signswipe.app.ui.components.PopDialog(
    title = stringResource(R.string.dlg_notif_title),
    body = stringResource(R.string.dlg_notif_body),
    onDismiss = onDismiss,
    buttons = listOf(
        com.signswipe.app.ui.components.DialogButton(stringResource(R.string.dlg_notif_open)) { onOpen() },
        com.signswipe.app.ui.components.DialogButton(stringResource(R.string.common_cancel), null) { onDismiss() },
    ),
)
