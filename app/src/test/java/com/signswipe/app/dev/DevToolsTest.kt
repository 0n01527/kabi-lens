package com.signswipe.app.dev

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.di.AppContainer
import com.signswipe.app.di.Overrides
import com.signswipe.app.ui.components.ToastState
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.navigation.LocalToast
import com.signswipe.app.ui.settings.SettingsNav
import com.signswipe.app.ui.settings.SettingsRoute
import com.signswipe.app.ui.theme.SignSwipeTheme
import com.signswipe.core.fakes.FakeAppLocale
import com.signswipe.core.fakes.InMemoryAppFlagsRepository
import com.signswipe.core.fakes.InMemoryProgressRepository
import com.signswipe.core.fakes.InMemorySessionRepository
import com.signswipe.core.fakes.InMemorySettingsRepository
import com.signswipe.core.fakes.InMemoryStatsRepository
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp")
class DevToolsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    // The real clock path (DevClock) is used on purpose: no clock override.
    private val progress = InMemoryProgressRepository()
    private val stats = InMemoryStatsRepository()
    private val container = AppContainer(
        androidx.test.core.app.ApplicationProvider.getApplicationContext(),
        Overrides(settings = InMemorySettingsRepository(), progress = progress, stats = stats, session = InMemorySessionRepository(), flags = InMemoryAppFlagsRepository(), appLocale = FakeAppLocale()),
    )
    private var home = 0

    private fun open() {
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides container, LocalToast provides ToastState()) {
                SignSwipeTheme { SettingsRoute(SettingsNav({}, {}, {}, {}, { home++ })) }
            }
        }
        compose.onNodeWithTag("row:version").performScrollTo().performTouchInput { longClick() }
        compose.onNodeWithText("Developer tools").assertExists()
    }

    @Test fun `FR-124 next day moves the clock forward one day`() {
        open()
        val before = container.clock.nowMillis()
        compose.onNodeWithText("NEXT DAY ⏭").performClick()
        assertEquals(1, container.devClock.offsetDays)
        assertTrue(container.clock.nowMillis() - before >= 86_400_000L - 5_000)
    }

    @Test fun `FR-124 sample progress loads the prototype data and goes home`() {
        open()
        compose.onNodeWithText("SAMPLE PROGRESS").performClick()
        compose.waitUntil(3_000) { home == 1 }
        assertEquals(9, progress.value.size)
        assertEquals(4, stats.value.streak)
    }

    @Test fun `FR-124 the release source set has no developer tools`() {
        val release = File("src/release/java/com/signswipe/app/dev/DevTools.kt").readText()
        assertTrue("ENABLED = false" in release)
        assertFalse("loadSampleProgress" in release || "nextDay" in release)
    }
}
