package com.signswipe.app.di

import android.content.Context
import com.signswipe.app.adapter.content.AssetContentRepository
import com.signswipe.app.adapter.image.AssetImageLoader
import com.signswipe.app.adapter.platform.AppCompatAppLocale
import com.signswipe.app.adapter.store.JsonAppFlagsRepository
import com.signswipe.app.adapter.store.JsonFileStore
import com.signswipe.app.adapter.store.JsonProgressRepository
import com.signswipe.app.adapter.store.JsonSessionRepository
import com.signswipe.app.adapter.store.JsonSettingsRepository
import com.signswipe.app.adapter.store.JsonStatsRepository
import com.signswipe.app.adapter.system.KotlinRandomSource
import com.signswipe.app.adapter.system.SystemClockAdapter
import com.signswipe.core.application.AnswerCard
import com.signswipe.core.application.CompleteOnboarding
import com.signswipe.core.application.FinishSession
import com.signswipe.core.application.GetActiveSession
import com.signswipe.core.application.GetHomeSummary
import com.signswipe.core.application.GetProgressStats
import com.signswipe.core.application.GetSavedSigns
import com.signswipe.core.application.GetSignDetail
import com.signswipe.core.application.PeekCard
import com.signswipe.core.application.ResetProgress
import com.signswipe.core.application.SettingsSource
import com.signswipe.core.application.ShouldNotifyToday
import com.signswipe.core.application.StartSession
import com.signswipe.core.application.StateLock
import com.signswipe.core.application.SyncLanguage
import com.signswipe.core.application.ToggleSaved
import com.signswipe.core.application.UndoLastAnswer
import com.signswipe.core.application.UpdateSettings
import com.signswipe.core.domain.l10n.LocaleResolver
import com.signswipe.core.port.AppFlagsRepository
import com.signswipe.core.port.AppLocale
import com.signswipe.core.port.Clock
import com.signswipe.core.port.ContentRepository
import com.signswipe.core.port.ProgressRepository
import com.signswipe.core.port.RandomSource
import com.signswipe.core.port.ReminderScheduler
import com.signswipe.core.port.SessionRepository
import com.signswipe.core.port.SettingsRepository
import com.signswipe.core.port.StatsRepository
import java.io.File
import java.time.LocalTime

/** Replaces individual ports in tests (DESIGN §3.1). */
data class Overrides(
    val content: ContentRepository? = null,
    val clock: Clock? = null,
    val random: RandomSource? = null,
    val settings: SettingsRepository? = null,
    val progress: ProgressRepository? = null,
    val stats: StatsRepository? = null,
    val session: SessionRepository? = null,
    val flags: AppFlagsRepository? = null,
    val appLocale: AppLocale? = null,
    val reminders: ReminderScheduler? = null,
    val splashMillis: Long? = null,
    val feedback: com.signswipe.core.port.Feedback? = null,
    val voices: com.signswipe.core.port.VoiceCatalog? = null,
    val clips: com.signswipe.core.port.ClipPlayer? = null,
    val tts: com.signswipe.core.port.DeviceTts? = null,
    val textReader: com.signswipe.app.adapter.ocr.TextReader? = null,
    val explainer: com.signswipe.core.port.SignExplainer? = null,
    val aiKeys: com.signswipe.core.port.AiKeyStore? = null,
    val aiUsage: com.signswipe.core.port.AiUsageRepository? = null,
)

/**
 * Composition root: the only place that creates adapters and wires use cases (constructor injection everywhere else).
 */
class AppContainer(context: Context, private val o: Overrides = Overrides()) {
    private val app = context.applicationContext

    val devClock = com.signswipe.app.adapter.system.DevClock(SystemClockAdapter())
    val clock: Clock = o.clock ?: devClock
    val random: RandomSource = o.random ?: KotlinRandomSource()
    val content: ContentRepository by lazy { o.content ?: AssetContentRepository(app.assets) }
    private val store by lazy { JsonFileStore(File(app.filesDir, "state")) }
    val settingsRepo: SettingsRepository by lazy { o.settings ?: JsonSettingsRepository(store) }
    val progressRepo: ProgressRepository by lazy { o.progress ?: JsonProgressRepository(store) }
    val statsRepo: StatsRepository by lazy { o.stats ?: JsonStatsRepository(store) }
    val sessionRepo: SessionRepository by lazy { o.session ?: JsonSessionRepository(store) }
    val flagsRepo: AppFlagsRepository by lazy { o.flags ?: JsonAppFlagsRepository(store) }
    val appLocale: AppLocale by lazy { o.appLocale ?: AppCompatAppLocale() }
    val reminders: ReminderScheduler by lazy { o.reminders ?: com.signswipe.app.adapter.reminder.WorkManagerReminderScheduler(app, clock) }
    val notifier by lazy { com.signswipe.app.adapter.reminder.ReminderNotifier(app) }
    val splashMillis: Long = o.splashMillis ?: 1_000L
    val feedback: com.signswipe.core.port.Feedback by lazy { o.feedback ?: com.signswipe.app.adapter.platform.AndroidFeedback(app) }
    private val assetVoices by lazy { com.signswipe.app.adapter.audio.AssetVoiceCatalog(app.assets) }
    val voices: com.signswipe.core.port.VoiceCatalog by lazy { o.voices ?: assetVoices }
    val clips: com.signswipe.core.port.ClipPlayer by lazy { o.clips ?: com.signswipe.app.adapter.audio.MediaPlayerClipPlayer(app.assets, assetVoices) }
    val tts: com.signswipe.core.port.DeviceTts by lazy { o.tts ?: com.signswipe.app.adapter.audio.AndroidDeviceTts(app) }
    val lock = StateLock()
    val images by lazy { AssetImageLoader(app.assets) }
    val lastResult = com.signswipe.app.ui.session.LastResult()

