package com.signswipe.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.ui.theme.SignSwipeTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ComponentsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `PopButton shows its text as written (v1_8 sentence case) and clicks`() {
        var clicks by mutableIntStateOf(0)
        compose.setContent { SignSwipeTheme { PopButton("Start · 10 cards", { clicks++ }) } }
        compose.onNodeWithText("Start · 10 cards").assertIsDisplayed().performClick()
        assertEquals(1, clicks)
    }

    @Test fun `disabled PopButton does not click`() {
        var clicks = 0
        compose.setContent { SignSwipeTheme { PopButton("Start learning", { clicks++ }, enabled = false) } }
        compose.onNodeWithText("Start learning").performClick()
        assertEquals(0, clicks)
    }

    @Test fun `TC-UI16 icon buttons have a label and a 48dp touch target`() {
        compose.setContent { SignSwipeTheme { PopIconButton(Icons.Rounded.Close, "Close", {}) } }
        compose.onNodeWithContentDescription("Close").assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
    }

    @Test fun `FR-123 toast disappears after 1_8 seconds`() {
        val state = ToastState()
        compose.mainClock.autoAdvance = false
        compose.setContent { SignSwipeTheme { Box(Modifier.fillMaxSize()) { ToastHost(state, 80.dp) } } }
        compose.runOnIdle { state.show("Saved ⭐") }
        compose.mainClock.advanceTimeByFrame() // pick up the state change
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("Saved ⭐").assertExists()
        compose.mainClock.advanceTimeBy(2_000)
        compose.onNodeWithText("Saved ⭐").assertDoesNotExist()
    }

    @Test fun `choice dialog checks the current value and picks another`() {
        var picked: Int? = null
        compose.setContent { SignSwipeTheme { ChoiceDialog("Cards per session", listOf(Choice("5", 5), Choice("10", 10), Choice("15", 15)), 10, "Cancel", { picked = it }, {}) } }
        compose.onNodeWithText("10").assertIsSelected()
        compose.onNodeWithText("15").performClick()
        assertEquals(15, picked)
    }

    @Test fun `bottom tabs mark the current tab`() {
        var current by mutableStateOf("home")
        compose.setContent {
            SignSwipeTheme { BottomTabs(listOf(TabItem("home", Icons.Rounded.Home, "Learn"), TabItem("settings", Icons.Rounded.Person, "Profile")), current, { current = it }) }
        }
        compose.onNodeWithText("Learn").assertIsDisplayed()
        compose.onNodeWithText("Profile").performClick()
        assertEquals("settings", current)
    }

    @Test fun `setting row toggles through the whole row`() {
        var on by mutableStateOf(false)
        compose.setContent { SignSwipeTheme { SettingRow("Daily reminder", toggle = on, onClick = { on = !on }) } }
        compose.onNodeWithText("Daily reminder").performClick()
        assertEquals(true, on)
    }

    @Test fun `streak pill shows the count`() {
        compose.setContent { SignSwipeTheme { StreakPill(4, {}, "Streak") } }
        compose.onNodeWithText("🔥 4").assertIsDisplayed()
    }
}
