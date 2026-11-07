package com.signswipe.app.shots

import android.graphics.Bitmap

import com.signswipe.app.ui.home.HomeScreen
import com.signswipe.app.ui.session.SessionCard
import com.signswipe.app.ui.session.SessionScreen
import com.signswipe.app.ui.session.SessionUiState
import com.signswipe.app.ui.session.GestureDeck
import com.signswipe.core.domain.model.CardKind
import com.signswipe.core.domain.model.Category
import com.signswipe.core.domain.model.EnterFrom
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.domain.stats.Greeting
import com.signswipe.core.domain.stats.HeroMode
import com.signswipe.core.domain.stats.HomeSummary
import com.signswipe.core.domain.stats.Overall
import com.signswipe.core.domain.stats.WeekDay
import com.signswipe.core.domain.model.Voice
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.ui.unit.dp
import org.junit.Test
import java.time.LocalDate

open class CoreScreensShots : Shots() {
    private val signs by lazy { t.container.content.signs() }

    @Test fun home() {
        val today = LocalDate.of(2026, 10, 21)
        val s = HomeSummary(
            Greeting.BACK, 3, (0..6).map { WeekDay(today.minusDays(2L - it), it < 2, it == 2) },
            HeroMode.Start(10, 3, 10, 3), false, signs.take(3).map { it.id }, Overall(2, 5, 13), Category.entries.take(4),
        )
        render("10-home") { HomeScreen(s, signs.associateBy { it.id }, {}, {}, t.container.content.courses()) }
    }

    /** v1.5 SCR-60: camera viewfinder (a bundled photo stands in for the live preview) and the result. */
    @Test fun scan() = render("60-scan") {
        val photo = signs.first { it.hangul == "편의점" }.image
        com.signswipe.app.ui.scan.ScanScreen(com.signswipe.app.ui.scan.ScanUi.Aiming, true, {}, {}, {}, {}, {}, {}, {}) { m ->
            com.signswipe.app.ui.common.AssetImage(photo, null, m)
        }
    }

    @Test fun scanResult() = render("61-scan-result") {
        val outcome = t.container.matchScan(listOf("CU", "편의점", "24시"))
        com.signswipe.app.ui.scan.ScanScreen(com.signswipe.app.ui.scan.ScanUi.Done(outcome), true, {}, {}, {}, {}, {}, {}, {}) { }
    }

    @Test fun scanUnknown() = render("62-scan-unknown") {
        val outcome = t.container.matchScan(listOf("하늘 문구점"))
        com.signswipe.app.ui.scan.ScanScreen(com.signswipe.app.ui.scan.ScanUi.Done(outcome), true, {}, {}, {}, {}, {}, {}, {}) { }
    }

