package com.signswipe.app.ui.result

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.signswipe.app.R
import com.signswipe.app.ui.common.SignThumb
import com.signswipe.app.ui.common.LocalSeason
import com.signswipe.app.ui.common.confetti
import com.signswipe.core.domain.model.Season
import com.signswipe.app.ui.components.PopButton
import com.signswipe.app.ui.components.TextAction
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.navigation.LocalToast
import com.signswipe.app.ui.session.LastResult
import com.signswipe.app.ui.session.rememberReducedMotion
import com.signswipe.app.ui.theme.Dimens
import com.signswipe.app.ui.theme.Palette
import com.signswipe.app.ui.theme.popShadow
import com.signswipe.core.application.StartSession
import com.signswipe.core.domain.model.Sign
import com.signswipe.core.domain.model.SessionResult
import com.signswipe.core.domain.model.SignId
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlin.random.Random

sealed interface ResultEffect {
    data object OpenSession : ResultEffect
    data object NothingToStudy : ResultEffect
}

/** SCR-24 (FR-50~54). Shows the hand-over from the session; "Study again" starts a new normal session. */
class ResultViewModel(lastResult: LastResult, private val startSession: StartSession) : ViewModel() {
    private val _result = MutableStateFlow(lastResult.value)
    val result: StateFlow<SessionResult?> = _result
    private val effects = Channel<ResultEffect>(Channel.BUFFERED)
    val effect = effects.receiveAsFlow()
    private var starting = false

    fun again() {
        if (starting) return
        starting = true
        viewModelScope.launch {
            try {
                effects.send(if (startSession() != null) ResultEffect.OpenSession else ResultEffect.NothingToStudy)
            } finally {
                starting = false
            }
        }
    }
}

@Composable
fun ResultRoute(onContinue: () -> Unit, onAgain: () -> Unit, onOpenDetail: (SignId) -> Unit) {
    val c = LocalAppContainer.current
    val vm: ResultViewModel = viewModel(factory = viewModelFactory { initializer { ResultViewModel(c.lastResult, c.startSession) } })
    val result by vm.result.collectAsStateWithLifecycle()
    val toast = LocalToast.current
    val res = LocalContext.current.resources
    val again by rememberUpdatedState(onAgain)
    val cont by rememberUpdatedState(onContinue)
    LaunchedEffect(vm) {
        vm.effect.collect { e ->
            when (e) {
                ResultEffect.OpenSession -> again()
                ResultEffect.NothingToStudy -> toast.show(res.getString(R.string.toast_nothing))
            }
        }
    }
    // Nothing to show (e.g. the app was restarted on this screen): go home.
    LaunchedEffect(result) { if (result == null) cont() }
    BackHandler { cont() } // FR-54: back = Continue
    val signs = remember(c) { c.content.signs().associateBy { it.id } }
    result?.let { ResultScreen(it, signs, onContinue, vm::again, onOpenDetail) }
}

@Composable
fun ResultScreen(r: SessionResult, signs: Map<SignId, Sign>, onContinue: () -> Unit, onAgain: () -> Unit, onOpenDetail: (SignId) -> Unit) {
    Box(Modifier.fillMaxSize().testTag("screen:result")) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 28.dp)) {
                Hero(r.good)
                Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 22.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Tile(stringResource(R.string.result_read), "✓ ${r.read}", Palette.known, Palette.knownDark, Modifier.weight(1f))
                    Tile(stringResource(R.string.result_notYet), "${r.notYet}", Palette.unknown, Palette.unknownDark, Modifier.weight(1f))
                    Tile(stringResource(R.string.result_accuracy), "${r.accuracy}%", Palette.brand, Palette.brandDark, Modifier.weight(1f))
                }
                if (r.streakUp) StreakCard(r.streak)
                Text(
                    stringResource(R.string.result_review),
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 12.dp).semantics { heading() },
                )
                val missed = r.missed.mapNotNull { signs[it] }
                if (missed.isEmpty()) {
                    Text(stringResource(R.string.result_perfect), style = MaterialTheme.typography.bodyLarge, color = Palette.textSub, modifier = Modifier.padding(horizontal = 16.dp))
                } else {
                    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        missed.chunked(2).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                row.forEach { s -> SignThumb(s, { onOpenDetail(s.id) }, Modifier.weight(1f)) }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
            Box(Modifier.fillMaxWidth().height(2.dp).background(Palette.line))
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PopButton(stringResource(R.string.result_continue), onContinue)
                TextAction(stringResource(R.string.result_again), onAgain)
            }
        }
        if (r.good) Confetti()
    }
}

