package com.signswipe.core.domain.swipe

import com.signswipe.core.domain.swipe.SwipeDecision.FLY_LEFT
import com.signswipe.core.domain.swipe.SwipeDecision.FLY_RIGHT
import com.signswipe.core.domain.swipe.SwipeDecision.SETTLE
import com.signswipe.core.domain.swipe.SwipeDecision.TAP
import kotlin.test.Test
import kotlin.test.assertEquals

class SwipeTest {
    private val w = 300f

    @Test fun `TC-G01 a short quiet touch is a tap`() = assertEquals(TAP, SwipeDecider.decide(7f, 7f, 0f, 299, w))

    @Test fun `TC-G02 eight dp or 300 ms is not a tap`() {
        assertEquals(SETTLE, SwipeDecider.decide(8f, 0f, 0f, 100, w))
        assertEquals(SETTLE, SwipeDecider.decide(0f, 8f, 0f, 100, w))
        assertEquals(SETTLE, SwipeDecider.decide(1f, 1f, 0f, 300, w))
    }

    @Test fun `TC-G03 thirty percent flies (boundary included)`() {
        assertEquals(FLY_RIGHT, SwipeDecider.decide(90f, 0f, 0f, 500, w))
        assertEquals(FLY_LEFT, SwipeDecider.decide(-90f, 30f, 0f, 500, w))
    }

    @Test fun `TC-G04 just short settles back`() = assertEquals(SETTLE, SwipeDecider.decide(89f, 0f, 0f, 500, w))

    @Test fun `TC-G05 a flick flies`() = assertEquals(FLY_RIGHT, SwipeDecider.decide(21f, 0f, 1000f, 120, w))

    @Test fun `TC-G06 a flick needs more than 20dp`() = assertEquals(SETTLE, SwipeDecider.decide(20f, 0f, 1500f, 120, w))

    @Test fun `TC-G07 a flick against the drag direction settles`() = assertEquals(SETTLE, SwipeDecider.decide(-30f, 0f, 1200f, 120, w))

    @Test fun `TC-G08 rotation is fifteen degrees at a full width and capped`() {
        assertEquals(15f, DragVisuals.of(w, w).rotationDeg)
        assertEquals(15f, DragVisuals.of(2 * w, w).rotationDeg)
        assertEquals(-15f, DragVisuals.of(-5 * w, w).rotationDeg)
    }

    @Test fun `TC-G09 halfway to the threshold`() {
        val v = DragVisuals.of(0.15f * w, w)
        assertEquals(0.5f, v.progress, 1e-5f)
        assertEquals(0.5f, v.yesAlpha, 1e-5f)
        assertEquals(0f, v.noAlpha)
        assertEquals(1.075f, v.yesScale, 1e-5f)
        assertEquals(1f, v.noScale)
        val left = DragVisuals.of(-0.3f * w, w)
        assertEquals(1f, left.noAlpha, 1e-5f)
        assertEquals(1.15f, left.noScale, 1e-5f)
    }

    @Test fun `no drag shows nothing`() = assertEquals(DragVisuals(0f, 0f, 0f, 0f, 1f, 1f), DragVisuals.of(0f, w))
}
