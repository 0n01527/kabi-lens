package com.signswipe.app.adapter.system

import com.signswipe.core.port.Clock
import java.time.ZoneId

/** A clock that the debug menu can move forward by whole days (FR-124 "Next day"). Release builds never change it. */
class DevClock(private val base: Clock) : Clock {
    @Volatile var offsetDays: Int = 0
        private set

    fun nextDay() { offsetDays++ }

    override fun nowMillis(): Long = base.nowMillis() + offsetDays * DAY
    override fun zone(): ZoneId = base.zone()

    private companion object {
        const val DAY = 86_400_000L
    }
}
