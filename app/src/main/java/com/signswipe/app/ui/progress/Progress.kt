package com.signswipe.app.ui.progress

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.offset
import com.signswipe.app.ui.common.LocalSeason
import com.signswipe.app.ui.common.accent
import com.signswipe.app.ui.common.emoji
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.signswipe.app.ui.common.currentLang
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.domain.stats.CalendarDay
import com.signswipe.core.domain.stats.PodiumEntry
import java.time.DayOfWeek
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

sealed interface ProgressEffect {
    data object OpenSession : ProgressEffect
    data object NothingToStudy : ProgressEffect
}

/** SCR-40 (FR-70~73). v1.11 FR-190/191: a study calendar and the top-3 podium. */
class ProgressViewModel(private val stats: GetProgressStats, private val startSession: StartSession) : ViewModel() {
    private val _state = MutableStateFlow<ProgressStats?>(null)
    val state: StateFlow<ProgressStats?> = _state.asStateFlow()
    private val effects = Channel<ProgressEffect>(Channel.BUFFERED)
    val effect = effects.receiveAsFlow()
    private var starting = false
    private var month: YearMonth? = null

    fun refresh() {
        viewModelScope.launch { _state.value = stats(month) }
    }

    /** FR-190: ‹ › move one month; the calendar never goes past this month. */
    fun showMonth(m: YearMonth) {
        month = m
        refresh()
    }

    /** FR-73 empty-state Start → a normal session. */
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
fun ProgressRoute(onOpenSign: (SignId) -> Unit = {}, onOpenSession: () -> Unit) {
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
    val signs = remember(c) { c.content.signs().associateBy { it.id } }
    state?.let { ProgressScreen(it, signs, { vm.start(null) }, vm::showMonth, onOpenSign) }
}

@Composable
fun ProgressScreen(
    s: ProgressStats,
    signs: Map<SignId, Sign>,
    onStart: () -> Unit,
    onMonth: (YearMonth) -> Unit = {},
    onOpenSign: (SignId) -> Unit = {},
) {
    Column(Modifier.fillMaxSize().testTag("progress:content")) {
        TopBar(stringResource(R.string.progress_title))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            CalendarCard(s, onMonth, Modifier.padding(horizontal = 16.dp))
            if (s.isEmpty) {
                EmptyState("📈", stringResource(R.string.progress_empty_title), stringResource(R.string.progress_empty_body)) {
                    PopButton(stringResource(R.string.progress_start), onStart)
                }
            } else {
                Section(stringResource(R.string.progress_podium))
                Text(
                    stringResource(R.string.progress_podiumSub), style = MaterialTheme.typography.bodyMedium, color = Palette.textSub,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                )
                Podium(s.podium, signs, onOpenSign)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Section(title: String) = Text(
    title,
    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 4.dp).semantics { heading() },
)

private fun Lang.locale(): Locale = when (this) {
    Lang.JA -> Locale.JAPANESE
    Lang.ZH -> Locale.SIMPLIFIED_CHINESE
    Lang.ZH_TW -> Locale.TRADITIONAL_CHINESE
    Lang.KO -> Locale.KOREAN
    else -> Locale.ENGLISH
}

/** Month title in the reader's language: "October 2026", "2026年10月", (v1.16.2, developer Korean) "2026년 10월". */
fun monthTitle(m: YearMonth, lang: Lang): String = when (lang) {
    Lang.EN -> m.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH))
    Lang.KO -> "${m.year}년 ${m.monthValue}월"
    else -> "${m.year}年${m.monthValue}月"
}

/** Weekday headers, Monday first, as short words ("Mon", "月", "周一") — single letters read as a puzzle. */
fun weekdayHeaders(lang: Lang): List<String> =
    DayOfWeek.entries.map { it.getDisplayName(TextStyle.SHORT, lang.locale()) }

/** FR-190: Duolingo-style month — studied days filled, today ringed, streak and days studied on top. */
@Composable
private fun CalendarCard(s: ProgressStats, onMonth: (YearMonth) -> Unit, modifier: Modifier) {
    val lang = currentLang()
    val m = s.month
    val shape = RoundedCornerShape(20.dp)
    Column(modifier.fillMaxWidth().testTag("progress:calendar").background(Palette.bg2, shape).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.progress_calendar), style = MaterialTheme.typography.labelLarge, color = Palette.textSub)
                Text(monthTitle(m.month, lang), style = MaterialTheme.typography.titleLarge, color = Palette.ink, modifier = Modifier.testTag("cal:title"))
            }
            MonthArrow(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(R.string.progress_prevMonth), m.hasPrev, "cal:prev") { onMonth(m.month.minusMonths(1)) }
            MonthArrow(Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(R.string.progress_nextMonth), m.hasNext, "cal:next") { onMonth(m.month.plusMonths(1)) }
        }
        Row(Modifier.padding(top = 10.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill(stringResource(R.string.progress_streakLine, s.streak), Palette.amberSoft, "cal:streak")
            Pill(pluralStringResource(R.plurals.progress_days, m.studiedDays, m.studiedDays), Palette.surface, "cal:days")
        }
        Row(Modifier.fillMaxWidth()) {
            weekdayHeaders(lang).forEach { d ->
                Text(d, style = MaterialTheme.typography.labelMedium, color = Palette.textSub, textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.weight(1f).testTag("cal:wd"))
            }
        }
        val cells: List<CalendarDay?> = List(m.leadingBlanks) { null } + m.days
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                week.forEach { d -> Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { if (d != null) DayCell(d, lang) } }
                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Pill(text: String, bg: androidx.compose.ui.graphics.Color, tag: String) = Text(
    text, style = MaterialTheme.typography.labelLarge, color = Palette.ink,
    modifier = Modifier.testTag(tag).background(bg, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 6.dp),
)

@Composable
private fun MonthArrow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, tag: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(androidx.compose.foundation.shape.CircleShape).testTag(tag)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = if (enabled) Palette.ink else Palette.line, modifier = Modifier.size(26.dp)) }
}

