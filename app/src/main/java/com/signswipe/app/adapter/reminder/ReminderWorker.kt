package com.signswipe.app.adapter.reminder

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.signswipe.app.SignSwipeApp

/** Wakes at the reminder time: books tomorrow's job and shows the notification unless today's session is done. */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as? SignSwipeApp)?.container ?: return Result.success()
        return try {
            if (container.runDailyReminder()) container.notifier.show(container.settings.current().lang)
            Result.success()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
