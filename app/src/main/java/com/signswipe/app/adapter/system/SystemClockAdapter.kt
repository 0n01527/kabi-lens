package com.signswipe.app.adapter.system

import com.signswipe.core.port.Clock
import java.time.ZoneId

/** Real wall clock in the device time zone (re-read every call so zone changes apply immediately). */
class SystemClockAdapter : Clock {
    override fun nowMillis(): Long = System.currentTimeMillis()
    override fun zone(): ZoneId = ZoneId.systemDefault()
}
