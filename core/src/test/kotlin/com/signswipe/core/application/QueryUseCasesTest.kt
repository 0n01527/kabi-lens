package com.signswipe.core.application

import com.signswipe.core.domain.model.Answer
import com.signswipe.core.domain.model.CardProgress
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.domain.model.Stats
import com.signswipe.core.domain.stats.HeroMode
import com.signswipe.core.domain.stats.SavedSort
import com.signswipe.core.fakes.TestApp
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QueryUseCasesTest {
    @Test fun `TC-V07 toggling saved twice and savedAt updates`() = runTest {
        val app = TestApp()
        assertTrue(app.toggleSaved(SignId("s01")))
        app.clock.advanceMillis(5)
        assertFalse(app.toggleSaved(SignId("s01")))
        assertEquals(app.clock.millis, app.progressRepo.value.getValue(SignId("s01")).savedAt)
    }

    @Test fun `TC-V10 reset clears learning but keeps saved signs`() = runTest {
        val app = TestApp()
        app.startSession()
        app.answer(Answer.KNOWN)
        app.toggleSaved(SignId("s01"))
        app.statsRepo.value = Stats(streak = 4, sessions = 3)
        app.resetProgress()
        val p = app.progressRepo.value.getValue(SignId("s01"))
        assertEquals(CardProgress(saved = true, savedAt = p.savedAt), p)
        assertEquals(Stats(), app.statsRepo.value)
        assertNull(app.sessionRepo.value)
        assertEquals(1, app.progressRepo.value.size)
    }

    @Test fun `home summary reflects a running session`() = runTest {
        val app = TestApp()
        app.startSession()
        app.answer(Answer.KNOWN)
        assertEquals(HeroMode.Continue(9), app.homeSummary().hero)
    }

    @Test fun `saved list and detail come from stored progress`() = runTest {
        val app = TestApp()
        app.toggleSaved(SignId("s02"))
        assertEquals(listOf("s02"), app.savedSigns(null, SavedSort.RECENT).items.map { it.id.value })
        assertEquals(true, app.signDetail(SignId("s02"))!!.progress.saved)
        assertNull(app.signDetail(SignId("nope")))
    }

    @Test fun `progress stats are empty before studying`() = runTest {
        assertTrue(TestApp().progressStats().isEmpty)
    }
}
