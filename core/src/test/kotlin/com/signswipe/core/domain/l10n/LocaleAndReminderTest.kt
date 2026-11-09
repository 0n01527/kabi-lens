package com.signswipe.core.domain.l10n

import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.reminder.ReminderPolicy
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LocaleAndReminderTest {
    private val supported = listOf(Lang.EN, Lang.JA)

    @Test fun `TC-I04 Japanese device gets Japanese`() = assertEquals(Lang.JA, LocaleResolver.resolve(null, listOf("ja-JP"), supported))

    @Test fun `TC-I05 first supported language in the device list wins`() =
        assertEquals(Lang.JA, LocaleResolver.resolve(null, listOf("ko-KR", "ja-JP", "en-US"), supported))

    @Test fun `TC-I06 unsupported device language falls back to English`() {
        assertEquals(Lang.EN, LocaleResolver.resolve(null, listOf("fr-FR"), supported))
        assertEquals(Lang.EN, LocaleResolver.resolve(null, emptyList(), supported))
        assertEquals(Lang.EN, LocaleResolver.resolve(null, listOf("ko-KR"), supported)) // LR-02: Korean users get English
    }

    /** v1.17.1 (LR-02): the app is for visitors — a Korean phone opens in English even though the Korean
     *  developer UI is in the language list; Korean is only shown when someone picks it in Profile. */
    @Test fun `LR-02 a Korean device opens in English even with the Korean developer UI supported`() {
        val all = listOf(Lang.EN, Lang.JA, Lang.ZH, Lang.ZH_TW, Lang.KO)
        assertEquals(Lang.EN, LocaleResolver.resolve(null, listOf("ko-KR"), all))
        assertEquals(Lang.EN, LocaleResolver.resolve(null, listOf("ko-KR", "en-US"), all))
        assertEquals(Lang.JA, LocaleResolver.resolve(null, listOf("ko-KR", "ja-JP"), all))
        assertEquals(Lang.KO, LocaleResolver.resolve(Lang.KO, listOf("en-US"), all), "picking Korean on purpose still works")
    }

    @Test fun `TC-I07 the user's choice wins over the device`() =
        assertEquals(Lang.EN, LocaleResolver.resolve(Lang.EN, listOf("ja-JP"), supported))

    @Test fun `an unsupported saved language is ignored`() =
        assertEquals(Lang.JA, LocaleResolver.resolve(Lang("de"), listOf("ja"), supported))

    private val seoul = ZoneId.of("Asia/Seoul")
    private fun at(h: Int, m: Int = 0, day: Int = 21, zone: ZoneId = seoul) = LocalDateTime.of(2026, 10, day, h, m).atZone(zone).toInstant().toEpochMilli()

    @Test fun `TC-R01 later today`() {
        val t = ReminderPolicy.nextTrigger(at(19), seoul, LocalTime.of(20, 0))
        assertEquals(LocalDateTime.of(2026, 10, 21, 20, 0), t.toLocalDateTime())
    }

    @Test fun `TC-R02 already past means tomorrow, exactly now also means tomorrow`() {
        assertEquals(LocalDate.of(2026, 10, 22), ReminderPolicy.nextTrigger(at(21), seoul, LocalTime.of(20, 0)).toLocalDate())
        assertEquals(LocalDate.of(2026, 10, 22), ReminderPolicy.nextTrigger(at(20), seoul, LocalTime.of(20, 0)).toLocalDate())
    }

    @Test fun `TC-R03 daylight saving gap moves forward, local time is kept across the change`() {
        val ny = ZoneId.of("America/New_York") // 2026-03-08 02:00 → 03:00
        val beforeGap = LocalDateTime.of(2026, 3, 8, 1, 0).atZone(ny).toInstant().toEpochMilli()
        val t = ReminderPolicy.nextTrigger(beforeGap, ny, LocalTime.of(2, 30))
        assertEquals(LocalTime.of(3, 30), t.toLocalTime())
        val dayBefore = LocalDateTime.of(2026, 3, 7, 21, 0).atZone(ny).toInstant().toEpochMilli()
        val next = ReminderPolicy.nextTrigger(dayBefore, ny, LocalTime.of(20, 0))
        assertEquals(LocalDateTime.of(2026, 3, 8, 20, 0), next.toLocalDateTime()) // 23h later in UTC, still 20:00 local
    }

    @Test fun `TC-V13 no reminder after today's session`() {
        val d = LocalDate.of(2026, 10, 21)
        assertFalse(ReminderPolicy.shouldNotify(d, d))
        assertTrue(ReminderPolicy.shouldNotify(d.minusDays(1), d))
        assertTrue(ReminderPolicy.shouldNotify(null, d))
    }
}
