package com.signswipe.core.domain

import com.signswipe.core.domain.model.Category
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.SignText
import com.signswipe.core.fakes.TestSigns
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SignTest {
    @Test fun `LR-04 text uses the requested language`() {
        val s = TestSigns.sign("s01", ja = SignText("ヤックク", "薬局", "d", "t"))
        assertEquals("薬局", s.text(Lang.JA).meaning)
        assertEquals("ヤックク", s.text(Lang.JA).reading)
    }

    @Test fun `TC-I08 missing language falls back to English`() {
        val s = TestSigns.sign("s01")
        assertEquals(s.text(Lang.EN), s.text(Lang("xx")))
    }

    @Test fun `missing English yields empty text instead of crashing`() {
        val s = TestSigns.sign("s01").copy(l10n = emptyMap())
        assertEquals(SignText.EMPTY, s.text(Lang.JA))
    }

    @Test fun `categories parse from content keys in either case`() {
        assertEquals(Category.SIGHTS, Category.fromKey("sights"))
        assertEquals(Category.FOOD, Category.fromKey("FOOD"))
        assertFailsWith<IllegalArgumentException> { Category.fromKey("warning") }
    }

    @Test fun `category order matches the prototype (topic tiles)`() {
        assertEquals(listOf("food", "transport", "shopping", "health", "service", "public", "sights", "brands", "local"), Category.entries.map { it.key })
    }

    @Test fun `target box must be inside the photo`() {
        assertFailsWith<IllegalArgumentException> { com.signswipe.core.domain.model.Box(0.5f, 0.5f, 0.6f, 0.1f) }
        assertFailsWith<IllegalArgumentException> { com.signswipe.core.domain.model.Box(-0.1f, 0f, 0.1f, 0.1f) }
    }

    /** v1.17 (user feedback): read the whole sign — 화일약국 = 화일 (the shop's name) + 약국 — while the card still teaches 약국. */
    @Test fun `the whole sign text must contain the word the card teaches`() {
        val s = TestSigns.sign("s01", hangul = "약국").copy(fullSign = "화일약국")
        assertEquals("화일약국", s.fullSign)
        assertFailsWith<IllegalArgumentException> { TestSigns.sign("s02", hangul = "약국").copy(fullSign = "편의점") }
        assertEquals(null, TestSigns.sign("s03").fullSign)
    }

    @Test fun `difficulty is 1 to 3`() {
        assertFailsWith<IllegalArgumentException> { TestSigns.sign("s99").copy(difficulty = 4) }
    }

    @Test fun `lang codes are normalised`() {
        assertEquals(Lang.JA, Lang.of("JA"))
        assertEquals(Lang.EN, Lang.of("en-US"))
    }
}
