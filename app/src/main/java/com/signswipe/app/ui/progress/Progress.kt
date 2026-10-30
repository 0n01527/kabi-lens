package com.signswipe.app.ui.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.signswipe.app.R
import com.signswipe.app.ui.common.AssetImage
import com.signswipe.app.ui.common.categoryLabel
import com.signswipe.app.ui.components.EmptyState
import com.signswipe.app.ui.components.PopButton
import com.signswipe.app.ui.components.StatTile
import com.signswipe.app.ui.components.TopBar
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.navigation.LocalToast
import com.signswipe.app.ui.theme.Dimens
import com.signswipe.app.ui.theme.Palette
import com.signswipe.app.ui.theme.popShadow
import com.signswipe.core.application.GetProgressStats
import com.signswipe.core.application.StartSession
import com.signswipe.core.domain.model.Category
import com.signswipe.core.domain.model.SessionMode
import com.signswipe.core.domain.model.Sign
import com.signswipe.core.domain.stats.DayBar
import com.signswipe.core.domain.stats.ProgressStats
import com.signswipe.core.domain.stats.TopicProgress
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

sealed interface ProgressEffect {
    data object OpenSession : ProgressEffect
    data object NothingToStudy : ProgressEffect
}

/** SCR-40 (FR-70~73). */
class ProgressViewModel(private val stats: GetProgressStats, private val startSession: StartSession) : ViewModel() {
    private val _state = MutableStateFlow<ProgressStats?>(null)
    val state: StateFlow<ProgressStats?> = _state.asStateFlow()
    private val effects = Channel<ProgressEffect>(Channel.BUFFERED)
    val effect = effects.receiveAsFlow()
    private var starting = false

    fun refresh() {
        viewModelScope.launch { _state.value = stats() }
    }

    /** FR-72 topic row → that topic's session; FR-73 empty-state Start → a normal session. */
    fun start(topic: Category?) {
        if (starting) return
        starting = true
        viewModelScope.launch {
            try {
                val s = startSession(if (topic == null) SessionMode.Normal else SessionMode.Topic(topic))
                effects.send(if (s != null) ProgressEffect.OpenSession else ProgressEffect.NothingToStudy)
            } finally {
                starting = false
            }
        }
    }
}

@Composable
fun ProgressRoute(onOpenSession: () -> Unit) {
    val c = LocalAppContainer.current
    val vm: ProgressViewModel = viewModel(factory = viewModelFactory { initializer { ProgressViewModel(c.progressStats, c.startSession) } })
    val state by vm.state.collectAsStateWithLifecycle()
    val toast = LocalToast.current
    val res = LocalContext.current.resources
    val open by rememberUpdatedState(onOpenSession)
    LaunchedEffect(Unit) { vm.refresh() }
    LaunchedEffect(vm) {
        vm.effect.collect {
            when (it) {
                ProgressEffect.OpenSession -> open()
                ProgressEffect.NothingToStudy -> toast.show(res.getString(R.string.toast_nothing))
            }
        }
    }
    val covers = remember(c) { c.content.signs().groupBy { it.category }.mapValues { it.value.first() } }
    state?.let { ProgressScreen(it, covers, vm::start) }
}

