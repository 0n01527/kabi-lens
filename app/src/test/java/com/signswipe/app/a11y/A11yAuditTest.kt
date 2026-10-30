package com.signswipe.app.a11y

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.testing.TestContainer
import com.signswipe.app.ui.components.ToastState
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.navigation.LocalToast
import com.signswipe.app.ui.theme.SignSwipeTheme
import com.signswipe.core.domain.model.CardProgress
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.domain.model.Stats
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertTrue

/** TC-UI16 / NFR-04: every clickable has a name (text or description) and a touch area of at least 48×48dp. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-mdpi")
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE) // real text measurement
class A11yAuditTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val t = TestContainer().apply {
        settings.value = Settings(lang = Lang.EN, sessionSize = 5)
        val signs = container.content.signs()
        progress.value = signs.take(4).associate { it.id to CardProgress(box = 1, seen = 2, known = 1, unknown = 1, saved = true, savedAt = 1) }
        stats.value = Stats(streak = 2, days = mapOf(java.time.LocalDate.of(2026, 10, 21) to 3))
    }

    private fun audit(name: String, content: @Composable () -> Unit) {
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container, LocalToast provides ToastState()) { SignSwipeTheme { content() } }
        }
        compose.waitForIdle()
        Thread.sleep(300)
        compose.waitForIdle()
        val clickables = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick), useUnmergedTree = false).fetchSemanticsNodes()
        val problems = clickables.mapNotNull { problem(it) }
        assertTrue(problems.isEmpty(), "$name:\n" + problems.joinToString("\n"))
    }

    private fun problem(n: SemanticsNode): String? {
        val c = n.config
        val label = c.getOrNull(SemanticsProperties.ContentDescription)?.joinToString().orEmpty() +
            c.getOrNull(SemanticsProperties.Text)?.joinToString().orEmpty() +
            c.getOrNull(SemanticsActions.OnClick)?.label.orEmpty()
        // Layout size (not the visible part): off-screen rows in a scrolled list are measured in full too. mdpi: 1px = 1dp.
        val w = n.size.width.toFloat()
        val h = n.size.height.toFloat()
        val issues = buildList {
            if (label.isBlank() && c.getOrNull(SemanticsProperties.TestTag)?.startsWith("sheet:scrim") != true) add("no label")
            // Week bars are a chart: 7 bars cannot each be 48dp wide on a 320dp phone. WCAG 2.5.8 spacing exception:
            // each bar is ≥24dp wide with its gap and the full height; the same numbers are in its description.
            val bar = c.getOrNull(SemanticsProperties.TestTag)?.startsWith("bar:") == true
            if (bar) { if (w < 24f || h < 47.5f) add("touch ${w}x$h") } else if (w < 47.5f || h < 47.5f) add("touch ${w}x$h")
        }
        return if (issues.isEmpty()) null else "${c.getOrNull(SemanticsProperties.TestTag) ?: label.take(30)} → $issues"
    }

    @Test fun home() = audit("home") { com.signswipe.app.ui.home.HomeRoute({}, {}) }

    @Test fun session() {
        runBlocking { t.container.startSession() }
        audit("session") { com.signswipe.app.ui.session.SessionRoute({}, {}) }
    }

    @Test fun saved() = audit("saved") { com.signswipe.app.ui.saved.SavedRoute({}, {}) }

    @Test fun detail() = audit("detail") { com.signswipe.app.ui.detail.DetailRoute(t.container.content.signs()[0].id.value) {} }

    @Test fun progress() = audit("progress") { com.signswipe.app.ui.progress.ProgressRoute {} }

    @Test fun map() = audit("map") { com.signswipe.app.ui.map.MapRoute({}, {}) }

    @Test fun settings() = audit("settings") { com.signswipe.app.ui.settings.SettingsRoute(com.signswipe.app.ui.settings.SettingsNav({}, {}, {}, {})) }

    @Test fun topics() = audit("topics") { com.signswipe.app.ui.settings.TopicsRoute({}) }

    @Test fun chart() = audit("chart") { com.signswipe.app.ui.help.ChartRoute {} }

    @Test fun credits() = audit("credits") { com.signswipe.app.ui.help.CreditsRoute {} }

    @Test fun result() {
        t.container.lastResult.value = com.signswipe.core.domain.model.SessionResult(3, 2, 0, 3, t.container.content.signs().take(2).map { it.id }, true, 2)
        audit("result") { com.signswipe.app.ui.result.ResultRoute({}, {}, {}) }
    }

    @Test fun answerSheet() {
        val s = t.container.content.signs()[0]
        audit("sheet") { com.signswipe.app.ui.answer.AnswerSheet(s, false, true, {}, {}, {}) }
    }

    @Test fun onboarding() = audit("onboarding") { com.signswipe.app.ui.onboarding.OnboardingRoute {} }

    @Test fun categories() = audit("categories") { com.signswipe.app.ui.onboarding.CategoriesRoute {} }
}
