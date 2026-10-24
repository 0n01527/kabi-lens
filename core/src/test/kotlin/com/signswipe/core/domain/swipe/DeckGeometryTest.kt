package com.signswipe.core.domain.swipe

import com.signswipe.core.domain.model.Box
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DeckGeometryTest {
    private fun assertNear(expected: Float, actual: Float) = assertTrue(kotlin.math.abs(expected - actual) < 1e-4f, "expected $expected, was $actual")

    @Test fun `TC-G10 level one at rest and fully pulled forward`() {
        assertEquals(DeckStack.Transform(12f, 0.95f, 0f, 0.18f), DeckStack.at(1, 0f))
        assertEquals(DeckStack.Transform(0f, 1f, 0f, 0f), DeckStack.at(1, 1f))
    }

    @Test fun `TC-G11 level three halfway`() {
        val t = DeckStack.at(3, 0.5f)
        assertNear(28f, t.translateYDp)
        assertNear(0.875f, t.scale)
        assertNear(0f, t.rotationDeg)
    }

    @Test fun `v1_2 the stack is straight so the deck stays centred`() {
        (1..DeckStack.MAX_BEHIND).forEach { assertEquals(0f, DeckStack.at(it).rotationDeg) }
    }

    @Test fun `progress is clamped`() {
        assertEquals(DeckStack.at(2, 1f), DeckStack.at(2, 3f))
        assertEquals(DeckStack.at(2, 0f), DeckStack.at(2, -1f))
    }

    @Test fun `TC-G12 only remaining cards show behind, at most three`() {
        assertEquals(0, DeckStack.behindCount(1))
        assertEquals(1, DeckStack.behindCount(2))
        assertEquals(3, DeckStack.behindCount(10))
        assertEquals(0, DeckStack.behindCount(0))
    }

    @Test fun `crop mapping matches the photo when the view has the same ratio`() {
        val r = CropMapper.map(Box(0.1f, 0.2f, 0.5f, 0.1f), 750f, 1000f, 375f, 500f)
        assertEquals(Rect(37.5f, 100f, 187.5f, 50f), r)
    }

    @Test fun `crop mapping on a wider view crops top and bottom`() {
        // view 400x400 shows a 750x1000 photo scaled by 400/750; vertical overflow is centred.
        val r = CropMapper.map(Box(0f, 0.5f, 1f, 0.1f), 750f, 1000f, 400f, 400f)
        val s = 400f / 750f
        assertNear(0f, r.left)
        assertNear((400f - 1000f * s) / 2f + 500f * s, r.top)
        assertNear(400f, r.width)
    }

    @Test fun `label goes below only near the top`() {
        assertTrue(CropMapper.labelBelow(Box(0.1f, 0.05f, 0.5f, 0.1f)))
        assertFalse(CropMapper.labelBelow(Box(0.1f, 0.3f, 0.5f, 0.1f)))
    }
}
