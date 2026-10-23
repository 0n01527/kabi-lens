package com.signswipe.app.ui.detail

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.signswipe.app.R
import com.signswipe.app.ui.answer.AnswerBody
import com.signswipe.app.ui.answer.FullPhoto
import com.signswipe.app.ui.audio.SpeakButton
import com.signswipe.app.ui.audio.Speaker
import com.signswipe.app.ui.audio.SpeakerEvent
import com.signswipe.app.ui.audio.TtsMissingDialog
import com.signswipe.app.ui.audio.VoiceSwitch
import com.signswipe.app.ui.common.AssetImage
import com.signswipe.app.ui.common.currentLang
import com.signswipe.app.ui.common.formatMonthDay
import com.signswipe.app.ui.components.BackBar
import com.signswipe.app.ui.components.PopIconButton
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.navigation.LocalToast
import com.signswipe.app.ui.theme.Dimens
import com.signswipe.app.ui.theme.Palette
import com.signswipe.app.ui.theme.popShadow
import com.signswipe.core.application.GetSignDetail
import com.signswipe.core.application.SettingsSource
import com.signswipe.core.application.ToggleSaved
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.domain.stats.NextReview
import com.signswipe.core.domain.stats.SignDetail
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

data class DetailUiState(val detail: SignDetail, val settings: Settings)

sealed interface DetailEffect {
    data class SavedChanged(val saved: Boolean) : DetailEffect
    data object Missing : DetailEffect
}

/** SCR-31 (FR-63/64). */
class DetailViewModel(
    private val id: SignId,
    private val detail: GetSignDetail,
    private val toggleSaved: ToggleSaved,
    private val settingsSource: SettingsSource,
    makeSpeaker: (kotlinx.coroutines.CoroutineScope) -> Speaker?,
) : ViewModel() {
    val speaker: Speaker? = makeSpeaker(viewModelScope)
    private val _state = MutableStateFlow<DetailUiState?>(null)
    val state: StateFlow<DetailUiState?> = _state.asStateFlow()
    private val effects = Channel<DetailEffect>(Channel.BUFFERED)
    val effect = effects.receiveAsFlow()
    private var busy = false

    fun load() {
        viewModelScope.launch {
            val d = detail(id)
            if (d == null) effects.send(DetailEffect.Missing) else _state.value = DetailUiState(d, settingsSource.current())
        }
    }

    fun toggleStar() {
        if (_state.value == null || busy) return
        busy = true
        viewModelScope.launch {
            try {
                val now = toggleSaved(id)
                // Copy from the latest state: a voice pick may have changed the settings meanwhile.
                _state.value = _state.value?.let { it.copy(detail = it.detail.copy(progress = it.detail.progress.copy(saved = now))) }
                effects.send(DetailEffect.SavedChanged(now))
            } finally {
                busy = false
            }
        }
    }

    fun speak() {
        _state.value?.let { speaker?.speak(it.detail.sign.hangul, manual = true) }
    }

    fun pickVoice(v: com.signswipe.core.domain.model.Voice) {
        val cur = _state.value ?: return
        viewModelScope.launch { speaker?.pick(v, cur.detail.sign.hangul)?.let { s -> _state.value = _state.value?.copy(settings = s) } }
    }

    override fun onCleared() {
        speaker?.stop()
    }
}

