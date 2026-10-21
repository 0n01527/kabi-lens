package com.signswipe.app.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints

/**
 * Lays [content] out at its natural height and, when that does not fit, scales it down uniformly (centred) so
 * nothing is cut off — small phones and 130% font scale (NFR-04, LR-09). Hit testing follows the scale.
 */
@Composable
fun FitToHeight(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val loose = constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
        val placeables = measurables.map { it.measure(loose) }
        val natural = placeables.maxOfOrNull { it.height } ?: 0
        val maxH = if (constraints.hasBoundedHeight) constraints.maxHeight else natural
        val scale = if (natural > maxH && natural > 0) maxH.toFloat() / natural else 1f
        val width = constraints.maxWidth.takeIf { constraints.hasBoundedWidth } ?: (placeables.maxOfOrNull { it.width } ?: 0)
        val height = if (constraints.hasBoundedHeight) constraints.maxHeight else natural
        layout(width, height) {
            placeables.forEach { p ->
                val x = (width - p.width) / 2
                val y = ((height - p.height * scale) / 2).toInt()
                p.placeWithLayer(x, y) {
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0.5f, 0f)
                }
            }
        }
    }
}
