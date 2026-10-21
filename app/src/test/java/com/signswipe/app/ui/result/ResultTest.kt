package com.signswipe.app.ui.result

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.SessionResult
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.domain.model.SignId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp")
class ResultTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val t = TestContainer()
    private val signs = t.container.content.signs()
    private val toast = ToastState()
    private var continued = 0
    private var again = 0
    private val opened = mutableListOf<SignId>()

    private fun route(r: SessionResult?) {
        t.container.lastResult.value = r
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container, LocalToast provides toast) {
                SignSwipeTheme { ResultRoute({ continued++ }, { again++ }, { opened += it }) }
            }
        }
    }

    private fun result(read: Int, no: Int, missed: List<SignId> = emptyList(), streakUp: Boolean = false, streak: Int = 0) =
        SessionResult(read, no, 0, read, missed, streakUp, streak)

    @Test fun `TC-UI11 70 percent is a good round with confetti`() {
        compose.mainClock.autoAdvance = false
        route(result(7, 3, signs.take(3).map { it.id }))
        compose.mainClock.advanceTimeBy(300)
        compose.onNodeWithText("Session complete!").assertExists()
        compose.onNodeWithText("✓ 7").assertExists()
        compose.onNodeWithText("70%").assertExists()
        compose.onNodeWithTag("confetti").assertExists()
        compose.mainClock.advanceTimeBy(2_000)
        compose.onNodeWithTag("confetti").assertDoesNotExist()
    }

    @Test fun `TC-UI11 69 percent is a nice effort without confetti`() {
        route(result(9, 4))
        compose.onNodeWithText("Nice effort!").assertExists()
        compose.onNodeWithText("69%").assertExists()
        compose.onNodeWithTag("confetti").assertDoesNotExist()
    }

    @Test fun `FR-52 streak card counts up after 0_6 s`() {
        compose.mainClock.autoAdvance = false
        route(result(5, 0, streakUp = true, streak = 4))
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("3 day streak!").assertExists()
        compose.mainClock.advanceTimeBy(700)
        compose.onNodeWithText("4 day streak!").assertExists()
    }

    @Test fun `no streak card when the streak did not grow`() {
        route(result(5, 0))
        compose.onNodeWithTag("result:streak").assertDoesNotExist()
    }

    @Test fun `FR-53 missed thumbnails open the detail, perfect rounds say so`() {
        val missed = signs.take(3).map { it.id }
        route(result(7, 3, missed))
        compose.onNodeWithTag("thumb:${missed[2].value}").performScrollTo().performClick()
        assertEquals(listOf(missed[2]), opened)
    }

    @Test fun `FR-53 perfect round message`() {
        route(result(5, 0))
        compose.onNodeWithText("Perfect round — nothing to review!").assertExists()
    }

    @Test fun `FR-54 continue and back both go home`() {
        route(result(5, 0))
        compose.onNodeWithText("CONTINUE").performClick()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        assertEquals(2, continued)
    }

    @Test fun `FR-54 study again starts a new session`() {
        t.settings.value = Settings(lang = Lang.EN, sessionSize = 5)
        route(result(5, 0))
        compose.onNodeWithText("STUDY AGAIN").performClick()
        compose.waitUntil(3_000) { again == 1 }
        assertEquals(5, t.session.value!!.queue.size)
    }

    @Test fun `no result goes straight home`() {
        route(null)
        compose.waitUntil(2_000) { continued == 1 }
    }
}
