package com.signswipe.app.adapter.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.signswipe.app.MainActivity
import com.signswipe.app.R
import com.signswipe.core.domain.model.Lang
import java.util.Locale

/** Shows the daily reminder in the app language (FR-110). Tapping it opens the app on Home. */
class ReminderNotifier(private val context: Context) {
    fun show(lang: Lang) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val local = localized(lang)
        ensureChannel(local)
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(local.getString(R.string.notif_title))
            .setContentText(local.getString(R.string.notif_body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(ID, n) }
    }

    private fun ensureChannel(local: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(CHANNEL, local.getString(R.string.notif_channel), NotificationManager.IMPORTANCE_DEFAULT))
    }

    /** The worker runs outside any Activity, so build a context in the app language explicitly. */
    private fun localized(lang: Lang): Context {
        val cfg = Configuration(context.resources.configuration)
        cfg.setLocale(Locale.forLanguageTag(lang.code))
        return context.createConfigurationContext(cfg)
    }

    companion object {
        const val CHANNEL = "daily-reminder"
        const val ID = 1001
    }
}
