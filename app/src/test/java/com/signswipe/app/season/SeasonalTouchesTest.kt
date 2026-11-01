package com.signswipe.app.season

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.adapter.content.AssetContentRepository
import com.signswipe.app.adapter.content.ContentMapper
import com.signswipe.app.adapter.store.StateMappers.toDomain
import com.signswipe.app.adapter.store.StateMappers.toDto
import com.signswipe.app.testing.TestContainer
import com.signswipe.app.ui.common.Kabi
import com.signswipe.app.ui.common.KabiMood
import com.signswipe.app.ui.common.LocalSeason
import com.signswipe.app.ui.components.ToastState
import com.signswipe.app.ui.home.HomeAction
import com.signswipe.app.ui.home.HomeEffect
import com.signswipe.app.ui.home.HomeScreen
import com.signswipe.app.ui.home.HomeViewModel
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.navigation.LocalToast
import com.signswipe.app.ui.settings.SettingsNav
import com.signswipe.app.ui.settings.SettingsRoute
import com.signswipe.app.ui.theme.SignSwipeTheme
import com.signswipe.core.application.SeasonalPicks
import com.signswipe.core.domain.model.Category
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Season
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.domain.stats.Greeting
import com.signswipe.core.domain.stats.HeroMode
import com.signswipe.core.domain.stats.HomeSummary
import com.signswipe.core.domain.stats.Overall
import com.signswipe.core.port.ContentFormatException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** v1.15 FR-201: seasonal touches — Kabi's outfit, the home row, confetti, calendar ring and the setting. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp")
class SeasonalTouchesTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val t = TestContainer() // the test clock is 21 Oct 2026: autumn
    private val repo = AssetContentRepository(ApplicationProvider.getApplicationContext<android.content.Context>().assets)

    @Test fun `FR-201 every season bundles six real signs that exist`() {
        val picks = repo.seasonalPicks()
        assertEquals(Season.entries.toSet(), picks.keys)
        val known = repo.signs().map { it.id }.toSet()
        picks.forEach { (season, ids) ->
            assertEquals(6, ids.size, "$season")
            assertTrue(ids.all { it in known }, "$season names a removed sign")
            assertEquals(ids.size, ids.toSet().size)
        }
    }

    @Test fun `FR-201 seasons json fails loudly on unknown seasons or signs`() {
        assertFailsWith<ContentFormatException> { ContentMapper.parseSeasons("""{"monsoon":["s10"]}""", repo.signs()) }
        assertFailsWith<ContentFormatException> { ContentMapper.parseSeasons("""{"spring":["s999"]}""", repo.signs()) }
        assertEquals(emptyList(), ContentMapper.parseSeasons("""{"_comment":"x","winter":[]}""", repo.signs()).getValue(Season.WINTER))
    }

    @Test fun `FR-201 the setting is saved and an older settings file keeps seasonal touches on`() {
        val off = Settings(lang = Lang.EN, seasonal = false)
        assertEquals(false, off.toDto().toDomain().seasonal)
        assertTrue(com.signswipe.app.adapter.store.SettingsDto(lang = "en").toDomain().seasonal)
    }

    @Test fun `FR-201 Kabi wears the season's outfit, and nothing when it is off`() {
        val season = androidx.compose.runtime.mutableStateOf<Season?>(Season.WINTER)
        compose.setContent { CompositionLocalProvider(LocalSeason provides season.value) { Kabi(KabiMood.HAPPY) } }
        compose.onNodeWithTag("kabi:season:winter", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("kabi:happy").assertExists()
        season.value = null
        compose.waitForIdle()
        compose.onAllNodesWithTag("kabi:season:winter", useUnmergedTree = true).assertCountEquals0()
    }

    @Test fun `FR-201 the home row shows this season's signs and starts them as one short course`() {
        val signs = t.container.content.signs()
        val picks = SeasonalPicks(Season.AUTUMN, repo.seasonalPicks().getValue(Season.AUTUMN))
        var action: HomeAction? = null
        val summary = HomeSummary(
            Greeting.BACK, 0, emptyList(), HeroMode.Start(10, 0, 10, 3), false, emptyList(), Overall(0, 0, 0), Category.entries.take(4),
        )
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container) {
                SignSwipeTheme { HomeScreen(summary, signs.associateBy { it.id }, { action = it }, {}, season = picks) }
            }
        }
        compose.onNodeWithText("🍁 This season's signs · Autumn").performScrollTo().assertExists()
        compose.onNodeWithTag("home:season:autumn").assertExists()
        compose.onNodeWithTag("season:${picks.signIds.first().value}").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        assertEquals(HomeAction.Season(picks), action)
    }

    @Test fun `FR-201 the view model loads the season and starts its signs in order`() = runTest {
        val c = t.container
        val vm = HomeViewModel(c.homeSummary, c.startSession, null, null, c.seasonalPicks)
        vm.refresh()
        val picks = vm.season.first { it != null }!!
        assertEquals(Season.AUTUMN, picks.season)
        vm.onAction(HomeAction.Season(picks))
        assertEquals(HomeEffect.OpenSession, vm.effect.first())
        assertEquals(picks.signIds, t.session.value!!.queue.map { it.id })
    }

    @Test fun `FR-201 turning seasonal touches off in Settings takes the outfit off right away`() {
        t.settings.value = Settings(lang = Lang.EN)
        val nav = SettingsNav({}, {}, {}, {})
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container, LocalToast provides ToastState()) {
                SignSwipeTheme { SettingsRoute(nav) }
            }
        }
        compose.waitUntil(3_000) { compose.onAllNodesWithTag("settings:content").fetchSemanticsNodes().isNotEmpty() }
        compose.waitUntil(3_000) { t.container.seasonDecor.value == Season.AUTUMN }
        compose.onNodeWithTag("settings:seasonal").performScrollTo().assertIsOn()
        compose.onNodeWithText("Seasonal touches").performClick()
        compose.waitUntil(3_000) { t.settings.value?.seasonal == false }
        compose.onNodeWithTag("settings:seasonal").assertIsOff()
        compose.waitUntil(3_000) { t.container.seasonDecor.value == null }
        assertNull(t.container.seasonDecor.value)
    }
}

private fun androidx.compose.ui.test.SemanticsNodeInteractionCollection.assertCountEquals0() =
    assertTrue(fetchSemanticsNodes().isEmpty())