    val settings by lazy {
        SettingsSource(settingsRepo) { LocaleResolver.resolve(null, appLocale.deviceLanguageTags(), content.languages()) }
    }
    val activeSession by lazy { GetActiveSession(content, sessionRepo) }
    val startSession by lazy { StartSession(content, settings, progressRepo, sessionRepo, clock, random, lock) }
    val answerCard by lazy { AnswerCard(progressRepo, statsRepo, sessionRepo, clock, lock) }
    val peekCard by lazy { PeekCard(sessionRepo, lock) }
    val undo by lazy { UndoLastAnswer(progressRepo, statsRepo, sessionRepo, lock) }
    val finishSession by lazy { FinishSession(statsRepo, sessionRepo, clock, lock) }
    val completeOnboarding by lazy { CompleteOnboarding(settings, flagsRepo, lock) }
    val homeSummary by lazy { GetHomeSummary(content, progressRepo, statsRepo, settings, activeSession, clock, random) }
    val progressStats by lazy { GetProgressStats(content, progressRepo, statsRepo, clock) }
    val savedSigns by lazy { GetSavedSigns(content, progressRepo) }
    // v1.10 FR-180~182: "Ask AI" for signs the on-device reader could not match
    val explainer: com.signswipe.core.port.SignExplainer by lazy { o.explainer ?: com.signswipe.app.adapter.ai.GeminiSignExplainer() }
    val aiKeys: com.signswipe.core.port.AiKeyStore by lazy { o.aiKeys ?: com.signswipe.app.adapter.ai.KeystoreAiKeyStore(app) }
    val aiUsage: com.signswipe.core.port.AiUsageRepository by lazy { o.aiUsage ?: com.signswipe.app.adapter.store.JsonAiUsageRepository(store) }
    val explainWithAi by lazy { com.signswipe.core.application.ExplainWithAi(explainer, aiKeys, aiUsage, clock, lock, content) }
    val aiStatus by lazy { com.signswipe.core.application.GetAiStatus(aiKeys, aiUsage, clock) }
    val updateAiKey by lazy { com.signswipe.core.application.UpdateAiKey(aiKeys) }
    /** v1.15 FR-201: seasonal touches. [seasonDecor] is what the UI decorates with (null = off), refreshed after settings change. */
    val seasonalPicks by lazy { com.signswipe.core.application.GetSeasonalPicks(content, settings, clock) }
    val seasonDecor = kotlinx.coroutines.flow.MutableStateFlow<com.signswipe.core.domain.model.Season?>(null)
    suspend fun refreshSeason() { seasonDecor.value = seasonalPicks.decor() }
    val ageRecommendation by lazy { com.signswipe.core.application.GetAgeRecommendation(content, settings) }
    val signDetail by lazy { GetSignDetail(content, progressRepo, clock) }
    val toggleSaved by lazy { ToggleSaved(progressRepo, clock, lock) }
    val resetProgress by lazy { ResetProgress(progressRepo, statsRepo, sessionRepo, lock) }
    val updateSettings by lazy { UpdateSettings(settings, content, reminders, appLocale, lock) }
    val syncLanguage by lazy { SyncLanguage(settings, { settingsRepo.load() != null }, content, appLocale, lock) }
    val pronounce by lazy { com.signswipe.core.application.Pronounce(settings, voices, clips, tts, flagsRepo, lock) }
    val runDailyReminder by lazy { com.signswipe.core.application.RunDailyReminder(settings, statsRepo, clock, reminders) }
    val loadSampleProgress by lazy { com.signswipe.core.application.LoadSampleProgress(content, progressRepo, statsRepo, sessionRepo, flagsRepo, clock, lock) }
    val shouldNotifyToday by lazy { ShouldNotifyToday(statsRepo, clock) }
    /** v1.5 FR-140: camera sign reader (on-device OCR) and the matcher against the bundled signs. */
    val textReader: com.signswipe.app.adapter.ocr.TextReader by lazy { o.textReader ?: com.signswipe.app.adapter.ocr.MlKitTextReader() }
    val matchScan by lazy { com.signswipe.core.application.MatchScannedText(content) }
}
