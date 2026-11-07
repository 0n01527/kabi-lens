package com.signswipe.app.ui.answer

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.click
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.testing.TestContainer
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.theme.SignSwipeTheme
import com.signswipe.core.domain.model.Sign
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AnswerSheetTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val t = TestContainer()
    private val signs = t.container.content.signs()
    private var closes = 0
    private var stars = 0
    private var photos = 0

    private fun show(sign: Sign = signs[0], saved: Boolean = false, reading: Boolean = true) {
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container) {
                SignSwipeTheme { AnswerSheet(sign, saved, reading, onClose = { closes++ }, onToggleSave = { stars++ }, onOpenPhoto = { photos++ }) }
            }
        }
        compose.waitForIdle()
    }

    private fun withHangul(ch: String) = signs.first { ch in it.hangul }

    @Test fun `TC-UI10 tapping a syllable breaks it into jamo`() {
        val s = withHangul("약")
        show(s)
        compose.onNodeWithText("Tap a syllable block to break it down").assertExists()
        compose.onNodeWithTag("syl:약").performClick()
        compose.onNodeWithTag("syl:약").assertIsSelected()
        compose.onNodeWithContentDescription("약 = ㅇ + ㅑ + ㄱ").assertExists()
    }

    /** QA Q-13 (S25 Ultra): with a long description the breakdown landed below the fold, so the tap seemed to do nothing. */
    @Config(qualifiers = "w360dp-h640dp")
    @Test fun `Q-13 the jamo breakdown scrolls into view after tapping a syllable`() {
        val lang = com.signswipe.core.domain.model.Lang.EN
        val s = signs.filter { it.hangul.isNotEmpty() }.maxBy { it.text(lang).description.length + it.text(lang).tip.length }
        show(s)
        val first = com.signswipe.core.domain.hangul.HangulDecomposer.blocks(s.hangul).first()
        compose.onAllNodesWithTag("syl:$first")[0].performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("jamo").assertIsDisplayed()
    }

    @Test fun `v1_17 a sign with a longer name shows the whole sign and its parts`() {
        val s = signs.first { it.id.value == "s01" }
        show(s)
        compose.onNodeWithText("On the sign").assertExists()
        compose.onNodeWithText(s.text(com.signswipe.core.domain.model.Lang.EN).fullParts).assertExists()
        compose.onNodeWithTag("full:화").performScrollTo().performClick()
        compose.waitForIdle()
        val j = compose.onNodeWithTag("jamo", useUnmergedTree = true).fetchSemanticsNode().config.toString()
        kotlin.test.assertTrue("화 = " in j, j) // tapping the whole sign breaks it down too
    }

    @Test fun `FR-41 shows reading, pronunciation, meaning, tags and tip`() {
        val s = signs[0]
        show(s)
        val en = s.text(com.signswipe.core.domain.model.Lang.EN)
        compose.onNodeWithText(listOf(en.reading, s.pronunciation).filter { it.isNotBlank() }.joinToString(" · ")).assertExists()
        compose.onNodeWithText(en.meaning).assertExists()
        compose.onNodeWithContentDescription("Difficulty ${s.difficulty} of 3").assertExists()
        if (en.tip.isNotBlank()) compose.onNodeWithText(en.tip).assertExists()
    }

    @Test fun `reading off keeps only the pronunciation`() {
        val s = signs.first { it.pronunciation.isNotBlank() }
        show(s, reading = false)
        compose.onNodeWithText(s.pronunciation).assertExists()
    }

    @Test fun `TC-UI10 star calls back with the right label`() {
        show(saved = false)
        compose.onNodeWithContentDescription("Save").performClick()
        assertEquals(1, stars)
    }

    @Test fun `saved sign offers removing`() {
        show(saved = true)
        compose.onNodeWithContentDescription("Remove from saved").assertExists()
    }

    @Test fun `FR-42 got it closes once`() {
        show()
        compose.onNodeWithTag("btn:gotIt").performClick()
        compose.onNodeWithTag("btn:gotIt").performClick()
        assertEquals(1, closes)
    }

    @Test fun `FR-42 tapping the scrim closes`() {
        show()
        compose.onNodeWithTag("sheet:scrim").performTouchInput { click(androidx.compose.ui.geometry.Offset(width / 2f, 10f)) }
        assertEquals(1, closes)
    }

    @Test fun `FR-42 dragging the head down past 100dp closes, a short drag snaps back`() {
        show()
        compose.onNodeWithTag("sheet:head").performTouchInput { swipeDown(startY = centerY, endY = centerY + 40.dp.toPx(), durationMillis = 300) }
        compose.waitForIdle()
        assertEquals(0, closes)
        compose.onNodeWithTag("sheet:head").performTouchInput { swipeDown(startY = centerY, endY = centerY + 160.dp.toPx(), durationMillis = 300) }
        compose.waitUntil(2_000) { closes == 1 }
    }

    @Test fun `FR-42 system back closes`() {
        show()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        assertEquals(1, closes)
    }

    @Test fun `FR-64 photo strip opens the full photo which closes on tap`() {
        var open by mutableStateOf(false)
        val s = signs[0]
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container) {
                SignSwipeTheme {
                    AnswerSheet(s, false, true, onClose = {}, onToggleSave = {}, onOpenPhoto = { open = true })
                    if (open) FullPhoto(s) { open = false }
                }
            }
        }
        // The sheet overlaps the bottom of the strip (as in the prototype): tap its visible top.
        compose.onNodeWithTag("sheet:photo").performTouchInput { click(androidx.compose.ui.geometry.Offset(centerX, 10f)) }
        compose.onNodeWithTag("photo:full").assertExists()
        compose.onNodeWithText("📷 ${s.credit.author} · ${s.credit.license}").assertExists()
        compose.onNodeWithTag("photo:full").performClick()
        compose.onNodeWithTag("photo:full").assertDoesNotExist()
    }

    private val Int.dp get() = androidx.compose.ui.unit.Dp(this.toFloat())
}
