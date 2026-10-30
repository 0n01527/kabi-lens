package com.signswipe.app.ui.session

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.testing.TestContainer
import com.signswipe.app.ui.components.ToastState
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.navigation.LocalToast
import com.signswipe.app.ui.theme.SignSwipeTheme
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Settings
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SessionRouteTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val t = TestContainer()
    private val toast = ToastState()
    private var closed = 0
    private var finished = 0

    private fun show(size: Int = 5) {
        t.settings.value = Settings(lang = Lang.EN, sessionSize = size)
        runBlocking { t.container.startSession() }
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container, LocalToast provides toast) {
                SignSwipeTheme { SessionRoute(onFinished = { finished++ }, onClose = { closed++ }) }
            }
        }
        compose.waitUntil(3_000) { compose.onAllTag("screen:session") }
    }

    private fun androidx.compose.ui.test.junit4.ComposeTestRule.onAllTag(tag: String) =
        onAllNodes(androidx.compose.ui.test.hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun index() = t.session.value!!.index

    @Test fun `TC-UI09 DLG-01 close asks first and keep learning stays`() {
        show()
        compose.onNodeWithContentDescription("Close").performClick()
        compose.onNodeWithText("Quit this session?").assertExists()
        compose.onNodeWithText("Keep learning").performClick()
        compose.onNodeWithText("Quit this session?").assertDoesNotExist()
        assertEquals(0, closed)
    }

    @Test fun `TC-UI09 DLG-01 quit leaves and keeps the session`() {
        show()
        compose.onNodeWithContentDescription("Close").performClick()
        compose.onNodeWithText("Quit").performClick()
        assertEquals(1, closed)
        assertEquals(0, index()) // FR-38: progress is kept for later
    }

    @Test fun `TC-UI09 system back opens the quit dialog`() {
        show()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Quit this session?").assertExists()
        assertEquals(0, closed)
    }

    @Test fun `TC-UI08 can read shows a praise flash that goes away`() {
        show()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("btn:yes").performClick()
        var seen: String? = null
        repeat(200) {
            if (seen == null) {
                compose.mainClock.advanceTimeBy(16)
                if (compose.onAllTag("praise")) seen = compose.onNodeWithTag("praise").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString()
            }
        }
        assertEquals("Great!", seen) // combo 1 → flash.1, like the prototype
        compose.mainClock.advanceTimeBy(1_000)
        assertEquals(false, compose.onAllTag("praise"))
        assertEquals(1, t.feedback.haptics)
    }

    @Test fun `TC-UI10 undo shows a toast and sound toggles with a toast`() {
        show()
        compose.onNodeWithTag("btn:yes").performClick()
        compose.waitUntil(3_000) { index() == 1 }
        compose.onNodeWithTag("btn:undo").performClick()
        compose.waitUntil(3_000) { index() == 0 }
        compose.waitForIdle()
        assertEquals("Undone", toast.message)
        compose.onNodeWithContentDescription("Sound").performClick()
        compose.waitUntil(3_000) { toast.message == "Sound off" }
        assertEquals(false, t.settings.value?.sound)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test fun `FR-29a keys answer, peek and undo`() {
        show()
        compose.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        compose.waitUntil(3_000) { index() == 1 }
        compose.onRoot().performKeyInput { pressKey(Key.Spacebar) }
        compose.waitUntil(3_000) { t.session.value!!.flipped }
        compose.onRoot().performKeyInput { pressKey(Key.Z) }
        compose.waitUntil(3_000) { index() == 0 }
        compose.onRoot().performKeyInput { pressKey(Key.DirectionLeft) }
        compose.waitUntil(3_000) { index() == 1 }
    }

    @Test fun `TC-UI10 not yet opens the sheet, star toasts, got it moves on`() {
        show()
        compose.onNodeWithTag("btn:no").performClick()
        compose.waitUntil(3_000) { compose.onAllTag("sheet") }
        compose.onNodeWithTag("btn:star").performClick()
        compose.waitUntil(3_000) { toast.message == "Saved ⭐" }
        compose.onNodeWithTag("btn:gotIt").performClick()
        compose.waitUntil(3_000) { !compose.onAllTag("sheet") }
        assertEquals(1, index())
        compose.onNodeWithTag("btn:yes").performClick()
        compose.waitUntil(3_000) { index() == 2 }
    }

    @OptIn(ExperimentalTestApi::class)
    @Test fun `sheet keys - arrows wait, Enter closes`() {
        show()
        compose.onRoot().performKeyInput { pressKey(Key.DirectionLeft) }
        compose.waitUntil(3_000) { compose.onAllTag("sheet") }
        compose.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        compose.waitForIdle()
        assertEquals(1, index())
        compose.onRoot().performKeyInput { pressKey(Key.Enter) }
        compose.waitUntil(3_000) { !compose.onAllTag("sheet") }
    }

    @Test fun `back on the sheet closes it instead of asking to quit`() {
        show()
        compose.onNodeWithTag("btn:no").performClick()
        compose.waitUntil(3_000) { compose.onAllTag("sheet") }
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitUntil(3_000) { !compose.onAllTag("sheet") }
        compose.onNodeWithText("Quit this session?").assertDoesNotExist()
    }

    @Config(qualifiers = "w360dp-h780dp")
    @Test fun `DLG-03 no Korean voice - dialog on the first tap, toast after`() {
        t.tts.korean = false
        t.settings.value = Settings(lang = Lang.EN, sessionSize = 5, voice = com.signswipe.core.domain.model.Voice.DEVICE)
        runBlocking { t.container.startSession() }
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container, LocalToast provides toast) {
                SignSwipeTheme { SessionRoute(onFinished = {}, onClose = {}) }
            }
        }
        compose.waitUntil(3_000) { compose.onAllTag("screen:session") }
        compose.onNodeWithTag("card:top").performClick() // peek
        compose.waitUntil(3_000) { compose.onAllTag("btn:speak") }
        compose.onNodeWithTag("btn:speak").performClick()
        compose.waitUntil(3_000) { compose.onAllNodes(androidx.compose.ui.test.hasText("Audio not available")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Not now").performClick()
        compose.onNodeWithTag("btn:speak").performClick()
        compose.waitUntil(3_000) { toast.message == "Korean voice not available" }
    }

    @Config(qualifiers = "w360dp-h780dp") // a phone-sized card fits the whole back
    @Test fun `FR-101 card back voice switch shows the bundled voices`() {
        show()
        compose.onNodeWithTag("card:top").performClick()
        compose.waitUntil(3_000) { compose.onAllTag("voice:gemini") }
        compose.onNodeWithTag("voice:typecast").assertIsNotEnabled()
        compose.onNodeWithTag("voice:gemini").assertIsSelected()
        compose.onNodeWithTag("voice:device").performClick()
        compose.waitUntil(3_000) { t.settings.value?.voice == com.signswipe.core.domain.model.Voice.DEVICE }
        compose.waitUntil(3_000) { t.tts.spoken.isNotEmpty() }
    }
}
