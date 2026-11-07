package com.signswipe.core.domain.stats

import com.signswipe.core.domain.model.GeoPoint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * QA Q-04 (S25 Ultra, English): in "Seoul up close" the pins of Myeongdong / N Seoul Tower / Gyeongbokgung / Dongdaemun
 * sat on top of each other and their names were cut ("Gyeongbo…", "N Seoul To…", "Seongsu-d…" at the edge).
 */
class PinLayoutTest {
    // The Seoul zoom box on a 360dp phone: 328dp wide (16dp gutters), height from the area's aspect.
    private val w = 328f
    private val h = w * MapArea.SEOUL.aspect

    // TOP 10 spots inside the Seoul box, in rank order, with their English names (content/courses.json).
    private val seoul = listOf(
        Triple("myeongdong", GeoPoint(37.5636, 126.986), "Myeongdong"),
        Triple("gyeongbokgung", GeoPoint(37.5796, 126.977), "Gyeongbokgung"),
        Triple("hongdae", GeoPoint(37.5563, 126.9236), "Hongdae"),
        Triple("seongsu", GeoPoint(37.5445, 127.0557), "Seongsu-dong"),
        Triple("gangnam", GeoPoint(37.4979, 127.0276), "Gangnam"),
        Triple("dongdaemun", GeoPoint(37.571, 127.0095), "Dongdaemun"),
        Triple("nseoultower", GeoPoint(37.5512, 126.9882), "N Seoul Tower"),
    )

    /** 11sp label: about 6.2dp a character plus 8dp padding (the app measures the real text). */
    private fun boxes() = seoul.mapIndexed { i, (id, g, name) ->
        val (x, y) = MapArea.SEOUL.project(g)
        PinBox(id, x * w, y * h, icon = if (i < 3) 44f else 34f, labelW = name.length * 6.2f + 8f, labelH = 18f)
    }

    @Test fun `reproduction - pins drawn at their true spots overlap each other`() {
        val icons = boxes().map { Rect(it.x - it.icon / 2, it.y - it.icon / 2, it.x + it.icon / 2, it.y + it.icon / 2) }
        val clashes = icons.indices.sumOf { i -> (i + 1 until icons.size).count { j -> icons[i].overlaps(icons[j]) } }
        assertTrue(clashes > 0, "the raw Seoul layout has overlapping pins")
    }

    @Test fun `Q-04 no icon or name overlaps another and every name fits inside the box`() {
        val placed = PinLayout.arrange(boxes(), w, h)
        assertEquals(seoul.size, placed.size)
        val rects = placed.flatMap { p -> listOfNotNull(p.iconRect, p.labelRect) }
        placed.forEach { assertNotNull(it.labelRect, "${it.id} keeps its name") }
        rects.forEach { r -> assertTrue(r.left >= 0f && r.top >= 0f && r.right <= w && r.bottom <= h, "inside the box: $r") }
        for (i in rects.indices) for (j in i + 1 until rects.size) assertTrue(!rects[i].overlaps(rects[j]), "${rects[i]} vs ${rects[j]}")
    }

    @Test fun `Q-04 pins move only a little from their true spot`() {
        val before = boxes().associateBy { it.id }
        PinLayout.arrange(boxes(), w, h).forEach { p ->
            val b = before.getValue(p.id)
            val d = kotlin.math.hypot(p.x - b.x, p.y - b.y)
            assertTrue(d <= 40f, "${p.id} moved ${d}dp")
        }
    }

    @Test fun `a lone pin keeps its spot and puts its name below`() {
        val p = PinLayout.arrange(listOf(PinBox("a", 100f, 50f, 34f, 60f, 18f)), 300f, 200f).single()
        assertEquals(100f, p.x)
        assertEquals(50f, p.y)
        assertEquals(LabelSide.BELOW, p.side)
    }

    /** The country map: Busan, Ulsan, Daegu and Gyeongnam sit close together; Ulsan's name found no side (prototype check). */
    @Test fun `every region and spot on the country map keeps its name`() {
        val kh = w * MapArea.KOREA.aspect.coerceIn(0.55f, 1.75f)
        val korea = listOf(
            Triple("seoul", GeoPoint(37.566, 126.978), "Seoul"), Triple("busan", GeoPoint(35.18, 129.075), "Busan"),
            Triple("gyeonggi", GeoPoint(37.12, 127.55), "Gyeonggi"), Triple("jeju", GeoPoint(33.38, 126.55), "Jeju"),
            Triple("incheon", GeoPoint(37.46, 126.4), "Incheon"), Triple("gangwon", GeoPoint(37.78, 128.45), "Gangwon"),
            Triple("gyeongbuk", GeoPoint(36.35, 128.75), "Gyeongbuk"), Triple("gyeongnam", GeoPoint(35.3, 128.15), "Gyeongnam"),
            Triple("daegu", GeoPoint(35.87, 128.6), "Daegu"), Triple("ulsan", GeoPoint(35.55, 129.31), "Ulsan"),
            Triple("udo", GeoPoint(33.5, 126.95), "Udo Island"),
        )
        val boxes = korea.mapIndexed { i, (id, g, name) ->
            val (x, y) = MapArea.KOREA.project(g)
            PinBox(id, x * w, y * kh, icon = if (i < 3) 44f else 34f, labelW = name.length * 6.2f + 8f, labelH = 18f)
        }
        val placed = PinLayout.arrange(boxes, w, kh)
        assertEquals(emptyList(), placed.filter { it.labelRect == null }.map { it.id })
        val rects = placed.flatMap { p -> listOfNotNull(p.iconRect, p.labelRect) }
        for (i in rects.indices) for (j in i + 1 until rects.size) assertTrue(!rects[i].overlaps(rects[j]), "${rects[i]} vs ${rects[j]}")
    }
}
