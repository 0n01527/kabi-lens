package com.signswipe.core.fakes

import com.signswipe.core.domain.model.Answer
import com.signswipe.core.domain.model.AppFlags
import com.signswipe.core.domain.model.CardKind
import com.signswipe.core.domain.model.CardProgress
import com.signswipe.core.domain.model.Category
import com.signswipe.core.domain.model.EnterFrom
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.QueueItem
import com.signswipe.core.domain.model.Session
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.domain.model.Stats
import com.signswipe.core.domain.model.UndoRecord
import com.signswipe.core.domain.model.Voice
import com.signswipe.core.port.AppFlagsRepository
import com.signswipe.core.port.ProgressRepository
import com.signswipe.core.port.SessionRepository
import com.signswipe.core.port.SettingsRepository
import com.signswipe.core.port.StatsRepository
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Contract every state-repository implementation must satisfy (DESIGN §7.1).
 * Run it against the in-memory fakes (core) and the JSON adapters (app) so fakes never drift from reality.
 */
abstract class StateRepositoriesContract {
    abstract fun settings(): SettingsRepository
    abstract fun progress(): ProgressRepository
    abstract fun stats(): StatsRepository
    abstract fun session(): SessionRepository
    abstract fun flags(): AppFlagsRepository

    /** Re-creates the repositories over the same storage (simulates an app restart). */
    open fun reopen() {}

    companion object Samples {
        val day: LocalDate = LocalDate.of(2026, 10, 21)
        val settings = Settings(
            lang = Lang.JA, sessionSize = 15, highlight = false, showReading = false, topics = setOf(Category.FOOD, Category.SIGHTS),
            sound = false, autoPlay = false, voice = Voice.GEMINI, rate = 0.5f, reminder = true, reminderTime = LocalTime.of(8, 0),
            ageGroup = com.signswipe.core.domain.model.AgeGroup.SENIOR, // v1.9: the age range survives a restart
        )
        val progress = mapOf(
            SignId("s01") to CardProgress(box = 3, next = 1_800_000_000_123L, seen = 4, known = 3, unknown = 1, saved = true, savedAt = 99),
            SignId("s02") to CardProgress(box = 5, next = 7, seen = 6, known = 6, mastered = true),
        )
        val stats = Stats(streak = 4, lastDoneDay = day, sessions = 9, days = mapOf(day to 12, day.minusDays(1) to 3), doneDays = setOf(day, day.minusDays(1)))
        val session = Session(
            queue = listOf(QueueItem(SignId("s01"), CardKind.REVIEW), QueueItem(SignId("s02"), CardKind.NEW), QueueItem(SignId("s01"), CardKind.AGAIN)),
            index = 1, flipped = true, results = mapOf(SignId("s01") to Answer.UNKNOWN), seenCount = mapOf(SignId("s01") to 1),
            missed = listOf(SignId("s01")), mastered = emptyList(),
            last = UndoRecord(0, SignId("s01"), CardProgress(box = 2, seen = 3), 2, null, true, false, day, Answer.UNKNOWN, 1, 2),
            hintsLeft = 2, combo = 0, best = 2, enterFrom = EnterFrom.LEFT,
        )
    }

    @Test fun `TC-A01 empty storage gives defaults`() = runTest {
        assertNull(settings().load())
        assertEquals(emptyMap(), progress().loadAll())
        assertEquals(Stats(), stats().load())
        assertNull(session().load())
        assertEquals(AppFlags(), flags().load())
    }

    @Test fun `TC-A02 every field round-trips`() = runTest {
        settings().save(Samples.settings)
        progress().saveAll(Samples.progress)
        stats().save(Samples.stats)
        session().save(Samples.session)
        flags().save(AppFlags(onboardingDone = true, ttsWarned = true))
        reopen()
        assertEquals(Samples.settings, settings().load())
        assertEquals(Samples.progress, progress().loadAll())
        assertEquals(Samples.stats, stats().load())
        assertEquals(Samples.session, session().load())
        assertEquals(AppFlags(onboardingDone = true, ttsWarned = true), flags().load())
    }

    @Test fun `saving null deletes the session`() = runTest {
        session().save(Samples.session)
        session().save(null)
        reopen()
        assertNull(session().load())
    }

    @Test fun `later saves replace earlier ones`() = runTest {
        stats().save(Samples.stats)
        stats().save(Stats(streak = 1))
        reopen()
        assertEquals(Stats(streak = 1), stats().load())
    }
}
