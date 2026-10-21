package com.signswipe.app.ui.session

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.SemanticsActions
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
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class GestureDeckTest {
    @get:Rule val compose = createComposeRule()
    private val t = TestContainer()
    private val signs = t.container.content.signs()
    private val answers = mutableListOf<Answer>()
    private var flips = 0

    private fun deck() {
        val st = SessionUiState(
            SessionCard(signs[0], CardKind.NEW), signs.drop(1).take(3).map { SessionCard(it, CardKind.NEW) }, false, 0, 10, 0.04f, 0, 3, false,
            EnterFrom.BEHIND, Settings(lang = Lang.EN),
        )
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container) {
                SignSwipeTheme {
                    val c = rememberDeckController()
                    Box(Modifier.size(300.dp, 420.dp)) { GestureDeck(st, c, onAnswer = { answers += it }, onFlip = { flips++ }) }
                }
            }
        }
    }

    private fun drag(fraction: Float, ms: Long = 400) = compose.onNodeWithTag("card:top").performTouchInput {
        swipe(center, Offset(center.x + width * fraction, center.y), durationMillis = ms)
    }

    @Test fun `TC-UI07 a drag past thirty percent answers after the fly-out`() {
        deck()
        drag(0.45f)
        compose.waitUntil(2_000) { answers.isNotEmpty() }
        assertEquals(listOf(Answer.KNOWN), answers)
    }

    @Test fun `TC-UI07 a left drag answers not yet`() {
        deck()
        drag(-0.45f)
        compose.waitUntil(2_000) { answers.isNotEmpty() }
        assertEquals(listOf(Answer.UNKNOWN), answers)
    }

    @Test fun `TC-UI07 a short slow drag settles back without an answer`() {
        deck()
        drag(0.2f, ms = 800)
        compose.mainClock.advanceTimeBy(1_000)
        assertTrue(answers.isEmpty())
    }

    @Test fun `TC-UI08 a tap flips the card`() {
        deck()
        compose.onNodeWithTag("card:top").performTouchInput { down(center); up() }
        compose.waitForIdle()
        assertEquals(1, flips)
        assertTrue(answers.isEmpty())
    }

    @Test fun `NFR-04 TalkBack can answer with custom actions`() {
        deck()
        val node = compose.onNodeWithTag("card:top").fetchSemanticsNode()
        val actions = node.config[SemanticsActions.CustomActions]
        assertEquals(listOf("Can read", "Not yet", "Tap to flip back"), actions.map { it.label })
        compose.runOnIdle { actions[0].action() }
        compose.waitUntil(2_000) { answers.isNotEmpty() }
        assertEquals(Answer.KNOWN, answers.single())
    }
}
