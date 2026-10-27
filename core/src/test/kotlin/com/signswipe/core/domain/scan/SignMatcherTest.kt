package com.signswipe.core.domain.scan

import com.signswipe.core.fakes.TestSigns
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SignMatcherTest {
    private val signs = listOf(
        TestSigns.sign("pharm", hangul = "약국"),
        TestSigns.sign("conv", hangul = "편의점"),
        TestSigns.sign("dak", hangul = "닭갈비"),
        TestSigns.sign("dakst", hangul = "닭갈비골목"),
        TestSigns.sign("exit", hangul = "출구"),
        TestSigns.sign("trans", hangul = "갈아타는 곳"),
        TestSigns.sign("mak", hangul = "막국수"),
        TestSigns.sign("kalshop", hangul = "칼국수집"),
    )
    private fun ids(r: List<ScanMatch>) = r.map { it.sign.id.value }

    @Test fun `FR-140 exact text wins, spaces and punctuation and latin are ignored`() {
        val r = SignMatcher.match(listOf("CU 편의점 24시", "GS25"), signs)
        assertEquals("conv", ids(r).first())
        assertTrue(r.first().exact)
        assertEquals("conv", ids(SignMatcher.match(listOf("편 의 점"), signs)).first())
        assertEquals("trans", ids(SignMatcher.match(listOf("갈아타는곳 Transfer"), signs)).first())
    }

    @Test fun `FR-140 a shop name around the sign word still finds it, longer specific signs first`() {
        assertEquals("mak", ids(SignMatcher.match(listOf("가리산막국수"), signs)).first())
        val r = SignMatcher.match(listOf("춘천 닭갈비골목"), signs)
        assertEquals(listOf("dakst", "dak"), ids(r).take(2))
    }

    @Test fun `FR-140 one misread letter (OCR noise) is forgiven, nonsense is not`() {
        // 약곡: ㄱ/ㅗ misread of 국
        assertEquals("pharm", ids(SignMatcher.match(listOf("약곡"), signs)).first())
        assertEquals("exit", ids(SignMatcher.match(listOf("3번 춘구"), signs)).first())
        assertEquals(emptyList(), SignMatcher.match(listOf("하늘바다"), signs))
        assertEquals(emptyList(), SignMatcher.match(listOf("", "   ", "OPEN"), signs))
    }

    @Test fun `FR-140 a look-alike food word is not mistaken, a shop sign is found by its food word`() {
        // 칼국수 differs from 막국수 by two jamo: not the same sign
        assertEquals(listOf("kalshop"), ids(SignMatcher.match(listOf("할매 손칼국수"), signs)))
        assertTrue(SignMatcher.match(listOf("할매 손칼국수"), signs).first().exact)
    }

    @Test fun `FR-140 lines read separately (vertical signs) are also tried joined`() {
        assertEquals("pharm", ids(SignMatcher.match(listOf("약", "국"), signs)).first())
    }

    @Test fun `results are capped and scores are between 0 and 1`() {
        val r = SignMatcher.match(listOf("닭갈비골목 막국수 약국 출구"), signs, limit = 3)
        assertEquals(3, r.size)
        assertTrue(r.all { it.score in 0.0..1.0 })
        assertEquals(r.sortedByDescending { it.score }, r)
    }

    @Test fun `hangul text helper keeps only syllables`() {
        assertEquals("편의점", SignMatcher.hangul("CU 편의점 24h!"))
    }
}

class MatchScannedTextTest {
    private val app = com.signswipe.core.fakes.TestApp(signs = listOf(TestSigns.sign("pharm", hangul = "약국"), TestSigns.sign("exit", hangul = "출구")))
    private val match = com.signswipe.core.application.MatchScannedText(app.content)

    @Test fun `FR-141 a known sign is found and blank lines are dropped`() {
        val r = match(listOf("  ", "온누리 약국 ", "OPEN"))
        assertEquals(listOf("온누리 약국", "OPEN"), r.lines)
        assertEquals("pharm", r.matches.first().sign.id.value)
        assertEquals("온누리약국", r.hangul)
    }

    @Test fun `FR-142 unknown Korean text is kept for the syllable breakdown, no Korean means nothing read`() {
        val r = match(listOf("한강 라면"))
        assertEquals(emptyList(), r.matches)
        assertEquals("한강라면", r.hangul)
        assertTrue(match(listOf("SALE 50%")).nothingRead)
    }
}
