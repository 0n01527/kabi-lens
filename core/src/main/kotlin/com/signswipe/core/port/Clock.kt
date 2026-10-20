package com.signswipe.core.port

import com.signswipe.core.domain.learning.DayKey
import java.time.LocalDate
import java.time.ZoneId

/** Time source. Never read the system clock directly in core (DESIGN §8.3). */
interface Clock {
    fun nowMillis(): Long
    fun zone(): ZoneId
}

fun Clock.today(): LocalDate = DayKey.of(nowMillis(), zone())
