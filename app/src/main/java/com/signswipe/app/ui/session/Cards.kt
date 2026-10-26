package com.signswipe.app.ui.session

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.signswipe.app.R
import com.signswipe.app.ui.common.AssetImage
import com.signswipe.app.ui.common.categoryLabel
import com.signswipe.app.ui.common.currentLang
import com.signswipe.app.ui.theme.Dimens
import com.signswipe.app.ui.theme.Palette
import com.signswipe.core.domain.model.CardKind
import com.signswipe.core.domain.model.Sign
import com.signswipe.core.domain.swipe.CropMapper

const val PHOTO_W = 750f
const val PHOTO_H = 1000f
val CardShape = RoundedCornerShape(Dimens.cardRadius)

/** Full-bleed photo card front (FR-22, FR-23). */
@Composable
fun CardFront(sign: Sign, kind: CardKind, highlight: Boolean, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().clip(CardShape).background(Color(0xFF222222)).testTag("card:front")) {
        AssetImage(sign.image, null, Modifier.fillMaxSize())
        if (highlight) HighlightBox(sign)
        Box(Modifier.fillMaxWidth().fillMaxHeight(0.14f).background(Brush.verticalGradient(listOf(Color(0x59000000), Color.Transparent))))
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.26f).background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x99020617)))))
        // v1.2: NEW is the default, so only REVIEW / AGAIN get a badge.
        if (kind != CardKind.NEW) KindBadge(kind, Modifier.align(Alignment.TopStart).padding(14.dp))
        Row(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f)) {
                Text("${sign.category.emoji} ${categoryLabel(sign.category)}", style = MaterialTheme.typography.titleSmall, color = Color.White)
                Text(
                    "★".repeat(sign.difficulty) + "☆".repeat(3 - sign.difficulty) + " " + stringResource(R.string.session_difficulty),
                    style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f),
                )
            }
            Text(
                "📷 ${sign.credit.author} · ${sign.credit.license}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.sp),
                color = Color.White.copy(alpha = 0.7f), textAlign = TextAlign.End, maxLines = 3,
                modifier = Modifier.fillMaxWidth(0.46f),
            )
        }
    }
}

/** Mint glowing box over the sign to read, with the "READ THIS" tag (FR-23, HTML `.target`). */
@Composable
private fun HighlightBox(sign: Sign) {
    // FR-29b: with "Remove animations" the glow stays still at its brightest.
    val pulse = if (rememberReducedMotion()) {
        0.85f
    } else {
        rememberInfiniteTransition(label = "ocr").animateFloat(0.4f, 0.85f, infiniteRepeatable(tween(2000), RepeatMode.Reverse), label = "glow").value
    }
    val label = stringResource(R.string.session_highlight)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val d = LocalDensity.current
        val r = with(d) { CropMapper.map(sign.targetBox, PHOTO_W, PHOTO_H, maxWidth.toPx(), maxHeight.toPx()) }
        Box(
            Modifier
                .testTag("highlight")
                .offset(with(d) { r.left.toDp() }, with(d) { r.top.toDp() })
                .size(with(d) { r.width.toDp() }, with(d) { r.height.toDp() })
                .drawBehind {
                    // v1.2: a thin frame 6dp outside the sign, so it never covers the letters.
                    val gap = 6.dp.toPx()
                    val rad = CornerRadius(10.dp.toPx())
                    val o = Offset(-gap, -gap)
                    val sz = Size(size.width + gap * 2, size.height + gap * 2)
                    drawRoundRect(Palette.known.copy(alpha = 0.30f * pulse), o - Offset(3f, 3f), Size(sz.width + 6f, sz.height + 6f), CornerRadius(rad.x + 3f), style = Stroke(6.dp.toPx()))
                    drawRoundRect(Color(0x8C020617), o, sz, rad, style = Stroke(3.dp.toPx()))
                    drawRoundRect(Palette.known, o, sz, rad, style = Stroke(2.dp.toPx()))
                },
        )
        val below = CropMapper.labelBelow(sign.targetBox)
        Text(
            label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = Color(0xFF020617),
            modifier = Modifier
                .layout { m, c ->
                    val p = m.measure(c.copy(minWidth = 0, minHeight = 0))
                    layout(p.width, p.height) {
                        val x = (r.left + r.width / 2 - p.width / 2).toInt()
                        val y = if (below) (r.top + r.height + 12.dp.toPx()).toInt() else (r.top - p.height - 12.dp.toPx()).toInt()
                        p.place(x, y)
                    }
                }
                .background(Palette.known, RoundedCornerShape(50))
                .padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}

/** NEW / REVIEW / AGAIN pill with a coloured dot. */
@Composable
fun KindBadge(kind: CardKind, modifier: Modifier = Modifier) {
    val (res, dot) = when (kind) {
        CardKind.NEW -> R.string.session_badge_new to Palette.known
        CardKind.REVIEW -> R.string.session_badge_review to Palette.brand
        CardKind.AGAIN -> R.string.session_badge_again to Palette.unknown
    }
    Row(
        modifier
            .background(Color.White, RoundedCornerShape(50))
            .border(2.dp, Palette.outline, RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(Modifier.size(6.dp).background(dot, CircleShape))
        Text(stringResource(res), style = MaterialTheme.typography.labelSmall, color = Palette.ink)
    }
}

/** Card back after a peek (FR-24): Hangul, reading aid, [pronunciation], speak + voice slot, meaning. */
@Composable
fun CardBack(sign: Sign, showReading: Boolean, modifier: Modifier = Modifier, audio: @Composable () -> Unit = {}) {
    val text = sign.text(currentLang())
    Box(modifier.fillMaxSize().clip(CardShape).background(Palette.surface).testTag("card:back")) {
        AssetImage(sign.image, null, Modifier.fillMaxSize().alpha(0.07f).blur(20.dp))
        Text(
            stringResource(R.string.session_peeked),
            style = MaterialTheme.typography.labelSmall,
            color = Palette.amberText,
            modifier = Modifier.align(Alignment.TopStart).padding(14.dp).background(Palette.amberSoft, RoundedCornerShape(9.dp)).border(2.dp, Palette.outline, RoundedCornerShape(9.dp)).padding(horizontal = 9.dp, vertical = 5.dp),
        )
        // Shrinks to fit on small phones / large fonts instead of pushing the voice switch out of the card.
        com.signswipe.app.ui.common.FitToHeight(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 48.dp, bottom = 40.dp).testTag("card:backContent")) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            val big = sign.hangul.codePointCount(0, sign.hangul.length) > 4
            Text(sign.hangul, style = MaterialTheme.typography.displayLarge.copy(fontSize = if (big) 34.sp else 44.sp, fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Visible)
            if (showReading) {
                Text(listOf(text.reading, sign.pronunciation).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.titleMedium, color = Palette.textSub, modifier = Modifier.padding(top = 6.dp))
            }
            Box(Modifier.padding(top = 14.dp)) { audio() }
            Text(text.meaning, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 14.dp))
        }
        }
        Text(stringResource(R.string.session_flipBack), style = MaterialTheme.typography.bodySmall, color = Palette.textSub, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp))
    }
}
