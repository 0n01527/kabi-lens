package com.signswipe.core.domain.swipe

import com.signswipe.core.domain.model.Box
import kotlin.math.max

/**
 * Card-pile layout behind the top card (FR-21). Port of the prototype's `STACK` / `stackT`:
 * level 0 = top card, levels 1..3 = cards behind, each lower, smaller and tilted, with a white veil.
 * Transform origin is the bottom centre of the card.
 */
object DeckStack {
    data class Transform(val translateYDp: Float, val scale: Float, val rotationDeg: Float, val veil: Float)

    // HTML v1.2: STACK=[[0,1,0],[12,.95,0],[23,.90,0],[33,.85,0]] — straight, centred stack; veil .18/.32/.45
    private val LEVELS = listOf(
        Transform(0f, 1f, 0f, 0f),
        Transform(12f, 0.95f, 0f, 0.18f),
        Transform(23f, 0.90f, 0f, 0.32f),
        Transform(33f, 0.85f, 0f, 0.45f),
    )
    const val MAX_BEHIND = 3

    /** Transform of a card at [level] while the top card is dragged with [progress] 0..1 (moves toward level-1). */
    fun at(level: Int, progress: Float = 0f): Transform {
        require(level in 0..MAX_BEHIND)
        if (level == 0) return LEVELS[0]
        val a = LEVELS[level]
        val b = LEVELS[level - 1]
        val p = progress.coerceIn(0f, 1f)
        fun lerp(x: Float, y: Float) = x + (y - x) * p
        return Transform(lerp(a.translateYDp, b.translateYDp), lerp(a.scale, b.scale), lerp(a.rotationDeg, b.rotationDeg), lerp(a.veil, b.veil))
    }

    /** How many cards show behind the top one. */
    fun behindCount(remaining: Int): Int = (remaining - 1).coerceIn(0, MAX_BEHIND)
}

/** Rectangle in view pixels. */
data class Rect(val left: Float, val top: Float, val width: Float, val height: Float)

/**
 * Maps the target box (fractions of the original photo) onto a view that shows the photo with centre-crop
 * (ContentScale.Crop), so the highlight sits on the sign whatever the card's aspect ratio (FR-23).
 */
object CropMapper {
    fun map(box: Box, imageWidth: Float, imageHeight: Float, viewWidth: Float, viewHeight: Float): Rect {
        val scale = max(viewWidth / imageWidth, viewHeight / imageHeight)
        val dx = (viewWidth - imageWidth * scale) / 2f
        val dy = (viewHeight - imageHeight * scale) / 2f
        return Rect(dx + box.x * imageWidth * scale, dy + box.y * imageHeight * scale, box.w * imageWidth * scale, box.h * imageHeight * scale)
    }

    /** FR-23: the "READ THIS" label goes below the box when the box touches the top 12% of the photo. */
    fun labelBelow(box: Box): Boolean = box.y < 0.12f
}
