package com.signswipe.app.ui.onboarding

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.signswipe.app.R
import com.signswipe.app.ui.common.AssetImage
import com.signswipe.app.ui.common.currentLang
import com.signswipe.app.ui.components.PopButton
import com.signswipe.app.ui.components.PopStyle
import com.signswipe.app.ui.components.TextAction
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.theme.Dimens
import com.signswipe.app.ui.theme.Palette
import com.signswipe.app.ui.theme.popShadow
import com.signswipe.core.domain.model.Sign
import com.signswipe.core.domain.model.SignId

const val ONBOARDING_PAGES = 3

/** SCR-01 (FR-02, FR-03). Pages swipe with ≥50dp horizontal drags; Skip on pages 1–2. */
@Composable
fun OnboardingRoute(onFinish: () -> Unit) {
    val signs = LocalAppContainer.current.content.signs()
    OnboardingScreen(signs, onFinish)
}

@Composable
fun OnboardingScreen(signs: List<Sign>, onFinish: () -> Unit) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    val threshold = with(LocalDensity.current) { 50.dp.toPx() }
    var drag by remember { mutableFloatStateOf(0f) }
    val titles = listOf(R.string.ob_1_title, R.string.ob_2_title, R.string.ob_3_title)
    val bodies = listOf(R.string.ob_1_body, R.string.ob_2_body, R.string.ob_3_body)
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("screen:onboarding")
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { drag = 0f },
                    onHorizontalDrag = { _, d -> drag += d },
                    onDragEnd = {
                        if (drag < -threshold && page < ONBOARDING_PAGES - 1) page++ else if (drag > threshold && page > 0) page--
                        drag = 0f
                    },
                )
            },
    ) {
        Box(Modifier.fillMaxWidth().height(56.dp), contentAlignment = Alignment.CenterEnd) {
            // v1.13: Kabi (default face) guides the tutorial
            com.signswipe.app.ui.common.Kabi(com.signswipe.app.ui.common.KabiMood.DEFAULT, Modifier.align(Alignment.CenterStart).padding(start = 12.dp), size = 52.dp)
            if (page < ONBOARDING_PAGES - 1) TextAction(stringResource(R.string.ob_skip), onFinish, Modifier.width(120.dp), color = Palette.brandDark)
        }
        Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.height(340.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                when (page) {
                    0 -> Collage(signs)
                    1 -> SwipeDemo(signs.firstOrNull())
                    else -> FlipDemo(signs.firstOrNull())
                }
            }
            Text(stringResource(titles[page]), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            Text(stringResource(bodies[page]), style = MaterialTheme.typography.bodyLarge, color = Palette.textSub, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp))
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
            repeat(ONBOARDING_PAGES) { i ->
                Box(
                    Modifier
                        .height(10.dp)
                        .width(if (i == page) 26.dp else 10.dp)
                        .background(pageDotColor(i == page), RoundedCornerShape(5.dp))
                        .border(1.dp, Palette.outline, RoundedCornerShape(5.dp)),
                )
            }
        }
        PopButton(
            stringResource(if (page < ONBOARDING_PAGES - 1) R.string.ob_continue else R.string.ob_start),
            onClick = { if (page < ONBOARDING_PAGES - 1) page++ else onFinish() },
            style = PopStyle.Cyan,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        )
    }
}

@Composable
private fun Photo(sign: Sign?, modifier: Modifier) {
    Box(modifier.popShadow(Dimens.popMd, 20.dp).clip(RoundedCornerShape(20.dp)).border(1.dp, Palette.outline, RoundedCornerShape(20.dp))) {
        if (sign != null) AssetImage(sign.image, null, Modifier.fillMaxSize())
    }
}

/** Page 1: four floating photos (HTML `.collage`). */
@Composable
private fun Collage(signs: List<Sign>) {
    val a = signs.firstOrNull { it.id == SignId("s01") } ?: signs.firstOrNull()
    val b = signs.getOrNull(1)
    val c = signs.getOrNull(4) ?: signs.getOrNull(2)
    val d = signs.getOrNull(8) ?: signs.getOrNull(3)
    val still = com.signswipe.app.ui.session.rememberReducedMotion() // FR-29b: no floating
    val t = rememberInfiniteTransition(label = "floaty")
    val f1a by t.animateFloat(0f, -8f, infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "f1")
    val f2a by t.animateFloat(0f, -8f, infiniteRepeatable(tween(1700, 400, FastOutSlowInEasing), RepeatMode.Reverse), label = "f2")
    val f1 = if (still) 0f else f1a
    val f2 = if (still) 0f else f2a
    Box(Modifier.width(320.dp).height(340.dp)) {
        Photo(b, Modifier.offset(10.dp, (40f + f1).dp).rotate(-10f).size(150.dp, 200.dp))
        Photo(c, Modifier.offset(160.dp, (30f + f2).dp).rotate(9f).size(150.dp, 200.dp))
        Photo(d, Modifier.offset(30.dp, 170.dp).rotate(6f).size(110.dp, 146.dp))
        Photo(a, Modifier.offset(85.dp, (110f + f2).dp).rotate(-2f).size(150.dp, 200.dp))
    }
}

