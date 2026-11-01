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

    @Test fun `LR-13 Taiwanese and Hong Kong devices get Traditional Chinese`() {
        // review fix: the UI language used to be read from Locale.language only, so a zh-TW phone got Simplified content
        assertEquals(Lang.ZH_TW, com.signswipe.app.ui.common.langOf(Locale.forLanguageTag("zh-TW")))
        assertEquals(Lang.ZH_TW, com.signswipe.app.ui.common.langOf(Locale.forLanguageTag("zh-Hant-HK")))
        assertEquals(Lang.ZH, com.signswipe.app.ui.common.langOf(Locale.SIMPLIFIED_CHINESE))
        assertEquals(Lang.JA, com.signswipe.app.ui.common.langOf(Locale.JAPAN))
        assertEquals(Lang.ZH_TW, Lang.of("zh-Hant-TW"))
        assertEquals(Lang.ZH_TW, Lang.of("zh_HK"))
        assertEquals(Lang.ZH, Lang.of("zh-Hans-CN"))
    }

    /** Characters that only exist in Simplified Chinese — none may appear in the Traditional texts. */
    private val simplifiedOnly = Regex("[简显罗张还语这说门车钱读认识让东时会对们来个国学书买卖见长马鱼鸟应开关发听进边过热电视话该样实点无为与业丽从仅优传体儿关养内务动区单卫厅压厂历县参双变号吗员团图场块坏声处备复头夺奖妈实宝宁层岁师币带帮广库应废开张弯归录总战户扑执扩扫扬护报担拥择择换据产挤热]")

    @Test fun `LR-13 Traditional Chinese UI, signs, courses and chart, with Taiwan words`() {
        val tw = res("zh-TW")
        assertEquals("繁體中文", tw.getString(R.string.lang_zhTW))
        assertEquals("顯示羅馬拼音", tw.getString(R.string.settings_reading))
        assertEquals("還剩 1 張", tw.getQuantityString(R.plurals.home_hero_cardsLeft, 1, 1))
        assertEquals(tw.getString(R.string.settings_reading), res("zh-HK").getString(R.string.settings_reading)) // Hong Kong uses it too
        val repo = AssetContentRepository(ctx.assets)
        val signs = repo.signs()
        val bad = signs.filter { s -> val t = s.text(Lang.ZH_TW); t.meaning.isBlank() || simplifiedOnly.containsMatchIn(t.meaning + t.description + t.tip) }.map { it.hangul }
        assertEquals(emptyList(), bad)
        assertTrue(signs.all { it.text(Lang.ZH_TW).reading == it.text(Lang.EN).reading }) // romanization, like Simplified
        // 「」『』 replace quotation marks only — an apostrophe in a Latin name (Paik’s) stays
        assertTrue(signs.none { Regex("[A-Za-z]』[A-Za-z]").containsMatchIn(it.text(Lang.ZH_TW).meaning + it.text(Lang.ZH_TW).description) })
        val byText = signs.associateBy { it.hangul }
        assertEquals("便利商店", byText.getValue("편의점").text(Lang.ZH_TW).meaning)
        assertEquals("機場巴士", byText.getValue("공항버스").text(Lang.ZH_TW).meaning)
        assertEquals("計程車", byText.getValue("택시").text(Lang.ZH_TW).meaning)
        assertTrue(repo.courses().all { c -> c.l10n.containsKey(Lang.ZH_TW) && !simplifiedOnly.containsMatchIn(c.text(Lang.ZH_TW).title + c.text(Lang.ZH_TW).place) })
        assertTrue(repo.chart().consonants.all { it.reading[Lang.ZH_TW] != null })
        assertTrue(Lang.ZH_TW in repo.languages())
    }

    @Test fun `v1_14_1 developer Korean - UI in Korean, labelled as the developer version, signs fall back to English`() {
        val ko = res("ko")
        assertEquals("한국어 (개발자 버전)", ko.getString(R.string.lang_ko))
        assertEquals("한국어 (개발자 버전)", res("en").getString(R.string.lang_ko))
        assertEquals("주제별 학습", ko.getString(R.string.home_byTopic))
        val s = AssetContentRepository(ctx.assets).signs().first { it.hangul == "약국" }
        assertEquals(s.text(Lang.EN).meaning, s.text(Lang.KO).meaning)
    }
}
