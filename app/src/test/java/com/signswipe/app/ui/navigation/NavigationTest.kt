package com.signswipe.app.ui.navigation

import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.testing.TestNavHostController
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.di.AppContainer
import com.signswipe.app.di.Overrides
import com.signswipe.core.domain.model.AppFlags
import com.signswipe.core.fakes.FakeAppLocale
import com.signswipe.core.fakes.InMemoryAppFlagsRepository
import com.signswipe.core.fakes.InMemorySettingsRepository
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class NavigationTest {
    @get:Rule val compose = createComposeRule()
    private val ctx = ApplicationProvider.getApplicationContext<Context>()

    private fun container(done: Boolean) = AppContainer(
        ctx,
        Overrides(flags = InMemoryAppFlagsRepository(AppFlags(onboardingDone = done)), settings = InMemorySettingsRepository(), appLocale = FakeAppLocale(), splashMillis = 1_000),
    )

    @Test fun `TC-UI01 first run goes from splash to onboarding after a second`() {
        compose.mainClock.autoAdvance = false
        compose.setContent { AppRoot(container(done = false)) }
        compose.onNodeWithTag("screen:splash").assertExists()
        compose.mainClock.advanceTimeBy(1_200)
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithTag("placeholder:onboarding").assertExists()
    }

    @Test fun `TC-UI01 returning user goes to home with tabs`() {
        compose.setContent { AppRoot(container(done = true)) }
        compose.waitUntil(5_000) { compose.onAllNodes(androidx.compose.ui.test.hasTestTag("screen:home")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Learn").assertExists()
    }

    @Test fun `FR-17 tabs switch and back from a tab returns home`() {
        lateinit var nav: TestNavHostController
        compose.setContent {
            nav = TestNavHostController(androidx.compose.ui.platform.LocalContext.current).apply { navigatorProvider.addNavigator(ComposeNavigator()) }
            AppRoot(container(done = true), nav)
        }
        compose.waitUntil(5_000) { compose.onAllNodes(androidx.compose.ui.test.hasTestTag("screen:home")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Saved").performClick()
        compose.onNodeWithTag("screen:saved").assertExists()
        compose.onNodeWithText("Profile").performClick()
        compose.onNodeWithTag("screen:settings").assertExists()
        assertEquals(listOf(Routes.HOME, Routes.SETTINGS), nav.currentBackStack.value.mapNotNull { it.destination.route }.filter { it in Routes.TABS })
        compose.runOnUiThread { nav.popBackStack() }
        compose.onNodeWithTag("screen:home").assertExists()
    }
}