@Composable
fun ProgressScreen(s: ProgressStats, covers: Map<Category, Sign>, onStart: (Category?) -> Unit) {
    Column(Modifier.fillMaxSize().testTag("progress:content")) {
        TopBar(stringResource(R.string.progress_title))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(Icons.Rounded.LocalFireDepartment, Palette.amber, s.streak, stringResource(R.string.stat_streak), Modifier.weight(1f))
                StatTile(Icons.Rounded.Visibility, Palette.brand, s.studied, stringResource(R.string.stat_studied), Modifier.weight(1f))
                StatTile(Icons.Rounded.Verified, Palette.known, s.mastered, stringResource(R.string.stat_mastered), Modifier.weight(1f))
            }
            if (s.isEmpty) {
                EmptyState("📈", stringResource(R.string.progress_empty_title), stringResource(R.string.progress_empty_body)) {
                    PopButton(stringResource(R.string.progress_start), { onStart(null) })
                }
            } else {
                Section(stringResource(R.string.progress_week))
                WeekBars(s.week)
                Section(stringResource(R.string.progress_byTopic))
                s.topics.forEach { t -> TopicRow(t, covers[t.category], { onStart(t.category) }) }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun Section(title: String) = Text(
    title,
    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 12.dp).semantics { heading() },
)

/** FR-71: 7 bars, today highlighted; a tap shows "n cards" for 1.5 s. */
@Composable
private fun WeekBars(week: List<DayBar>) {
    val initials = stringResource(R.string.week_initials).codePoints().toArray().map { String(Character.toChars(it)) }
    var tip by remember { mutableStateOf<Int?>(null) }
    var tipId by remember { mutableStateOf(0) }
    LaunchedEffect(tipId) {
        if (tip != null) {
            delay(TIP_MS)
            tip = null
        }
    }
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .popShadow(Dimens.popSm, 20.dp)
            .background(Palette.surface, shape)
            .border(1.dp, Palette.outline, shape)
            .padding(16.dp)
            .height(130.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        week.forEachIndexed { i, d ->
            val label = initials.getOrElse((d.date.dayOfWeek.value - 1)) { "" }
            val cards = pluralStringResource(R.plurals.progress_cards, d.count, d.count)
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("bar:$i")
                    .semantics(mergeDescendants = true) { contentDescription = "$label, $cards" }
                    .clickable(role = Role.Button) { tip = i; tipId++ },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom),
            ) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    val barShape = RoundedCornerShape(8.dp)
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 6.dp) // empty days still show a stub (HTML min-height: 6px)
                            .fillMaxHeight(d.height.coerceIn(0f, 1f))
                            .then(
                                if (d.isToday) {
                                    Modifier.background(Brush.verticalGradient(listOf(Palette.known, Palette.brand)), barShape).border(1.dp, Palette.outline, barShape)
                                } else {
                                    Modifier.background(Palette.line, barShape)
                                },
                            ),
                    )
                    if (tip == i) {
                        Text(
                            cards,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = Palette.bg,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.align(Alignment.TopCenter).testTag("bar:tip").background(Palette.text, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp), color = Palette.textSub)
            }
        }
    }
}

const val TIP_MS = 1_500L

/** FR-72: topic icon, name, studied/total, two-colour bar (mastered mint + learning cyan). Tap → topic session. */
@Composable
private fun TopicRow(t: TopicProgress, cover: Sign?, onClick: () -> Unit) {
    val name = categoryLabel(t.category)
    Row(
        Modifier
            .fillMaxWidth()
            .testTag("topic:${t.category.key}")
            .semantics(mergeDescendants = true) {}
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // v1.10.2: the topic icon on a soft circle instead of a busy street photo
        Box(Modifier.size(44.dp).background(Palette.bg2, androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
            Text(t.category.emoji, style = MaterialTheme.typography.titleMedium)
        }
        Column(Modifier.weight(1f)) {
            Row {
                Text(name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 1)
                Text("${t.mastered + t.learning}/${t.total}", style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = Palette.textSub)
            }
            val barShape = RoundedCornerShape(6.dp)
            Row(Modifier.padding(top = 8.dp).fillMaxWidth().height(12.dp).clip(barShape).background(Palette.line).border(1.dp, Palette.outline, barShape)) {
                if (t.mastered > 0) Box(Modifier.fillMaxHeight().weight(t.masteredFraction).background(Palette.known))
                if (t.learning > 0) Box(Modifier.fillMaxHeight().weight(t.learningFraction).background(Palette.brand))
                val rest = 1f - t.masteredFraction - t.learningFraction
                if (rest > 0f) Spacer(Modifier.weight(rest))
            }
        }
    }
}
