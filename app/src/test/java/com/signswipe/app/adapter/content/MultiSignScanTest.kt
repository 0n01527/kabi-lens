package com.signswipe.app.adapter.content

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.core.application.MatchScannedText
import com.signswipe.core.domain.scan.Area
import com.signswipe.core.domain.scan.OcrLine
import com.signswipe.core.domain.scan.ScanOutcome
import com.signswipe.core.domain.scan.SignMatcher
import com.signswipe.core.domain.scan.SignSpots
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertTrue

/**
 * v1.17 FR-204: photos with many signs (a shopping arcade). `multi_sign_eval.json` holds "facades" made of 4–6 of the
 * app's real sign photos side by side, read by a Korean OCR (RapidOCR, PP-OCRv5) with line boxes, and the same OCR on
 * each photo alone. Measured:
 *  - **pick**: when a photo's sign is found alone, the numbered spot inside that photo shows the same sign;
 *  - **frame**: aiming the frame at one photo answers with that photo's sign;
 *  - **no mixing**: a spot never joins lines from two neighbouring signs (that is how stitched, wrong words appear);
 *  - **wrong**: no spot claims a sign that is not written on the photo under it.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class MultiSignScanTest {
    @Serializable private data class Line(val text: String, val box: List<Float>)
    @Serializable private data class Tile(val sign: String, val area: List<Float>)
    @Serializable private data class Item(val id: String, val tiles: List<Tile>, val lines: List<Line>)
    @Serializable private data class Eval(val items: List<Item>, val alone: Map<String, List<String>>)

    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val signs = AssetContentRepository(ctx.assets).signs()
    private val match = MatchScannedText(AssetContentRepository(ctx.assets))
    private val eval = Json { ignoreUnknownKeys = true }.decodeFromString(
        Eval.serializer(), javaClass.classLoader!!.getResource("multi_sign_eval.json")!!.readText(),
    )

    private fun area(b: List<Float>) = Area(b[0], b[1], b[2], b[3])
    private fun lines(item: Item) = item.lines.map { OcrLine(it.text, area(it.box)) }
    private fun foundAlone(sign: String) = ScanOutcome(eval.alone[sign].orEmpty(), SignMatcher.match(eval.alone[sign].orEmpty(), signs)).found.map { it.sign.id.value }
    private fun tileAt(item: Item, a: Area): Tile? = item.tiles.firstOrNull { a.shareInside(area(it.area)) >= 0.8f }

    @Test fun `FR-204 numbered spots pick each sign out of an arcade photo`() {
        var readable = 0
        var picked = 0
        var spots = 0
        val mixed = mutableListOf<String>()
        val wrong = mutableListOf<String>()
        eval.items.forEach { item ->
            val all = SignSpots.locate(lines(item), signs)
            spots += all.size
            all.forEach { s ->
                val tile = tileAt(item, s.box)
                if (tile == null) mixed += "${item.id} #${s.number} ${s.lines}"
                // a sign is "written there" when the tile's own sign is it, or the same OCR on that photo alone found it
                s.matches.filter { it.exact }.forEach { m ->
                    if (tile != null && m.sign.id.value != tile.sign && m.sign.id.value !in foundAlone(tile.sign)) wrong += "${item.id} #${s.number} ${m.sign.hangul} on ${tile.sign} ${s.lines}"
                }
            }
            item.tiles.filter { it.sign in foundAlone(it.sign) }.forEach { t ->
                readable++
                if (all.any { s -> tileAt(item, s.box) == t && s.matches.any { it.exact && it.sign.id.value == t.sign } }) picked++
            }
        }
        println("FR-204 items=${eval.items.size} spots=$spots readable=$readable picked=$picked mixed=${mixed.size} wrong=${wrong.size}")
        println("FR-204 mixed: $mixed")
        println("FR-204 wrong: $wrong")
        assertTrue(readable >= 40, "eval too small: $readable")
        assertTrue(picked >= readable * 0.85, "picked only $picked of $readable")
        assertTrue(mixed.size <= spots * 0.05, "spots joining two signs: $mixed")
        assertTrue(wrong.size <= maxOf(1, spots / 100), "wrong signs: $wrong")
    }

    @Test fun `FR-204 aiming the frame at one sign answers with that sign`() {
        var aimed = 0
        var right = 0
        val other = mutableListOf<String>()
        eval.items.forEach { item ->
            item.tiles.filter { it.sign in foundAlone(it.sign) }.forEach { t ->
                aimed++
                // the on-screen frame is the middle 84% x 40% of the view: aim it at the middle of the tile
                val a = area(t.area)
                val frame = Area(a.left + a.width * 0.08f, a.top + a.height * 0.3f, a.right - a.width * 0.08f, a.bottom - a.height * 0.3f)
                val out = match.withBoxes(lines(item), frame)
                val found = out.found.map { it.sign.id.value }
                if (t.sign in found) right++
                found.filter { it != t.sign && it !in foundAlone(t.sign) }.forEach { other += "${item.id} ${t.sign}: $it" }
            }
        }
        println("FR-204 frame aimed=$aimed right=$right other=${other.size} $other")
        assertTrue(right >= aimed * 0.75, "frame found the aimed sign $right of $aimed")
        assertTrue(other.size <= maxOf(1, aimed / 50), "frame answered with a neighbour: $other")
    }
}
