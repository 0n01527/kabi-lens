package com.signswipe.core.application

import com.signswipe.core.domain.l10n.LocaleResolver
import com.signswipe.core.domain.model.AgeGroup
import com.signswipe.core.domain.model.Category
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.domain.model.Voice
import com.signswipe.core.domain.reminder.ReminderPolicy
import com.signswipe.core.port.AppLocale
import com.signswipe.core.port.Clock
import com.signswipe.core.port.ContentRepository
import com.signswipe.core.port.ReminderScheduler
import com.signswipe.core.port.StatsRepository
import com.signswipe.core.port.today
import java.time.LocalTime

sealed interface SettingsChange {
    data class Language(val lang: Lang) : SettingsChange
    data class SessionSize(val size: Int) : SettingsChange
    data class Highlight(val on: Boolean) : SettingsChange
    data class ShowReading(val on: Boolean) : SettingsChange
    data class ToggleTopic(val category: Category) : SettingsChange
    data class Sound(val on: Boolean) : SettingsChange
    data class AutoPlay(val on: Boolean) : SettingsChange
    data class VoiceChoice(val voice: Voice) : SettingsChange
    data class Rate(val rate: Float) : SettingsChange
    data class Reminder(val on: Boolean) : SettingsChange
    data class ReminderTime(val time: LocalTime) : SettingsChange

    /** v1.9 FR-170: picking an age range also applies its suggested session size and speech speed (changeable later). */
    data class Age(val group: AgeGroup) : SettingsChange

    /** v1.15 FR-201: seasonal touches on or off. */
    data class Seasonal(val on: Boolean) : SettingsChange
}

sealed interface SettingsUpdate {
    data class Saved(val settings: Settings) : SettingsUpdate

    /** FR-84: the last remaining topic cannot be turned off. */
    data object LastTopic : SettingsUpdate

    /** Value outside the allowed options (defensive; the UI only offers valid ones). */
    data object Invalid : SettingsUpdate
}

/** FR-80~89: validated settings changes with their side effects (reminder schedule, app language). */
class UpdateSettings(
    private val settings: SettingsSource,
    private val content: ContentRepository,
    private val reminders: ReminderScheduler,
    private val appLocale: AppLocale,
    private val lock: StateLock,
) {
    suspend operator fun invoke(change: SettingsChange): SettingsUpdate = lock.write {
        val s = settings.current()
        val updated: Settings = when (change) {
            is SettingsChange.Language -> if (change.lang in content.languages()) s.copy(lang = change.lang) else return@write SettingsUpdate.Invalid
            is SettingsChange.SessionSize -> if (change.size in Settings.SIZES) s.copy(sessionSize = change.size) else return@write SettingsUpdate.Invalid
            is SettingsChange.Highlight -> s.copy(highlight = change.on)
            is SettingsChange.ShowReading -> s.copy(showReading = change.on)
            is SettingsChange.ToggleTopic -> {
                val current = s.topics.ifEmpty { Category.entries.toSet() }
                val next = if (change.category in current) {
                    if (current.size == 1) return@write SettingsUpdate.LastTopic
                    current - change.category
                } else {
                    current + change.category
                }
                s.copy(topics = if (next.size == Category.entries.size) emptySet() else next)
            }
            is SettingsChange.Sound -> s.copy(sound = change.on)
            is SettingsChange.AutoPlay -> s.copy(autoPlay = change.on)
            is SettingsChange.VoiceChoice -> s.copy(voice = change.voice)
            is SettingsChange.Rate -> if (Settings.RATES.any { kotlin.math.abs(it - change.rate) < 0.001f }) s.copy(rate = change.rate) else return@write SettingsUpdate.Invalid
            is SettingsChange.Reminder -> s.copy(reminder = change.on)
            is SettingsChange.ReminderTime -> if (change.time in Settings.REMINDER_TIMES) s.copy(reminderTime = change.time) else return@write SettingsUpdate.Invalid
            is SettingsChange.Seasonal -> s.copy(seasonal = change.on)
            is SettingsChange.Age -> {
                val profile = content.ageProfiles()[change.group]
                s.copy(ageGroup = change.group, sessionSize = profile?.sessionSize ?: s.sessionSize, rate = profile?.rate ?: s.rate)
            }
        }
        settings.save(updated)
        when (change) {
            is SettingsChange.Reminder, is SettingsChange.ReminderTime ->
                if (updated.reminder) reminders.schedule(updated.reminderTime) else reminders.cancel()
            is SettingsChange.Language -> appLocale.apply(updated.lang)
            else -> Unit
        }
        SettingsUpdate.Saved(updated)
    }
}

/**
 * LR-01: keep the in-app language setting and the platform per-app language in sync at start-up.
 * A language picked in Android's app-language settings (newer) wins over the stored one.
 */
class SyncLanguage(
    private val settings: SettingsSource,
    private val repoHasValue: suspend () -> Boolean,
    private val content: ContentRepository,
    private val appLocale: AppLocale,
    private val lock: StateLock,
) {
    suspend operator fun invoke(): Lang = lock.write {
        val supported = content.languages()
        val platform = appLocale.current()?.takeIf { it in supported }
        val s = settings.current()
        val stored = s.lang.takeIf { repoHasValue() && it in supported }
        when {
            platform != null && platform != stored -> {
                settings.save(s.copy(lang = platform))
                platform
            }
            stored != null -> {
                if (platform != stored) appLocale.apply(stored)
                stored
            }
            else -> {
                val tags = appLocale.deviceLanguageTags()
                val resolved = LocaleResolver.resolve(null, tags, supported)
                settings.save(s.copy(lang = resolved))
                // v1.17.2: the screens follow the phone language unless the app sets its own. A Korean phone would draw
                // them from values-ko (the developer UI), so set the app language whenever it differs from the phone's.
                val phone = tags.firstOrNull()?.let(Lang::of)?.takeIf { it in supported }
                if (phone != resolved) appLocale.apply(resolved)
                resolved
            }
        }
    }
}

/** FR-111, used by the reminder worker. */
class ShouldNotifyToday(private val stats: StatsRepository, private val clock: Clock) {
    suspend operator fun invoke(): Boolean = ReminderPolicy.shouldNotify(stats.load().lastDoneDay, clock.today())
}

/**
 * FR-110~112: what the daily reminder job does when it wakes up — book the next one, then say whether to notify
 * (reminder still on and today's session not done yet).
 */
class RunDailyReminder(
    private val settings: SettingsSource,
    private val stats: StatsRepository,
    private val clock: Clock,
    private val reminders: ReminderScheduler,
) {
    suspend operator fun invoke(): Boolean {
        val s = settings.current()
        if (!s.reminder) return false
        reminders.schedule(s.reminderTime)
        return ReminderPolicy.shouldNotify(stats.load().lastDoneDay, clock.today())
    }
}
