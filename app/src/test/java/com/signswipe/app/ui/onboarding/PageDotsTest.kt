package com.signswipe.app.ui.onboarding

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.signswipe.app.ui.theme.Palette
import org.junit.Test
import kotlin.test.assertTrue

/** QA Q-15: the tutorial's other-page dots were white on a white page, so you couldn't tell how many pages there are. */
class PageDotsTest {
    private fun contrast(a: Color, b: Color): Double {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    @Test fun `Q-15 the other page dots stand out from the page (WCAG 1_4_11, 3 to 1)`() {
        assertTrue(contrast(pageDotColor(current = false), Palette.bg) >= 3.0, "idle dot vs page")
        assertTrue(contrast(pageDotColor(current = true), Palette.bg) >= 3.0, "current dot vs page")
    }
}
