package com.signswipe.app.l10n

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.R
import com.signswipe.app.adapter.content.AssetContentRepository
import com.signswipe.core.domain.model.Lang
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class L10nTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private fun res(tag: String) = ctx.createConfigurationContext(Configuration(ctx.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }).resources

    @Test fun `TC-I10 Japanese settings label and katakana readings`() {
        assertEquals("読みがな(カタカナ)を表示", res("ja").getString(R.string.settings_reading))
        val katakana = Regex("^[\\u30A0-\\u30FF・ー\\s]+$")
        val signs = AssetContentRepository(ctx.assets).signs()
        val bad = signs.filterNot { katakana.matches(it.text(Lang.JA).reading) }.map { "${it.hangul}=${it.text(Lang.JA).reading}" }
        assertEquals(emptyList(), bad)
    }

    @Test fun `TC-I11 English plurals, Japanese single form`() {
        val en = res("en")
        assertEquals("1 card left", en.getQuantityString(R.plurals.home_hero_cardsLeft, 1, 1))
        assertEquals("2 cards left", en.getQuantityString(R.plurals.home_hero_cardsLeft, 2, 2))
        val ja = res("ja")
        assertEquals(ja.getQuantityString(R.plurals.progress_cards, 1, 1).replace("1", "n"), ja.getQuantityString(R.plurals.progress_cards, 5, 5).replace("5", "n"))
    }

    @Test fun `LR-11 notification texts are translated`() {
        val ja = res("ja")
        assertTrue(ja.getString(R.string.notif_body).isNotBlank())
        assertTrue(ja.getString(R.string.notif_body) != res("en").getString(R.string.notif_body))
    }

    @Test fun `LR-12 Simplified Chinese UI, romanization reading aid and Chinese explanations`() {
        val zh = res("zh-CN")
        assertEquals("显示罗马音", zh.getString(R.string.settings_reading))
        assertEquals("简体中文", zh.getString(R.string.lang_zh))
        // Chinese has one plural form; the count is just a number
        assertEquals("还剩 1 张", zh.getQuantityString(R.plurals.home_hero_cardsLeft, 1, 1))
        assertTrue(zh.getString(R.string.notif_body) != res("en").getString(R.string.notif_body))
        val hanzi = Regex("[\\u4E00-\\u9FFF]")
        val signs = AssetContentRepository(ctx.assets).signs()
        val bad = signs.filter { s ->
            val t = s.text(Lang.ZH)
            t.reading != s.text(Lang.EN).reading || !hanzi.containsMatchIn(t.meaning) || !hanzi.containsMatchIn(t.description)
        }.map { it.hangul }
        assertEquals(emptyList(), bad)
        // no Japanese kana slipped into the Chinese text
        val kana = Regex("[\\u3040-\\u30FF]")
        assertEquals(emptyList(), signs.filter { s -> s.text(Lang.ZH).let { kana.containsMatchIn(it.meaning + it.description + it.tip) } }.map { it.hangul })
    }

    @Test fun `LR-12 Taiwanese and Hong Kong devices also resolve to Chinese`() {
        assertEquals(Lang.ZH, Lang.of("zh-Hant-TW"))
        assertEquals(Lang.ZH, Lang.of("zh_HK"))
    }
}
