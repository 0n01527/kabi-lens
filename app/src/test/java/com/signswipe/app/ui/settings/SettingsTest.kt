package com.signswipe.app.ui.settings

import android.Manifest
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.testing.TestContainer
import com.signswipe.app.ui.components.ToastState
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.navigation.LocalToast
import com.signswipe.app.ui.theme.SignSwipeTheme
import com.signswipe.core.domain.model.CardProgress
import com.signswipe.core.domain.model.Category
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.domain.model.Stats
import com.signswipe.core.domain.model.Voice
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp")
class SettingsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val t = TestContainer()
    private val toast = ToastState()
    private val opened = mutableListOf<String>()
    private val nav = SettingsNav({ opened += "topics" }, { opened += "chart" }, { opened += "tutorial" }, { opened += "credits" })

    private fun show(s: Settings = Settings(lang = Lang.EN), topics: Boolean = false) {
        t.settings.value = s
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container, LocalToast provides toast) {
                SignSwipeTheme { if (topics) TopicsRoute(onBack = {}) else SettingsRoute(nav) }
            }
        }
        compose.waitUntil(3_000) { compose.onAllNodesWithTag(if (topics) "screen:topics" else "settings:content").fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
    }

    private fun row(label: String) = compose.onNodeWithText(label).performScrollTo()

    @Test fun `TC-UI14 every row is shown with its value`() {
        show()
        listOf(
            "App language", "Cards per session", "Highlight the sign to read", "Show romanization", "Topics", "Sound effects & voice",
            "Auto-play pronunciation", "Voice", "Speech speed", "Daily reminder", "Reminder time", "Hangul chart", "Show tutorial again",
            "Photo & voice credits", "Reset progress", "Version",
        ).forEach { row(it).assertExists() }
        compose.onNodeWithText("Gemini · Kore").assertExists() // Typecast not bundled → Gemini (FR-87)
        compose.onNodeWithText("0.75x").assertExists()
    }

    @Test fun `TC-UI14 toggles save immediately`() {
        show()
        row("Highlight the sign to read").assertIsOn().performClick()
        compose.waitUntil(2_000) { t.settings.value?.highlight == false }
        row("Highlight the sign to read").assertIsOff()
        row("Auto-play pronunciation").performClick()
        compose.waitUntil(2_000) { t.settings.value?.autoPlay == false }
    }

    @Test fun `TC-UI14 reminder time is disabled while the reminder is off`() {
        show()
        compose.onNodeWithTag("row:time").performScrollTo().assertIsNotEnabled()
    }

    @Test fun `FR-89 turning the reminder on schedules it and toasts the time`() {
        shadowOf(compose.activity.application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        show()
        row("Daily reminder").performClick()
        compose.waitUntil(2_000) { toast.message == "Reminder set for 20:00" }
        assertEquals(listOf(LocalTime.of(20, 0)), t.reminders.scheduled)
        row("Reminder time").performClick()
        compose.onNodeWithText("08:00").performClick()
        compose.waitUntil(2_000) { toast.message == "Reminder set for 08:00" }
        row("Daily reminder").performClick()
        compose.waitUntil(2_000) { t.reminders.cancels == 1 }
    }

    @Test fun `FR-89 a refused notification permission leaves the reminder off`() {
        shadowOf(compose.activity.application).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        show()
        row("Daily reminder").performClick()
        compose.waitForIdle()
        assertEquals(false, t.settings.value?.reminder)
    }

    @Test fun `FR-81 FR-88 pickers save the choice`() {
        show()
        row("Cards per session").performClick()
        compose.onNode(androidx.compose.ui.test.hasText("10") and androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.isDialog())).assertIsSelected()
        compose.onNodeWithText("15").performClick()
        compose.waitUntil(2_000) { t.settings.value?.sessionSize == 15 }
        row("Speech speed").performClick()
        compose.onNodeWithText("Natural · 1.0x").performClick()
        compose.waitUntil(2_000) { t.settings.value?.rate == 1.0f }
    }

    @Test fun `FR-87 voice picker lists only bundled voices`() {
        show()
        row("Voice").performClick()
        compose.onNodeWithText("Typecast · Piljae").assertDoesNotExist()
        compose.onNodeWithText("Phone · device voice").performClick()
        compose.waitUntil(2_000) { t.settings.value?.voice == Voice.DEVICE }
    }

    @Test fun `FR-80 language picker applies the app language`() {
        show()
        row("App language").performClick()
        compose.onNodeWithText("日本語").performClick()
        compose.waitUntil(2_000) { t.locale.applied == listOf(Lang.JA) }
        assertEquals(Lang.JA, t.settings.value?.lang)
    }

    @Test fun `FR-91 FR-92 FR-90 FR-84 rows navigate`() {
        show()
        row("Topics").performClick()
        row("Hangul chart").performClick()
        row("Show tutorial again").performClick()
        row("Photo & voice credits").performClick()
        assertEquals(listOf("topics", "chart", "tutorial", "credits"), opened)
    }

    @Test fun `TC-V10 DLG-02 reset keeps saved signs`() {
        val id = t.container.content.signs()[0].id
        t.progress.value = mapOf(id to CardProgress(box = 3, seen = 4, known = 3, saved = true, savedAt = 5))
        t.stats.value = Stats(streak = 4, sessions = 2)
        show()
        row("Reset progress").performClick()
        compose.onNodeWithText("Reset all progress?").assertExists()
        compose.onNodeWithText("Reset").performClick()
        compose.waitUntil(2_000) { toast.message == "Progress reset" }
        assertEquals(CardProgress(saved = true, savedAt = 5), t.progress.value[id])
        assertEquals(0, t.stats.value.streak)
    }

    @Test fun `DLG-02 cancel keeps everything`() {
        t.stats.value = Stats(streak = 4)
        show()
        row("Reset progress").performClick()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(4, t.stats.value.streak)
    }

    @Test fun `TC-V08 TC-V09 topics - the last one stays, all on means All`() {
        show(Settings(lang = Lang.EN, topics = setOf(Category.FOOD, Category.HEALTH)), topics = true)
        compose.onNodeWithText("${Category.FOOD.emoji} Food", substring = true).performClick()
        compose.waitUntil(2_000) { t.settings.value?.topics == setOf(Category.HEALTH) }
        compose.onNodeWithText("${Category.HEALTH.emoji} Health", substring = true).performClick()
        compose.waitUntil(2_000) { toast.message == "Choose at least one topic" }
        assertEquals(setOf(Category.HEALTH), t.settings.value?.topics)
        Category.entries.filter { it != Category.HEALTH }.forEach { c ->
            compose.onNodeWithText(c.emoji, substring = true).performScrollTo().performClick()
            compose.waitForIdle()
        }
        compose.waitUntil(2_000) { t.settings.value?.topics?.isEmpty() == true }
        assertTrue(t.settings.value!!.topics.isEmpty())
    }
}
