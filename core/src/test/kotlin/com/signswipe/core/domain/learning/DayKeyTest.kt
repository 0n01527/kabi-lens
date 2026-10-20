package com.signswipe.core.domain.learning

import com.signswipe.core.fakes.FakeClock
import com.signswipe.core.port.today
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals

class DayKeyTest {
    private val seoul = ZoneId.of("Asia/Seoul")

    @Test fun `TC-T05 day is decided by local midnight`() {
        val before = LocalDateTime.of(2026, 10, 21, 23, 59).atZone(seoul).toInstant().toEpochMilli()
        val after = LocalDateTime.of(2026, 10, 22, 0, 1).atZone(seoul).toInstant().toEpochMilli()
        assertEquals(LocalDate.of(2026, 10, 21), DayKey.of(before, seoul))
        assertEquals(LocalDate.of(2026, 10, 22), DayKey.of(after, seoul))
    }

    @Test fun `TC-T06 the same instant is a different day in another zone`() {
        val t = LocalDateTime.of(2026, 10, 21, 23, 30).atZone(seoul).toInstant().toEpochMilli()
        assertEquals(LocalDate.of(2026, 10, 21), DayKey.of(t, seoul))
        assertEquals(LocalDate.of(2026, 10, 21), DayKey.of(t, ZoneId.of("Asia/Tokyo")))
        assertEquals(LocalDate.of(2026, 10, 21), DayKey.of(t, ZoneId.of("Europe/London")))
        assertEquals(LocalDate.of(2026, 10, 22), DayKey.of(t, ZoneId.of("Pacific/Kiritimati")))
    }

    @Test fun `fake clock advances by days and reports today`() {
        val c = FakeClock(LocalDateTime.of(2026, 10, 21, 9, 0), seoul)
        assertEquals(LocalDate.of(2026, 10, 21), c.today())
        c.advanceDays(1)
        assertEquals(LocalDate.of(2026, 10, 22), c.today())
        c.advanceMillis(15 * 3_600_000L)
        assertEquals(LocalDate.of(2026, 10, 23), c.today())
    }
}
