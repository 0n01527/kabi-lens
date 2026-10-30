package com.signswipe.app.e2e

import android.content.Context
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.di.AppContainer
import com.signswipe.app.di.Overrides
import com.signswipe.app.ui.navigation.AppRoot
import com.signswipe.core.domain.model.AppFlags
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.domain.stats.HeroMode
import com.signswipe.core.fakes.FakeAppLocale
import com.signswipe.core.fakes.FakeClock
import com.signswipe.core.fakes.FakeFeedback
import com.signswipe.core.fakes.FakeReminderScheduler
import com.signswipe.core.fakes.IdentityShuffle
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Real JSON files on disk; a new AppContainer over the same files stands in for a process restart. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp")
class RecoveryE2ETest {
    @get:Rule val compose = createComposeRule()
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val clock = FakeClock(LocalDateTime.of(2026, 10, 21, 9, 0))

    /** Only platform pieces are faked; every repository is the real file-backed one. */
    private fun process() = AppContainer(
        ctx, Overrides(clock = clock, random = IdentityShuffle, appLocale = FakeAppLocale(), reminders = FakeReminderScheduler(), feedback = FakeFeedback(), splashMillis = 300),
    )

    private fun cardLabel(n: Int) = ctx.getString(com.signswipe.app.R.string.session_cardA11y, n, 5)

    private fun has(tag: String) = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    @Test fun `TC-E02 FR-39a quit mid-session, restart, Continue shows the cards left`() {
        val first = process()
        runBlocking {
            first.settings.save(Settings(lang = Lang.EN, sessionSize = 5))
            first.flagsRepo.save(AppFlags(onboardingDone = true))
            first.startSession()
        }
        compose.setContent { AppRoot(first) }
        compose.waitUntil(5_000) { compose.onAllNodes(androidx.compose.ui.test.hasText("Continue")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Continue").performClick()
        compose.waitUntil(3_000) { has("screen:session") }
        repeat(2) { i ->
            compose.onNodeWithTag("btn:yes").performClick()
            // Not runBlocking on the main thread here: the file store resumes on it (that would deadlock).
            compose.waitUntil(3_000) { compose.onAllNodes(androidx.compose.ui.test.hasContentDescription(cardLabel(i + 2), substring = true)).fetchSemanticsNodes().isNotEmpty() }
        }
        compose.onNodeWithContentDescription("Close").performClick()
        compose.onNodeWithText("Quit").performClick()
        compose.waitUntil(3_000) { has("screen:home") }

        val restarted = process()
        val hero = runBlocking { restarted.homeSummary().hero }
        assertIs<HeroMode.Continue>(hero)
        assertEquals(3, hero.cardsLeft)
    }

    @Test fun `TC-E03 the next day brings reviews and the streak grows to 2`() {
        val app = process()
        runBlocking {
            app.settings.save(Settings(lang = Lang.EN, sessionSize = 5))
            app.startSession()
            repeat(5) { app.answerCard(com.signswipe.core.domain.model.Answer.KNOWN) }
            assertEquals(1, app.finishSession()!!.streak)
        }
        clock.millis += 86_400_000L
        val next = process()
        runBlocking {
            val hero = next.homeSummary().hero
            assertIs<HeroMode.Start>(hero)
            assertTrue(hero.reviews > 0, "yesterday's cards are due again")
            next.startSession()
            repeat(5) { next.answerCard(com.signswipe.core.domain.model.Answer.KNOWN) }
            assertEquals(2, next.finishSession()!!.streak)
        }
    }

    @Test fun `FR-121 a corrupted settings file starts from defaults and is kept aside`() {
        runBlocking { process().settings.save(Settings(lang = Lang.JA, sessionSize = 15)) }
        val dir = File(ctx.filesDir, "state")
        val file = dir.listFiles()!!.first { it.name.startsWith("settings") }
        file.writeText("{ not json")
        val s = runBlocking { process().settings.current() }
        assertEquals(Settings.DEFAULT_SIZE, s.sessionSize)
        assertTrue(dir.listFiles()!!.any { it.name.contains(".corrupt-") })
    }
}
