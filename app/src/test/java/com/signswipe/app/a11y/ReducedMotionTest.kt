package com.signswipe.app.a11y

import android.provider.Settings
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.testing.TestContainer
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.session.PraiseFlash
import com.signswipe.app.ui.session.PraiseShot
import com.signswipe.app.ui.session.rememberReducedMotion
import com.signswipe.app.ui.theme.SignSwipeTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/** FR-29b: the system "Remove animations" switch is detected and moving effects become still. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ReducedMotionTest {
    @get:Rule val compose = createComposeRule()
    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test fun `FR-29b remove-animations is detected`() {
        Settings.Global.putFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        var reduced: Boolean? = null
        compose.setContent { reduced = rememberReducedMotion() }
        compose.waitForIdle()
        assertEquals(true, reduced)
    }

    @Test fun `FR-29b the praise flash stays in place (fade only)`() {
        Settings.Global.putFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides TestContainer().container) {
                SignSwipeTheme { androidx.compose.foundation.layout.Box { PraiseFlash(PraiseShot("Nice!", 1)) } }
            }
        }
        compose.mainClock.advanceTimeBy(50)
        val start = compose.onNodeWithTag("praise").fetchSemanticsNode().boundsInRoot
        compose.mainClock.advanceTimeBy(550) // past the HTML's float-up phase
        val later = compose.onNodeWithTag("praise").fetchSemanticsNode().boundsInRoot
        assertEquals(start, later)
    }
}
