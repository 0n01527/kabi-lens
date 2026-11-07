package com.signswipe.app.ui.scan

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.testing.TestContainer
import com.signswipe.app.ui.navigation.AppRoot
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.theme.Palette
import com.signswipe.app.ui.theme.SignSwipeTheme
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.domain.scan.ScanOutcome
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ScanTest {
    @get:Rule val compose = createComposeRule()
    private val t = TestContainer()
    private val signs = t.container.content.signs()
    private fun id(hangul: String) = signs.first { it.hangul == hangul }.id
    private val photo: Bitmap = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)

    @Test fun `FR-140 every bundled sign, read on its own, finds itself first`() {
        val wrong = signs.filter { s -> t.container.matchScan(listOf(s.hangul)).matches.firstOrNull()?.sign?.id != s.id }.map { it.hangul }
        assertEquals(emptyList(), wrong)
    }

    @Test fun `FR-140 street-photo text finds the sign inside it`() {
        fun top(vararg lines: String) = t.container.matchScan(lines.toList()).matches.first().sign.hangul
        assertEquals("막국수", top("가리산막국수", "추어탕"))
        assertEquals("출구", top("3번 출구", "Exit 3"))
        assertEquals("약국", top("온누리", "약국"))
        assertEquals("편의점", top("CU", "편의점"))
        assertEquals("동문시장", top("제주동문시장"))
        assertEquals("칼국수집", top("할매 손칼국수"))
    }

    @Test fun `FR-141 view model reads a photo and finds the sign, a failure can be retried`() = runTest {
        val vm = ScanViewModel(t.textReader, t.container.matchScan, { null })
        t.ocrLines = listOf("GS25", "편의점")
        vm.read(photo, 90)
        val done = assertIs<ScanUi.Done>(vm.state.first { it is ScanUi.Done })
        assertEquals(id("편의점"), done.outcome.matches.first().sign.id)
        vm.again()
        assertEquals(ScanUi.Aiming, vm.state.value)
        t.ocrFails = true
        vm.read(photo, 0)
        assertEquals(ScanUi.Failed, vm.state.first { it != ScanUi.Reading && it != ScanUi.Aiming })
    }

    // ---- v1.17 FR-204: many signs on one photo ----
    private val arcade = listOf(
        com.signswipe.core.domain.scan.OcrLine("온누리약국", com.signswipe.core.domain.scan.Area(0.05f, 0.40f, 0.35f, 0.50f)),
        com.signswipe.core.domain.scan.OcrLine("GS25 편의점", com.signswipe.core.domain.scan.Area(0.60f, 0.40f, 0.95f, 0.50f)),
    )

    @Test fun `FR-204 the aiming frame reads the sign inside it and the photo keeps numbered signs`() = runTest {
        val vm = ScanViewModel(t.textReader, t.container.matchScan, { null })
        t.ocrBoxes = arcade
        vm.read(photo, 0, frame = com.signswipe.core.domain.scan.Area(0.55f, 0.3f, 1f, 0.6f))
        val done = assertIs<ScanUi.Done>(vm.state.first { it is ScanUi.Done })
        assertTrue(done.outcome.framed)
        assertEquals(listOf(id("편의점")), done.outcome.found.map { it.sign.id })
        assertEquals(2, done.outcome.spots.size)
        assertTrue(done.photo != null, "the photo stays in memory for the numbered boxes")
        vm.selectSpot(1)
        val one = assertIs<ScanUi.Done>(vm.state.value)
        assertEquals(1, one.outcome.spot)
        assertEquals(listOf(id("약국")), one.outcome.found.map { it.sign.id })
    }

    @Test fun `FR-204 asking AI about one numbered sign sends only that part of the photo`() = runTest {
        val sent = mutableListOf<Bitmap>()
        val vm = ScanViewModel(t.textReader, t.container.matchScan, { null }, t.container.explainWithAi, t.container.aiStatus, { com.signswipe.core.domain.model.Lang.EN }, { b -> sent += b; byteArrayOf(9) })
        t.aiKeys.key = "k".repeat(30)
        t.ocrBoxes = listOf(
            com.signswipe.core.domain.scan.OcrLine("왕만두", com.signswipe.core.domain.scan.Area(0.05f, 0.40f, 0.35f, 0.50f)),
            com.signswipe.core.domain.scan.OcrLine("행복분식", com.signswipe.core.domain.scan.Area(0.60f, 0.40f, 0.95f, 0.50f)),
        )
        val big = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
        vm.read(big, 0)
        vm.state.first { it is ScanUi.Done }
        vm.selectSpot(2)
        vm.ai.first { it is AiUi.Ready }
        vm.askAi()
        vm.ai.first { it is AiUi.Answered }
        val crop = sent.single()
        assertTrue(crop.width < 120 && crop.height < 80, "only the sign's part: ${crop.width}x${crop.height}")
    }

    @Test fun `FR-204 numbered boxes on the photo pick a sign`() {
        var picked: Int? = null
        val out = t.container.matchScan.withBoxes(arcade, null)
        show(ScanUi.Done(out, Bitmap.createBitmap(30, 40, Bitmap.Config.ARGB_8888)), onSpot = { picked = it })
        compose.onNodeWithText("Signs in this photo").performScrollTo().assertExists()
        compose.onNodeWithContentDescription("Sign 2: GS25 편의점").performClick()
        assertEquals(2, picked)
    }

    private fun show(state: ScanUi, allowed: Boolean = true, onOpen: (SignId) -> Unit = {}, onSay: (String) -> Unit = {}, onAllow: () -> Unit = {}, onSpot: (Int) -> Unit = {}) =
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container) {
                SignSwipeTheme {
                    ScanScreen(state, allowed, {}, {}, {}, onAllow, {}, onOpen, onSay, onSpot = onSpot) { m -> Box(m.background(Palette.ink)) }
                }
            }
        }

    @Test fun `FR-141 a found sign opens its detail`() {
        var opened: SignId? = null
        show(ScanUi.Done(t.container.matchScan(listOf("온누리 약국"))), onOpen = { opened = it })
        compose.onNodeWithText("This sign is in Kabi Lens").assertExists()
        compose.onNodeWithTag("scan:lines").assertExists()
        compose.onNodeWithTag("scan:match:${id("약국").value}").performClick()
        assertEquals(id("약국"), opened)
    }

    @Test fun `FR-142 an unknown sign is broken into syllables and can be heard`() {
        var said: String? = null
        show(ScanUi.Done(t.container.matchScan(listOf("하늘 라면"))), onSay = { said = it })
        compose.onNodeWithTag("scan:syllables").assertExists()
        compose.onNodeWithTag("syl:늘").performClick()
        compose.onNodeWithTag("jamo").assertExists()
        compose.onNodeWithTag("scan:listen").performClick()
        assertEquals("하늘라면", said)
    }

    @Test fun `FR-142 no Korean text gives tips to retake`() {
        show(ScanUi.Done(ScanOutcome(listOf("SALE"), emptyList())))
        compose.onNodeWithTag("scan:message").assertExists()
        compose.onNodeWithTag("scan:again").assertExists()
    }

    @Test fun `FR-143 without camera permission the gallery still works and the shutter is off`() {
        var asked = false
        show(ScanUi.Aiming, allowed = false, onAllow = { asked = true })
        compose.onNodeWithTag("scan:noPermission").assertExists()
        compose.onNodeWithTag("scan:shutter").assertIsNotEnabled()
        compose.onNodeWithTag("scan:gallery").assertExists()
        compose.onNodeWithText("Allow camera").performClick()
        assertTrue(asked)
    }

    @Test fun `reading shows a progress overlay over the camera and the privacy note`() {
        show(ScanUi.Reading)
        compose.onNodeWithTag("scan:reading").assertExists()
        compose.onNodeWithTag("scan:frame").assertExists()
        compose.onNodeWithText("Photos are read on your phone and never saved.\nNothing is sent unless you tap Ask AI.").assertExists() // v1.11 FR-193: line break after "saved."
    }

    @Test fun `FR-140 home camera button opens the scan screen and back returns home`() {
        compose.setContent { AppRoot(t.container) }
        compose.waitUntil(5_000) { compose.onAllNodes(androidx.compose.ui.test.hasTestTag("screen:home")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("home:scan").performClick()
        compose.onNodeWithTag("screen:scan").assertExists()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithTag("screen:home").assertExists()
    }

    // ---- v1.10 FR-180~182: Ask AI ----

    private fun scanVm() = ScanViewModel(t.textReader, t.container.matchScan, { null }, t.container.explainWithAi, t.container.aiStatus, { com.signswipe.core.domain.model.Lang.EN }, { byteArrayOf(9) })

    @Test fun `FR-180 AI is offered only when nothing matched, and a matched sign never costs a request`() = runTest {
        t.aiKeys.key = "test-key-0123456789abcdefghij"
        val vm = scanVm()
        t.ocrLines = listOf("GS25", "편의점")
        vm.read(photo, 0)
        vm.state.first { it is ScanUi.Done }
        assertEquals(AiUi.Hidden, vm.ai.value)
        vm.askAi()
        assertEquals(0, t.aiCalls)
        vm.again()
        t.ocrLines = listOf("하늘 라면")
        vm.read(photo, 0)
        val ready = assertIs<AiUi.Ready>(vm.ai.first { it is AiUi.Ready })
        assertEquals(5, ready.status.remaining)
    }

    @Test fun `FR-180 FR-181 asking reads the photo once and counts it, the same sign again is free`() = runTest {
        t.aiKeys.key = "test-key-0123456789abcdefghij"
        t.aiResult = com.signswipe.core.domain.scan.ExplainResult.Read(com.signswipe.core.domain.scan.AiReading("하늘라면", "haneul ramyeon", "Sky Ramen", "A ramen shop."))
        val vm = scanVm()
        t.ocrLines = listOf("하늘 라면")
        vm.read(photo, 0)
        vm.ai.first { it is AiUi.Ready }
        vm.askAi()
        val first = assertIs<com.signswipe.core.application.AiAnswer.Read>(assertIs<AiUi.Answered>(vm.ai.first { it is AiUi.Answered }).answer)
        assertEquals(4, first.remaining)
        vm.again()
        vm.read(photo, 0)
        vm.ai.first { it is AiUi.Ready }
        vm.askAi()
        val second = assertIs<com.signswipe.core.application.AiAnswer.Read>(assertIs<AiUi.Answered>(vm.ai.first { it is AiUi.Answered }).answer)
        assertTrue(second.cached)
        assertEquals(1, t.aiCalls)
    }

    private fun showAi(ai: AiUi, onAsk: () -> Unit = {}) = compose.setContent {
        CompositionLocalProvider(LocalAppContainer provides t.container) {
            SignSwipeTheme {
                ScanScreen(ScanUi.Done(t.container.matchScan(listOf("하늘 라면"))), true, {}, {}, {}, {}, {}, {}, {}, ai, onAsk) { m -> Box(m.background(Palette.ink)) }
            }
        }
    }

    @Test fun `FR-181 the button shows today's count and what is sent`() {
        var asked = false
        showAi(AiUi.Ready(com.signswipe.core.application.AiStatus(hasKey = true, remaining = 3))) { asked = true }
        compose.onNodeWithText("Sends this one photo to Google Gemini to read it. Nothing is saved.").assertExists()
        compose.onNodeWithText("Ask AI · 3 left today").performScrollTo().performClick() // v1.13: Kabi sits above it
        assertTrue(asked)
    }

    @Test fun `FR-182 without a key or at the limit there is no button`() {
        showAi(AiUi.Ready(com.signswipe.core.application.AiStatus(hasKey = false, remaining = 5)))
        compose.onNodeWithTag("ai:noKey").assertExists()
        compose.onNodeWithTag("ai:ask").assertDoesNotExist()
    }

    @Test fun `FR-181 limit reached explains when it resets`() {
        showAi(AiUi.Ready(com.signswipe.core.application.AiStatus(hasKey = true, remaining = 0)))
        compose.onNodeWithTag("ai:limit").assertExists()
        compose.onNodeWithTag("ai:ask").assertDoesNotExist()
    }

    @Test fun `FR-180 the AI reading shows Hangul, meaning and a listen button`() {
        showAi(AiUi.Answered(com.signswipe.core.application.AiAnswer.Read(com.signswipe.core.domain.scan.AiReading("하늘라면", "haneul ramyeon", "Sky Ramen", "A ramen shop."), 4, false)))
        compose.onNodeWithTag("ai:reading").assertExists()
        compose.onNodeWithText("Sky Ramen").assertExists()
        compose.onNodeWithText("4 of 5 left today").assertExists()
        compose.onNodeWithTag("ai:listen").assertExists()
    }

    @Test fun `FR-202 a close guess is asked, not told, and the AI check is offered`() = runTest {
        var opened: SignId? = null
        val guess = t.container.matchScan(listOf("약곡")) // one jamo off 약국
        assertEquals(emptyList(), guess.found)
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container) {
                SignSwipeTheme {
                    ScanScreen(ScanUi.Done(guess), true, {}, {}, {}, {}, {}, { opened = it }, {}, AiUi.Ready(com.signswipe.core.application.AiStatus(true, 5))) { m -> Box(m.background(Palette.ink)) }
                }
            }
        }
        compose.onNodeWithText("Not sure. Is it one of these?").assertExists()
        compose.onNodeWithText("This sign is in Kabi Lens").assertDoesNotExist()
        compose.onNodeWithText("약국?").assertExists()
        compose.onNodeWithTag("ai:ask").performScrollTo().assertExists()
        compose.onNodeWithTag("scan:maybe:${id("약국").value}").performClick()
        assertEquals(id("약국"), opened)
        // the view model offers the AI for a guess too
        t.aiKeys.key = "test-key-0123456789abcdefghij"
        val vm = scanVm()
        t.ocrLines = listOf("약곡")
        vm.read(photo, 0)
        assertIs<AiUi.Ready>(vm.ai.first { it is AiUi.Ready })
    }

    @Test fun `FR-203 when the AI reads a bundled sign, its card opens from the answer`() {
        var opened: SignId? = null
        val sign = signs.first { it.hangul == "약국" }
        val answer = com.signswipe.core.application.AiAnswer.Read(
            com.signswipe.core.domain.scan.AiReading("온누리약국", "onnuri yakguk", "Onnuri Pharmacy", "A pharmacy.", listOf("온누리약국")), 4, false,
            listOf(com.signswipe.core.domain.scan.ScanMatch(sign, 0.95, true)),
        )
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container) {
                SignSwipeTheme {
                    ScanScreen(ScanUi.Done(t.container.matchScan(listOf("온느리 약굴"))), true, {}, {}, {}, {}, {}, { opened = it }, {}, AiUi.Answered(answer)) { m -> Box(m.background(Palette.ink)) }
                }
            }
        }
        compose.onNodeWithTag("ai:matched").performScrollTo().assertExists()
        compose.onNodeWithTag("scan:match:${sign.id.value}").performScrollTo().performClick()
        assertEquals(sign.id, opened)
    }

    @Test fun `FR-203 the app wires the AI answer to the bundled signs`() = runTest {
        t.aiKeys.key = "test-key-0123456789abcdefghij"
        t.aiResult = com.signswipe.core.domain.scan.ExplainResult.Read(com.signswipe.core.domain.scan.AiReading("김밥천국", "gimbap cheonguk", "Kimbap Heaven", "A snack bar.", listOf("김밥천국", "분식")))
        val vm = scanVm()
        t.ocrLines = listOf("지상가치", "326-1286") // what the phone made of a blurry 김밥천국 photo
        vm.read(photo, 0)
        vm.ai.first { it is AiUi.Ready }
        vm.askAi()
        val read = assertIs<com.signswipe.core.application.AiAnswer.Read>(assertIs<AiUi.Answered>(vm.ai.first { it is AiUi.Answered }).answer)
        assertEquals(listOf("김밥천국"), read.matches.map { it.sign.hangul })
    }
}
