package com.signswipe.core.domain.l10n

import com.signswipe.core.domain.model.Lang
import kotlin.test.Test
import kotlin.test.assertEquals

/** v1.12 LR-13: Traditional Chinese (Taiwan) is its own language; Hong Kong and Macau devices get it too. */
class TraditionalChineseTest {
    private val all = listOf(Lang.EN, Lang.JA, Lang.ZH, Lang.ZH_TW)

    @Test fun `LR-13 Traditional tags map to zh-TW, Simplified ones to zh`() {
        listOf("zh-TW", "zh_TW", "zh-Hant", "zh-Hant-TW", "zh-HK", "zh_HK", "zh-Hant-HK", "zh-MO", "ZH-tw").forEach {
            assertEquals(Lang.ZH_TW, Lang.of(it), it)
        }
        listOf("zh", "zh-CN", "zh-Hans", "zh-Hans-CN", "zh-SG", "zh_CN").forEach { assertEquals(Lang.ZH, Lang.of(it), it) }
        assertEquals(Lang.JA, Lang.of("ja-JP"))
        assertEquals("zh-TW", Lang.ZH_TW.code)
    }

    @Test fun `LR-13 a Taiwanese or Hong Kong phone starts in Traditional, a mainland one in Simplified`() {
        assertEquals(Lang.ZH_TW, LocaleResolver.resolve(null, listOf("zh-Hant-TW"), all))
        assertEquals(Lang.ZH_TW, LocaleResolver.resolve(null, listOf("zh-HK", "en-US"), all))
        assertEquals(Lang.ZH, LocaleResolver.resolve(null, listOf("zh-Hans-CN"), all))
        // without Traditional content the app falls back to Simplified rather than English
        assertEquals(Lang.ZH, LocaleResolver.resolve(null, listOf("zh-TW"), listOf(Lang.EN, Lang.JA, Lang.ZH)))
        assertEquals(Lang.ZH, LocaleResolver.resolve(Lang.ZH, listOf("zh-TW"), all)) // the user's choice wins
    }
}
