package com.signswipe.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Page background. v1.8: the dot pattern is gone (flat white page); dots are still drawn if a caller passes a
 * visible [dot] colour, which no screen does any more.
 */
fun Modifier.dottedBackground(color: Color = Palette.bg, dot: Color = Palette.dots): Modifier = if (dot.alpha == 0f) this.background(color) else this
    .background(color)
    .drawBehind {
        val step = 16.dp.toPx()
        val r = 1.2.dp.toPx()
        var y = step / 2
        while (y < size.height) {
            var x = step / 2
            while (x < size.width) {
                drawCircle(dot, r, Offset(x, y))
                x += step
            }
            y += step
        }
    }

/**
 * Neo-pop "hard shadow": a solid copy of the shape drawn [depth] below, no blur
 * (HTML `box-shadow: 0 5px 0 0 #0F172A`). Draw before the background.
 */
fun Modifier.popShadow(depth: Dp, radius: Dp, color: Color = Palette.outline): Modifier = if (depth <= 0.dp || !HARD_SHADOWS) this else drawBehind {
    val d = depth.toPx()
    drawRoundRect(color, topLeft = Offset(0f, d), size = size, cornerRadius = CornerRadius(radius.toPx()))
}

/** v1.8 (REDESIGN_V2 §2.1): hard "pop" shadows are off everywhere; the swipe card keeps its own soft shadow. */
private const val HARD_SHADOWS = false

/** Outline + fill (+ hard shadow before v1.8): the common surface — now a flat card with a 1dp hairline. */
fun Modifier.popSurface(shape: Shape, radius: Dp, fill: Color = Palette.surface, border: Color = Palette.outline, borderWidth: Dp = Dimens.border, shadow: Dp = Dimens.popSm) =
    this.popShadow(shadow, radius, border).background(fill, shape).border(borderWidth, border, shape)
