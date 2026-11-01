package com.signswipe.app.ui.onboarding

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
        compose.onNodeWithText("Read it? Swipe right").assertExists()
        compose.onNodeWithText("Continue").performClick()
        compose.onNodeWithText("Tap to peek, hear it, keep it").assertExists()
        compose.onNodeWithText("Skip").assertDoesNotExist()
        compose.onNodeWithText("Get started").performClick()
        assertEquals(1, finished)
    }

    @Test fun `TC-UI02 pages follow horizontal swipes`() {
        onboarding {}
        compose.onNodeWithTag("screen:onboarding").performTouchInput { swipeLeft() }
        compose.onNodeWithText("Read it? Swipe right").assertExists()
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
        compose.onNodeWithTag("age:none").performScrollTo().performClick()
        compose.onNodeWithTag("age:next").performClick()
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
        compose.onNodeWithTag("age:none").performScrollTo().performClick()
        compose.onNodeWithTag("age:next").performClick()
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
        compose.onNodeWithTag("age:none").performScrollTo().performClick()
        compose.onNodeWithTag("age:next").performClick()
        compose.onNodeWithText("Skip for now").performClick()
        compose.onNodeWithText("Skip for now").performClick()
        compose.waitUntil(3_000) { calls > 0 }
        compose.waitForIdle()
        assertEquals(1, calls)
        assertEquals(1, t.session.saves)
    }

    @Test fun `v1_11 the age question has its own page and Continue waits for an answer`() {
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container) { SignSwipeTheme { CategoriesRoute(onStarted = {}) } }
        }
        compose.onNodeWithTag("step:1").assertExists()
        compose.onNodeWithText("How old are you?").assertExists()
        compose.onNodeWithTag("tile:food").assertDoesNotExist()
        compose.onNodeWithTag("age:hint").assertExists()
        compose.onNodeWithTag("age:next").assertIsNotEnabled()
        compose.onNodeWithTag("age:20s").performClick()
        compose.onNodeWithTag("age:hint").assertDoesNotExist()
        compose.onNodeWithTag("age:next").assertIsEnabled().performClick()
        compose.onNodeWithTag("step:2").assertExists()
        compose.onNodeWithTag("tile:food").assertExists()
        compose.onNodeWithTag("cat:back").performClick()
        compose.onNodeWithTag("step:1").assertExists()
        compose.onNodeWithTag("age:20s").assertIsSelected()
    }

    @Test fun `v1_11 onboarding bodies are split into short lines`() {
        onboarding {}
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        listOf(com.signswipe.app.R.string.ob_1_body, com.signswipe.app.R.string.ob_2_body, com.signswipe.app.R.string.ob_3_body).forEach {
            val lines = ctx.getString(it).lines()
            assertTrue(lines.size >= 3, ctx.getString(it))
            assertTrue(lines.all { l -> l.length <= 48 }, ctx.getString(it))
        }
    }

    @Test fun `v1_14_1 expert - the second tutorial page does not say "swipe right" twice`() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val title = ctx.getString(com.signswipe.app.R.string.ob_2_title)
        val body = ctx.getString(com.signswipe.app.R.string.ob_2_body)
        kotlin.test.assertTrue("Swipe right" in title && "Swipe right" !in body && "swipe right" !in body)
    }

    @Test fun `v1_14_1 expert - a chosen topic keeps its icon, only the outline turns blue`() {
        compose.setContent {
            com.signswipe.app.ui.theme.SignSwipeTheme {
                com.signswipe.app.ui.onboarding.CategoryTile(com.signswipe.core.domain.model.Category.FOOD, null, selected = true, count = 20) {}
            }
        }
        compose.onNodeWithTag("tile:food").assertIsOn()
        compose.onNodeWithText(com.signswipe.core.domain.model.Category.FOOD.emoji, useUnmergedTree = true).assertExists()
    }

    /** QA Q-10: on the Japanese tutorial the example card showed the English romanization (yakguk), not katakana. */
    @Test fun `Q-10 the tutorial example card reads in the learner's language`() {
        val sign = t.container.content.signs().first()
        val ja = sign.text(com.signswipe.core.domain.model.Lang.JA).reading
        assertTrue(ja.isNotBlank() && ja != sign.romanization, "the sample sign has a katakana reading")
        assertEquals(ja, demoReading(sign, com.signswipe.core.domain.model.Lang.JA))
        assertEquals(sign.text(com.signswipe.core.domain.model.Lang.EN).reading, demoReading(sign, com.signswipe.core.domain.model.Lang.EN))
    }
}
