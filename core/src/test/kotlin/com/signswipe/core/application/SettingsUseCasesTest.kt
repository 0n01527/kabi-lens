package com.signswipe.core.application

import com.signswipe.core.domain.model.Category
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.domain.model.SignText
import com.signswipe.core.domain.model.Stats
import com.signswipe.core.domain.model.Voice
import com.signswipe.core.fakes.FakeContentRepository
import com.signswipe.core.fakes.TestApp
import com.signswipe.core.fakes.TestSigns
import com.signswipe.core.port.today
import kotlinx.coroutines.test.runTest
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SettingsUseCasesTest {
    private suspend fun TestApp.saved(c: SettingsChange) = assertIs<SettingsUpdate.Saved>(updateSettings(c)).settings

    @Test fun `TC-V08 the last topic cannot be turned off`() = runTest {
        val app = TestApp()
        app.settingsRepo.value = Settings(lang = Lang.EN, topics = setOf(Category.FOOD, Category.HEALTH))
        assertEquals(setOf(Category.HEALTH), app.saved(SettingsChange.ToggleTopic(Category.FOOD)).topics)
        assertEquals(SettingsUpdate.LastTopic, app.updateSettings(SettingsChange.ToggleTopic(Category.HEALTH)))
        assertEquals(setOf(Category.HEALTH), app.settingsRepo.value!!.topics)
    }

    @Test fun `TC-V09 turning all topics on stores All, turning one off from All keeps six`() = runTest {
        val app = TestApp()
        app.settingsRepo.value = Settings(lang = Lang.EN, topics = Category.entries.toSet() - Category.SIGHTS)
        assertEquals(emptySet(), app.saved(SettingsChange.ToggleTopic(Category.SIGHTS)).topics)
        assertEquals(Category.entries.toSet() - Category.FOOD, app.saved(SettingsChange.ToggleTopic(Category.FOOD)).topics)
    }

    @Test fun `TC-V11 TC-V12 reminder schedules and cancels`() = runTest {
        val app = TestApp()
        app.saved(SettingsChange.Reminder(true))
        assertEquals(listOf(LocalTime.of(20, 0)), app.reminders.scheduled)
        app.saved(SettingsChange.ReminderTime(LocalTime.of(8, 0)))
        assertEquals(LocalTime.of(8, 0), app.reminders.scheduled.last())
        app.saved(SettingsChange.Reminder(false))
        assertEquals(1, app.reminders.cancels)
        app.saved(SettingsChange.ReminderTime(LocalTime.of(12, 0))) // off: changing the time does not schedule
        assertEquals(2, app.reminders.cancels)
        assertEquals(2, app.reminders.scheduled.size)
    }

    @Test fun `invalid options are refused`() = runTest {
        val app = TestApp()
        assertEquals(SettingsUpdate.Invalid, app.updateSettings(SettingsChange.SessionSize(7)))
        assertEquals(SettingsUpdate.Invalid, app.updateSettings(SettingsChange.Rate(2f)))
        assertEquals(SettingsUpdate.Invalid, app.updateSettings(SettingsChange.ReminderTime(LocalTime.of(7, 0))))
        assertEquals(SettingsUpdate.Invalid, app.updateSettings(SettingsChange.Language(Lang("de"))))
    }

    @Test fun `plain toggles and choices are saved`() = runTest {
        val app = TestApp()
        val s = app.saved(SettingsChange.SessionSize(15)).let { app.saved(SettingsChange.Highlight(false)) }
            .let { app.saved(SettingsChange.ShowReading(false)) }.let { app.saved(SettingsChange.Sound(false)) }
            .let { app.saved(SettingsChange.AutoPlay(false)) }.let { app.saved(SettingsChange.VoiceChoice(Voice.GEMINI)) }
            .let { app.saved(SettingsChange.Rate(1.0f)) }
        assertEquals(Settings(lang = Lang.EN, sessionSize = 15, highlight = false, showReading = false, sound = false, autoPlay = false, voice = Voice.GEMINI, rate = 1.0f), s)
    }

    @Test fun `changing the language applies it to the platform`() = runTest {
        val app = TestApp()
        app.saved(SettingsChange.Language(Lang.JA))
        assertEquals(listOf(Lang.JA), app.appLocale.applied)
    }

    @Test fun `first run resolves the device language and stores it`() = runTest {
        val app = TestApp()
        app.appLocale.device = listOf("ja-JP")
        assertEquals(Lang.JA, app.syncLanguage())
        assertEquals(Lang.JA, app.settingsRepo.value!!.lang)
    }

    @Test fun `a language chosen in Android settings wins over the stored one`() = runTest {
        val app = TestApp()
        app.settingsRepo.value = Settings(lang = Lang.EN)
        app.appLocale.lang = Lang.JA
        assertEquals(Lang.JA, app.syncLanguage())
        assertEquals(Lang.JA, app.settingsRepo.value!!.lang)
        assertTrue(app.appLocale.applied.isEmpty())
    }

    @Test fun `the stored language is applied when the platform follows the system`() = runTest {
        val app = TestApp()
        app.settingsRepo.value = Settings(lang = Lang.JA)
        assertEquals(Lang.JA, app.syncLanguage())
        assertEquals(listOf(Lang.JA), app.appLocale.applied)
    }

    @Test fun `should notify follows today's completion`() = runTest {
        val app = TestApp()
        assertTrue(app.shouldNotifyToday())
        app.statsRepo.value = Stats(lastDoneDay = app.clock.today())
        assertFalse(app.shouldNotifyToday())
    }

    @Test fun `TC-I09 a new language needs data only`() = runTest {
        val xx = Lang("xx")
        val signs = listOf(TestSigns.sign("a"), TestSigns.sign("b").let { it.copy(l10n = it.l10n + (xx to SignText("r", "m-xx", "d", "t"))) })
        val content = FakeContentRepository(signs, languages = listOf(Lang.EN, Lang.JA, xx))
        val app = TestApp()
        val update = UpdateSettings(app.settings, content, app.reminders, app.appLocale, app.lock)
        assertIs<SettingsUpdate.Saved>(update(SettingsChange.Language(xx)))
        assertEquals("m-xx", signs[1].text(xx).meaning)
        assertEquals("meaning-a", signs[0].text(xx).meaning) // falls back to English
    }

    @Test fun `FR-110~112 the reminder job books the next one and notifies only before today's session`() = runTest {
        val app = TestApp()
        app.settingsRepo.value = Settings(lang = Lang.EN, reminder = true, reminderTime = LocalTime.of(20, 0))
        assertTrue(app.runDailyReminder())
        assertEquals(listOf(LocalTime.of(20, 0)), app.reminders.scheduled)
        app.statsRepo.value = app.statsRepo.value.copy(lastDoneDay = app.clock.today())
        assertFalse(app.runDailyReminder()) // FR-111
        assertEquals(2, app.reminders.scheduled.size)
    }

    @Test fun `a reminder switched off neither notifies nor reschedules`() = runTest {
        val app = TestApp()
        app.settingsRepo.value = Settings(lang = Lang.EN, reminder = false)
        assertFalse(app.runDailyReminder())
        assertTrue(app.reminders.scheduled.isEmpty())
    }

    @Test fun `FR-170 picking an age range saves it and applies its suggested size and speed`() = runTest {
        val app = TestApp()
        app.content.ages = mapOf(
            com.signswipe.core.domain.model.AgeGroup.SENIOR to com.signswipe.core.domain.model.AgeProfile(com.signswipe.core.domain.model.AgeGroup.SENIOR, emptyList(), emptyList(), sessionSize = 5, rate = 0.5f),
        )
        val senior = app.saved(SettingsChange.Age(com.signswipe.core.domain.model.AgeGroup.SENIOR))
        assertEquals(com.signswipe.core.domain.model.AgeGroup.SENIOR, senior.ageGroup)
        assertEquals(5, senior.sessionSize)
        assertEquals(0.5f, senior.rate)
        // the learner can still change it afterwards, and a range without suggestions leaves the settings alone
        assertEquals(15, app.saved(SettingsChange.SessionSize(15)).sessionSize)
        val twenties = app.saved(SettingsChange.Age(com.signswipe.core.domain.model.AgeGroup.TWENTIES))
        assertEquals(15, twenties.sessionSize)
        assertEquals(com.signswipe.core.domain.model.AgeGroup.UNSET, app.saved(SettingsChange.Age(com.signswipe.core.domain.model.AgeGroup.UNSET)).ageGroup)
    }
}