@Composable
private fun DayCell(d: CalendarDay, lang: Lang) {
    val circle = androidx.compose.foundation.shape.CircleShape
    val state = when {
        d.studied -> "studied"
        d.isToday -> "today"
        d.isFuture -> "future"
        else -> "none"
    }
    val desc = d.date.format(DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM).withLocale(lang.locale())) +
        if (d.count > 0) ", " + pluralStringResource(R.plurals.progress_cards, d.count, d.count) else ""
    // v1.15 FR-201: with seasonal touches on, today's ring takes the season's color and a tiny mark.
    val season = LocalSeason.current
    Box(
        Modifier
            .size(36.dp)
            .testTag("cal:${d.date.dayOfMonth}:$state")
            .semantics { contentDescription = desc }
            // studied = streak orange (full when a session was finished, soft when only some cards were answered); today = ink ring
            .then(if (d.studied) Modifier.background(if (d.done) Palette.amber else Palette.amberSoft, circle) else Modifier)
            .then(if (d.isToday) Modifier.border(2.dp, season?.accent() ?: Palette.ink, circle) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (d.isToday && season != null) {
            Text(
                season.emoji(),
                fontSize = 9.sp,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp).testTag("cal:season:${season.key}").clearAndSetSemantics { },
            )
        }
        Text(
            "${d.date.dayOfMonth}",
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (d.studied || d.isToday) FontWeight.Bold else FontWeight.Normal),
            color = if (d.isFuture) Palette.textSub.copy(alpha = 0.5f) else Palette.ink,
        )
    }
}

private val GOLD = androidx.compose.ui.graphics.Color(0xFFF6C744)
private val SILVER = androidx.compose.ui.graphics.Color(0xFFC9D1DA)
private val BRONZE = androidx.compose.ui.graphics.Color(0xFFE0A774)

/** FR-191: 2nd · 1st · 3rd on steps of different heights, like a winners' podium. */
@Composable
private fun Podium(top: List<PodiumEntry>, signs: Map<SignId, Sign>, onOpen: (SignId) -> Unit) {
    if (top.isEmpty()) {
        Text(
            stringResource(R.string.progress_podiumEmpty), style = MaterialTheme.typography.bodyLarge, color = Palette.textSub,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(24.dp).testTag("podium:empty"),
        )
        return
    }
    val places = listOf(1, 0, 2) // left: 2nd, middle: 1st, right: 3rd
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("podium"), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        places.forEach { i ->
            val e = top.getOrNull(i)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                if (e != null) {
                    val sign = signs[e.id]
                    val label = sign?.hangul.orEmpty() + ", " + stringResource(R.string.progress_timesRight, e.known)
                    if (i == 0) Text("👑", fontSize = 24.sp)
                    Box(
                        Modifier.size(if (i == 0) 72.dp else 60.dp).clip(androidx.compose.foundation.shape.CircleShape)
                            .border(3.dp, listOf(GOLD, SILVER, BRONZE)[i], androidx.compose.foundation.shape.CircleShape)
                            .background(Palette.bg2)
                            .clickable(role = Role.Button) { onOpen(e.id) }
                            .semantics { contentDescription = label }
                            .testTag("podium:${i + 1}:${e.id.value}"),
                    ) { sign?.let { AssetImage(it.image, null, Modifier.fillMaxSize()) } }
                    // v1.14.1 (expert): a long name (나도먹고 너도먹고) shrinks on one line instead of breaking mid-word
                    com.signswipe.app.ui.common.AutoSizeText(sign?.hangul.orEmpty(), style = MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center), color = Palette.ink, modifier = Modifier.padding(top = 6.dp).testTag("podium:name"))
                    Text(stringResource(R.string.progress_timesRight, e.known), style = MaterialTheme.typography.labelMedium, color = Palette.textSub, maxLines = 1)
                }
                Box(
                    Modifier.padding(top = 8.dp).fillMaxWidth().height(listOf(96.dp, 68.dp, 48.dp)[i])
                        .background(listOf(GOLD, SILVER, BRONZE)[i], RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)),
                    contentAlignment = Alignment.TopCenter,
                ) { Text("${i + 1}", style = MaterialTheme.typography.headlineSmall, color = Palette.ink, modifier = Modifier.padding(top = 8.dp)) }
            }
        }
    }
}
