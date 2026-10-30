package com.signswipe.app.ui.session

import android.provider.Settings as SystemSettings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.signswipe.app.R
import com.signswipe.app.ui.theme.Dimens
import com.signswipe.app.ui.theme.Palette
import com.signswipe.app.ui.theme.popShadow
import com.signswipe.core.domain.model.Answer
import com.signswipe.core.domain.model.EnterFrom
import com.signswipe.core.domain.swipe.DeckStack
import com.signswipe.core.domain.swipe.DragVisuals
import com.signswipe.core.domain.swipe.SwipeDecider
import com.signswipe.core.domain.swipe.SwipeDecision
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** HTML easing for the fly-out: cubic-bezier(.33,1,.68,1). */
private val FlyEasing = CubicBezierEasing(0.33f, 1f, 0.68f, 1f)

/** HTML easing for card entry: cubic-bezier(.2,.9,.3,1.1). */
private val EnterEasing = CubicBezierEasing(0.2f, 0.9f, 0.3f, 1.1f)

/** HTML settle: cubic-bezier(.34,1.56,.64,1), 300 ms (slight overshoot). */
private val SettleEasing = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

/** True when the system "Remove animations" setting is on (FR-29b). */
@Composable
fun rememberReducedMotion(): Boolean {
    val ctx = LocalContext.current
    return remember(ctx) { SystemSettings.Global.getFloat(ctx.contentResolver, SystemSettings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

/**
 * Drives the top card: drag, fly-out, settle, flip and entry animations (FR-24~26, FR-29b).
 * Buttons use [fly] too, so a button press looks exactly like a swipe.
 */
@Stable
class DeckController internal constructor(private val reduceMotion: Boolean) {
    val x = Animatable(0f)
    val y = Animatable(0f)
    val rotation = Animatable(0f)
    val alpha = Animatable(1f)
    val flip = Animatable(0f)
    /** True from the start of a fly-out until the next card arrives: the stack stays pulled forward. */
    private var flying by mutableStateOf(false)

    /** 0..1: how far the cards behind are pulled forward; follows the card so a settle animates back smoothly. */
    val pull: Float get() = if (flying) 1f else visuals.progress
    var widthPx by mutableFloatStateOf(1f)
    var density by mutableFloatStateOf(1f)
    var busy by mutableStateOf(false)
        internal set
    /** Identity of the card on top; used to tell whether an answer was taken. */
    var topKey: String = ""

    val visuals: DragVisuals get() = DragVisuals.of(x.value / density, widthPx / density)

    suspend fun dragTo(dx: Float, dy: Float) {
        x.snapTo(dx)
        y.snapTo(dy * 0.3f)
        rotation.snapTo(visuals.rotationDeg)
    }

    suspend fun settle() = coroutineScope {
        launch { x.animateTo(0f, tween(300, easing = SettleEasing)) }
        launch { y.animateTo(0f, tween(300, easing = SettleEasing)) }
        launch { rotation.animateTo(0f, tween(300, easing = SettleEasing)) }
    }

    /** Fly the card out (260 ms) and pull the stack forward; the caller then commits the answer. */
    suspend fun fly(answer: Answer) = coroutineScope {
        val s = if (answer == Answer.KNOWN) 1f else -1f
        flying = true
        if (reduceMotion) {
            alpha.animateTo(0f, tween(150))
        } else {
            launch { x.animateTo(s * widthPx * 1.7f, tween(260, easing = FlyEasing)) }
            launch { y.animateTo(30f * density, tween(260, easing = FlyEasing)) }
            launch { rotation.animateTo(s * 22f, tween(260, easing = FlyEasing)) }
        }
    }

    /** A new top card arrived: enter from behind (normal) or from the side it flew to (after Undo). */
    suspend fun enter(from: EnterFrom) = coroutineScope {
        flying = false
        alpha.snapTo(1f)
        flip.snapTo(0f)
        if (reduceMotion) {
            x.snapTo(0f); y.snapTo(0f); rotation.snapTo(0f)
            return@coroutineScope
        }
        when (from) {
            EnterFrom.BEHIND -> {
                val t = DeckStack.at(1, 0f)
                x.snapTo(0f); y.snapTo(t.translateYDp * density); rotation.snapTo(t.rotationDeg)
                launch { y.animateTo(0f, tween(260, easing = EnterEasing)) }
                launch { rotation.animateTo(0f, tween(260, easing = EnterEasing)) }
            }
            EnterFrom.LEFT, EnterFrom.RIGHT -> {
                val s = if (from == EnterFrom.RIGHT) 1f else -1f
                x.snapTo(s * widthPx * 1.6f); y.snapTo(0f); rotation.snapTo(s * 20f)
                launch { x.animateTo(0f, tween(320, easing = EnterEasing)) }
                launch { rotation.animateTo(0f, tween(320, easing = EnterEasing)) }
            }
        }
    }

    suspend fun setFlipped(flipped: Boolean) {
        val target = if (flipped) 180f else 0f
        if (reduceMotion) flip.snapTo(target) else flip.animateTo(target, tween(400, easing = CubicBezierEasing(0.4f, 0.2f, 0.2f, 1f)))
    }

    /** Puts the card back when the answer was not taken (e.g. ignored while another one was being saved). */
    suspend fun reset() {
        flying = false
        alpha.snapTo(1f)
        settle()
    }
}

@Composable
fun rememberDeckController(): DeckController {
    val reduce = rememberReducedMotion()
    return remember(reduce) { DeckController(reduce) }
}

/**
 * The interactive deck: behind cards + top card with swipe/tap gestures (FR-21~26).
 * Answers are committed only after the fly-out animation, through [onAnswer].
 */
@Composable
fun BoxScope.GestureDeck(
    state: SessionUiState,
    deck: DeckController,
    onAnswer: (Answer) -> Unit,
    onFlip: () -> Unit,
    backAudio: @Composable () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val answer by rememberUpdatedState(onAnswer)
    val flipAction by rememberUpdatedState(onFlip)
    val topKey = "${state.index}:${state.top.sign.id.value}:${state.total}"

    // New top card → entry animation. Same card after a fly (answer ignored) → put it back.
    LaunchedEffect(topKey) {
        deck.topKey = topKey
        deck.enter(state.enterFrom)
    }
    LaunchedEffect(state.flipped) { deck.setFlipped(state.flipped) }

    BehindCards(state, deck.pull)

    val readLabel = stringResource(R.string.session_canRead)
    val notYetLabel = stringResource(R.string.session_notYet)
    val peekLabel = stringResource(R.string.session_flipBack)
    val cardLabel = stringResource(R.string.session_cardA11y, state.index + 1, state.total)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val d = LocalDensity.current
        deck.widthPx = with(d) { maxWidth.toPx() }
        deck.density = d.density
        Box(
            Modifier
                .fillMaxSize()
                .testTag("card:top")
                .semantics {
                    contentDescription = cardLabel
                    customActions = listOf(
                        CustomAccessibilityAction(readLabel) { scope.launch { commit(deck, Answer.KNOWN, answer) }; true },
                        CustomAccessibilityAction(notYetLabel) { scope.launch { commit(deck, Answer.UNKNOWN, answer) }; true },
                        CustomAccessibilityAction(peekLabel) { flipAction(); true },
                    )
                }
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 1f)
                    translationX = deck.x.value
                    translationY = deck.y.value
                    rotationZ = deck.rotation.value
                    alpha = deck.alpha.value
                }
                .pointerInput(topKey) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        if (deck.busy) return@awaitEachGesture
                        val tracker = VelocityTracker()
                        tracker.addPosition(down.uptimeMillis, down.position)
                        var dx = 0f
                        var dy = 0f
                        var lastTime = down.uptimeMillis
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) { lastTime = change.uptimeMillis; break }
                            val delta = change.positionChange()
                            dx += delta.x; dy += delta.y
                            tracker.addPosition(change.uptimeMillis, change.position)
                            change.consume()
                            lastTime = change.uptimeMillis
                            scope.launch { deck.dragTo(dx, dy) }
                        }
                        val vx = tracker.calculateVelocity().x / density
                        when (SwipeDecider.decide(dx / density, dy / density, vx, lastTime - down.uptimeMillis, size.width / density)) {
                            SwipeDecision.TAP -> { scope.launch { deck.dragTo(0f, 0f) }; flipAction() }
                            SwipeDecision.SETTLE -> scope.launch { deck.settle() }
                            SwipeDecision.FLY_RIGHT -> scope.launch { commit(deck, Answer.KNOWN, answer) }
                            SwipeDecision.FLY_LEFT -> scope.launch { commit(deck, Answer.UNKNOWN, answer) }
                        }
                    }
                }
                // v1.8: the swipe card is the one surface with a (soft) shadow — REDESIGN_V2 §2.1
                .shadow(10.dp, CardShape, clip = false, ambientColor = androidx.compose.ui.graphics.Color(0x14111111), spotColor = androidx.compose.ui.graphics.Color(0x1F111111))
                .border(1.dp, Palette.outline, CardShape),
        ) {
            val rot = deck.flip.value
            val back = rot > 90f
            Box(Modifier.fillMaxSize().graphicsLayer { rotationY = if (back) rot - 180f else rot; cameraDistance = 14f * density }) {
                if (back) CardBack(state.top.sign, state.settings.showReading, audio = backAudio) else CardFront(state.top.sign, state.top.kind, state.settings.highlight)
            }
            val v = deck.visuals
            Stamp(stringResource(R.string.session_stampYes), Palette.stampYes, Palette.knownDark, -14f, v.yesAlpha, Modifier.align(Alignment.TopStart).padding(start = 18.dp, top = 56.dp))
            Stamp(stringResource(R.string.session_stampNo), Palette.stampNo, Palette.unknownDark, 14f, v.noAlpha, Modifier.align(Alignment.TopEnd).padding(end = 18.dp, top = 56.dp))
        }
    }
}

