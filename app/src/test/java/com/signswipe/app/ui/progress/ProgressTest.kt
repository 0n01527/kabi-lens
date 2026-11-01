package com.signswipe.app.ui.progress

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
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
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.domain.model.Stats
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp")
class ProgressTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val t = TestContainer()
    private val signs = t.container.content.signs()
    private var sessions = 0
    private var opened: SignId? = null
    private val today = LocalDate.of(2026, 10, 21)

    private fun show(lang: Lang = Lang.EN) {
        t.settings.value = Settings(lang = lang, sessionSize = 5)
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container, LocalToast provides ToastState()) {
                SignSwipeTheme { ProgressRoute(onOpenSign = { opened = it }) { sessions++ } }
            }
        }
        compose.waitUntil(3_000) { compose.onAllNodesWithTag("progress:content").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun withHistory() {
        t.progress.value = mapOf(
            signs[0].id to CardProgress(box = 5, seen = 5, known = 5, mastered = true),
            signs[1].id to CardProgress(box = 1, seen = 1, known = 1),
            signs[2].id to CardProgress(box = 3, seen = 4, known = 3, unknown = 1),
            signs[3].id to CardProgress(box = 1, seen = 2, known = 2),
        )
        t.stats.value = Stats(streak = 2, lastDoneDay = today, days = mapOf(today to 7, today.minusDays(1) to 3), doneDays = setOf(today, today.minusDays(1)))
    }

    @Test fun `TC-UI13 FR-73 no history - calendar plus empty state whose Start opens a session`() {
        show()
        compose.onNodeWithTag("progress:calendar").assertExists()
        compose.onNodeWithText("No stats yet").assertExists()
        compose.onNodeWithText("Start").performScrollTo().performClick()
        compose.waitUntil(3_000) { sessions == 1 }
    }

    @Test fun `v1_11 the old stat tiles, week bars and topic list are gone`() {
        withHistory()
        show()
        compose.onNodeWithText("This week").assertDoesNotExist()
        compose.onNodeWithText("By topic").assertDoesNotExist()
        compose.onNodeWithTag("bar:0").assertDoesNotExist()
        compose.onNodeWithTag("topic:food").assertDoesNotExist()
    }

    @Test fun `FR-190 calendar - this month, weekday words, studied days and today, streak`() {
        withHistory()
        show()
        compose.onNodeWithTag("cal:title").assertExists()
        compose.onNodeWithText("October 2026").assertExists()
        compose.onNodeWithText("Mon").assertExists()
        compose.onNodeWithText("Sun").assertExists()
        compose.onNodeWithTag("cal:20:studied").assertExists()
        compose.onNodeWithTag("cal:21:studied").assertExists()
        compose.onNodeWithTag("cal:22:future").assertExists()
        compose.onNodeWithTag("cal:5:none").assertExists()
        compose.onNodeWithText("🔥 2-day streak").assertExists()
        compose.onNodeWithText("2 days studied").assertExists()
    }

    @Test fun `FR-190 earlier months are reachable, the future is not`() {
        withHistory()
        show()
        compose.onNodeWithTag("cal:next").assertIsNotEnabled()
        compose.onNodeWithTag("cal:prev").assertIsEnabled().performClick()
        compose.waitUntil(3_000) { compose.onAllNodesWithTag("cal:title").fetchSemanticsNodes().isNotEmpty() && runCatching { compose.onNodeWithText("September 2026").assertExists() }.isSuccess }
        compose.onNodeWithTag("cal:next").assertIsEnabled()
        compose.onNodeWithText("0 days studied").assertExists()
    }

    @Test fun `FR-191 podium - the three signs read right most often, first in the middle, tap opens it`() {
        withHistory()
        show()
        compose.onNodeWithText("Your best reads").performScrollTo()
        compose.onNodeWithTag("podium:1:${signs[0].id.value}").assertExists()
        compose.onNodeWithTag("podium:2:${signs[2].id.value}").assertExists()
        compose.onNodeWithTag("podium:3:${signs[3].id.value}").assertExists()
        compose.onNodeWithText("5× right").assertExists()
        val first = compose.onNodeWithTag("podium:1:${signs[0].id.value}").fetchSemanticsNode().boundsInRoot
        val second = compose.onNodeWithTag("podium:2:${signs[2].id.value}").fetchSemanticsNode().boundsInRoot
        kotlin.test.assertTrue(second.right <= first.left, "2nd stands left of 1st")
        compose.onNodeWithTag("podium:1:${signs[0].id.value}").performClick()
        assertEquals(signs[0].id, opened)
    }

    @Test fun `FR-190 Japanese and Chinese headers are words, not letters`() {
        assertEquals("2026年10月", monthTitle(YearMonth.of(2026, 10), Lang.JA))
        assertEquals("2026년 10월", monthTitle(YearMonth.of(2026, 10), Lang.KO)) // v1.16.2: found on a real phone set to Korean
        assertEquals(listOf("月", "火", "水", "木", "金", "土", "日"), weekdayHeaders(Lang.JA))
        assertEquals("周一", weekdayHeaders(Lang.ZH).first())
        assertEquals("Mon", weekdayHeaders(Lang.EN).first())
    }
}
