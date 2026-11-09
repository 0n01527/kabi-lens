package com.signswipe.app.di

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.testing.TestContainer
import com.signswipe.core.domain.model.Lang
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * v1.17.1 (LR-02): the app is for visitors. On a Korean phone the first launch must be in English, even though the
 * bundled content lists Korean (the developer UI). A visitor's own phone language (ja, zh, zh-TW) is still used.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class FirstLaunchLanguageTest {
    /**
     * Returns the language the screens are drawn in: the per-app locale when the app set one, else the phone's own
     * first language when the app has strings for it (values-ko exists for the developer UI), else the default English.
     * v1.17.2: found on the real phone — 1.17.1 saved English but never set the app locale, so a Korean phone still
     * drew every screen from values-ko.
     */
    private fun firstLaunch(vararg device: String): Lang {
        val t = TestContainer(onboardingDone = false)
        t.locale.device = device.toList()
        return runBlocking {
            assertTrue(Lang.KO in t.container.content.languages(), "the Korean developer UI is bundled")
            val lang = t.container.syncLanguage()
            assertEquals(lang, t.settings.load()?.lang, "the first-launch language is saved")
            val shown = t.locale.current() ?: Lang.of(device.first()).takeIf { it in t.container.content.languages() } ?: Lang.EN
            assertEquals(lang, shown, "the screens are drawn in the saved language")
            lang
        }
    }

    @Test fun `a Korean phone opens in English`() = assertEquals(Lang.EN, firstLaunch("ko-KR"))

    @Test fun `a visitor's phone language is still used`() {
        assertEquals(Lang.JA, firstLaunch("ja-JP"))
        assertEquals(Lang.ZH_TW, firstLaunch("zh-TW"))
        assertEquals(Lang.EN, firstLaunch("fr-FR"))
    }
}
