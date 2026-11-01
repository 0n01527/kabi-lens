package com.signswipe.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AppSmokeTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun `app launches and shows its name`() {
        compose.onNodeWithText("Kabi Lens").assertIsDisplayed()
    }

    @Test fun `content assets are packaged`() {
        val assets = compose.activity.assets
        val signs = assets.list("signs").orEmpty()
        kotlin.test.assertEquals(106, signs.count { it.endsWith(".webp") }) // v1.16.5: + 경복궁 station sign (QA Q-03)
        kotlin.test.assertTrue(assets.list("content").orEmpty().contains("signs.json"))
        kotlin.test.assertTrue(assets.list("voice/gemini").orEmpty().contains("manifest.json"))
    }

    @Test fun `app never allows cleartext traffic (v1_10 - internet only for the opt-in AI reading, see SEC-05)`() {
        val ctx = compose.activity
        kotlin.test.assertEquals(0, ctx.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_USES_CLEARTEXT_TRAFFIC)
    }
}
