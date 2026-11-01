package com.signswipe.app.ui.session

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.signswipe.app.ui.theme.Dimens
import com.signswipe.app.ui.theme.Palette
import com.signswipe.app.ui.theme.Jakarta
import com.signswipe.app.ui.theme.popShadow
import com.signswipe.core.domain.model.Answer

/** One praise flash; [id] makes the same text replay. */
data class PraiseShot(val text: String, val id: Int)

/** HTML `.flash`: mint pill that pops in and floats up over 0.7 s (FR-29). */
@Composable
fun BoxScope.PraiseFlash(shot: PraiseShot?) {
    if (shot == null) return
    var visible by remember(shot.id) { mutableStateOf(true) }
    val t = remember(shot.id) { Animatable(0f) }
    LaunchedEffect(shot.id) {
        t.animateTo(1f, keyframes { durationMillis = FLASH_MS; 0.2f at 140 using FastOutSlowInEasing; 0.7f at 490 })
        visible = false
    }
    if (!visible) return
    val p = t.value
    // keyframes: 0% fade/scale .8 from below → 20% full, 1.05 → 70% hold → 100% fade out upward
    val alpha = when {
        p < 0.2f -> p / 0.2f
        p < 0.7f -> 1f
        else -> 1f - (p - 0.7f) / 0.3f
    }
    // FR-29b: with animations removed the pill only fades in and out — no pop or float.
    val still = rememberReducedMotion()
    val scale = if (still) 1f else if (p < 0.2f) 0.8f + 0.25f * (p / 0.2f) else 1.05f - 0.05f * ((p - 0.2f) / 0.8f)
    val dy = if (still) 0f else if (p < 0.2f) 20f * (1 - p / 0.2f) else if (p < 0.7f) 0f else -30f * ((p - 0.7f) / 0.3f)
    // v1.13: Kabi cheers with its happy face next to the praise pill
    androidx.compose.foundation.layout.Row(
        Modifier
            .align(Alignment.TopCenter)
            .padding(top = 268.dp)
            .graphicsLayer { this.alpha = alpha; scaleX = scale; scaleY = scale; translationY = dy * density },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        com.signswipe.app.ui.common.Kabi(com.signswipe.app.ui.common.KabiMood.HAPPY, size = 52.dp)
        Text(
            shot.text,
            style = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp),
            color = Palette.ink,
            maxLines = 1,
            modifier = Modifier
                .testTag("praise")
                .semantics { liveRegion = LiveRegionMode.Polite }
                .popShadow(Dimens.popMd, 16.dp)
                .background(Palette.known, RoundedCornerShape(16.dp))
                .border(1.dp, Palette.outline, RoundedCornerShape(16.dp))
                .padding(horizontal = 18.dp, vertical = 10.dp),
        )
    }
}

const val FLASH_MS = 700

/** FR-29a hardware keys: ←/→ answer, Space peeks, Z or Backspace undoes. Returns true when consumed. */
object SessionKeys {
    fun handle(ev: KeyEvent, fly: (Answer) -> Unit, act: (SessionAction) -> Unit): Boolean {
        if (ev.type != KeyEventType.KeyDown) return false
        // Holding a key must not answer a run of cards: only the first press counts (still consumed).
        if (ev.nativeKeyEvent.repeatCount > 0) return ev.key in KEYS
        when (ev.key) {
            Key.DirectionRight -> fly(Answer.KNOWN)
            Key.DirectionLeft -> fly(Answer.UNKNOWN)
            Key.Spacebar -> act(SessionAction.Flip)
            Key.Z, Key.Backspace -> act(SessionAction.Undo)
            else -> return false
        }
        return true
    }

    /** While the answer sheet is open: Enter or Escape closes it; everything else is swallowed. */
    fun handleSheet(ev: KeyEvent, close: () -> Unit): Boolean {
        if (ev.key != Key.Enter && ev.key != Key.Escape && ev.key != Key.NumPadEnter) return ev.key in KEYS
        if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.repeatCount == 0) close()
        return true
    }

    private val KEYS = setOf(Key.DirectionRight, Key.DirectionLeft, Key.Spacebar, Key.Z, Key.Backspace)
}
