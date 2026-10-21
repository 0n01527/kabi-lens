package com.signswipe.app.ui.progress

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.testing.TestContainer
import com.signswipe.app.ui.components.ToastState
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.navigation.LocalToast
import com.signswipe.app.ui.theme.SignSwipeTheme
import com.signswipe.core.domain.model.CardProgress
import com.signswipe.core.domain.model.Category
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.domain.model.Stats
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp")
class ProgressTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val t = TestContainer()
    private val signs = t.container.content.signs()
    private var sessions = 0

    private fun show() {
        t.settings.value = Settings(lang = Lang.EN, sessionSize = 5)
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container, LocalToast provides ToastState()) {
                SignSwipeTheme { ProgressRoute { sessions++ } }
            }
        }
        compose.waitUntil(3_000) { compose.onAllNodesWithTag("progress:content").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun withHistory() {
        val today = java.time.LocalDate.of(2026, 10, 21)
        t.progress.value = mapOf(signs[0].id to CardProgress(box = 5, seen = 5, known = 5, mastered = true), signs[1].id to CardProgress(box = 1, seen = 1, known = 1))
        t.stats.value = Stats(streak = 2, lastDoneDay = today, days = mapOf(today to 7, today.minusDays(1) to 3))
    }

    @Test fun `TC-UI13 FR-73 no history - empty state whose Start opens a session`() {
        show()
        compose.onNodeWithText("No stats yet").assertExists()
        compose.onNodeWithText("START").performClick()
        compose.waitUntil(3_000) { sessions == 1 }
    }

    @Test fun `FR-70 three stats`() {
        withHistory()
        show()
        compose.onNodeWithText("This week").assertExists()
        compose.onNodeWithContentDescription("W, 7 cards").assertExists() // 2026-10-21 is a Wednesday
    }

    @Test fun `TC-UI13 FR-71 tapping a bar shows n cards for 1_5 s`() {
        withHistory()
        show()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("bar:5").performClick()
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithTag("bar:tip", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("3 cards", useUnmergedTree = true).assertExists()
        compose.mainClock.advanceTimeBy(1_700)
        compose.onNodeWithTag("bar:tip", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test fun `FR-72 a topic row starts that topic`() {
        withHistory()
        show()
        val cat = Category.entries.last()
        compose.onNodeWithTag("topic:${cat.key}").performScrollTo().performClick()
        compose.waitUntil(3_000) { sessions == 1 }
        val ids = t.session.value!!.queue.map { it.id }.toSet()
        assertTrue(ids.isNotEmpty())
        assertEquals(setOf(cat), signs.filter { it.id in ids }.map { it.category }.toSet())
    }
}
