package com.signswipe.core.domain.stats

import kotlin.math.hypot

/** An axis-aligned box in dp, used to keep map pins and their names apart. */
data class Rect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    fun overlaps(o: Rect) = left < o.right && o.left < right && top < o.bottom && o.top < bottom
    fun inside(w: Float, h: Float) = left >= 0f && top >= 0f && right <= w && bottom <= h
}

/** A pin to place: centre [x],[y] in dp inside a box, the badge size and the size of its name label. */
data class PinBox(val id: String, val x: Float, val y: Float, val icon: Float, val labelW: Float, val labelH: Float)

enum class LabelSide { BELOW, ABOVE, RIGHT, LEFT }

/** Where a pin ends up: its (possibly nudged) centre and its name label, or no label when nothing fits. */
data class PlacedPin(val id: String, val x: Float, val y: Float, val iconRect: Rect, val side: LabelSide?, val labelRect: Rect?)

/**
 * QA Q-04: city spots a kilometre apart landed on top of each other in "Seoul up close" and their names were cut.
 * 1) nudges badges apart until there is a name's height between them (they stay near their true spot) and keeps them inside the box,
 * 2) gives each name the first side (below, above, right, left) that stays inside the box and clear of every badge
 *    and every name already placed. Pins are placed in the order given, so pass them by rank.
 */
object PinLayout {
    /** Room between badges for one line of name (18dp) plus a little air, so every name finds a free side. */
    private const val GAP = 24f
    private const val LABEL_GAP = 2f
    private const val ROUNDS = 80

    fun arrange(pins: List<PinBox>, width: Float, height: Float): List<PlacedPin> {
        val xs = FloatArray(pins.size) { pins[it].x }
        val ys = FloatArray(pins.size) { pins[it].y }
        fun clamp(i: Int) {
            val r = pins[i].icon / 2
            xs[i] = xs[i].coerceIn(r, (width - r).coerceAtLeast(r))
            ys[i] = ys[i].coerceIn(r, (height - r).coerceAtLeast(r))
        }
        pins.indices.forEach(::clamp)
        repeat(ROUNDS) {
            var moved = false
            for (i in pins.indices) for (j in i + 1 until pins.size) {
                val need = (pins[i].icon + pins[j].icon) / 2 + GAP
                var dx = xs[j] - xs[i]
                var dy = ys[j] - ys[i]
                var d = hypot(dx, dy)
                if (d >= need) continue
                if (d < 0.01f) { dx = 0f; dy = 1f; d = 1f }
                val push = (need - d) / 2 + 0.01f
                xs[i] -= dx / d * push; ys[i] -= dy / d * push
                xs[j] += dx / d * push; ys[j] += dy / d * push
                clamp(i); clamp(j)
                moved = true
            }
            if (!moved) return@repeat
        }
        val icons = pins.indices.map { i -> iconRect(xs[i], ys[i], pins[i].icon) }
        val labels = mutableListOf<Rect>()
        return pins.indices.map { i ->
            val p = pins[i]
            val others = icons.filterIndexed { k, _ -> k != i }
            val choice = LabelSide.entries.firstNotNullOfOrNull { side ->
                val r = labelRect(side, xs[i], ys[i], p, width)
                if (r.inside(width, height) && others.none { it.overlaps(r) } && labels.none { it.overlaps(r) }) side to r else null
            }
            choice?.let { labels += it.second }
            PlacedPin(p.id, xs[i], ys[i], icons[i], choice?.first, choice?.second)
        }
    }

    private fun iconRect(x: Float, y: Float, s: Float) = Rect(x - s / 2, y - s / 2, x + s / 2, y + s / 2)

    /** Below/above a name is centred under the badge but slides sideways to stay inside the box. */
    private fun labelRect(side: LabelSide, x: Float, y: Float, p: PinBox, width: Float): Rect {
        val half = p.icon / 2
        return when (side) {
            LabelSide.BELOW, LabelSide.ABOVE -> {
                val left = (x - p.labelW / 2).coerceIn(0f, (width - p.labelW).coerceAtLeast(0f))
                val top = if (side == LabelSide.BELOW) y + half + LABEL_GAP else y - half - LABEL_GAP - p.labelH
                Rect(left, top, left + p.labelW, top + p.labelH)
            }
            LabelSide.RIGHT -> Rect(x + half + LABEL_GAP, y - p.labelH / 2, x + half + LABEL_GAP + p.labelW, y + p.labelH / 2)
            LabelSide.LEFT -> Rect(x - half - LABEL_GAP - p.labelW, y - p.labelH / 2, x - half - LABEL_GAP, y + p.labelH / 2)
        }
    }
}
