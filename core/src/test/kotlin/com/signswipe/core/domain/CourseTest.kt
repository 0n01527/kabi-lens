package com.signswipe.core.domain

import com.signswipe.core.domain.model.Course
import com.signswipe.core.domain.model.CourseKind
import com.signswipe.core.domain.model.CourseText
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.SignId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class CourseTest {
    private val en = CourseText("Busan seafood", "Fish market and pork soup")

    @Test fun `FR-130 text falls back to English, then to the region name`() {
        val c = Course("busan", "부산", listOf(SignId("s1")), mapOf(Lang.EN to en))
        assertEquals(en, c.text(Lang.JA))
        assertEquals("부산", Course("x", "부산", listOf(SignId("s1")), emptyMap()).text(Lang.EN).title)
    }

    @Test fun `a course needs signs and no duplicates`() {
        assertFailsWith<IllegalArgumentException> { Course("busan", "부산", emptyList(), emptyMap()) }
        assertFailsWith<IllegalArgumentException> { Course("busan", "부산", listOf(SignId("s1"), SignId("s1")), emptyMap()) }
    }

    @Test fun `FR-130 rank and visit share must be sane`() {
        val c = Course("seoul", "서울", listOf(SignId("s1")), emptyMap(), rank = 1, visitShare = 75.7)
        assertEquals(1, c.rank)
        assertFailsWith<IllegalArgumentException> { Course("x", "x", listOf(SignId("s1")), emptyMap(), rank = -1) }
        assertFailsWith<IllegalArgumentException> { Course("x", "x", listOf(SignId("s1")), emptyMap(), visitShare = 120.0) }
    }

    @Test fun `v1_7 place name follows the reader, falling back to English then the Korean name`() {
        val c = Course("busan", "부산", listOf(SignId("s1")), mapOf(Lang.EN to CourseText("t", "d", "Busan"), Lang.JA to CourseText("t", "d", "釜山")))
        assertEquals("釜山", c.place(Lang.JA))
        assertEquals("Busan", c.place(Lang.ZH))
        assertEquals("부산", Course("x", "부산", listOf(SignId("s1")), emptyMap()).place(Lang.EN))
        assertEquals(CourseKind.SPOT, CourseKind.fromKey("spot"))
        assertEquals(CourseKind.REGION, CourseKind.fromKey(null))
    }
}