/** Page 2: a card swiping right ("I CAN READ") then left ("NOT YET") (HTML obSwipe/obYes/obNo, 4 s loop). */
@Composable
private fun SwipeDemo(sign: Sign?) {
    val t = rememberInfiniteTransition(label = "swipe")
    val xa by t.animateFloat(0f, 0f, infiniteRepeatable(keyframes {
        durationMillis = 4000
        0f at 400; 150f at 1200; 150f at 1600; 0f at 1640; 0f at 2400; -150f at 3200; -150f at 3600; 0f at 3640
    }), label = "x")
    val yesA by t.animateFloat(0f, 0f, infiniteRepeatable(keyframes { durationMillis = 4000; 0f at 400; 1f at 1000; 1f at 1600; 0f at 1640 }), label = "yes")
    val noA by t.animateFloat(0f, 0f, infiniteRepeatable(keyframes { durationMillis = 4000; 0f at 2400; 1f at 3000; 1f at 3600; 0f at 3640 }), label = "no")
    // FR-29b: with animations removed the card stays put and both stamps show what the swipes mean.
    val still = com.signswipe.app.ui.session.rememberReducedMotion()
    val x = if (still) 0f else xa
    val yes = if (still) 1f else yesA
    val no = if (still) 1f else noA
    Box(Modifier.size(180.dp, 240.dp).graphicsLayer { translationX = x * density; rotationZ = x / 150f * 16f; alpha = 1f - (kotlin.math.abs(x) / 150f) * 0.6f }) {
        Photo(sign, Modifier.fillMaxSize())
        DemoStamp(stringResource(R.string.session_stampYes), Palette.stampYes, Modifier.align(Alignment.TopStart).padding(10.dp).graphicsLayer { alpha = yes; rotationZ = -14f })
        DemoStamp(stringResource(R.string.session_stampNo), Palette.stampNo, Modifier.align(Alignment.TopEnd).padding(10.dp).graphicsLayer { alpha = no; rotationZ = 14f })
    }
}

@Composable
private fun DemoStamp(text: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = color,
        modifier = modifier.background(Palette.surface, RoundedCornerShape(10.dp)).border(3.dp, color, RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

/** Page 3: the card flips to its answer and back (HTML obFlip). */
@Composable
private fun FlipDemo(sign: Sign?) {
    val t = rememberInfiniteTransition(label = "flip")
    val ra by t.animateFloat(0f, 0f, infiniteRepeatable(keyframes { durationMillis = 4000; 0f at 1000; 180f at 1600; 180f at 3000; 360f at 3600 }), label = "r")
    val r = if (com.signswipe.app.ui.session.rememberReducedMotion()) 180f else ra // FR-29b: show the answer side, no spinning
    val lang = currentLang()
    Box(Modifier.size(180.dp, 240.dp).graphicsLayer { rotationY = r; cameraDistance = 12f * density }) {
        val back = (r % 360f) in 90f..270f
        if (!back) {
            Photo(sign, Modifier.fillMaxSize())
        } else {
            Column(
                Modifier.fillMaxSize().graphicsLayer { rotationY = 180f }.popShadow(Dimens.popMd, 20.dp).background(Palette.surface, RoundedCornerShape(20.dp)).border(1.dp, Palette.outline, RoundedCornerShape(20.dp)),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(sign?.hangul.orEmpty(), style = MaterialTheme.typography.displayLarge.copy(fontSize = MaterialTheme.typography.displayLarge.fontSize * 0.75f))
                // QA Q-10: the reading in the learner's language (katakana in Japanese), like the answer sheet
                Text(sign?.let { demoReading(it, lang) }.orEmpty(), style = MaterialTheme.typography.titleSmall, color = Palette.textSub)
                Text(sign?.text(lang)?.meaning.orEmpty(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}

/** Tutorial page dots: the current page is the accent, the others grey (QA Q-15: were white on white, 3.1:1 now). */
internal fun pageDotColor(current: Boolean): androidx.compose.ui.graphics.Color = if (current) Palette.brand else IDLE_DOT

private val IDLE_DOT = androidx.compose.ui.graphics.Color(0xFF8B95A1)

/** The reading on the tutorial's answer side (QA Q-10). */
internal fun demoReading(sign: Sign, lang: com.signswipe.core.domain.model.Lang): String =
    sign.text(lang).reading.ifBlank { sign.romanization } // katakana in Japanese, like the answer sheet