    /** v1.17 FR-204: an "arcade" of four sign photos (eval item arcade01) with numbered signs; number 2 picked. */
    @Test fun scanMulti() {
        val ev = kotlinx.serialization.json.Json.parseToJsonElement(javaClass.classLoader!!.getResource("multi_sign_eval.json")!!.readText())
        val item = (ev as kotlinx.serialization.json.JsonObject)["items"]!!.let { it as kotlinx.serialization.json.JsonArray }
            .map { it as kotlinx.serialization.json.JsonObject }.first { (it["cols"].toString() == "2") }
        fun f(e: kotlinx.serialization.json.JsonElement) = (e as kotlinx.serialization.json.JsonPrimitive).content.toFloat()
        val lines = (item["lines"] as kotlinx.serialization.json.JsonArray).map { l ->
            val o = l as kotlinx.serialization.json.JsonObject
            val b = o["box"] as kotlinx.serialization.json.JsonArray
            com.signswipe.core.domain.scan.OcrLine((o["text"] as kotlinx.serialization.json.JsonPrimitive).content, com.signswipe.core.domain.scan.Area(f(b[0]), f(b[1]), f(b[2]), f(b[3])))
        }
        val byId = signs.associateBy { it.id.value }
        val photo = Bitmap.createBitmap(750, 1000, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(photo)
        (item["tiles"] as kotlinx.serialization.json.JsonArray).forEachIndexed { i, tile ->
            val id = ((tile as kotlinx.serialization.json.JsonObject)["sign"] as kotlinx.serialization.json.JsonPrimitive).content
            val src = compose.activity.assets.open(byId.getValue(id).image).use { android.graphics.BitmapFactory.decodeStream(it) }
            canvas.drawBitmap(src, null, android.graphics.Rect((i % 2) * 375, (i / 2) * 500, (i % 2 + 1) * 375, (i / 2 + 1) * 500), null)
        }
        val all = t.container.matchScan.withBoxes(lines, null)
        val picked = t.container.matchScan.forSpot(all, all.spots[1])
        // the same data feeds the HTML prototype's arcade sample (design/prototype.template.html ARCADE)
        println("ARCADE " + kotlinx.serialization.json.buildJsonObject {
            put("tiles", item["tiles"]!!)
            put("spots", kotlinx.serialization.json.JsonArray(all.spots.map { sp ->
                kotlinx.serialization.json.buildJsonObject {
                    put("n", kotlinx.serialization.json.JsonPrimitive(sp.number))
                    put("box", kotlinx.serialization.json.JsonArray(listOf(sp.box.left, sp.box.top, sp.box.right, sp.box.bottom).map { kotlinx.serialization.json.JsonPrimitive(Math.round(it * 1000) / 1000.0) }))
                    put("lines", kotlinx.serialization.json.JsonArray(sp.lines.map { kotlinx.serialization.json.JsonPrimitive(it) }))
                    put("sign", kotlinx.serialization.json.JsonPrimitive(sp.match?.sign?.id?.value))
                    put("exact", kotlinx.serialization.json.JsonPrimitive(sp.match?.exact ?: false))
                }
            }))
        })
        render("61b-scan-multi") {
            com.signswipe.app.ui.scan.ScanScreen(com.signswipe.app.ui.scan.ScanUi.Done(picked, photo), true, {}, {}, {}, {}, {}, {}, {}) { }
        }
    }

    /** v1.10 FR-180: no bundled sign matched -> the AI reading (fake answer, no network). */
    @Test fun scanAi() = render("63-scan-ai") {
        val outcome = t.container.matchScan(listOf("하늘 라면"))
        val ai = com.signswipe.app.ui.scan.AiUi.Answered(
            com.signswipe.core.application.AiAnswer.Read(
                com.signswipe.core.domain.scan.AiReading("하늘라면", "haneul ramyeon", "Sky Ramen", "A small ramen shop. Order at the counter; most have spicy and mild ramen."), 4, false,
            ),
        )
        com.signswipe.app.ui.scan.ScanScreen(com.signswipe.app.ui.scan.ScanUi.Done(outcome), true, {}, {}, {}, {}, {}, {}, {}, ai) { }
    }

    /** v1.11: onboarding step 1 — the age question on its own page (50+ picked). */
    @Test fun categoriesAge() = render("02-categories-age") {
        com.signswipe.app.ui.onboarding.CategoriesScreen(signs, {}, {}, com.signswipe.core.domain.model.AgeGroup.SENIOR, {})
    }

    /** v1.11: onboarding step 2 — topics only. */
    @Test fun categoriesTopics() = render("02-categories-topics") {
        com.signswipe.app.ui.onboarding.CategoriesScreen(signs, {}, {}, com.signswipe.core.domain.model.AgeGroup.SENIOR, {}, startOnTopics = true)
    }

    /** v1.11 FR-192: the casual TOP 10 map. */
    @Test fun map() = render("12-map") {
        val courses = t.container.content.courses()
        com.signswipe.app.ui.map.MapScreen(courses, signs.associateBy { it.id }, {}, {})
    }

    /** v1.9 FR-172: home with the courses picked for the 20s. */
    @Test fun homeForYou() {
        val today = LocalDate.of(2026, 10, 21)
        val s = HomeSummary(
            Greeting.BACK, 3, (0..6).map { WeekDay(today.minusDays(2L - it), it < 2, it == 2) },
            HeroMode.Start(10, 3, 10, 3), false, signs.take(3).map { it.id }, Overall(2, 5, 13), Category.entries.take(4),
        )
        val courses = t.container.content.courses()
        val forYou = com.signswipe.core.application.AgeRecommendation(
            com.signswipe.core.domain.model.AgeGroup.TWENTIES,
            t.container.content.ageProfiles().getValue(com.signswipe.core.domain.model.AgeGroup.TWENTIES).courseIds.mapNotNull { id -> courses.firstOrNull { it.id == id } },
        )
        render("11-home-foryou") { HomeScreen(s, signs.associateBy { it.id }, {}, {}, courses, {}, forYou) }
    }

    private fun session(flipped: Boolean) = SessionUiState(
        SessionCard(signs[1], CardKind.NEW), signs.drop(2).take(3).map { SessionCard(it, CardKind.NEW) }, flipped, 0, 10, 0.04f, 0, 3, false,
        EnterFrom.BEHIND, Settings(lang = Lang.EN),
    )

    @Test fun sessionFront() = render("20-session") { SessionScreen(session(false), {}, {}) }

    @Test fun sessionBack() = render("21-card-back", settle = 900) {
        val st = session(true)
        val deck = com.signswipe.app.ui.session.rememberDeckController()
        val options = Voice.entries.map { com.signswipe.app.ui.audio.VoiceOption(it, it != Voice.TYPECAST, t.voices.speakerName(it)) }
        SessionScreen(st, {}, {}) {
            GestureDeck(st, deck, {}, {}, backAudio = {
                androidx.compose.foundation.layout.Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                    com.signswipe.app.ui.audio.SpeakButton(false, {})
                    com.signswipe.app.ui.audio.VoiceSwitch(options, Voice.GEMINI, {}, androidx.compose.ui.Modifier.padding(top = 14.dp))
                }
            })
        }
    }

