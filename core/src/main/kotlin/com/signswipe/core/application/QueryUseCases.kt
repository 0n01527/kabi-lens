package com.signswipe.core.application

import com.signswipe.core.domain.model.CardProgress
import com.signswipe.core.domain.model.Category
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.domain.model.Stats
import com.signswipe.core.domain.stats.HomeSummary
import com.signswipe.core.domain.stats.HomeSummaryCalculator
import com.signswipe.core.domain.stats.ProgressCalculator
import com.signswipe.core.domain.stats.ProgressStats
import com.signswipe.core.domain.stats.SavedList
import com.signswipe.core.domain.stats.SavedQuery
import com.signswipe.core.domain.stats.SavedSort
import com.signswipe.core.domain.stats.SignDetail
import com.signswipe.core.domain.stats.SignDetailCalculator
import com.signswipe.core.port.Clock
import com.signswipe.core.port.ContentRepository
import com.signswipe.core.port.ProgressRepository
import com.signswipe.core.port.RandomSource
import com.signswipe.core.port.SessionRepository
import com.signswipe.core.port.StatsRepository
import com.signswipe.core.port.today

class GetHomeSummary(
    private val content: ContentRepository,
    private val progress: ProgressRepository,
    private val stats: StatsRepository,
    private val settings: SettingsSource,
    private val activeSession: GetActiveSession,
    private val clock: Clock,
    private val random: RandomSource,
) {
    suspend operator fun invoke(): HomeSummary = HomeSummaryCalculator.compute(
        content.signs(), progress.loadAll(), stats.load(), settings.current(), activeSession(), clock.nowMillis(), clock.today(), random,
    )
}

class GetProgressStats(
    private val content: ContentRepository,
    private val progress: ProgressRepository,
    private val stats: StatsRepository,
    private val clock: Clock,
) {
    /** v1.11: month = the calendar page to show (null = this month). */
    suspend operator fun invoke(month: java.time.YearMonth? = null): ProgressStats {
        val today = clock.today()
        return ProgressCalculator.compute(content.signs(), progress.loadAll(), stats.load(), today, month ?: java.time.YearMonth.from(today))
    }
}

class GetSavedSigns(private val content: ContentRepository, private val progress: ProgressRepository) {
    suspend operator fun invoke(filter: Category?, sort: SavedSort): SavedList = SavedQuery.query(content.signs(), progress.loadAll(), filter, sort)
}

class GetSignDetail(private val content: ContentRepository, private val progress: ProgressRepository, private val clock: Clock) {
    suspend operator fun invoke(id: SignId): SignDetail? {
        val sign = content.signs().firstOrNull { it.id == id } ?: return null
        return SignDetailCalculator.compute(sign, progress.loadAll()[id], clock.nowMillis(), clock.zone())
    }
}

/** FR-41/63: toggle ☆. Returns the new saved state. */
class ToggleSaved(private val progress: ProgressRepository, private val clock: Clock, private val lock: StateLock) {
    suspend operator fun invoke(id: SignId): Boolean = lock.write {
        val all = progress.loadAll()
        val p = all[id] ?: CardProgress()
        val updated = p.copy(saved = !p.saved, savedAt = clock.nowMillis())
        progress.saveAll(all + (id to updated))
        updated.saved
    }
}

/** FR-93: wipe learning state, stats and the running session; keep ☆ saved signs. */
class ResetProgress(
    private val progress: ProgressRepository,
    private val stats: StatsRepository,
    private val sessions: SessionRepository,
    private val lock: StateLock,
) {
    suspend operator fun invoke() = lock.write {
        val kept = progress.loadAll().filterValues { it.saved }.mapValues { CardProgress(saved = true, savedAt = it.value.savedAt) }
        progress.saveAll(kept)
        stats.save(Stats())
        sessions.save(null)
    }
}

/** FR-124 (debug builds only): replace the learning state with the prototype's sample and skip onboarding. */
class LoadSampleProgress(
    private val content: ContentRepository,
    private val progress: ProgressRepository,
    private val stats: StatsRepository,
    private val sessions: SessionRepository,
    private val flags: com.signswipe.core.port.AppFlagsRepository,
    private val clock: Clock,
    private val lock: StateLock,
) {
    suspend operator fun invoke() = lock.write {
        val sample = com.signswipe.core.domain.dev.SampleProgress.build(clock.nowMillis(), clock.zone(), content.signs().map { it.id }.toSet())
        progress.saveAll(sample.progress)
        stats.save(sample.stats)
        sessions.save(null)
        flags.save(flags.load().copy(onboardingDone = true))
    }
}

/** v1.5 FR-140: OCR lines from a street photo → the bundled signs they show (best first, up to 3). */
class MatchScannedText(private val content: ContentRepository) {
    operator fun invoke(lines: List<String>): com.signswipe.core.domain.scan.ScanOutcome {
        val clean = lines.map { it.trim() }.filter { it.isNotEmpty() }
        return com.signswipe.core.domain.scan.ScanOutcome(clean, com.signswipe.core.domain.scan.SignMatcher.match(clean, content.signs()))
    }
}

/** v1.9 (FR-172): the learner's age range and the courses recommended for it, in the profile's order. */
data class AgeRecommendation(val group: com.signswipe.core.domain.model.AgeGroup, val courses: List<com.signswipe.core.domain.model.Course>)

class GetAgeRecommendation(private val content: ContentRepository, private val settings: SettingsSource) {
    /** Null when no range is set (or it has no profile): the home screen then looks exactly as before. */
    suspend operator fun invoke(): AgeRecommendation? {
        val group = settings.current().ageGroup
        val profile = content.ageProfiles()[group] ?: return null
        val byId = content.courses().associateBy { it.id }
        return AgeRecommendation(group, profile.courseIds.mapNotNull { byId[it] }).takeIf { it.courses.isNotEmpty() }
    }
}

/** v1.15 FR-201: this season's signs for the home row. */
data class SeasonalPicks(val season: com.signswipe.core.domain.model.Season, val signIds: List<SignId>)

/** v1.15 FR-201: the current season when seasonal touches are on (null when off), and its signs. */
class GetSeasonalPicks(private val content: ContentRepository, private val settings: SettingsSource, private val clock: Clock) {
    /** The season to decorate with, or null when the learner turned seasonal touches off. */
    suspend fun decor(): com.signswipe.core.domain.model.Season? =
        if (settings.current().seasonal) com.signswipe.core.domain.model.Season.of(clock.today()) else null

    /** Null when off or when the season has no bundled signs: the home screen then looks as before. */
    suspend operator fun invoke(): SeasonalPicks? {
        val season = decor() ?: return null
        val known = content.signs().map { it.id }.toSet()
        val ids = content.seasonalPicks()[season].orEmpty().filter { it in known }
        return SeasonalPicks(season, ids).takeIf { ids.isNotEmpty() }
    }
}

