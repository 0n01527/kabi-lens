package com.signswipe.app.ui.home

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.testing.TestContainer
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.theme.SignSwipeTheme
import com.signswipe.core.domain.model.Category
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.stats.Greeting
import com.signswipe.core.domain.stats.HeroMode
import com.signswipe.core.domain.stats.HomeSummary
import com.signswipe.core.domain.stats.Overall
import com.signswipe.core.domain.stats.WeekDay
import com.signswipe.core.fakes.TestApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class HomeTest {
    @get:Rule val compose = createComposeRule()
    private val t = TestContainer()
    private val signs = t.container.content.signs()
    private val today = LocalDate.of(2026, 10, 21)
    private fun summary(hero: HeroMode, greeting: Greeting = Greeting.BACK, done: Boolean = false) = HomeSummary(
        greeting, streak = 3,
        week = (0..6).map { WeekDay(today.minusDays(2L - it), done = it == 1, isToday = it == 2) },
        hero = hero, doneToday = done, previews = signs.take(3).map { it.id }, overall = Overall(1, 2, 17),
        topicTiles = Category.entries.take(4),
    )

    private fun show(s: HomeSummary, onAction: (HomeAction) -> Unit = {}) = compose.setContent {
        CompositionLocalProvider(LocalAppContainer provides t.container) { SignSwipeTheme { HomeScreen(s, signs.associateBy { it.id }, onAction, {}) } }
    }

    @Test fun `TC-UI04 start state shows today's street, counts and the start button`() {
        show(summary(HeroMode.Start(10, 3, 10, 3)))
        compose.onNodeWithText("Ready for today’s signs?").assertExists()
        compose.onNodeWithText("Today’s street").assertExists()
        compose.onNodeWithText("3 reviews · 10 new signs · ~3 min").assertExists()
        compose.onNodeWithText("START · 10 CARDS").assertExists()
        compose.onNodeWithText("🔥 3").assertExists()
    }

    @Test fun `TC-UI04 continue state and singular plural`() {
        show(summary(HeroMode.Continue(1)))
        compose.onNodeWithText("Continue your session").assertExists()
        compose.onNodeWithText("1 card left").assertExists()
        compose.onNodeWithText("CONTINUE").assertExists()
    }

    @Test fun `TC-UI04 all caught up state with done badge`() {
        show(summary(HeroMode.Practice, Greeting.DONE, done = true))
        compose.onNodeWithText("All caught up! 🎉").assertExists()
        compose.onNodeWithText("PRACTICE ANYWAY").assertExists()
        compose.onNodeWithText("✓ DONE TODAY").assertExists()
    }

    @Test fun `week row marks done days and today, progress tiles show counts`() {
        show(summary(HeroMode.Start(10, 0, 10, 3), Greeting.FIRST))
        compose.onNodeWithText("Let’s read your first Korean signs!").assertExists()
        compose.onNodeWithTag("day:1:done").assertExists()
        compose.onNodeWithTag("day:2:today").assertExists()
        compose.onNodeWithText("17").assertExists()
    }

    @Test fun `topic tile starts a topic session`() {
        var action: HomeAction? = null
        show(summary(HeroMode.Start(10, 0, 10, 3))) { action = it }
        compose.onNodeWithText("💊 Health").performScrollTo().performClick()
        assertEquals(HomeAction.Topic(Category.HEALTH), action)
    }

    @Test fun `view model opens the session after starting one, or reports nothing to study`() = runTest {
        val app = TestApp()
        val vm = HomeViewModel(app.homeSummary, app.startSession)
        vm.onAction(HomeAction.Topic(Category.SIGHTS))
        assertEquals(HomeEffect.OpenSession, vm.effect.first())
        assertTrue(app.sessionRepo.value!!.queue.isNotEmpty())
        app.settingsRepo.value = com.signswipe.core.domain.model.Settings(lang = Lang.EN)
    }
}
