package com.signswipe.core.domain.stats

import com.signswipe.core.domain.model.Course
import com.signswipe.core.domain.model.CourseKind
import com.signswipe.core.domain.model.CourseText
import com.signswipe.core.domain.model.GeoPoint
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.SignId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** v1.11 FR-192: the TOP 10 courses as pins on a casual map of Korea. */
class CourseMapTest {
    private fun course(id: String, kind: CourseKind, rank: Int, lat: Double, lon: Double) =
        Course(id, id, listOf(SignId("s01")), mapOf(Lang.EN to CourseText(id, "", id)), rank, 1.0, kind, icon = "📍", pin = GeoPoint(lat, lon))

    private val seoul = course("seoul", CourseKind.REGION, 1, 37.566, 126.978)
    private val jeju = course("jeju", CourseKind.REGION, 4, 33.40, 126.55)
    private val myeongdong = course("myeongdong", CourseKind.SPOT, 1, 37.5636, 126.986)
    private val haeundae = course("haeundae", CourseKind.SPOT, 7, 35.1587, 129.1604)
    private val udo = course("udo", CourseKind.SPOT, 6, 33.50, 126.95)

    @Test fun `FR-192 regions go on the country map, north up, west left, inside the frame`() {
        val pins = CourseMap.layout(listOf(seoul, jeju))
        val s = pins.first { it.course.id == "seoul" }
        val j = pins.first { it.course.id == "jeju" }
        assertEquals(MapArea.KOREA, s.area)
        assertTrue(s.y < j.y, "Seoul is north of Jeju")
        listOf(s, j).forEach { assertTrue(it.x in 0f..1f && it.y in 0f..1f) }
    }

    @Test fun `FR-192 city spots go to their zoom box so they don't pile up on one dot`() {
        val pins = CourseMap.layout(listOf(seoul, myeongdong, haeundae, udo))
        assertEquals(MapArea.SEOUL, pins.first { it.course.id == "myeongdong" }.area)
        assertEquals(MapArea.BUSAN, pins.first { it.course.id == "haeundae" }.area)
        assertEquals(MapArea.KOREA, pins.first { it.course.id == "udo" }.area)
        assertEquals(MapArea.KOREA, pins.first { it.course.id == "seoul" }.area) // the region itself stays on the big map
    }

    @Test fun `FR-192 the top 3 of each list are marked hot, and courses without a pin are left off`() {
        val noPin = Course("x", "x", listOf(SignId("s01")), mapOf(Lang.EN to CourseText("x", "")), 2, null, CourseKind.REGION)
        val pins = CourseMap.layout(listOf(seoul, jeju, myeongdong, udo, noPin))
        assertEquals(setOf("seoul", "myeongdong"), pins.filter { it.hot }.map { it.course.id }.toSet())
        assertTrue(pins.none { it.course.id == "x" })
    }

    @Test fun `GeoPoint must be in Korea`() {
        assertFailsWith<IllegalArgumentException> { GeoPoint(51.5, -0.1) }
    }
}
