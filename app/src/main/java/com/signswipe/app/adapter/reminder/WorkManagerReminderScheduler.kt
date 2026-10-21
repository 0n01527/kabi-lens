package com.signswipe.app.adapter.reminder

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.signswipe.core.domain.reminder.ReminderPolicy
import com.signswipe.core.port.Clock
import com.signswipe.core.port.ReminderScheduler
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/**
 * FR-110~112: one delayed job until the next reminder time (device time zone); the job books the following one.
 * A unique name means scheduling again replaces the pending job. WorkManager keeps it across reboots and updates.
 */
class WorkManagerReminderScheduler(private val context: Context, private val clock: Clock) : ReminderScheduler {
    private val work get() = WorkManager.getInstance(context)

    override fun schedule(at: LocalTime) {
        val now = clock.nowMillis()
        val next = ReminderPolicy.nextTrigger(now, clock.zone(), at)
        val delay = (next.toInstant().toEpochMilli() - now).coerceAtLeast(0)
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .addTag(TAG)
            .build()
        work.enqueueUniqueWork(NAME, ExistingWorkPolicy.REPLACE, request)
    }

    override fun cancel() {
        work.cancelUniqueWork(NAME)
    }

    companion object {
        const val NAME = "daily-reminder"
        const val TAG = "reminder"
    }
}
