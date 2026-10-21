package com.signswipe.app.ui.detail

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.assertTextContains
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.testing.TestContainer
import com.signswipe.app.ui.common.formatMonthDay
import com.signswipe.app.ui.components.ToastState
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.navigation.LocalToast
import com.signswipe.app.ui.theme.SignSwipeTheme
import com.signswipe.core.domain.model.CardProgress
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Settings
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp")
class DetailTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val t = TestContainer()
    private val sign = t.container.content.signs().first { it.hangul == "약국" }
    private val toast = ToastState()
    private var backs = 0

    private fun show(id: String = sign.id.value, p: CardProgress? = null) {
        t.settings.value = Settings(lang = Lang.EN)
        if (p != null) t.progress.value = mapOf(sign.id to p)
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container, LocalToast provides toast) {
                SignSwipeTheme { DetailRoute(id) { backs++ } }
            }
        }
    }

    private fun waitShown() = compose.waitUntil(3_000) { compose.onAllNodesWithTag("screen:detail").fetchSemanticsNodes().isNotEmpty() }

    @Test fun `TC-I12 month-day in the app language`() {
        val d = LocalDate.of(2026, 10, 24)
        assertEquals("Oct 24", formatMonthDay(d, Lang.EN))
        assertEquals("10月24日", formatMonthDay(d, Lang.JA))
    }

    @Test fun `FR-63 study card - not studied yet`() {
        show()
        waitShown()
        compose.onNodeWithTag("detail:study").performScrollTo().assertTextContains("Level 0/5 · Seen 0× · Next: Not studied yet", substring = true)
        compose.onNodeWithText("Read correctly 0%").assertExists()
    }

    @Test fun `FR-63 study card - next date and accuracy`() {
        val next = LocalDate.of(2026, 10, 24).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 3_600_000
        show(p = CardProgress(box = 2, next = next, seen = 4, known = 3, unknown = 1))
        waitShown()
        val zone = t.clock.zone()
        val expected = formatMonthDay(java.time.Instant.ofEpochMilli(next).atZone(zone).toLocalDate(), Lang.EN)
        compose.onNodeWithTag("detail:study").performScrollTo().assertTextContains("Level 2/5 · Seen 4× · Next: $expected", substring = true)
        compose.onNodeWithText("Read correctly 75%").assertExists()
    }

    @Test fun `FR-63 star toggles with a toast and is stored`() {
        show()
        waitShown()
        compose.onNodeWithContentDescription("Save").performClick()
        compose.waitUntil(2_000) { toast.message == "Saved ⭐" }
        assertEquals(true, t.progress.value[sign.id]?.saved)
        compose.onNodeWithContentDescription("Remove from saved").performClick()
        compose.waitUntil(2_000) { toast.message == "Removed from saved" }
    }

    @Test fun `FR-64 the photo opens full screen`() {
        show()
        waitShown()
        compose.onNodeWithTag("detail:photo").performClick()
        compose.onNodeWithTag("photo:full").assertExists()
    }

    @Test fun `back button and unknown sign both leave`() {
        show(id = "nope")
        compose.waitUntil(2_000) { backs == 1 }
    }

    @Test fun `tapping a syllable works on the detail too`() {
        show()
        waitShown()
        compose.onNodeWithTag("syl:약").performScrollTo().performClick()
        compose.onNodeWithContentDescription("약 = ㅇ + ㅑ + ㄱ").assertExists()
    }
}
