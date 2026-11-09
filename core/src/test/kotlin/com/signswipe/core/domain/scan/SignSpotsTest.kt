package com.signswipe.core.domain.scan

import com.signswipe.core.fakes.TestSigns
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.17 FR-204 (multi-sign photos, e.g. a shopping arcade): the OCR lines keep where they were in the photo,
 * so each sign becomes one numbered spot the learner can tap, and the aiming frame picks the one sign inside it.
 */
class SignSpotsTest {
    private val signs = listOf(
        TestSigns.sign("pharm", hangul = "약국"),
        TestSigns.sign("conv", hangul = "편의점"),
        TestSigns.sign("bank", hangul = "은행"),
        TestSigns.sign("exit", hangul = "출구"),
    )

    private fun line(text: String, l: Float, t: Float, r: Float, b: Float) = OcrLine(text, Area(l, t, r, b))

    // An arcade facade: three shop signs in a row on top, a vertical sign on the right, small print below.
    private val arcade = listOf(
        line("행복약국", 0.05f, 0.10f, 0.30f, 0.18f),
        line("GS25 편의점", 0.38f, 0.10f, 0.62f, 0.18f),
        line("신한은행", 0.70f, 0.10f, 0.95f, 0.18f),
        line("출", 0.88f, 0.30f, 0.94f, 0.36f),
        line("구", 0.88f, 0.37f, 0.94f, 0.43f),
        line("영업시간 09:00", 0.05f, 0.19f, 0.25f, 0.22f),
        line("Open 24h", 0.40f, 0.19f, 0.55f, 0.22f),
    )

    @Test fun `each sign becomes one spot with its own box, numbered in reading order`() {
        val spots = SignSpots.locate(arcade, signs)
        assertEquals(listOf("pharm", "conv", "bank", "exit"), spots.mapNotNull { it.match?.sign?.id?.value })
        assertEquals(listOf(1, 2, 3, 4), spots.map { it.number }.take(4))
        val exit = spots.first { it.match?.sign?.id?.value == "exit" }
        assertEquals("출구", SignMatcher.hangul(exit.lines.joinToString("")), "a vertical sign read one syllable per line is one spot")
        assertTrue(exit.box.top <= 0.30f && exit.box.bottom >= 0.43f)
    }

    @Test fun `opening hours under a shop name stay with that shop, a line without Hangul is no spot`() {
        val spots = SignSpots.locate(arcade, signs)
        val pharm = spots.first { it.match?.sign?.id?.value == "pharm" }
        assertTrue(pharm.lines.any { "영업시간" in it }, "small print just under the name belongs to the same sign")
        assertTrue(spots.none { it.lines == listOf("Open 24h") })
    }

    @Test fun `a sign that is not in the app is still a spot, with no match`() {
        val spots = SignSpots.locate(listOf(line("왕만두", 0.1f, 0.1f, 0.4f, 0.2f), line("약국", 0.6f, 0.1f, 0.8f, 0.2f)), signs)
        assertEquals(2, spots.size)
        assertNull(spots.first { "왕만두" in it.lines.joinToString() }.match)
    }

    @Test fun `at most ten spots, the biggest signs first`() {
        val many = (0 until 14).map { i -> line("가게$i", 0.01f + (i % 7) * 0.14f, 0.1f + (i / 7) * 0.4f, 0.01f + (i % 7) * 0.14f + (0.02f + i * 0.004f), 0.1f + (i / 7) * 0.4f + 0.05f) }
        val spots = SignSpots.locate(many, signs)
        assertEquals(SignSpots.MAX, spots.size)
        assertTrue(spots.none { "가게0" == it.lines.single() }, "the smallest name is left out")
    }

    @Test fun `lines without position (older OCR, tests) give no spots`() {
        assertTrue(SignSpots.locate(listOf(OcrLine("약국")), signs).isEmpty())
    }

    @Test fun `the frame keeps only lines mostly inside it`() {
        val frame = Area(0.35f, 0.05f, 0.65f, 0.25f)
        assertEquals(listOf("GS25 편의점", "Open 24h"), ScanFocus.inside(arcade, frame).map { it.text })
    }

    @Test fun `the guide frame on screen maps to the photo the camera took (fill-centre preview)`() {
        // a 300x400 view showing a 1440x1920 photo: same 3:4 shape, so the frame maps 1:1 in fractions
        val same = FrameMapper.toPhoto(300f, 400f, Area(24f, 115f, 276f, 285f), 1440, 1920)
        assertEquals(0.08f, same.left, 0.001f)
        assertEquals(0.2875f, same.top, 0.001f)
        // a 300x300 view of a 3:4 photo: the preview crops the top and bottom, so the frame covers less of the photo's height
        val cropped = FrameMapper.toPhoto(300f, 300f, Area(0f, 100f, 300f, 200f), 1500, 2000)
        assertEquals(0f, cropped.left, 0.001f)
        assertEquals(0.375f, cropped.top, 0.001f)
        assertEquals(0.625f, cropped.bottom, 0.001f)
    }

    /**
     * v1.17.3 (real phone): the phone's OCR also reads the small, blurred print around the signs — a departures board,
     * a reflection — as Hangul-looking noise ("과건가D", "708-1s0E이 주가니다"). Those became extra numbers on the photo
     * and pushed the real ones aside. A spot that matches no sign is kept only when it is a real sign: as big as the
     * signs around it (at least 40% of the tallest line) and mostly Hangul.
     */
    @Test fun `v1_17_3 small or garbled text that matches nothing is not a numbered spot`() {
        val photo = listOf(
            line("갈아타는 곳", 0.10f, 0.10f, 0.40f, 0.16f),          // a sign in the app
            line("왕만두", 0.55f, 0.60f, 0.85f, 0.67f),               // a big shop name not in the app: kept
            line("과건가D", 0.15f, 0.35f, 0.22f, 0.37f),              // small print on a departures board
            line("708-1s0E이 주가니다", 0.30f, 0.40f, 0.45f, 0.42f),   // small and garbled
            line("CU 24 OPEN 이", 0.55f, 0.20f, 0.90f, 0.27f),        // big but hardly Hangul
        )
        val spots = SignSpots.locate(photo, signs + TestSigns.sign("trans", hangul = "갈아타는 곳"))
        assertEquals(listOf("갈아타는 곳", "왕만두"), spots.map { it.lines.joinToString(" ") })
        assertEquals(listOf(1, 2), spots.map { it.number })
    }
}
