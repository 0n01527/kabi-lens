package com.signswipe.app.adapter.content

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import com.signswipe.core.domain.model.Category
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.port.ContentFormatException
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AssetContentRepositoryTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val repo = AssetContentRepository(ctx.assets)

    @Test fun `TC-A06 bundled signs are complete and consistent`() {
        val signs = repo.signs()
        assertEquals(106, signs.size) // v1.16.5: + 경복궁 (QA Q-03). v1.14.1: only real signs — the 81 pasted-panel photos were removed
        // v1.1: every topic has 20 signs; v1.3 adds 40 signs from the TOP 10 regions (FR-130).
        val perTopic = signs.groupingBy { it.category }.eachCount()
        assertEquals(6, perTopic[Category.BRANDS]) // v1.14: real chain-store signs
        assertTrue(Category.entries.all { (perTopic[it] ?: 0) >= 6 }, "every topic keeps enough cards: $perTopic")
        assertEquals(signs.size, signs.map { it.id }.toSet().size)
        val images = ctx.assets.list("signs").orEmpty().toSet()
        signs.forEach { s ->
            assertTrue(s.image.removePrefix("signs/") in images, "missing image ${s.image}")
            with(s.targetBox) { assertTrue(x + w <= 1.0001f && y + h <= 1.0001f) }
        }
        assertTrue(Category.entries.all { c -> signs.any { it.category == c } }, "every topic has at least one sign")
    }

    @Test fun `R6 v1_14 real shop signs - brand signs and the food streets are real photos, fewer pasted panels`() {
        val signs = repo.signs()
        val pasted = signs.filter { "added by" in it.credit.modified.orEmpty() }
        assertEquals(emptyList(), pasted.map { it.hangul }, "a photo with a pasted text panel is not a real sign")
        assertTrue(signs.filter { it.category == Category.BRANDS }.none { it in pasted })
        // the restaurant cards the user flagged show the shop's own sign now
        listOf("치킨집", "냉면집", "국밥집", "돼지국밥", "칼국수집", "족발집", "곱창집", "떡볶이집", "밀면", "어묵", "닭갈비", "짜장면").forEach { t ->
            assertTrue(signs.first { it.hangul == t } !in pasted, "$t still a pasted panel")
        }
        assertTrue(pasted.none { "Sign Swipe" in it.credit.modified.orEmpty() })
    }

    @Test fun `FR-131 TOP 10 region courses are ranked by visit share and mix specialties with everyday signs`() {
        val courses = repo.courses().filter { it.kind == com.signswipe.core.domain.model.CourseKind.REGION }
        assertEquals(
            listOf("seoul", "busan", "gyeonggi", "jeju", "incheon", "gangwon", "gyeongbuk", "gyeongnam", "daegu", "ulsan"),
            courses.map { it.id },
        )
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 9), courses.map { it.rank }) // Daegu and Ulsan tie at 1.5%
        val shares = courses.map { assertNotNull(it.visitShare) }
        assertEquals(shares.sortedDescending(), shares)
        assertEquals(75.7, shares.first())
        val byId = repo.signs().associateBy { it.id }
        courses.forEach { c ->
            // v1.14.1: only real signs are left, so some courses got shorter (Ulsan keeps its everyday signs only)
            assertTrue(c.signIds.size in 3..12, "${c.id} has ${c.signIds.size} stops")
            listOf(Lang.EN, Lang.JA, Lang.ZH, Lang.ZH_TW).forEach { l -> assertTrue(c.text(l).title.isNotBlank() && c.text(l).description.isNotBlank()) }
        }
        assertTrue(courses.count { c -> c.signIds.any { byId.getValue(it).category == Category.LOCAL } } >= 9, "regional courses lead with regional signs")
        assertEquals("돼지국밥", byId.getValue(courses.first { it.id == "busan" }.signIds.first()).hangul)
        assertTrue(repo.signs().filter { it.category == Category.LOCAL }.all { s -> repo.courses().any { s.id in it.signIds } }, "every regional sign is on a course")
    }

    @Test fun `FR-160 TOP 10 spots visitors liked most are ranked 1 to 10 with their share`() {
        val spots = repo.courses().filter { it.kind == com.signswipe.core.domain.model.CourseKind.SPOT }
        assertEquals(
            listOf("myeongdong", "gyeongbokgung", "hongdae", "seongsu", "gangnam", "udo", "haeundae", "busancity", "dongdaemun", "nseoultower"),
            spots.map { it.id },
        )
        assertEquals((1..10).toList(), spots.map { it.rank })
        assertEquals(17.7, spots.first().visitShare)
        val shares = spots.map { assertNotNull(it.visitShare) }
        assertEquals(shares.sortedDescending(), shares)
        spots.forEach { assertTrue(it.signIds.size in 3..12, "${it.id} has ${it.signIds.size} stops") }
    }

    /** v1.17: signs whose photo shows a longer name read the whole sign and explain it part by part. */
    @Test fun `v1_17 whole-sign names are on the photo, contain the taught word, and are explained in every language`() {
        val byId = repo.signs().associateBy { it.id.value }
        assertEquals("화일약국", byId.getValue("s01").fullSign)
        assertEquals("신한은행", byId.getValue("s094").fullSign)
        val full = repo.signs().filter { it.fullSign != null }
        assertTrue(full.size >= 20, "${full.size} signs read the whole sign")
        full.forEach { s ->
            listOf(Lang.EN, Lang.JA, Lang.ZH, Lang.ZH_TW).forEach { l ->
                val parts = s.text(l).fullParts
                val hangulInParts = parts.filter { it in '가'..'힣' }
                assertTrue(parts.isNotBlank() && s.hangul.replace(" ", "") in hangulInParts, "${s.id.value}/${l.code}: $parts")
                assertTrue(s.fullSign!!.filter { it in '가'..'힣' } == hangulInParts, "${s.id.value}/${l.code} names every part in order: $parts")
            }
        }
    }

    /** QA Q-03: the Gyeongbokgung card showed a Changdeokgung sign — the course had no sign of its own place. */
    @Test fun `Q-03 a spot course opens with the sign of its own place`() {
        val byId = repo.signs().associateBy { it.id }
        val spots = repo.courses().filter { it.kind == com.signswipe.core.domain.model.CourseKind.SPOT }
        assertEquals("경복궁", byId.getValue(spots.first { it.id == "gyeongbokgung" }.signIds.first()).hangul)
        spots.forEach { c ->
            val own = repo.signs().firstOrNull { it.hangul == c.region }
            if (own != null) assertEquals(own.id, c.signIds.first(), "${c.id} cover")
        }
    }

    @Test fun `v1_7 English-first - every course place name is in the reader's script, Hangul only in the signs`() {
        val hangul = Regex("[\\uAC00-\\uD7A3]")
        repo.courses().forEach { c ->
            listOf(Lang.EN, Lang.JA, Lang.ZH, Lang.ZH_TW).forEach { l ->
                val t = c.text(l)
                assertTrue(!hangul.containsMatchIn(c.place(l) + t.title + t.description), "${c.id}/${l.code}: ${c.place(l)} ${t.title}")
            }
        }
    }

    @Test fun `FR-192 every TOP 10 course has a map pin and icon, city spots land in their zoom box`() {
        val pins = com.signswipe.core.domain.stats.CourseMap.layout(repo.courses())
        assertEquals(repo.courses().size, pins.size)
        assertTrue(repo.courses().all { it.icon != "📍" && it.icon.isNotBlank() })
        val area = pins.associate { it.course.id to it.area }
        val seoulSpots = listOf("myeongdong", "gyeongbokgung", "hongdae", "seongsu", "gangnam", "dongdaemun", "nseoultower")
        seoulSpots.forEach { assertEquals(com.signswipe.core.domain.stats.MapArea.SEOUL, area[it], it) }
        listOf("haeundae", "busancity").forEach { assertEquals(com.signswipe.core.domain.stats.MapArea.BUSAN, area[it], it) }
        assertEquals(6, pins.count { it.hot }) // top 3 regions + top 3 spots
    }

    @Test fun `FR-192 a pin must be lat-lon inside Korea`() {
        val bad = """[{"id":"x","region":"x","signs":["s01"],"pin":[51.5,-0.1],"l10n":{"en":{"title":"t","description":"d"}}}]"""
        assertFailsWith<ContentFormatException> { ContentMapper.parseCourses(bad, repo.signs()) }
    }

    @Test fun `parseCourses rejects a course that names an unknown sign`() {
        val signs = repo.signs()
        val bad = """[{"id":"x","region":"x","signs":["s999"],"l10n":{"en":{"title":"t","description":"d"}}}]"""
        assertFailsWith<ContentFormatException> { ContentMapper.parseCourses(bad, signs) }
    }

    @Test fun `TC-A07 every sign is explained in every supported language`() {
        val langs = repo.languages()
        assertEquals(listOf(Lang.EN, Lang.JA, Lang.ZH, Lang.ZH_TW, Lang.KO), langs) // v1.12 Traditional Chinese, v1.14.1 developer Korean
        repo.signs().forEach { s ->
            // the developer's Korean UI shows the English explanations (LR-04 fallback), so only learner languages are checked
            langs.filter { it != Lang.KO }.forEach { l ->
                val t = s.l10n[l]
                assertTrue(t != null && t.meaning.isNotBlank() && t.reading.isNotBlank() && t.description.isNotBlank() && t.tip.isNotBlank(), "${s.id.value} lacks $l")
            }
        }
    }

    @Test fun `LR-05 Japanese reading aid is katakana, English is latin`() {
        val s = repo.signs().first { it.hangul == "약국" }
        assertEquals("yakguk", s.text(Lang.EN).reading)
        assertEquals("ヤックク", s.text(Lang.JA).reading)
        assertEquals("[약꾹]", s.pronunciation)
    }

    @Test fun `hangul chart has 19 consonants, 21 vowels, 7 finals with readings`() {
        val c = repo.chart()
        assertEquals(19, c.consonants.size)
        assertEquals(21, c.vowels.size)
        assertEquals(7, c.finals.size)
        assertEquals("カ・ガ", c.consonants.first().reading(Lang.JA))
        assertEquals("g/k", c.consonants.first().reading(Lang.EN))
    }

    @Test fun `TC-A08 malformed content fails loudly`() {
        assertFailsWith<ContentFormatException> { ContentMapper.parseSigns("{not json") }
        val bad = """[{"id":"x","text":"가","romanization":"ga","category":"warning","difficulty":1,"image":"a","target_box":[0,0,0.1,0.1],"l10n":{},"image_credit":{}}]"""
        val e = assertFailsWith<ContentFormatException> { ContentMapper.parseSigns(bad) }
        assertTrue("warning" in e.message.orEmpty())
        val dup = bad.replace("warning", "food").let { "[" + it.trim('[', ']') + "," + it.trim('[', ']') + "]" }
        assertFailsWith<ContentFormatException> { ContentMapper.parseSigns(dup) }
        assertFailsWith<ContentFormatException> { ContentMapper.parseLanguages("""["ja"]""") }
    }
}
