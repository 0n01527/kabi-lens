package com.signswipe.app.ui.settings

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.testing.TestContainer
import com.signswipe.app.ui.components.ToastState
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.navigation.LocalToast
import com.signswipe.app.ui.theme.SignSwipeTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AiSettingsTest {
    @get:Rule val compose = createComposeRule()
    private val t = TestContainer()
    private val toast = ToastState()

    private fun show() {
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container, LocalToast provides toast) { SignSwipeTheme { SettingsRoute(SettingsNav({}, {}, {}, {})) } }
        }
        compose.waitUntil(3_000) { compose.onAllNodes(hasTestTag("settings:aiKey")).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun `FR-182 a key is saved masked, junk is refused, and it can be removed`() {
        show()
        compose.onNodeWithText("Not set").assertExists()
        compose.onNodeWithText("5 of 5 left today").assertExists()
        compose.onNodeWithTag("settings:aiKey").performScrollTo().performClick()
        compose.onNodeWithTag("ai:keyField").performTextInput("hello")
        compose.onNodeWithText("Save").performClick()
        compose.onNodeWithText("That doesn’t look like an API key.").assertExists()
        compose.onNodeWithTag("kabi:confused", useUnmergedTree = true).assertExists() // v1.13: a wrong key gets the confused face
        assertNull(t.aiKeys.key)
        compose.onNodeWithTag("ai:keyField").performTextInput("test-key-0123456789abcdefghij")
        compose.onNodeWithText("Save").performClick()
        compose.waitUntil(3_000) { toast.message == "AI key saved" }
        assertEquals("hellotest-key-0123456789abcdefghij", t.aiKeys.key)
        compose.waitUntil(3_000) { compose.onAllNodes(androidx.compose.ui.test.hasText("Saved")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("settings:aiKey").performScrollTo().performClick()
        compose.onNodeWithText("Remove").performClick()
        compose.waitUntil(3_000) { t.aiKeys.key == null }
    }
}
