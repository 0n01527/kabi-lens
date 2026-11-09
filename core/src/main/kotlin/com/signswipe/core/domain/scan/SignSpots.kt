package com.signswipe.core.domain.scan

import com.signswipe.core.domain.model.Sign
import kotlin.math.max
import kotlin.math.min

/** A rectangle in a photo as fractions of its width and height (0..1, top-left origin), or in view pixels for [FrameMapper]. */
data class Area(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val size: Float get() = max(0f, width) * max(0f, height)

    /** Share of this rectangle that lies inside [other] (0..1). */
    fun shareInside(other: Area): Float {
        if (size <= 0f) return 0f
        val w = min(right, other.right) - max(left, other.left)
        val h = min(bottom, other.bottom) - max(top, other.top)
        return if (w <= 0f || h <= 0f) 0f else w * h / size
    }

    fun union(o: Area) = Area(min(left, o.left), min(top, o.top), max(right, o.right), max(bottom, o.bottom))
}

/** v1.17 FR-204: one line the OCR read, with where it was in the (upright) photo when the reader knows it. */
data class OcrLine(val text: String, val box: Area? = null)

/**
 * A sign in a multi-sign photo: its number on screen, its box, its lines and the bundled signs it shows — [match] is
 * the best one (a board can carry two words the app teaches, e.g. 지하철 and 출구).
 */
data class SignSpot(val number: Int, val box: Area, val lines: List<String>, val matches: List<ScanMatch>) {
    val match: ScanMatch? get() = matches.firstOrNull()
    val hangul: String get() = SignMatcher.hangul(lines.joinToString(""))
}

/**
 * v1.17 FR-204: a shopping-arcade photo has many signs. Lines that sit together on the photo — the letters of
 * a vertical sign, a shop name with the small print under it, words spaced along one board — are joined into
 * one spot; each spot is matched on its own, so the learner can point at the sign they mean.
 */
object SignSpots {
    /** More numbers than this only clutter a phone screen; the biggest signs are the ones people ask about. */
    const val MAX = 10

    fun locate(lines: List<OcrLine>, signs: List<Sign>): List<SignSpot> {
        val placed = lines.filter { it.box != null && it.box.size > 0f }
        if (placed.isEmpty()) return emptyList()
        val tallest = placed.maxOf { it.box!!.height }
        val found = group(placed).filter { g -> g.any { SignMatcher.hangul(it.text).isNotEmpty() } }.map { g ->
            val text = g.sortedWith(compareBy({ it.box!!.top }, { it.box!!.left })).map { it.text }
            Triple(g, text, SignMatcher.match(text, signs))
        }.filter { (g, text, matches) -> matches.isNotEmpty() || looksLikeASign(g, text, tallest) }
        val boxes = found.map { (g) -> g.map { it.box!! }.reduce(Area::union) }
        val biggest = found.indices.sortedByDescending { boxes[it].size }.take(MAX)
        return readingOrder(biggest.map { boxes[it] }).mapIndexed { n, k ->
            val (_, text, matches) = found[biggest[k]]
            SignSpot(n + 1, boxes[biggest[k]], text, matches)
        }
    }

    /**
     * v1.17.3 (real phone): the phone's OCR also reads small print and blur around the signs (a departures board, a
     * reflection) as Hangul-looking noise. Text that matches no bundled sign is a spot only when it looks like a sign:
     * its letters are at least [MIN_HEIGHT] of the tallest line on the photo and mostly Hangul (digits aside).
     */
    private fun looksLikeASign(g: List<OcrLine>, text: List<String>, tallest: Float): Boolean {
        val joined = text.joinToString("")
        val letters = joined.count { it.isLetter() }
        val hangul = SignMatcher.hangul(joined).length
        return g.maxOf { it.box!!.height } >= MIN_HEIGHT * tallest && letters > 0 && hangul >= MIN_HANGUL * letters
    }

    private const val MIN_HEIGHT = 0.4f
    private const val MIN_HANGUL = 0.6f

