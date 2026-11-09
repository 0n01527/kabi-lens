package com.signswipe.app.ui.scan

import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * v1.17.3 (real phone): on a busy arcade photo two numbers sat on top of each other (5 hidden under 7), so one sign
 * could not be tapped. Numbers whose circles would overlap are moved apart, staying inside the photo.
 */
class BadgeSpreadTest {
    @Test fun `numbers that would overlap are moved apart, inside the photo`() {
        val placed = spreadBadges(listOf(100f to 100f, 108f to 104f, 300f to 40f), width = 320f, height = 280f, gap = 30f)
        for (i in placed.indices) for (j in i + 1 until placed.size) {
            val (a, b) = placed[i] to placed[j]
            assertTrue(hypot(a.first - b.first, a.second - b.second) >= 30f, "badges $i and $j overlap: $placed")
        }
        assertTrue(placed.all { (x, y) -> x in 0f..320f && y in 0f..280f })
        assertEquals(100f to 100f, placed[0], "the first number stays where it was")
        assertEquals(300f to 40f, placed[2], "a number with room stays where it was")
    }
}
