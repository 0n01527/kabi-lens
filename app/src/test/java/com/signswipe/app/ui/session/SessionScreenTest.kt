package com.signswipe.app.ui.session

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.testing.TestContainer
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.theme.SignSwipeTheme
import com.signswipe.core.domain.model.Answer
import com.signswipe.core.domain.model.CardKind
import com.signswipe.core.domain.model.EnterFrom
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Settings
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SessionScreenTest {
    @get:Rule val compose = createComposeRule()
    private val t = TestContainer()
    private val signs = t.container.content.signs()

    private fun state(behind: Int = 3, hints: Int = 3, highlight: Boolean = true, flipped: Boolean = false, canUndo: Boolean = false) = SessionUiState(
        top = SessionCard(signs[0], CardKind.NEW), behind = signs.drop(1).take(behind).map { SessionCard(it, CardKind.NEW) },
        flipped = flipped, index = 0, total = 10, progress = 0.04f, combo = 0, hintsLeft = hints, canUndo = canUndo,
        enterFrom = EnterFrom.BEHIND, settings = Settings(lang = Lang.EN, highlight = highlight),
    )

    private fun show(s: SessionUiState, onAction: (SessionAction) -> Unit = {}) = compose.setContent {
        CompositionLocalProvider(LocalAppContainer provides t.container) { SignSwipeTheme { SessionScreen(s, onAction, onClose = {}) } }
    }

    @Test fun `TC-UI05 three cards behind and the highlight with its label`() {
        show(state())
        (1..3).forEach { compose.onNodeWithTag("behind:$it", useUnmergedTree = true).assertExists() }
        compose.onNodeWithTag("highlight", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("READ THIS").assertExists()
        assertEquals(0, compose.onAllNodesWithText("NEW").fetchSemanticsNodes().size) // v1.2: new cards carry no badge
    }

    @Test fun `TC-UI05 fewer cards left and highlight off`() {
        show(state(behind = 1, highlight = false))
        compose.onNodeWithTag("behind:1", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("behind:2", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("highlight", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test fun `TC-UI05 hint shows only while hints are left`() {
        show(state(hints = 0))
        compose.onNodeWithText("Tap the card to peek · swipe to answer").assertDoesNotExist()
    }

    @Test fun `back side shows Hangul, reading and meaning`() {
        show(state(flipped = true))
        compose.onNodeWithText("👀 PEEKED").assertExists()
        compose.onNodeWithText(signs[0].hangul).assertExists()
        compose.onNodeWithText("yakguk · [약꾹]").assertExists()
        compose.onNodeWithText("Pharmacy").assertExists()
    }

    @Test fun `buttons answer and undo is disabled without history`() {
        val actions = mutableListOf<SessionAction>()
        show(state()) { actions += it }
        compose.onNodeWithTag("btn:undo").assertIsNotEnabled()
        compose.onNodeWithTag("btn:yes").performClick()
        compose.onNodeWithTag("btn:no").performClick()
        assertEquals(listOf<SessionAction>(SessionAction.Swiped(Answer.KNOWN), SessionAction.Swiped(Answer.UNKNOWN)), actions)
    }
}