    /** Union of lines that touch as parts of one sign (see [together]). */
    private fun group(lines: List<OcrLine>): List<List<OcrLine>> {
        val parent = IntArray(lines.size) { it }
        fun find(i: Int): Int { var x = i; while (parent[x] != x) { parent[x] = parent[parent[x]]; x = parent[x] }; return x }
        for (i in lines.indices) for (j in i + 1 until lines.size) {
            if (together(lines[i].box!!, lines[j].box!!)) parent[find(i)] = find(j)
        }
        return lines.indices.groupBy(::find).values.map { ids -> ids.map { lines[it] } }
    }

    /**
     * Stacked (a vertical sign's syllables, a name over its small print): they overlap sideways by half the narrower
     * one, the gap is at most 0.6 of the smaller line and one is at most 3 times taller. Side by side (spaced letters,
     * words on one board): they share most of their height, the gap is at most half a line and the heights are close.
     */
    private fun together(a: Area, b: Area): Boolean {
        val minH = min(a.height, b.height)
        val xOverlap = min(a.right, b.right) - max(a.left, b.left)
        val yOverlap = min(a.bottom, b.bottom) - max(a.top, b.top)
        val vGap = max(a.top, b.top) - min(a.bottom, b.bottom)
        val hGap = max(a.left, b.left) - min(a.right, b.right)
        val ratio = max(a.height, b.height) / minH.coerceAtLeast(1e-6f)
        // a name and its small print can differ in size, but a paragraph of tiny text never chains two boards together
        val stacked = xOverlap >= 0.5f * min(a.width, b.width) && vGap <= 0.6f * minH && ratio <= 3f
        val sideBySide = yOverlap >= 0.6f * minH && hGap <= 0.5f * minH && ratio <= 2f
        return stacked || sideBySide
    }

    /** Indexes of [boxes] top to bottom, and left to right within a row (boxes whose middles are within half a box high). */
    private fun readingOrder(boxes: List<Area>): List<Int> {
        val byTop = boxes.indices.sortedBy { (boxes[it].top + boxes[it].bottom) / 2 }
        val rows = mutableListOf<MutableList<Int>>()
        byTop.forEach { i ->
            val mid = (boxes[i].top + boxes[i].bottom) / 2
            val row = rows.lastOrNull()
            val rowMid = row?.let { r -> r.map { (boxes[it].top + boxes[it].bottom) / 2 }.average().toFloat() }
            if (row != null && rowMid != null && kotlin.math.abs(mid - rowMid) <= 0.5f * min(boxes[i].height, boxes[row.first()].height).coerceAtLeast(0.02f)) row += i
            else rows += mutableListOf(i)
        }
        return rows.flatMap { r -> r.sortedBy { boxes[it].left } }
    }
}

/** v1.17 FR-204: the aiming frame — only lines mostly inside it are read, so one sign is picked out of many. */
object ScanFocus {
    fun inside(lines: List<OcrLine>, frame: Area, minShare: Float = 0.5f): List<OcrLine> =
        lines.filter { l -> l.box != null && l.box.shareInside(frame) >= minShare }

    /** The spot whose middle is closest to the frame's middle (when nothing is inside the frame). */
    fun nearest(spots: List<SignSpot>, frame: Area): SignSpot? {
        val cx = (frame.left + frame.right) / 2
        val cy = (frame.top + frame.bottom) / 2
        return spots.minByOrNull { s -> val dx = (s.box.left + s.box.right) / 2 - cx; val dy = (s.box.top + s.box.bottom) / 2 - cy; dx * dx + dy * dy }
    }
}

/**
 * v1.17 FR-204: where the on-screen guide frame falls on the photo. The preview fills its view and is centred
 * (CameraX FILL_CENTER), so a photo with another shape is cropped on two sides; the frame is mapped back through
 * that crop. View and frame are in pixels; the result is in fractions of the upright photo.
 */
object FrameMapper {
    fun toPhoto(viewW: Float, viewH: Float, frame: Area, photoW: Int, photoH: Int): Area {
        val scale = max(viewW / photoW, viewH / photoH)
        val shownW = photoW * scale
        val shownH = photoH * scale
        val dx = (shownW - viewW) / 2
        val dy = (shownH - viewH) / 2
        fun fx(x: Float) = ((x + dx) / shownW).coerceIn(0f, 1f)
        fun fy(y: Float) = ((y + dy) / shownH).coerceIn(0f, 1f)
        return Area(fx(frame.left), fy(frame.top), fx(frame.right), fy(frame.bottom))
    }
}
