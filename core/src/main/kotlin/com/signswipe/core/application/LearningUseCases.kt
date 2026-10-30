package com.signswipe.core.application

import com.signswipe.core.domain.learning.QueueBuilder
import com.signswipe.core.domain.learning.SessionEngine
import com.signswipe.core.domain.learning.StreakPolicy
import com.signswipe.core.domain.model.Answer
import com.signswipe.core.domain.model.Category
import com.signswipe.core.domain.model.Praise
import com.signswipe.core.domain.model.Session
import com.signswipe.core.domain.model.SessionMode
import com.signswipe.core.domain.model.SessionResult
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.port.AppFlagsRepository
import com.signswipe.core.port.Clock
import com.signswipe.core.port.ContentRepository
import com.signswipe.core.port.ProgressRepository
import com.signswipe.core.port.RandomSource
import com.signswipe.core.port.SessionRepository
import com.signswipe.core.port.StatsRepository
import com.signswipe.core.port.today

/** FR-35~37: build and save a new session. Returns null when there is nothing to study ("Nothing to study here yet"). */
class StartSession(
    private val content: ContentRepository,
    private val settings: SettingsSource,
    private val progress: ProgressRepository,
    private val sessions: SessionRepository,
    private val clock: Clock,
    random: RandomSource,
    private val lock: StateLock,
) {
    private val builder = QueueBuilder(random)

    suspend operator fun invoke(mode: SessionMode = SessionMode.Normal): Session? = lock.write {
        val s = settings.current()
        val queue = builder.build(mode, content.signs(), progress.loadAll(), s.topics, s.sessionSize, clock.nowMillis(), content.ageProfiles()[s.ageGroup]?.focus.orEmpty())
        if (queue.isEmpty()) return@write null
        Session(queue = queue).also { sessions.save(it) }
    }
}

/**
 * The running session, or null. A saved session that no longer matches the content is discarded.
 * A finished session is not "running" but is kept so [FinishSession] can still count it
 * (e.g. the app was closed while the last answer sheet was open).
 */
class GetActiveSession(private val content: ContentRepository, private val sessions: SessionRepository) {
    suspend operator fun invoke(): Session? {
        val s = sessions.load() ?: return null
        val known = content.signs().map { it.id }.toSet()
        val valid = s.queue.isNotEmpty() && s.queue.all { it.id in known }
        if (!valid) {
            sessions.save(null)
            return null
        }
        return if (s.isFinished) null else s
    }
}

data class AnswerOutcome(val session: Session, val answeredId: SignId, val praise: Praise?) {
    val finished: Boolean get() = session.isFinished
}

/** FR-32~34: apply a swipe and persist progress, stats and session right away. */
class AnswerCard(
    private val progress: ProgressRepository,
    private val stats: StatsRepository,
    private val sessions: SessionRepository,
    private val clock: Clock,
    private val lock: StateLock,
) {
    suspend operator fun invoke(answer: Answer): AnswerOutcome? = lock.write {
        val session = sessions.load() ?: return@write null
        val item = session.current ?: return@write null
        val all = progress.loadAll()
        val t = SessionEngine.answer(session, all[item.id] ?: com.signswipe.core.domain.model.CardProgress(), stats.load(), answer, clock.nowMillis(), clock.today())
        progress.saveAll(all + (item.id to t.progress))
        stats.save(t.stats)
        sessions.save(t.session)
        AnswerOutcome(t.session, item.id, t.praise)
    }
}

/** FR-24: peek (flip the top card). */
class PeekCard(private val sessions: SessionRepository, private val lock: StateLock) {
    suspend operator fun invoke(): Session? = lock.write {
        val s = sessions.load() ?: return@write null
        SessionEngine.flip(s).also { sessions.save(it) }
    }
}

/** FR-38: undo the last answer (one step). Returns null when there is nothing to undo. */
class UndoLastAnswer(
    private val progress: ProgressRepository,
    private val stats: StatsRepository,
    private val sessions: SessionRepository,
    private val lock: StateLock,
) {
    suspend operator fun invoke(): Session? = lock.write {
        val s = sessions.load() ?: return@write null
        val u = SessionEngine.undo(s, stats.load()) ?: return@write null
        progress.saveAll(progress.loadAll() + (u.id to u.progress))
        stats.save(u.stats)
        sessions.save(u.session)
        u.session
    }
}

/** FR-39: close the session, update the streak, return the result data. */
class FinishSession(
    private val stats: StatsRepository,
    private val sessions: SessionRepository,
    private val clock: Clock,
    private val lock: StateLock,
) {
    suspend operator fun invoke(): SessionResult? = lock.write {
        val s = sessions.load() ?: return@write null
        // Only a completed session counts toward the streak (a stray call must not end a running session).
        if (!s.isFinished) return@write null
        val (result, newStats) = StreakPolicy.finish(s, stats.load(), clock.today())
        stats.save(newStats)
        sessions.save(null)
        result
    }
}

/** FR-03/04: finish onboarding; topics empty or all = all topics. */
class CompleteOnboarding(private val settings: SettingsSource, private val flags: AppFlagsRepository, private val lock: StateLock) {
    suspend operator fun invoke(topics: Set<Category>?) = lock.write {
        if (topics != null) {
            val normalized = if (topics.size == Category.entries.size) emptySet() else topics
            settings.save(settings.current().copy(topics = normalized))
        }
        flags.save(flags.load().copy(onboardingDone = true))
    }
}
