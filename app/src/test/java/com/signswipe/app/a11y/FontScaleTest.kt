package com.signswipe.app.a11y

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.testing.TestContainer
import com.signswipe.app.ui.components.ToastState
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.navigation.LocalToast
import com.signswipe.app.ui.session.SessionRoute
import com.signswipe.app.ui.theme.SignSwipeTheme
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Settings
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertTrue

/** TC-UI18: at 130% font on a small 320×568dp phone the card back keeps the speak button and voice switch inside the card. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w320dp-h568dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FontScaleTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun `TC-UI18 card back fits at 1_3x font`() {
        RuntimeEnvironment.setFontScale(1.3f)
        val t = TestContainer()
        t.settings.value = Settings(lang = Lang.EN, sessionSize = 5)
        runBlocking { t.container.startSession() }
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container, LocalToast provides ToastState()) { SignSwipeTheme { SessionRoute({}, {}) } }
        }
        compose.waitUntil(3_000) { compose.onAllNodes(androidx.compose.ui.test.hasTestTag("card:top")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("card:top").performClick()
        compose.waitUntil(3_000) { compose.onAllNodes(androidx.compose.ui.test.hasTestTag("voice:device")).fetchSemanticsNodes().isNotEmpty() }
        compose.mainClock.advanceTimeBy(800)
        val card = compose.onNodeWithTag("card:top").fetchSemanticsNode().boundsInRoot
        listOf("btn:speak", "voice:typecast", "voice:gemini", "voice:device").forEach { tag ->
            val b = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            assertTrue(b.width > 0 && b.height > 0, "$tag has no size")
            assertTrue(b.top >= card.top - 1 && b.bottom <= card.bottom + 1, "$tag $b outside card $card")
        }
    }
}
