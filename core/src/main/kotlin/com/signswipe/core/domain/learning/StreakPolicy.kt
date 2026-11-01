package com.signswipe.core.domain.learning

import com.signswipe.core.domain.model.Answer
import com.signswipe.core.domain.model.Session
import com.signswipe.core.domain.model.SessionResult
import com.signswipe.core.domain.model.Stats
import java.time.LocalDate

/** FR-39: streak and session counters when a session finishes. Port of the prototype's `finishSession`. */
object StreakPolicy {
    data class Completion(val stats: Stats, val streakUp: Boolean)

    fun complete(stats: Stats, today: LocalDate): Completion {
        val first = stats.lastDoneDay != today
        var s = stats.copy(sessions = stats.sessions + 1)
        if (first) {
            val streak = if (stats.lastDoneDay == today.minusDays(1)) stats.streak + 1 else 1
            s = s.copy(streak = streak, lastDoneDay = today, doneDays = s.doneDays + today)
        }
        return Completion(s, first)
    }

    /** Builds the result screen data and the updated stats. */
    fun finish(session: Session, stats: Stats, today: LocalDate): Pair<SessionResult, Stats> {
        val c = complete(stats, today)
        // QA Q-19: a card missed even once is "not yet" (it is in the review list too), whatever its last answer
        val missed = session.missed.toSet()
        val result = SessionResult(
            read = session.results.count { (id, a) -> a == Answer.KNOWN && id !in missed },
            notYet = session.results.keys.count { it in missed },
            mastered = session.mastered.size,
            best = session.best,
            missed = session.missed,
            streakUp = c.streakUp,
            streak = c.stats.streak,
        )
        return result to c.stats
    }

    /**
     * Current streak as seen on a given day: if the last finished day is neither today nor yesterday the streak is broken.
     * (The prototype keeps the stored value until the next finish; showing 0 avoids a stale flame. Used by Home/Progress.)
     */
    fun displayStreak(stats: Stats, today: LocalDate): Int {
        val last = stats.lastDoneDay ?: return 0
        return if (last == today || last == today.minusDays(1)) stats.streak else 0
    }
}