    @Test fun sessionDragging() = render("20b-dragging", settle = 900) {
        val st = session(false)
        val deck = com.signswipe.app.ui.session.rememberDeckController()
        androidx.compose.runtime.LaunchedEffect(Unit) { kotlinx.coroutines.delay(300); deck.dragTo(deck.widthPx * 0.22f, 40f) }
        val v = deck.visuals
        SessionScreen(st, {}, {}, com.signswipe.app.ui.session.ButtonScale(v.noScale, v.yesScale)) {
            GestureDeck(st, deck, {}, {})
        }
    }

    @Test fun answerSheet() = render("22-answer-sheet", settle = 900) {
        val sign = signs.first { "약" in it.hangul }
        androidx.compose.foundation.layout.Box {
            SessionScreen(session(false), {}, {})
            val options = Voice.entries.map { com.signswipe.app.ui.audio.VoiceOption(it, it != Voice.TYPECAST, t.voices.speakerName(it)) }
            com.signswipe.app.ui.answer.AnswerSheet(
                sign, saved = true, showReading = true, onClose = {}, onToggleSave = {}, onOpenPhoto = {},
                speak = { com.signswipe.app.ui.audio.SpeakButton(true, {}, small = true) },
                voices = { com.signswipe.app.ui.audio.VoiceSwitch(options, Voice.GEMINI, {}, center = false) },
            )
        }
    }

    @Test fun result() = render("24-result", settle = 1_200) {
        val r = com.signswipe.core.domain.model.SessionResult(7, 3, 1, 4, signs.take(3).map { it.id }, true, 3)
        com.signswipe.app.ui.result.ResultScreen(r, signs.associateBy { it.id }, {}, {}, {})
    }

    @Test fun saved() = render("30-saved") {
        val list = com.signswipe.core.domain.stats.SavedList(signs.take(5), true)
        com.signswipe.app.ui.saved.SavedScreen(com.signswipe.app.ui.saved.SavedUiState(null, com.signswipe.core.domain.stats.SavedSort.RECENT, list), {}, {}, {}, {})
    }

    @Test fun detail() = render("31-detail") {
        val sign = signs.first { it.hangul == "약국" }
        val p = com.signswipe.core.domain.model.CardProgress(box = 2, next = 0, seen = 4, known = 3, unknown = 1, saved = true)
        val d = com.signswipe.core.domain.stats.SignDetail(sign, p, com.signswipe.core.domain.stats.NextReview.On(java.time.LocalDate.of(2026, 10, 24)))
        com.signswipe.app.ui.detail.DetailScreen(com.signswipe.app.ui.detail.DetailUiState(d, Settings(lang = Lang.EN)), {}, {})
    }

