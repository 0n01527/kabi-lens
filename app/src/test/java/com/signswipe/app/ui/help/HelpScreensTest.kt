package com.signswipe.app.ui.help

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.testing.TestContainer
import com.signswipe.app.ui.components.ToastState
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.navigation.LocalToast
import com.signswipe.app.ui.theme.SignSwipeTheme
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Settings
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp")
class HelpScreensTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val t = TestContainer()

    private fun show(content: @androidx.compose.runtime.Composable () -> Unit) {
        t.settings.value = Settings(lang = Lang.EN)
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container, LocalToast provides ToastState()) { SignSwipeTheme { content() } }
        }
    }

    @Test fun `FR-90 tabs hold 19 consonants, 21 vowels and 7 finals`() {
        val chart = t.container.content.chart()
        assertEquals(listOf(19, 21, 7), listOf(chart.consonants.size, chart.vowels.size, chart.finals.size))
        show { ChartRoute {} }
        compose.onNodeWithTag("jamo:ㄱ").assertExists()
        compose.onNodeWithText("g/k").assertExists()
        compose.onNodeWithText("Vowels").performClick()
        compose.onNodeWithTag("jamo:ㅏ").assertExists()
        compose.onNodeWithText("Final consonants").performClick()
        compose.onNodeWithTag("chart:finals").performScrollToNode(hasTestTag("final:${chart.finals.last().jamo}"))
        compose.onNodeWithTag("final:${chart.finals.last().jamo}").assertExists()
    }

    @Test fun `FR-90 tapping a cell speaks its Korean name`() {
        show { ChartRoute {} }
        compose.onNodeWithTag("jamo:ㄱ").performClick()
        compose.waitUntil(2_000) { t.tts.spoken.isNotEmpty() }
        assertEquals("기역", t.tts.spoken.single().first)
    }

    @Config(qualifiers = "ja-w360dp-h780dp")
    @Test fun `LR-04 Japanese readings`() {
        show { ChartRoute {} }
        compose.onNodeWithText("カ・ガ").assertExists()
    }

    @Test fun `FR-92 credits list every sign and mark missing voices`() {
        val signs = t.container.content.signs()
        show { CreditsRoute {} }
        signs.forEach { s -> compose.onNodeWithTag("credits:list").performScrollToNode(hasTestTag("credit:${s.id.value}")) }
        compose.onNodeWithTag("credits:list").performScrollToNode(hasTestTag("credits:voices"))
        compose.onNodeWithText("(not downloaded yet)", substring = true).assertExists() // Typecast is not bundled in tests
        compose.onNodeWithText("Kore by Google Gemini TTS", substring = true).assertExists()
    }
}
