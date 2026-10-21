package com.signswipe.app.ui.settings

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.testing.TestContainer
import com.signswipe.app.ui.navigation.AppRoot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** TC-UI17: with the Japanese locale the tabs read 学ぶ/保存/記録/設定. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "ja-w360dp-h780dp")
class LocaleTabsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `TC-UI17 Japanese tab names`() {
        val t = TestContainer()
        compose.setContent { AppRoot(t.container) }
        compose.waitUntil(5_000) { compose.onAllNodes(androidx.compose.ui.test.hasText("学ぶ")).fetchSemanticsNodes().isNotEmpty() }
        listOf("保存", "記録", "設定").forEach { compose.onNodeWithText(it).assertExists() }
    }
}