/**
 * Fly, then commit the answer. If the same card is still on top a moment later (the answer was not taken,
 * e.g. ignored while the answer sheet was open) the card comes back instead of staying off-screen.
 */
suspend fun commit(deck: DeckController, a: Answer, onAnswer: (Answer) -> Unit) = coroutineScope {
    if (deck.busy) return@coroutineScope
    deck.busy = true
    val key = deck.topKey
    try {
        deck.fly(a)
        onAnswer(a)
    } finally {
        deck.busy = false
    }
    launch {
        delay(900)
        if (deck.topKey == key && (deck.x.value != 0f || deck.alpha.value < 1f)) deck.reset()
    }
}

/** "I CAN READ" / "NOT YET" stamp (HTML `.stamp`). */
@Composable
private fun Stamp(text: String, color: Color, shadow: Color, rotation: Float, alpha: Float, modifier: Modifier) {
    if (alpha <= 0f) return
    Text(
        text,
        style = MaterialTheme.typography.headlineSmall,
        color = color,
        modifier = modifier
            .graphicsLayer { this.alpha = alpha; rotationZ = rotation }
            .popShadow(Dimens.popMd, 16.dp, shadow)
            .background(Color.White, RoundedCornerShape(16.dp))
            .border(4.dp, color, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp),
    )
}
