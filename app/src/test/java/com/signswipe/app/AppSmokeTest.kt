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
        compose.onNodeWithText("Sign Swipe").assertIsDisplayed()
    }

    @Test fun `content assets are packaged`() {
        val assets = compose.activity.assets
        val signs = assets.list("signs").orEmpty()
        kotlin.test.assertEquals(140, signs.count { it.endsWith(".webp") })
        kotlin.test.assertTrue(assets.list("content").orEmpty().contains("signs.json"))
        kotlin.test.assertTrue(assets.list("voice/gemini").orEmpty().contains("manifest.json"))
    }

    @Test fun `app requests no internet permission`() {
        val ctx = compose.activity
        val info = ctx.packageManager.getPackageInfo(ctx.packageName, android.content.pm.PackageManager.GET_PERMISSIONS)
        kotlin.test.assertFalse(info.requestedPermissions.orEmpty().contains(android.Manifest.permission.INTERNET))
    }
}
