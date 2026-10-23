package com.signswipe.core.domain.dev

import com.signswipe.core.application.LoadSampleProgress
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.fakes.TestApp
import com.signswipe.core.port.today
import kotlinx.coroutines.test.runTest
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SampleProgressTest {
    @Test fun `FR-124 same data as the prototype tool`() {
        val ids = ((1..20).map { "s%02d".format(it) } + (141..157).map { "s$it" }).map(::SignId).toSet()
        val s = SampleProgress.build(1_792_540_800_000, ZoneId.of("Asia/Seoul"), ids)
        assertEquals(9, s.progress.size)
        assertEquals(2, s.progress.values.count { it.mastered })
        assertEquals(5, s.progress.values.count { it.saved })
        assertEquals(4, s.stats.streak)
        assertEquals(4, s.stats.doneDays.size)
    }

    @Test fun `unknown sign ids are skipped`() {
        val s = SampleProgress.build(0, ZoneId.of("UTC"), setOf(SignId("s01")))
        assertEquals(setOf(SignId("s01")), s.progress.keys)
    }

    @Test fun `loading replaces state, drops the running session and skips onboarding`() = runTest {
        val app = TestApp()
        app.startSession()
        LoadSampleProgress(app.content, app.progressRepo, app.statsRepo, app.sessionRepo, app.flagsRepo, app.clock, app.lock)()
        assertNull(app.sessionRepo.value)
        assertTrue(app.flagsRepo.load().onboardingDone)
        assertEquals(app.clock.today().minusDays(1), app.statsRepo.value.lastDoneDay)
    }
}
