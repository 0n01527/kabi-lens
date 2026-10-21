package com.signswipe.app.adapter.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.signswipe.app.SignSwipeApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * FR-112: the pending job holds a fixed delay, so a time-zone or clock change would shift the reminder.
 * Re-book it from the new local time (these broadcasts are allowed for manifest receivers).
 */
class TimeChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in ACTIONS) return
        val container = (context.applicationContext as? SignSwipeApp)?.container ?: return
        val pending: PendingResult? = goAsync() // null when invoked directly (tests)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val s = container.settings.current()
                if (s.reminder) container.reminders.schedule(s.reminderTime)
            } finally {
                pending?.finish()
            }
        }
    }

    companion object {
        val ACTIONS = setOf(Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_TIME_CHANGED)
    }
}
