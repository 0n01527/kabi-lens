package com.signswipe.core.domain.scan

import com.signswipe.core.fakes.TestSigns
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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
        TestSigns.sign("toilet", hangul = "화장실"),
        TestSigns.sign("cosm", hangul = "화장품"),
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
        // v1.16 FR-202: the food word alone is only a guess for the shop sign (돼지국밥 is not 국밥집)
        assertFalse(SignMatcher.match(listOf("할매 손칼국수"), signs).first().exact)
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

    @Test fun `FR-202 only verbatim hits are found, a close guess is only a maybe`() {
        val guess = ScanOutcome(listOf("약곡"), SignMatcher.match(listOf("약곡"), signs))
        assertEquals(emptyList(), guess.found)
        assertEquals(listOf("pharm"), ids(guess.maybe))
        val sure = ScanOutcome(listOf("온누리약국", "3번 춘구"), SignMatcher.match(listOf("온누리약국", "3번 춘구"), signs))
        assertEquals(listOf("pharm"), ids(sure.found))
        assertEquals(emptyList(), sure.maybe) // a found sign hides the guesses
    }

    @Test fun `FR-202 a two-syllable sign is guessed only from two-syllable windows, and never told`() {
        val s = listOf(TestSigns.sign("dent", hangul = "치과"))
        // real OCR noise from a blurry 김밥천국 photo: 가치 / 치인 are not 치과
        assertEquals(emptyList(), SignMatcher.match(listOf("지상가치"), s)) // 상가 / 가치 / 지상 are not 치과
        val noisy = listOf("지상가치", "가치인", "326-1286")
        assertEquals(emptyList(), ScanOutcome(noisy, SignMatcher.match(noisy, s)).found) // lines joined can still look close: a guess at most
        assertEquals(listOf("dent"), ids(SignMatcher.match(listOf("치가"), s))) // one misread jamo in the same two syllables is still a guess
    }

    @Test fun `FR-202 a sign must stand as a word, not be stitched from neighbours or hidden in another word`() {
        val s = listOf(
            TestSigns.sign("clinic", hangul = "의원"), TestSigns.sign("books", hangul = "서점"), TestSigns.sign("mart", hangul = "마트"),
            TestSigns.sign("care", hangul = "주의"), TestSigns.sign("exit", hangul = "출구"), TestSigns.sign("market", hangul = "남대문시장"),
            TestSigns.sign("transfer", hangul = "갈아타는 곳"), TestSigns.sign("stairs", hangul = "계단"),
        )
        fun found(vararg lines: String) = ScanOutcome(lines.toList(), SignMatcher.match(lines.toList(), s)).found.map { it.sign.id.value }
        // real OCR lines from street photos that used to give wrong answers
        assertEquals(emptyList(), found("사도세자의 원침"))          // 의 + 원 across two words
        assertEquals(emptyList(), found("소개서면서 점점"))          // 서 + 점 across two words
        assertEquals(emptyList(), found("대한민국 대표 스마트폰"))     // 마트 inside 스마트폰
        assertEquals(emptyList(), found("조선민주주의"), "주의 at the end of a long word")
        assertEquals(emptyList(), found("병공 직원 주주의"))
        assertEquals(emptyList(), found("내부는 전두에 편리한 구조를 갖추었으며 계단을 통해 오르내렸다")) // prose on an information board
        // and the right ones still are
        assertEquals(listOf("exit"), found("East Exit 동쪽출구"))
        assertEquals(listOf("mart"), found("이마트"))
        assertEquals(listOf("care"), found("미끄럼 주의"))
        assertEquals(listOf("market"), found("남대문 시장"))
        assertEquals(listOf("transfer"), found("2호선 갈아타는 곳"))
        assertEquals(listOf("clinic"), found("연세의원"))
        assertEquals(listOf("stairs"), found("돌계단"))
    }

    @Test fun `hangul text helper keeps only syllables`() {
        assertEquals("편의점", SignMatcher.hangul("CU 편의점 24h!"))
    }
    /**
     * v1.17.3 (real phone, S25 Ultra): the phone's OCR read the restroom sign "전통 화장실" as "전통 화장" — the last
     * syllable was cut off at the edge of its box. A word that is the start of a longer sign (2 of 3 syllables or more)
     * is now a guess, never an answer: "화장실? 화장품?" — 화장 alone never reads as a confident 화장실.
     */
    @Test fun `v1_17_3 a sign cut off at the end is a guess, not an answer`() {
        val r = SignMatcher.match(listOf("전통 화장", "Tradition Toilet"), signs)
        assertTrue(r.isNotEmpty() && r.none { it.exact }, "a guess, not an answer: $r")
        assertTrue("toilet" in ids(r))
        assertTrue("conv" in ids(SignMatcher.match(listOf("편의"), signs)), "편의 → 편의점?")
        assertTrue(SignMatcher.match(listOf("화"), signs).isEmpty(), "one syllable is too little")
        assertTrue(SignMatcher.match(listOf("화장 실습실"), signs).none { it.exact && it.sign.id.value == "toilet" })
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

    /** v1.17 FR-204: with positions, the frame decides what is read; the whole photo still lists every sign. */
    @Test fun `FR-204 the aiming frame picks the sign inside it, spots keep the rest`() {
        val lines = listOf(
            OcrLine("행복약국", Area(0.05f, 0.4f, 0.35f, 0.5f)),
            OcrLine("출구", Area(0.6f, 0.4f, 0.9f, 0.5f)),
        )
        val framed = match.withBoxes(lines, frame = Area(0.55f, 0.3f, 0.95f, 0.6f))
        assertTrue(framed.framed)
        assertEquals(listOf("출구"), framed.lines)
        assertEquals(listOf("exit"), framed.found.map { it.sign.id.value })
        assertEquals(listOf("pharm", "exit"), framed.spots.mapNotNull { it.match?.sign?.id?.value })
    }

    @Test fun `FR-204 a frame that missed reads the nearest sign, a gallery photo reads the whole photo`() {
        val lines = listOf(OcrLine("행복약국", Area(0.05f, 0.4f, 0.35f, 0.5f)), OcrLine("출구", Area(0.6f, 0.4f, 0.9f, 0.5f)))
        val missed = match.withBoxes(lines, frame = Area(0.5f, 0.8f, 0.7f, 0.95f))
        assertFalse(missed.framed)
        assertEquals(listOf("exit"), missed.found.map { it.sign.id.value }, "not every board on the photo")
        assertEquals(2, missed.spot)
        val gallery = match.withBoxes(lines, frame = null)
        assertFalse(gallery.framed)
        assertEquals(2, gallery.spots.size)
    }

    @Test fun `FR-204 choosing a spot reads only that sign`() {
        val lines = listOf(OcrLine("행복약국", Area(0.05f, 0.4f, 0.35f, 0.5f)), OcrLine("출구", Area(0.6f, 0.4f, 0.9f, 0.5f)))
        val all = match.withBoxes(lines, frame = null)
        val one = match.forSpot(all, all.spots.first { it.match?.sign?.id?.value == "pharm" })
        assertEquals(listOf("행복약국"), one.lines)
        assertEquals(listOf("pharm"), one.found.map { it.sign.id.value })
        assertEquals(all.spots, one.spots, "the numbers stay on the photo")
        assertEquals(1, one.spot)
    }

    /**
     * v1.17.3 (real phone): "We read" under a photo with numbered signs showed the board noise too
     * ("708-1s0E이 주가니다 갈아타는 곳 Transfer 과건가D ..."). It now shows the signs on the photo, in number order;
     * the noise is still not thrown away for matching.
     */
    @Test fun `v1_17_3 We read lists the signs on the photo, not the small print around them`() {
        val lines = listOf(
            OcrLine("행복약국", Area(0.05f, 0.40f, 0.35f, 0.50f)),
            OcrLine("과건가D", Area(0.40f, 0.70f, 0.46f, 0.72f)),
            OcrLine("출구", Area(0.60f, 0.40f, 0.90f, 0.50f)),
        )
        val gallery = match.withBoxes(lines, frame = null)
        assertEquals(listOf("행복약국", "출구"), gallery.lines)
        assertEquals(setOf("pharm", "exit"), gallery.found.map { it.sign.id.value }.toSet())
    }
}
