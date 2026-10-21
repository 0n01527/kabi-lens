package com.signswipe.app.adapter.reminder

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.signswipe.app.SignSwipeApp
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.fakes.FakeClock
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ReminderTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val zone = ZoneId.of("Asia/Seoul")

    @Before fun init() {
        WorkManagerTestInitHelper.initializeTestWorkManager(ctx)
    }

    private fun infos() = WorkManager.getInstance(ctx).getWorkInfosForUniqueWork(WorkManagerReminderScheduler.NAME).get()

    @Test fun `FR-112 schedule books one job at the next reminder time, again replaces it, cancel removes it`() {
        val clock = FakeClock(LocalDateTime.of(2026, 10, 21, 19, 0), zone)
        val s = WorkManagerReminderScheduler(ctx, clock)
        s.schedule(LocalTime.of(20, 0))
        val first = infos().single()
        assertEquals(WorkInfo.State.ENQUEUED, first.state)
        assertEquals(TimeUnit.HOURS.toMillis(1), first.initialDelayMillis) // TC-R01 via the adapter
        s.schedule(LocalTime.of(8, 0))
        val active = infos().filter { it.state == WorkInfo.State.ENQUEUED }
        assertEquals(1, active.size)
        assertEquals(TimeUnit.HOURS.toMillis(13), active.single().initialDelayMillis) // TC-R02: tomorrow 08:00
        s.cancel()
        assertTrue(infos().all { it.state == WorkInfo.State.CANCELLED })
    }

    @Test fun `FR-110 the worker notifies in the app language and books tomorrow`() {
        shadowOf(ctx as android.app.Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val app = ctx as SignSwipeApp
        runBlocking { app.container.settings.save(Settings(lang = Lang.JA, reminder = true, reminderTime = LocalTime.of(20, 0))) }
        val worker = TestListenableWorkerBuilder<ReminderWorker>(ctx).build()
        val result = runBlocking { worker.doWork() }
        assertEquals(androidx.work.ListenableWorker.Result.success(), result)
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val posted = shadowOf(nm).allNotifications.single()
        assertEquals("今日の看板タイム🔥", posted.extras.getString("android.title"))
        assertEquals(1, infos().count { it.state == WorkInfo.State.ENQUEUED })
    }

    @Test fun `FR-89 without the notification permission nothing is shown`() {
        shadowOf(ctx as android.app.Application).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val app = ctx as SignSwipeApp
        runBlocking { app.container.settings.save(Settings(lang = Lang.EN, reminder = true)) }
        runBlocking { TestListenableWorkerBuilder<ReminderWorker>(ctx).build().doWork() }
        val nm = ctx.getSystemService(NotificationManager::class.java)
        assertTrue(shadowOf(nm).allNotifications.isEmpty())
    }

    @Test fun `FR-112 a time-zone change re-books the reminder`() {
        val app = ctx as SignSwipeApp
        runBlocking { app.container.settings.save(Settings(lang = Lang.EN, reminder = true)) }
        TimeChangeReceiver().onReceive(ctx, android.content.Intent(android.content.Intent.ACTION_TIMEZONE_CHANGED))
        val deadline = System.currentTimeMillis() + 3_000
        while (infos().none { it.state == WorkInfo.State.ENQUEUED } && System.currentTimeMillis() < deadline) Thread.sleep(20)
        assertEquals(1, infos().count { it.state == WorkInfo.State.ENQUEUED })
    }
}
