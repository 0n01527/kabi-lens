package com.signswipe.core.domain.swipe

import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sign

enum class SwipeDecision { TAP, SETTLE, FLY_LEFT, FLY_RIGHT }

/**
 * What a finished touch on the top card means (FR-24~26). Port of the prototype's `up` handler:
 * tap = moved < 8dp and < 300 ms; fly = |dx| ≥ 30% of the card width, or a flick ≥ 1000 dp/s in the drag direction with |dx| > 20dp.
 * All distances in dp, velocity in dp/s.
 */
object SwipeDecider {
    const val TAP_SLOP_DP = 8f
    const val TAP_MAX_MS = 300L
    const val DISTANCE_FRACTION = 0.3f
    const val FLICK_DP_PER_S = 1000f
    const val FLICK_MIN_DX_DP = 20f

    fun decide(dx: Float, dy: Float, vx: Float, durationMs: Long, cardWidth: Float): SwipeDecision {
        if (abs(dx) < TAP_SLOP_DP && abs(dy) < TAP_SLOP_DP && durationMs < TAP_MAX_MS) return SwipeDecision.TAP
        val far = abs(dx) >= DISTANCE_FRACTION * cardWidth
        val flick = abs(vx) >= FLICK_DP_PER_S && sign(vx) == sign(dx) && abs(dx) > FLICK_MIN_DX_DP
        return when {
            far || flick -> if (dx > 0) SwipeDecision.FLY_RIGHT else SwipeDecision.FLY_LEFT
            else -> SwipeDecision.SETTLE
        }
    }
}

/** Visual feedback while dragging (FR-25). Port of the prototype's `paint`. */
data class DragVisuals(val progress: Float, val rotationDeg: Float, val yesAlpha: Float, val noAlpha: Float, val yesScale: Float, val noScale: Float) {
    companion object {
        const val MAX_ROTATION = 15f

        fun of(dx: Float, cardWidth: Float): DragVisuals {
            val pr = min(abs(dx) / (SwipeDecider.DISTANCE_FRACTION * cardWidth), 1f)
            val rot = (dx / cardWidth * MAX_ROTATION).coerceIn(-MAX_ROTATION, MAX_ROTATION)
            return DragVisuals(
                progress = pr,
                rotationDeg = rot,
                yesAlpha = if (dx > 0) pr else 0f,
                noAlpha = if (dx < 0) pr else 0f,
                yesScale = if (dx > 0) 1f + 0.15f * pr else 1f,
                noScale = if (dx < 0) 1f + 0.15f * pr else 1f,
            )
        }
    }
}
