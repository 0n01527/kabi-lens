package com.signswipe.app.ui.common

import android.content.res.Configuration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.R
import com.signswipe.app.testing.TestContainer
import com.signswipe.app.ui.components.EmptyState
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.theme.SignSwipeTheme
import com.signswipe.core.domain.model.SessionResult
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** v1.13 FR-196: Kabi the magpie mascot, the Kabi app icon and the KL / Kabi Lens name. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp")
class KabiTest {
    @get:Rule val compose = createComposeRule()
    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    private fun res(tag: String) = ctx.createConfigurationContext(Configuration(ctx.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }).resources

    @Test fun `FR-196 four moods, each its own drawable`() {
        assertEquals(4, KabiMood.entries.map { it.drawable() }.toSet().size)
        KabiMood.entries.forEach { assertTrue(ctx.resources.getDrawable(it.drawable(), null) != null, it.name) }
    }

    @Test fun `FR-196 launcher name KL, full name Kabi Lens in every language`() {
        listOf("en", "ja", "zh-CN", "zh-TW").forEach { l ->
            assertEquals("KL", res(l).getString(R.string.app_name), l)
            assertEquals("Kabi Lens", res(l).getString(R.string.app_fullName), l)
            assertTrue("Kabi" in res(l).getString(R.string.kabi_name), l)
        }
        val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "content/strings.json").exists() }
        assertTrue("Sign Swipe" !in File(root, "content/strings.json").readText(), "old name left in UI text")
    }

    @Test fun `FR-196 adaptive icon is Kabi on yellow FFD66B`() {
        assertEquals(0xFFFFD66B.toInt(), ctx.getColor(R.color.ic_launcher_background))
        val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "app/src/main/res").exists() }
        val xml = File(root, "app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml").readText()
        assertTrue("@color/ic_launcher_background" in xml && "@mipmap/ic_launcher_foreground" in xml && "@mipmap/ic_launcher_monochrome" in xml)
        listOf("mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi").forEach { d ->
            listOf("ic_launcher.png", "ic_launcher_round.png", "ic_launcher_foreground.png", "ic_launcher_monochrome.png").forEach { f ->
                assertTrue(File(root, "app/src/main/res/mipmap-$d/$f").exists(), "$d/$f")
            }
        }
    }

    @Test fun `FR-196 splash reads, empty screens show the default face`() {
        compose.setContent {
            SignSwipeTheme {
                androidx.compose.foundation.layout.Column {
                    com.signswipe.app.ui.splash.SplashScreen()
                    EmptyState("⭐", "t", "b")
                }
            }
        }
        compose.onNodeWithTag("kabi:reading").assertExists()
        compose.onNodeWithTag("kabi:default").assertExists()
    }

    @Test fun `FR-196 a finished session gets the happy face`() {
        val t = TestContainer()
        t.container.lastResult.value = SessionResult(3, 2, 0, 3, t.container.content.signs().take(2).map { it.id }, true, 2)
        compose.setContent { CompositionLocalProvider(LocalAppContainer provides t.container) { SignSwipeTheme { com.signswipe.app.ui.result.ResultRoute({}, {}, {}) } } }
        compose.onNodeWithTag("kabi:happy").assertExists()
    }

    @Test fun `FR-196 a photo it could not read gets the confused face`() {
        compose.setContent {
            SignSwipeTheme { com.signswipe.app.ui.scan.ScanScreen(com.signswipe.app.ui.scan.ScanUi.Failed, true, {}, {}, {}, {}, {}, {}, {}) { } }
        }
        compose.onNodeWithTag("kabi:confused").assertExists()
    }

    @Test fun `FR-196 status-bar notification icon is Kabi's white silhouette`() {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "app/src/main/res").exists() }
        assertTrue(!File(root, "app/src/main/res/drawable/ic_notification.xml").exists(), "old signboard vector still there")
        mapOf("mdpi" to 24, "hdpi" to 36, "xhdpi" to 48, "xxhdpi" to 72, "xxxhdpi" to 96).forEach { (d, px) ->
            val png = File(root, "app/src/main/res/drawable-$d/ic_notification.png").readBytes()
            // PNG IHDR: width at byte 16, height at 20; colour type 6 (RGBA) at 25 — white silhouette on alpha
            val w = java.nio.ByteBuffer.wrap(png, 16, 4).int
            val h = java.nio.ByteBuffer.wrap(png, 20, 4).int
            assertEquals(px to px, w to h, d)
            assertEquals(6, png[25].toInt(), d)
        }
    }

    @Test fun `FR-196 settings About opens with Kabi and the full name`() {
        val t = TestContainer()
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container, com.signswipe.app.ui.navigation.LocalToast provides com.signswipe.app.ui.components.ToastState()) {
                SignSwipeTheme { com.signswipe.app.ui.settings.SettingsRoute(com.signswipe.app.ui.settings.SettingsNav({}, {}, {}, {})) }
            }
        }
        compose.waitUntil(3_000) { compose.onAllNodes(androidx.compose.ui.test.hasTestTag("settings:kabi")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("settings:kabi").assertExists()
        compose.onNodeWithTag("kabi:default", useUnmergedTree = true).assertExists()
    }

    @Test fun `FR-196 credits name Kabi and the old app name is gone from photo credits`() {
        val t = TestContainer()
        compose.setContent { CompositionLocalProvider(LocalAppContainer provides t.container) { SignSwipeTheme { com.signswipe.app.ui.help.CreditsScreen(t.container.content.signs().take(2), t.voices) {} } } }
        compose.onNodeWithTag("credits:list").performScrollToNode(androidx.compose.ui.test.hasTestTag("credits:kabi"))
        compose.onNodeWithTag("kabi:happy", useUnmergedTree = true).assertExists()
        val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "content/signs.json").exists() }
        val signs = File(root, "content/signs.json").readText()
        assertTrue("Sign Swipe" !in signs) // v1.14.1: no pasted panels are left, so no "added by" credits either
    }
}
