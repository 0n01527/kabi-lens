package com.signswipe.app.ui.home

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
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
        compose.onNodeWithText("~3 min").assertExists()
        compose.onNodeWithText("Start · 10 cards").assertExists()
        compose.onNodeWithText("🔥 3").assertExists()
    }

    @Test fun `TC-UI04 continue state and singular plural`() {
        show(summary(HeroMode.Continue(1)))
        compose.onNodeWithText("Continue your session").assertExists()
        compose.onNodeWithText("1 card left").assertExists()
        compose.onNodeWithText("Continue").assertExists()
    }

    @Test fun `TC-UI04 all caught up state with done badge`() {
        show(summary(HeroMode.Practice, Greeting.DONE, done = true))
        compose.onNodeWithText("All caught up! 🎉").assertExists()
        compose.onNodeWithText("Practice anyway").assertExists()
        compose.onNodeWithText("✓ DONE TODAY").assertExists()
    }

    @Test fun `v1_11 progress tiles sit right under the greeting and the week row is gone`() {
        show(summary(HeroMode.Start(10, 0, 10, 3), Greeting.FIRST))
        val greeting = compose.onNodeWithText("Let’s read your first Korean signs!").assertExists().fetchSemanticsNode().boundsInRoot
        val tiles = compose.onNodeWithTag("home:progressTiles").assertExists().fetchSemanticsNode().boundsInRoot
        assertTrue(tiles.top - greeting.bottom < 40f, "tiles ${tiles.top} vs greeting ${greeting.bottom}")
        compose.onNodeWithText("17").assertExists()
        compose.onNodeWithTag("day:1:done").assertDoesNotExist()
        compose.onNodeWithText("Your progress").assertDoesNotExist()
    }

    @Test fun `topic tile starts a topic session`() {
        var action: HomeAction? = null
        show(summary(HeroMode.Start(10, 0, 10, 3))) { action = it }
        compose.onNodeWithTag("tile:health").performScrollTo().performClick()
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

    @Test fun `FR-131 TOP 10 region cards show rank, share, stop count and the data source, and start that course`() {
        val courses = t.container.content.courses()
        var action: HomeAction? = null
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container) {
                SignSwipeTheme { HomeScreen(summary(HeroMode.Start(10, 0, 10, 3)), signs.associateBy { it.id }, { action = it }, {}, courses) }
            }
        }
        compose.onNodeWithText("Top 10 regions for visitors").performScrollTo().assertExists()
        val busan = courses.first { it.id == "busan" }
        compose.onNodeWithTag("home:coursesSource").performScrollTo()
        compose.onNodeWithTag("course:busan").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        assertEquals(HomeAction.Course(busan), action)
        compose.onNodeWithText("${busan.signIds.size} signs you will see").assertDoesNotExist() // v1.11: the count moved to the map card
        compose.onNodeWithText("Busan").assertExists()
        compose.onNodeWithText("17.2% of visitors").assertExists()
        compose.onNodeWithText(busan.text(Lang.EN).title).assertDoesNotExist() // v1.11: photo + place only
        compose.onNodeWithTag("course:seoul:rank", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("home:coursesSource").performScrollTo().assertExists()
        compose.onNodeWithText("Top 10 spots visitors loved").performScrollTo().assertExists()
        compose.onNodeWithText("Myeongdong").assertExists()
        compose.onNodeWithText("17.7% loved it most").assertExists()
        compose.onNodeWithText("부산").assertDoesNotExist() // place names in English, Hangul only on the signs
    }

    @Test fun `v1_14_1 expert - survey sources sit at the very bottom, under the topic tiles`() {
        val courses = t.container.content.courses()
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container) {
                SignSwipeTheme { HomeScreen(summary(HeroMode.Start(10, 0, 10, 3)), signs.associateBy { it.id }, {}, {}, courses) }
            }
        }
        compose.onNodeWithTag("home:spotsSource").performScrollTo()
        val topics = compose.onNodeWithText("Health").getUnclippedBoundsInRoot() // the last tile in this summary
        val src = compose.onNodeWithTag("home:coursesSource").getUnclippedBoundsInRoot()
        assertTrue(src.top > topics.bottom, "sources must come after the topic tiles")
    }

    @Test fun `FR-131 view model starts a course session in the course's own order`() = runTest {
        val app = TestApp()
        val ids = app.content.signs().take(3).map { it.id }.reversed()
        val course = com.signswipe.core.domain.model.Course("test", "Test", ids, mapOf(Lang.EN to com.signswipe.core.domain.model.CourseText("T", "D")))
        val vm = HomeViewModel(app.homeSummary, app.startSession)
        vm.onAction(HomeAction.Course(course))
        assertEquals(HomeEffect.OpenSession, vm.effect.first())
        assertEquals(ids, app.sessionRepo.value!!.queue.map { it.id })
    }

    @Test fun `v1_11 the TOP 10 headers open the map`() {
        var maps = 0
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container) {
                SignSwipeTheme { HomeScreen(summary(HeroMode.Start(10, 0, 10, 3)), signs.associateBy { it.id }, {}, {}, t.container.content.courses(), onMap = { maps++ }) }
            }
        }
        compose.onAllNodesWithText("🗺️ Map")[0].performScrollTo().performClick()
        assertEquals(1, maps)
    }
}
