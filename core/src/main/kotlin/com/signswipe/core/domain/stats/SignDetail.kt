package com.signswipe.core.domain.stats

import com.signswipe.core.domain.model.CardProgress
import com.signswipe.core.domain.model.Sign
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** "Next:" value on the detail screen (FR-63). */
sealed interface NextReview {
    data object NotStudied : NextReview
    data object Mastered : NextReview
    data object Today : NextReview
    data class On(val date: LocalDate) : NextReview
}

data class SignDetail(val sign: Sign, val progress: CardProgress, val next: NextReview)

object SignDetailCalculator {
    fun compute(sign: Sign, progress: CardProgress?, now: Long, zone: ZoneId): SignDetail {
        val p = progress ?: CardProgress()
        val next = when {
            !p.isSeen -> NextReview.NotStudied
            p.mastered -> NextReview.Mastered
            p.next <= now -> NextReview.Today
            else -> NextReview.On(Instant.ofEpochMilli(p.next).atZone(zone).toLocalDate())
        }
        return SignDetail(sign, p, next)
    }
}
