package com.signswipe.core.domain.dev

import com.signswipe.core.domain.learning.DayKey
import com.signswipe.core.domain.model.CardProgress
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.domain.model.Stats
import java.time.ZoneId

/**
 * FR-124: the prototype's "Sample progress" tool, same data — a 4-day streak that ended yesterday,
 * a few mastered/learning/saved signs and some due today.
 */
object SampleProgress {
    private const val DAY = 86_400_000L

    data class Sample(val progress: Map<SignId, CardProgress>, val stats: Stats)

    fun build(now: Long, zone: ZoneId, known: Set<SignId>): Sample {
        val p = LinkedHashMap<SignId, CardProgress>()
        fun set(id: String, box: Int, days: Int, seen: Int, ok: Int, saved: Boolean = false, savedAgo: Long = 0) {
            val sid = SignId(id)
            if (sid !in known) return
            p[sid] = CardProgress(
                box = box, next = now + days * DAY, seen = seen, known = ok, unknown = seen - ok,
                mastered = box >= 5 && days > 5, saved = saved, savedAt = if (saved) now - savedAgo else 0,
            )
        }
        set("s04", 5, 30, 6, 6); set("s143", 5, 25, 5, 5); set("s02", 4, -1, 4, 4, true, 400_000); set("s09", 3, -1, 3, 3)
        set("s01", 1, 0, 4, 1, true, 100_000); set("s144", 2, -1, 3, 2, true, 700_000); set("s08", 1, 0, 3, 0, true, 300_000)
        set("s12", 2, 1, 2, 2); set("s157", 1, 0, 2, 0, true, 900_000)
        val today = DayKey.of(now, zone)
        val days = (1..4).associate { k -> today.minusDays(k.toLong()) to 6 + k * 3 }
        val stats = Stats(streak = 4, lastDoneDay = today.minusDays(1), sessions = 9, days = days, doneDays = days.keys)
        return Sample(p, stats)
    }
}
