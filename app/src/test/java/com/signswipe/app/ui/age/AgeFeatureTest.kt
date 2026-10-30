package com.signswipe.app.ui.age

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.testing.TestContainer
import com.signswipe.app.ui.home.HomeRoute
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.onboarding.CategoriesRoute
import com.signswipe.app.ui.settings.SettingsNav
import com.signswipe.app.ui.settings.SettingsRoute
import com.signswipe.app.ui.theme.SignSwipeTheme
import com.signswipe.core.domain.model.AgeGroup
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.domain.model.SignId
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AgeFeatureTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `FR-170 bundled age profiles load and every range has signs and courses`() {
        val t = TestContainer()
        val ages = t.container.content.ageProfiles()
        assertEquals(AgeGroup.entries.toSet() - AgeGroup.UNSET, ages.keys)
        ages.values.forEach { assertTrue(it.focus.size >= 8 && it.courseIds.size >= 3, "${it.group}") }
        assertEquals(5, ages.getValue(AgeGroup.SENIOR).sessionSize)
    }

    @Test fun `FR-170 FR-171 picking 50+ at onboarding saves the range, its defaults, and starts with its signs`() {
        val t = TestContainer(onboardingDone = false)
        var started: Boolean? = null
        compose.setContent { CompositionLocalProvider(LocalAppContainer provides t.container) { SignSwipeTheme { CategoriesRoute(onStarted = { started = it }) } } }
        compose.onNodeWithTag("age:picker").assertExists()
        compose.onNodeWithTag("age:50plus").performScrollTo().performClick()
        compose.onNodeWithTag("age:next").performClick()
        compose.onNodeWithText("Skip for now").performClick()
        compose.waitUntil(3_000) { started != null }
        val s = runBlocking { t.settings.load() }!!
        assertEquals(AgeGroup.SENIOR, s.ageGroup)
        assertEquals(5, s.sessionSize)
        assertEquals(0.5f, s.rate)
        val focus = t.container.content.ageProfiles().getValue(AgeGroup.SENIOR).focus
        assertEquals(focus.take(5), t.session.value!!.queue.map { it.id })
    }

    @Test fun `FR-170 not choosing an age keeps the app exactly as before`() {
        val t = TestContainer(onboardingDone = false)
        var started: Boolean? = null
        compose.setContent { CompositionLocalProvider(LocalAppContainer provides t.container) { SignSwipeTheme { CategoriesRoute(onStarted = { started = it }) } } }
        compose.onNodeWithTag("age:none").performScrollTo().performClick()
        compose.onNodeWithTag("age:next").performClick()
        compose.onNodeWithText("Skip for now").performClick()
        compose.waitUntil(3_000) { started != null }
        val s = runBlocking { t.settings.load() }!!
        assertEquals(AgeGroup.UNSET, s.ageGroup)
        assertEquals(10, s.sessionSize)
        assertTrue(t.session.value!!.queue.first().id != SignId("s069"))
    }

    @Test fun `FR-170 the age range can be changed in settings`() {
        val t = TestContainer()
        val toast = com.signswipe.app.ui.components.ToastState()
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container, com.signswipe.app.ui.navigation.LocalToast provides toast) { SignSwipeTheme { SettingsRoute(SettingsNav({}, {}, {}, {})) } }
        }
        compose.waitUntil(3_000) { compose.onAllNodes(hasTestTag("settings:age")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("settings:age").performScrollTo().performClick()
        compose.onNodeWithText("20s").performClick()
        compose.waitUntil(3_000) { runBlocking { t.settings.load() }?.ageGroup == AgeGroup.TWENTIES }
        compose.waitUntil(3_000) { toast.message == "Suggestions updated for your age range" }
    }

    @Test fun `FR-172 home recommends courses for the age range, and shows nothing extra when none is set`() {
        val t = TestContainer()
        runBlocking { t.settings.save(Settings(lang = Lang.EN, ageGroup = AgeGroup.TWENTIES)) }
        compose.setContent { CompositionLocalProvider(LocalAppContainer provides t.container) { SignSwipeTheme { HomeRoute({}, {}) } } }
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("home:forYou")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("home:forYou").performScrollTo()
        compose.onNodeWithTag("forYou:seongsu").assertExists() // first course for the 20s
        compose.onNodeWithText("Picked for your age · 20s").assertExists()
    }

    @Test fun `FR-172 no age range, no recommendation row`() {
        val t = TestContainer()
        compose.setContent { CompositionLocalProvider(LocalAppContainer provides t.container) { SignSwipeTheme { HomeRoute({}, {}) } } }
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("home:content")).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        assertTrue(compose.onAllNodes(hasTestTag("home:forYou")).fetchSemanticsNodes().isEmpty())
    }
}