@Composable
fun DetailRoute(id: String, onBack: () -> Unit) {
    val c = LocalAppContainer.current
    val vm: DetailViewModel = viewModel(
        key = "detail:$id",
        factory = viewModelFactory {
            initializer { DetailViewModel(SignId(id), c.signDetail, c.toggleSaved, c.settings, { scope -> Speaker(c.pronounce, c.voices, c.updateSettings, scope) }) }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val toast = LocalToast.current
    val res = LocalContext.current.resources
    val back by rememberUpdatedState(onBack)
    var ttsDialog by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.load() }
    LaunchedEffect(vm) {
        vm.effect.collect {
            when (it) {
                is DetailEffect.SavedChanged -> toast.show(res.getString(if (it.saved) R.string.toast_saved else R.string.toast_unsaved))
                DetailEffect.Missing -> back()
            }
        }
    }
    val speaker = vm.speaker
    if (speaker != null) {
        LaunchedEffect(speaker) {
            speaker.event.collect {
                when (it) {
                    SpeakerEvent.NeedsTtsInstall -> ttsDialog = true
                    SpeakerEvent.TtsUnavailable -> toast.show(res.getString(R.string.toast_noKoVoice))
                }
            }
        }
    }
    val playing by (speaker?.playing ?: NotPlaying).collectAsStateWithLifecycle()
    state?.let { s ->
        DetailScreen(
            s, onBack, vm::toggleStar,
            speak = { SpeakButton(playing, vm::speak, small = true) },
            voices = { if (speaker != null) VoiceSwitch(speaker.options, speaker.effective(s.settings.voice), vm::pickVoice, center = false) },
        )
    }
    if (ttsDialog) TtsMissingDialog(onDismiss = { ttsDialog = false })
}

private val NotPlaying = MutableStateFlow(false)

@Composable
fun DetailScreen(
    s: DetailUiState,
    onBack: () -> Unit,
    onToggleStar: () -> Unit,
    speak: @Composable () -> Unit = {},
    voices: @Composable () -> Unit = {},
) {
    val d = s.detail
    val sign = d.sign
    var photo by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().testTag("screen:detail")) {
        BackBar("", stringResource(R.string.common_back), onBack) {
            val saved = d.progress.saved
            PopIconButton(
                if (saved) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                stringResource(if (saved) R.string.answer_unsave else R.string.answer_save),
                onToggleStar,
                tint = if (saved) Palette.amber else Palette.ink,
                modifier = Modifier.testTag("btn:star"),
            )
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            AssetImage(
                sign.image, stringResource(R.string.photo_open),
                Modifier.fillMaxWidth().aspectRatio(4f / 3f).testTag("detail:photo").clickable(role = Role.Button) { photo = true },
            )
            Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                AnswerBody(sign, s.settings.showReading, speak = speak, voices = voices)
                StudyCard(d)
                val credit = sign.credit
                val link = stringResource(R.string.detail_source)
                Text(
                    buildAnnotatedString {
                        append("📷 ${credit.author} · ${credit.license}")
                        if (credit.sourceUrl.isNotBlank()) {
                            append(" — ")
                            withStyle(SpanStyle(color = Palette.brandDark, textDecoration = TextDecoration.Underline)) { append(link) }
                        }
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = Palette.textSub,
                    modifier = Modifier
                        .padding(bottom = 20.dp)
                        .then(
                            if (credit.sourceUrl.isNotBlank()) {
                                Modifier.clickable(role = Role.Button, onClickLabel = link) {
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(credit.sourceUrl))) }
                                }
                            } else {
                                Modifier
                            },
                        )
                        .heightIn(min = Dimens.minTouch) // 48dp link target, text centred
                        .wrapContentHeight(Alignment.CenterVertically),
                )
            }
        }
    }
    if (photo) FullPhoto(sign) { photo = false }
}

/** "Level b/5 · Seen n× · Next: …" with the accuracy bar (FR-63). */
@Composable
private fun StudyCard(d: SignDetail) {
    val p = d.progress
    val lang = currentLang()
    val next = when (val n = d.next) {
        NextReview.NotStudied -> stringResource(R.string.detail_notStudied)
        NextReview.Mastered -> stringResource(R.string.detail_mastered)
        NextReview.Today -> stringResource(R.string.detail_today)
        is NextReview.On -> formatMonthDay(n.date, lang)
    }
    val pct = p.accuracyPercent
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier
            .padding(top = 18.dp, bottom = 24.dp)
            .fillMaxWidth()
            .testTag("detail:study")
            .semantics(mergeDescendants = true) {}
            .popShadow(Dimens.popMd, 20.dp)
            .background(Palette.surface, shape)
            .border(2.dp, Palette.outline, shape)
            .padding(16.dp),
    ) {
        val levelSeen = "${stringResource(R.string.detail_level, p.box)} · ${stringResource(R.string.detail_seen, p.seen)} · "
        val nextLabel = stringResource(R.string.detail_next, "\u0000")
        Text(
            buildAnnotatedString {
                append(levelSeen)
                val (before, after) = nextLabel.split("\u0000").let { it[0] to it.getOrElse(1) { "" } }
                append(before)
                withStyle(SpanStyle(fontWeight = FontWeight.Black)) { append(next) }
                append(after)
            },
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.ExtraBold),
        )
        Box(
            Modifier
                .padding(top = 10.dp)
                .fillMaxWidth()
                .height(10.dp)
                .background(Palette.bg2, RoundedCornerShape(5.dp))
                .border(1.5.dp, Palette.outline, RoundedCornerShape(5.dp))
                .semantics { progressBarRangeInfo = ProgressBarRangeInfo(pct / 100f, 0f..1f) },
        ) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(pct / 100f).background(Palette.known, RoundedCornerShape(5.dp)))
        }
        Text(
            stringResource(R.string.detail_accuracy, pct),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold),
            color = Palette.textSub,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}
