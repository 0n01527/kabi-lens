package com.signswipe.core.fakes

import com.signswipe.core.port.Clock
import java.time.LocalDateTime
import java.time.ZoneId

class FakeClock(var millis: Long, var zoneId: ZoneId = ZoneId.of("Asia/Seoul")) : Clock {
    constructor(at: LocalDateTime, zone: ZoneId = ZoneId.of("Asia/Seoul")) : this(at.atZone(zone).toInstant().toEpochMilli(), zone)

    override fun nowMillis() = millis
    override fun zone(): ZoneId = zoneId

    fun advanceMillis(ms: Long) { millis += ms }
    fun advanceDays(days: Int) { millis += days * 86_400_000L }
}