    @Test fun progress() = render("40-progress") {
        val today = LocalDate.of(2026, 10, 21)
        val prog = signs.take(6).withIndex().associate { (i, it) -> it.id to com.signswipe.core.domain.model.CardProgress(box = 2, seen = 8 - i, known = 7 - i, unknown = 1, mastered = i == 0) }
        val days = mapOf(today to 9, today.minusDays(1) to 4, today.minusDays(3) to 12, today.minusDays(4) to 6, today.minusDays(9) to 10, today.minusDays(10) to 3)
        val st = com.signswipe.core.domain.stats.ProgressCalculator.compute(
            signs, prog, com.signswipe.core.domain.model.Stats(streak = 2, lastDoneDay = today, days = days, doneDays = days.keys - today.minusDays(4)), today,
        )
        com.signswipe.app.ui.progress.ProgressScreen(st, signs.associateBy { it.id }, {})
    }

    @Test fun settings() = render("50-settings") {
        val st = com.signswipe.app.ui.settings.SettingsUiState(
            Settings(lang = Lang.EN), com.signswipe.app.ui.settings.VoiceRow(Voice.GEMINI, "Kore"), listOf(com.signswipe.app.ui.settings.VoiceRow(Voice.GEMINI, "Kore")),
        )
        com.signswipe.app.ui.settings.SettingsScreen(st, listOf(Lang.EN, Lang.JA, Lang.ZH, Lang.ZH_TW), "1.0.0", {}, {}, {}, com.signswipe.app.ui.settings.SettingsNav({}, {}, {}, {}))
    }

    @Test fun chart() = render("51-chart") { com.signswipe.app.ui.help.ChartScreen(t.container.content.chart(), {}, {}) }

    @Test fun credits() = render("53-credits") { com.signswipe.app.ui.help.CreditsScreen(signs, t.voices) {} }

    @Test fun icon() = render("99-icon") {
        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.size(216.dp).iconBg()) {
            androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(com.signswipe.app.R.mipmap.ic_launcher_foreground), null, androidx.compose.ui.Modifier.size(216.dp))
        }
    }
}

private fun androidx.compose.ui.Modifier.iconBg() = this.then(androidx.compose.ui.Modifier.background(androidx.compose.ui.graphics.Color(0xFFFFD66B), androidx.compose.foundation.shape.RoundedCornerShape(48.dp)))

/** LR-09 / TC-I10: the same screens in Japanese. */
@org.robolectric.annotation.Config(sdk = [34], qualifiers = "ja-w360dp-h800dp-xhdpi")
class JaScreensShots : CoreScreensShots() {
    override val prefix = "ja-"
}

/** TC-UI18: the same screens at 130% font size on a small phone. */
@org.robolectric.annotation.Config(sdk = [34], qualifiers = "w320dp-h640dp-xhdpi", fontScale = 1.3f)
class LargeFontShots : CoreScreensShots() {
    override val prefix = "font130-"
}

/** LR-09: pseudo-locale with longer, accented text (debug builds generate values-en-rXA). */
@org.robolectric.annotation.Config(sdk = [34], qualifiers = "en-rXA-w360dp-h800dp-xhdpi")
class PseudoLocaleShots : CoreScreensShots() {
    override val prefix = "xa-"
}

/** v1.4 LR-12: the same screens in Simplified Chinese. */
@org.robolectric.annotation.Config(sdk = [34], qualifiers = "zh-w360dp-h800dp-xhdpi")
class ZhScreensShots : CoreScreensShots() {
    override val prefix = "zh-"
}

/** v1.12 LR-13: the same screens in Traditional Chinese (Taiwan). */
@org.robolectric.annotation.Config(sdk = [34], qualifiers = "zh-rTW-w360dp-h800dp-xhdpi")
class ZhTwScreensShots : CoreScreensShots() {
    override val prefix = "zhtw-"
}
