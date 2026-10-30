package com.signswipe.app.ui.onboarding

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.testing.TestContainer
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.theme.SignSwipeTheme
import com.signswipe.core.domain.model.Category
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class OnboardingTest {
    @get:Rule val compose = createComposeRule()
    private val t = TestContainer(onboardingDone = false)

    private fun onboarding(onFinish: () -> Unit) = compose.setContent {
        CompositionLocalProvider(LocalAppContainer provides t.container) { SignSwipeTheme { OnboardingScreen(t.container.content.signs(), onFinish) } }
    }

    @Test fun `TC-UI02 Skip on pages one and two, Get started on page three`() {
        var finished = 0
        onboarding { finished++ }
        compose.onNodeWithText("Read the streets of Korea").assertExists()
        compose.onNodeWithText("Skip").assertExists()
        compose.onNodeWithText("Continue").performClick()
        compose.onNodeWithText("Can you read it? Swipe right").assertExists()
        compose.onNodeWithText("Continue").performClick()
        compose.onNodeWithText("Tap to peek, hear it, keep it").assertExists()
        compose.onNodeWithText("Skip").assertDoesNotExist()
        compose.onNodeWithText("Get started").performClick()
        assertEquals(1, finished)
    }

    @Test fun `TC-UI02 pages follow horizontal swipes`() {
        onboarding {}
        compose.onNodeWithTag("screen:onboarding").performTouchInput { swipeLeft() }
        compose.onNodeWithText("Can you read it? Swipe right").assertExists()
        compose.onNodeWithTag("screen:onboarding").performTouchInput { swipeRight() }
        compose.onNodeWithText("Read the streets of Korea").assertExists()
        compose.onNodeWithTag("screen:onboarding").performTouchInput { swipeRight() } // already first page
        compose.onNodeWithText("Read the streets of Korea").assertExists()
    }

    @Test fun `Skip finishes immediately`() {
        var finished = false
        onboarding { finished = true }
        compose.onNodeWithText("Skip").performClick()
        assertTrue(finished)
    }

    @Test fun `TC-UI03 Start is enabled only after picking a topic, then onboarding is done and a session starts`() {
        var started: Boolean? = null
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container) { SignSwipeTheme { CategoriesRoute(onStarted = { started = it }) } }
        }
        compose.onNodeWithText("Start learning").assertIsNotEnabled()
        compose.onNodeWithTag("tile:food").performClick()
        compose.onNodeWithText("Start learning").assertIsEnabled().performClick()
        compose.waitUntil(3_000) { started != null }
        assertEquals(true, started)
        assertTrue(t.flags.value.onboardingDone)
        assertEquals(setOf(Category.FOOD), t.settings.value!!.topics)
        val s = assertNotNull(t.session.value)
        val food = t.container.content.signs().filter { it.category == Category.FOOD }.map { it.id }.toSet()
        assertTrue(s.queue.all { it.id in food })
    }

    @Test fun `Skip for now uses every topic`() {
        var started: Boolean? = null
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container) { SignSwipeTheme { CategoriesRoute(onStarted = { started = it }) } }
        }
        compose.onNodeWithText("Skip for now").performClick()
        compose.waitUntil(3_000) { started != null }
        assertEquals(emptySet(), runBlocking { t.settings.load() }!!.topics)
        assertEquals(10, t.session.value!!.queue.size)
    }

    @Test fun `review fix - double tapping Start starts one session`() {
        var calls = 0
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container) { SignSwipeTheme { CategoriesRoute(onStarted = { calls++ }) } }
        }
        compose.onNodeWithText("Skip for now").performClick()
        compose.onNodeWithText("Skip for now").performClick()
        compose.waitUntil(3_000) { calls > 0 }
        compose.waitForIdle()
        assertEquals(1, calls)
        assertEquals(1, t.session.saves)
    }
}
