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
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AssetContentRepositoryTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val repo = AssetContentRepository(ctx.assets)

    @Test fun `TC-A06 bundled signs are complete and consistent`() {
        val signs = repo.signs()
        assertEquals(140, signs.size)
        // v1.1: every topic has 20 signs to study.
        assertTrue(signs.groupingBy { it.category }.eachCount().values.all { it == 20 })
        assertEquals(signs.size, signs.map { it.id }.toSet().size)
        val images = ctx.assets.list("signs").orEmpty().toSet()
        signs.forEach { s ->
            assertTrue(s.image.removePrefix("signs/") in images, "missing image ${s.image}")
            with(s.targetBox) { assertTrue(x + w <= 1.0001f && y + h <= 1.0001f) }
        }
        assertTrue(Category.entries.all { c -> signs.any { it.category == c } }, "every topic has at least one sign")
    }

    @Test fun `TC-A07 every sign is explained in every supported language`() {
        val langs = repo.languages()
        assertEquals(listOf(Lang.EN, Lang.JA), langs)
        repo.signs().forEach { s ->
            langs.forEach { l ->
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
