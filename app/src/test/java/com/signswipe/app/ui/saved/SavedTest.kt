package com.signswipe.app.ui.saved

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsSelected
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
import com.signswipe.core.domain.model.SignId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp")
class SavedTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val t = TestContainer()
    private val signs = t.container.content.signs()
    private var sessions = 0
    private val opened = mutableListOf<SignId>()

    private fun show(saved: Map<SignId, CardProgress> = emptyMap()) {
        t.progress.value = saved
        t.settings.value = Settings(lang = Lang.EN, sessionSize = 10)
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container, LocalToast provides ToastState()) {
                SignSwipeTheme { SavedRoute({ sessions++ }, { opened += it }) }
            }
        }
        compose.waitUntil(3_000) { compose.onAllNodesWithTag("saved:content").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun saved(vararg pairs: Pair<Int, CardProgress>) = pairs.associate { (i, p) -> signs[i].id to p.copy(saved = true) }

    @Test fun `TC-UI12 nothing saved shows the star empty state and no practice button`() {
        show()
        compose.onNodeWithText("No saved signs yet").assertExists()
        compose.onNodeWithText("Practice these · 0").assertDoesNotExist()
    }

    @Test fun `TC-UI12 a topic without saved signs has its own message`() {
        show(saved(0 to CardProgress(savedAt = 1)))
        val other = Category.entries.first { it != signs[0].category }
        compose.onNodeWithTag("chip:${other.key}").performScrollTo().performClick()
        compose.onNodeWithText("No saved signs in this topic.").assertExists()
        compose.onNodeWithTag("chip:${other.key}").assertIsSelected()
    }

    @Test fun `FR-61 thumbnails open the detail`() {
        show(saved(0 to CardProgress(savedAt = 1), 1 to CardProgress(savedAt = 2)))
        compose.onNodeWithTag("thumb:${signs[1].id.value}").performClick()
        assertEquals(listOf(signs[1].id), opened)
    }

    @Test fun `TC-UI12 sort dialog switches to hardest first`() {
        show(saved(0 to CardProgress(savedAt = 2, unknown = 0, seen = 1, known = 1), 1 to CardProgress(savedAt = 1, unknown = 3, seen = 3)))
        val order = { compose.onAllNodesWithTag("saved:grid").fetchSemanticsNodes().isNotEmpty() }
        assert(order())
        compose.onNodeWithContentDescription("Sort").performClick()
        compose.onNodeWithText("Recently saved").assertIsSelected()
        compose.onNodeWithText("Hardest first").performClick()
        compose.waitForIdle()
        val tops = compose.onAllNodesWithTag("thumb:${signs[1].id.value}").fetchSemanticsNodes().single().boundsInRoot.top
        val second = compose.onAllNodesWithTag("thumb:${signs[0].id.value}").fetchSemanticsNodes().single().boundsInRoot
        assert(tops <= second.top) { "hardest first should come first" }
    }

    @Test fun `TC-E04 practice these starts a session with exactly the listed signs`() {
        show(saved(0 to CardProgress(savedAt = 1), 3 to CardProgress(savedAt = 2)))
        compose.onNodeWithText("Practice these · 2").performClick()
        compose.waitUntil(3_000) { sessions == 1 }
        assertEquals(setOf(signs[0].id, signs[3].id), t.session.value!!.queue.map { it.id }.toSet())
    }
}
