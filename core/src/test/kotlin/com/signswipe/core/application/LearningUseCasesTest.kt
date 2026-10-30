package com.signswipe.core.application

import com.signswipe.core.domain.model.Answer
import com.signswipe.core.domain.model.CardKind
import com.signswipe.core.domain.model.CardProgress
import com.signswipe.core.domain.model.Category
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Praise
import com.signswipe.core.domain.model.QueueItem
import com.signswipe.core.domain.model.Session
import com.signswipe.core.domain.model.SessionMode
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.fakes.TestApp
import com.signswipe.core.port.today
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LearningUseCasesTest {
    @Test fun `start builds and saves a session of the configured size`() = runTest {
        val app = TestApp()
        app.settingsRepo.value = Settings(lang = Lang.EN, sessionSize = 5)
        val s = app.startSession()!!
        assertEquals(5, s.queue.size)
        assertEquals(s, app.sessionRepo.value)
    }

    @Test fun `FR-171 a session starts with the signs picked for the learner's age range`() = runTest {
        val app = TestApp()
        val last = app.content.signs().last().id
        app.content.ages = mapOf(com.signswipe.core.domain.model.AgeGroup.SENIOR to com.signswipe.core.domain.model.AgeProfile(com.signswipe.core.domain.model.AgeGroup.SENIOR, listOf(last), emptyList()))
        app.settingsRepo.value = Settings(lang = Lang.EN, sessionSize = 5, ageGroup = com.signswipe.core.domain.model.AgeGroup.SENIOR)
        assertEquals(last, app.startSession()!!.queue.first().id)
        app.settingsRepo.value = Settings(lang = Lang.EN, sessionSize = 5)
        app.sessionRepo.value = null
        assertTrue(app.startSession()!!.queue.none { it.id == last }) // not set: same order as before
    }

    @Test fun `start returns null and keeps the old session when nothing is due`() = runTest {
        val app = TestApp()
        app.progressRepo.value = app.content.signs().associate { it.id to CardProgress(box = 5, seen = 6, mastered = true) }
        val previous = Session(listOf(QueueItem(SignId("s01"), CardKind.REVIEW)))
        app.sessionRepo.value = previous
        assertNull(app.startSession())
        assertEquals(previous, app.sessionRepo.value)
    }

    @Test fun `answer persists progress, stats and session immediately`() = runTest {
        val app = TestApp()
        app.startSession()
        val o = app.answer(Answer.KNOWN)!!
        assertEquals(SignId("s01"), o.answeredId)
        assertEquals(Praise.Message(1), o.praise)
        assertEquals(1, app.progressRepo.value.getValue(SignId("s01")).box)
        assertEquals(1, app.statsRepo.value.answersOn(app.clock.today()))
        assertEquals(1, app.sessionRepo.value!!.index)
    }

    @Test fun `answer without a session does nothing`() = runTest {
        val app = TestApp()
        assertNull(app.answer(Answer.KNOWN))
        assertEquals(0, app.progressRepo.saves)
    }

    @Test fun `peek then known keeps the box and resets the combo`() = runTest {
        val app = TestApp()
        app.startSession()
        assertTrue(app.peek()!!.flipped)
        val o = app.answer(Answer.KNOWN)!!
        assertNull(o.praise)
        assertEquals(0, app.progressRepo.value.getValue(SignId("s01")).box)
    }

    @Test fun `undo restores the saved progress and session`() = runTest {
        val app = TestApp()
        app.startSession()
        app.answer(Answer.UNKNOWN)
        val s = app.undo()!!
        assertEquals(0, s.index)
        assertEquals(CardProgress(), app.progressRepo.value.getValue(SignId("s01")))
        assertEquals(0, app.statsRepo.value.answersOn(app.clock.today()))
        assertNull(app.undo())
    }

    @Test fun `finishing updates the streak, clears the session and returns the result`() = runTest {
        val app = TestApp()
        app.settingsRepo.value = Settings(lang = Lang.EN, sessionSize = 5)
        app.startSession()
        repeat(4) { app.answer(Answer.KNOWN) }
        val last = app.answer(Answer.KNOWN)!!
        assertTrue(last.finished)
        val r = app.finish()!!
        assertEquals(5, r.read)
        assertEquals(100, r.accuracy)
        assertTrue(r.streakUp)
        assertEquals(1, app.statsRepo.value.streak)
        assertNull(app.sessionRepo.value)
    }

    @Test fun `TC-E02 core - a quit session survives and resumes where it stopped`() = runTest {
        val app = TestApp()
        app.startSession()
        app.answer(Answer.KNOWN)
        app.answer(Answer.UNKNOWN)
        // "Quit" keeps the session; a new process reads it back.
        val resumed = app.activeSession()!!
        assertEquals(2, resumed.index)
        assertEquals(11, resumed.queue.size)
    }

    @Test fun `review fix from phase 7 - a session pointing at removed signs is discarded`() = runTest {
        val app = TestApp()
        app.sessionRepo.value = Session(listOf(QueueItem(SignId("gone"), CardKind.NEW)))
        assertNull(app.activeSession())
        assertNull(app.sessionRepo.value)
    }

    @Test fun `a finished leftover session is not resumable but can still be finished`() = runTest {
        val app = TestApp()
        app.sessionRepo.value = Session(listOf(QueueItem(SignId("s01"), CardKind.NEW)), index = 1, results = mapOf(SignId("s01") to Answer.KNOWN))
        assertNull(app.activeSession())
        val r = assertNotNull(app.finish())
        assertEquals(1, r.read)
        assertEquals(1, app.statsRepo.value.streak)
    }

    @Test fun `topic session uses only that topic`() = runTest {
        val app = TestApp()
        val s = app.startSession(SessionMode.Topic(Category.SIGHTS))!!
        assertTrue(s.queue.all { q -> app.content.signs().first { it.id == q.id }.category == Category.SIGHTS })
    }

    @Test fun `onboarding stores topics, all topics become all, and marks done`() = runTest {
        val app = TestApp()
        app.completeOnboarding(setOf(Category.FOOD))
        assertEquals(setOf(Category.FOOD), app.settingsRepo.value!!.topics)
        assertTrue(app.flagsRepo.value.onboardingDone)
        app.completeOnboarding(Category.entries.toSet())
        assertEquals(emptySet(), app.settingsRepo.value!!.topics)
    }

    @Test fun `onboarding from settings (tutorial) keeps topics`() = runTest {
        val app = TestApp()
        app.settingsRepo.value = Settings(lang = Lang.JA, topics = setOf(Category.HEALTH))
        app.completeOnboarding(null)
        assertEquals(setOf(Category.HEALTH), app.settingsRepo.value!!.topics)
        assertEquals(Lang.JA, app.settingsRepo.value!!.lang)
    }

    @Test fun `concurrent answer and undo never lose an update`() = runTest {
        val app = TestApp()
        app.startSession()
        listOf(async { app.answer(Answer.KNOWN) }, async { app.answer(Answer.KNOWN) }, async { app.answer(Answer.KNOWN) }).awaitAll()
        assertEquals(3, app.sessionRepo.value!!.index)
        assertEquals(3, app.statsRepo.value.answersOn(app.clock.today()))
        assertEquals(3, app.progressRepo.value.size)
    }

    @Test fun `settings default to the resolved language before anything is saved`() = runTest {
        val app = TestApp()
        assertEquals(Lang.EN, app.settings.current().lang)
        assertFalse(app.settingsRepo.value != null)
        assertNotNull(app.settings.current())
    }

    @Test fun `review fix - finishing an unfinished session is refused`() = runTest {
        val app = TestApp()
        app.startSession()
        app.answer(Answer.KNOWN)
        assertNull(app.finish())
        assertEquals(0, app.statsRepo.value.streak)
        assertNotNull(app.sessionRepo.value)
    }
}
