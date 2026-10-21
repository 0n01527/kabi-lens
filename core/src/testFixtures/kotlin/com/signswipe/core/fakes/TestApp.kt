package com.signswipe.core.fakes

import com.signswipe.core.application.AnswerCard
import com.signswipe.core.application.CompleteOnboarding
import com.signswipe.core.application.FinishSession
import com.signswipe.core.application.GetHomeSummary
import com.signswipe.core.application.GetProgressStats
import com.signswipe.core.application.GetSavedSigns
import com.signswipe.core.application.GetSignDetail
import com.signswipe.core.application.ResetProgress
import com.signswipe.core.application.ToggleSaved
import com.signswipe.core.application.UpdateSettings
import com.signswipe.core.application.SyncLanguage
import com.signswipe.core.application.ShouldNotifyToday
import com.signswipe.core.application.GetActiveSession
import com.signswipe.core.application.PeekCard
import com.signswipe.core.application.SettingsSource
import com.signswipe.core.application.StartSession
import com.signswipe.core.application.StateLock
import com.signswipe.core.application.UndoLastAnswer
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Sign
import com.signswipe.core.port.RandomSource
import java.time.LocalDateTime

/** Wires the core use cases over fakes, like the app's AppContainer does over real adapters. */
class TestApp(
    signs: List<Sign> = TestSigns.many(20),
    val clock: FakeClock = FakeClock(LocalDateTime.of(2026, 10, 21, 9, 0)),
    val random: RandomSource = IdentityShuffle,
) {
    val content = FakeContentRepository(signs)
    val settingsRepo = InMemorySettingsRepository()
    val progressRepo = InMemoryProgressRepository()
    val statsRepo = InMemoryStatsRepository()
    val sessionRepo = InMemorySessionRepository()
    val flagsRepo = InMemoryAppFlagsRepository()
    val lock = StateLock()
    val settings = SettingsSource(settingsRepo) { Lang.EN }

    val startSession = StartSession(content, settings, progressRepo, sessionRepo, clock, random, lock)
    val activeSession = GetActiveSession(content, sessionRepo)
    val answer = AnswerCard(progressRepo, statsRepo, sessionRepo, clock, lock)
    val peek = PeekCard(sessionRepo, lock)
    val undo = UndoLastAnswer(progressRepo, statsRepo, sessionRepo, lock)
    val finish = FinishSession(statsRepo, sessionRepo, clock, lock)
    val completeOnboarding = CompleteOnboarding(settings, flagsRepo, lock)
    val homeSummary = GetHomeSummary(content, progressRepo, statsRepo, settings, activeSession, clock, random)
    val progressStats = GetProgressStats(content, progressRepo, statsRepo, clock)
    val savedSigns = GetSavedSigns(content, progressRepo)
    val signDetail = GetSignDetail(content, progressRepo, clock)
    val toggleSaved = ToggleSaved(progressRepo, clock, lock)
    val resetProgress = ResetProgress(progressRepo, statsRepo, sessionRepo, lock)
    val reminders = FakeReminderScheduler()
    val appLocale = FakeAppLocale()
    val updateSettings = UpdateSettings(settings, content, reminders, appLocale, lock)
    val syncLanguage = SyncLanguage(settings, { settingsRepo.value != null }, content, appLocale, lock)
    val shouldNotifyToday = ShouldNotifyToday(statsRepo, clock)
    val runDailyReminder = com.signswipe.core.application.RunDailyReminder(settings, statsRepo, clock, reminders)
}