@Composable
private fun Hero(good: Boolean) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 0.dp).padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        // v1.13: a finished session always gets Kabi's happy face (the title still says how it went)
        com.signswipe.app.ui.common.Kabi(com.signswipe.app.ui.common.KabiMood.HAPPY, size = 120.dp)
        Text(
            stringResource(if (good) R.string.result_good_title else R.string.result_meh_title),
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 28.sp, fontWeight = FontWeight.Black),
            color = if (good) Palette.amberDeep else Palette.brandDark,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 10.dp).semantics { heading() },
        )
        Text(
            stringResource(if (good) R.string.result_good_body else R.string.result_meh_body),
            style = MaterialTheme.typography.bodyLarge, color = Palette.textSub, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun Tile(label: String, value: String, color: Color, dark: Color, modifier: Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.popShadow(Dimens.popSm, 16.dp).background(Palette.surface, shape).border(1.dp, Palette.outline, shape).semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        com.signswipe.app.ui.common.AutoSizeText(
            label,
            MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
            // v1.8: the accent is now dark, so its header needs white text (ink on the light answer colours)
            color = if (color.luminance() < 0.2f) Palette.onBrand else Palette.ink, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().background(color, RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)).padding(horizontal = 4.dp, vertical = 4.dp),
        )
        Text(value, style = MaterialTheme.typography.headlineSmall.copy(fontSize = 22.sp, fontWeight = FontWeight.Black), color = dark, modifier = Modifier.padding(vertical = 10.dp))
    }
}

/** FR-52: "🔥 n day streak!" whose number ticks up from the old value after 0.6 s. */
@Composable
private fun StreakCard(streak: Int) {
    var shown by rememberSaveable { mutableIntStateOf(maxOf(0, streak - 1)) }
    LaunchedEffect(streak) {
        delay(600)
        shown = streak
    }
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .padding(start = 16.dp, end = 16.dp, top = 14.dp)
            .fillMaxWidth()
            .testTag("result:streak")
            .popShadow(Dimens.popMd, 20.dp, Palette.amberDeep) // HTML: border-color var(--streak)
            .background(Palette.surface, shape)
            .border(3.dp, Palette.amber, shape)
            .padding(16.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("🔥", fontSize = 34.sp)
        Column {
            Text(pluralStringResource(R.plurals.result_streak, shown, shown), style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Black), color = Palette.amberDeep)
            Text(stringResource(R.string.result_streakSub), style = MaterialTheme.typography.bodyMedium, color = Palette.textSub)
        }
    }
}

private val CONFETTI = listOf(Color(0xFF58CC02), Color(0xFF1CB0F6), Color(0xFFFF9600), Color(0xFFFFC800), Color(0xFFFF4B4B), Color(0xFFCE82FF))

private class Piece(val x: Float, val delay: Float, val duration: Float, val color: Color, val spin: Float)

/**
 * FR-50: 46 pieces falling for 0.7–1.2 s (delay up to 0.3 s); skipped with reduced motion.
 * v1.15 FR-201: with seasonal touches on, the pieces become petals, drops, leaves or snowflakes.
 */
@Composable
private fun Confetti() {
    val season = LocalSeason.current
    // Plays once per result: not again after rotation or coming back from a sign detail.
    var played by rememberSaveable { mutableStateOf(false) }
    if (rememberReducedMotion() || played) return
    val colors = season?.confetti() ?: CONFETTI
    val pieces = remember { List(46) { i -> Piece(Random.nextFloat(), Random.nextFloat() * 0.3f, 0.7f + Random.nextFloat() * 0.5f, colors[i % colors.size], Random.nextFloat() * 360f) } }
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        t.animateTo(1.6f, tween(1_600, easing = LinearEasing))
        played = true
    }
    if (t.value >= 1.6f) return
    Canvas(Modifier.fillMaxSize().testTag(if (season == null) "confetti" else "confetti:${season.key}")) {
        val w = 9.dp.toPx()
        val h = 14.dp.toPx()
        pieces.forEach { p ->
            val local = ((t.value - p.delay) / p.duration).coerceIn(0f, 1f)
            if (local <= 0f || local >= 1f) return@forEach
            val eased = local * local // ease-in fall
            val y = -h + eased * (size.height + h)
            rotate(p.spin + local * 540f, Offset(p.x * size.width, y)) {
                val at = Offset(p.x * size.width - w / 2, y - h / 2)
                when (season) {
                    null -> drawRoundRect(p.color, at, Size(w, h), CornerRadius(2.dp.toPx()))
                    Season.SPRING -> drawOval(p.color, at, Size(w * 1.2f, h * 0.8f)) // petal
                    Season.SUMMER -> drawOval(p.color, at, Size(w, h)) // drop
                    Season.AUTUMN -> drawRoundRect(p.color, at, Size(w * 1.3f, h), CornerRadius(w, w * 0.2f)) // leaf
                    Season.WINTER -> {
                        drawCircle(p.color, w * 0.6f, Offset(p.x * size.width, y)) // snow
                        drawCircle(Color(0xFF8FB8DE), w * 0.6f, Offset(p.x * size.width, y), style = Stroke(1.dp.toPx()))
                    }
                }
            }
        }
    }
}

