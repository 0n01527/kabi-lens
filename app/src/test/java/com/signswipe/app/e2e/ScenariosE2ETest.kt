package com.signswipe.app.e2e

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.testing.TestContainer
import com.signswipe.app.ui.navigation.AppRoot
import com.signswipe.core.domain.model.CardProgress
import com.signswipe.core.domain.model.Category
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Settings
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Whole-app scenarios through the real navigation graph (in-memory state, real content). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp")
class ScenariosE2ETest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun has(tag: String) = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
    private fun shows(text: String): Boolean = compose.onAllNodes(androidx.compose.ui.test.hasText(text)).fetchSemanticsNodes().isNotEmpty()
    private fun waitTag(tag: String) = compose.waitUntil(5_000) { has(tag) }
    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    @Test fun `TC-E01 first run - skip onboarding, one topic, three not-yet, result, home shows today done`() {
        val t = TestContainer(onboardingDone = false)
        compose.setContent { AppRoot(t.container) }
        waitTag("screen:onboarding")
        compose.onNodeWithText("Skip").performClick()
        waitTag("screen:categories")
        compose.onNodeWithTag("age:none").performScrollTo().performClick()
        compose.onNodeWithTag("age:next").performClick()
        compose.onNodeWithTag("tile:${Category.FOOD.key}").performClick()
        compose.onNodeWithText("Start learning").performClick()
        waitTag("screen:session")
        val firstRound = t.session.value!!.queue.size
        assertTrue(firstRound > 3)
        var answered = 0
        while (!has("screen:result")) {
            val idx = t.session.value?.index ?: break
            if (answered < 3) {
                compose.onNodeWithTag("btn:no").performClick()
                compose.waitUntil(3_000) { has("btn:gotIt") }
                compose.onNodeWithTag("btn:gotIt").performClick()
                compose.waitUntil(3_000) { !has("sheet") }
            } else {
                compose.onNodeWithTag("btn:yes").performClick()
            }
            answered++
            compose.waitUntil(3_000) { has("screen:result") || (t.session.value?.index ?: -1) > idx }
            check(answered < 40) { "session did not end" }
        }
        val r = t.container.lastResult.value!!
        assertEquals(3, r.missed.size) // they come back and are read on the retry, so they end as read
        compose.onNodeWithText("${r.accuracy}%").assertExists()
        compose.onNodeWithText(if (r.good) "Session complete!" else "Nice effort!").assertExists()
        compose.onNodeWithText("Continue").performClick()
        waitTag("screen:home")
        compose.onNodeWithText("✓ DONE TODAY").assertExists() // v1.11: the week row moved to the Progress calendar
        assertEquals(setOf(Category.FOOD), t.settings.value?.topics)
    }

    @Test fun `TC-E05 Japanese everywhere, reset keeps saved signs`() {
        val t = TestContainer()
        val id = t.container.content.signs()[0].id
        t.settings.value = Settings(lang = Lang.EN)
        t.progress.value = mapOf(id to CardProgress(box = 2, seen = 2, known = 2, saved = true, savedAt = 3))
        compose.setContent { AppRoot(t.container) }
        waitTag("screen:home")
        compose.onNodeWithText("Profile").performClick()
        compose.onNodeWithText("App language").performClick()
        compose.onNodeWithText("日本語").performClick()
        compose.waitUntil(3_000) { t.locale.applied.lastOrNull() == Lang.JA }
        // Robolectric does not recreate the Activity for AppCompat locales; the stored setting and the platform call are what matter.
        compose.onNodeWithText("Reset progress").performScrollTo().performClick()
        compose.onNodeWithText("Reset").performClick()
        compose.waitForIdle()
        compose.waitUntil(3_000) { t.progress.value[id]?.seen == 0 }
        assertEquals(CardProgress(saved = true, savedAt = 3), t.progress.value[id])
        assertEquals(Lang.JA, t.settings.value?.lang)
    }

    @Test fun `TC-UI15 FR-122 back rules`() {
        val t = TestContainer()
        t.settings.value = Settings(lang = Lang.EN, sessionSize = 5)
        val id = t.container.content.signs()[0].id
        t.progress.value = mapOf(id to CardProgress(saved = true, savedAt = 1))
        compose.setContent { AppRoot(t.container) }
        waitTag("screen:home")
        // tab → back → home
        compose.onNodeWithText("Saved").performClick(); waitTag("screen:saved")
        back(); waitTag("screen:home")
        // detail → back → where it came from (saved)
        compose.onNodeWithText("Saved").performClick(); waitTag("screen:saved")
        compose.onNodeWithTag("thumb:${id.value}").performClick(); waitTag("screen:detail")
        back(); waitTag("screen:saved")
        // topics / chart / credits → back → settings
        compose.onNodeWithText("Profile").performClick(); waitTag("screen:settings")
        for (row in listOf("Topics" to "screen:topics", "Hangul chart" to "screen:chart", "Photo & voice credits" to "screen:credits")) {
            compose.onNodeWithText(row.first).performScrollTo().performClick(); waitTag(row.second)
            back(); waitTag("screen:settings")
        }
        // session → back → quit dialog; dialog → back → closes
        back(); waitTag("screen:home")
        compose.onNodeWithText("Start · 5 cards").performClick(); waitTag("screen:session")
        back()
        compose.waitUntil(3_000) { shows("Quit this session?") }
        compose.onNodeWithText("Keep learning").performClick()
        compose.waitUntil(3_000) { !shows("Quit this session?") }
        compose.onNodeWithContentDescription("Close").performClick()
        compose.onNodeWithText("Quit").performClick(); waitTag("screen:home")
        // home → back → leaves the app
        back()
        compose.waitUntil(3_000) { compose.activity.isFinishing }
    }
}
