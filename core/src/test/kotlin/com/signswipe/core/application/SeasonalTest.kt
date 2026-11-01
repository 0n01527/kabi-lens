package com.signswipe.core.application

import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Season
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.fakes.FakeClock
import com.signswipe.core.fakes.FakeContentRepository
import com.signswipe.core.fakes.InMemorySettingsRepository
import com.signswipe.core.fakes.TestSigns
import kotlinx.coroutines.test.runTest
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SeasonalTest {
    @Test fun `FR-201 Korea's seasons by month - Mar-May spring, Jun-Aug summer, Sep-Nov autumn, Dec-Feb winter`() {
        val byMonth = (1..12).map { Season.of(LocalDate.of(2026, it, 15)) }
        assertEquals(
            listOf(Season.WINTER, Season.WINTER, Season.SPRING, Season.SPRING, Season.SPRING, Season.SUMMER,
                Season.SUMMER, Season.SUMMER, Season.AUTUMN, Season.AUTUMN, Season.AUTUMN, Season.WINTER),
            byMonth,
        )
        assertEquals(Season.AUTUMN, Season.fromKey("autumn"))
        assertNull(Season.fromKey("fall"))
    }

    @Test fun `FR-201 seasonal touches are on by default`() {
        assertTrue(Settings(lang = Lang.EN).seasonal)
    }

    @Test fun `FR-201 the picks follow today's season, skip unknown ids, and vanish when turned off`() = runTest {
        val signs = TestSigns.many(4)
        val content = FakeContentRepository(signs)
        content.seasons = mapOf(
            Season.AUTUMN to listOf(signs[2].id, SignId("gone"), signs[0].id),
            Season.WINTER to listOf(signs[1].id),
        )
        val repo = InMemorySettingsRepository()
        val settings = SettingsSource(repo) { Lang.EN }
        val clock = FakeClock(LocalDateTime.of(2026, 11, 1, 9, 0))
        val get = GetSeasonalPicks(content, settings, clock)
        val autumn = get()!!
        assertEquals(Season.AUTUMN, autumn.season)
        assertEquals(listOf(signs[2].id, signs[0].id), autumn.signIds)
        assertEquals(Season.AUTUMN, get.decor())

        clock.advanceDays(40) // Dec 11
        assertEquals(Season.WINTER, get()!!.season)

        clock.advanceDays(100) // Mar: no spring signs bundled -> no row, but Kabi still dresses up
        assertNull(get())
        assertEquals(Season.SPRING, get.decor())

        repo.value = Settings(lang = Lang.EN, seasonal = false)
        assertNull(get())
        assertNull(get.decor())
    }

    @Test fun `FR-201 the seasonal toggle is saved`() = runTest {
        val app = com.signswipe.core.fakes.TestApp()
        app.updateSettings(SettingsChange.Seasonal(false))
        assertEquals(false, app.settingsRepo.value?.seasonal)
        app.updateSettings(SettingsChange.Seasonal(true))
        assertEquals(true, app.settingsRepo.value?.seasonal)
    }
}
