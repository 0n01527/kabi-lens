package com.signswipe.app.adapter.store

import com.signswipe.core.domain.model.Answer
import com.signswipe.core.domain.model.AppFlags
import com.signswipe.core.domain.model.CardKind
import com.signswipe.core.domain.model.CardProgress
import com.signswipe.core.domain.model.Category
import com.signswipe.core.domain.model.EnterFrom
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.QueueItem
import com.signswipe.core.domain.model.Session
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.domain.model.Stats
import com.signswipe.core.domain.model.UndoRecord
import com.signswipe.core.domain.model.Voice
import java.time.LocalDate
import java.time.LocalTime

/**
 * DTO ⇄ domain. Reading is forgiving: out-of-range or unknown values are repaired to safe defaults
 * so a hand-edited or older file never crashes the app (review note, Phase 3).
 */
internal object StateMappers {
    fun Settings.toDto() = SettingsDto(
        lang.code, sessionSize, highlight, showReading, topics.map { it.key }, sound, autoPlay, voice.key, rate, reminder,
        "%02d:%02d".format(reminderTime.hour, reminderTime.minute), ageGroup.key, seasonal,
    )

    fun SettingsDto.toDomain() = Settings(
        lang = Lang.of(lang),
        sessionSize = sessionSize.takeIf { it in Settings.SIZES } ?: Settings.DEFAULT_SIZE,
        highlight = highlight,
        showReading = showReading,
        topics = topics.mapNotNull { k -> Category.entries.firstOrNull { it.key == k } }.toSet()
            .let { if (it.size == Category.entries.size) emptySet() else it },
        sound = sound,
        autoPlay = autoPlay,
        voice = Voice.fromKey(voice) ?: Voice.TYPECAST,
        rate = Settings.RATES.firstOrNull { kotlin.math.abs(it - rate) < 0.001f } ?: Settings.DEFAULT_RATE,
        reminder = reminder,
        reminderTime = runCatching { LocalTime.parse(reminderTime) }.getOrDefault(Settings.DEFAULT_REMINDER),
        ageGroup = com.signswipe.core.domain.model.AgeGroup.fromKey(ageGroup),
        seasonal = seasonal,
    )

    fun CardProgress.toDto() = CardProgressDto(box, next, seen, known, unknown, mastered, saved, savedAt)

    fun CardProgressDto.toDomain() = CardProgress(
        box = box.coerceIn(0, 5),
        next = next,
        seen = seen.coerceAtLeast(0),
        known = known.coerceAtLeast(0),
        unknown = unknown.coerceAtLeast(0),
        mastered = mastered,
        saved = saved,
        savedAt = savedAt,
    )

    fun Stats.toDto() = StatsDto(streak, lastDoneDay?.toString(), sessions, days.mapKeys { it.key.toString() }, doneDays.map { it.toString() }.sorted())

    fun StatsDto.toDomain() = Stats(
        streak = streak.coerceAtLeast(0),
        lastDoneDay = lastDoneDay?.let(::dayOrNull),
        sessions = sessions.coerceAtLeast(0),
        days = days.mapNotNull { (k, v) -> dayOrNull(k)?.let { it to v.coerceAtLeast(0) } }.toMap(),
        doneDays = doneDays.mapNotNull(::dayOrNull).toSet(),
    )

    fun Session.toDto() = SessionDto(
        queue = queue.map { QueueItemDto(it.id.value, it.kind.name) },
        index = index,
        flipped = flipped,
        results = results.entries.associate { it.key.value to it.value.name },
        seenCount = seenCount.entries.associate { it.key.value to it.value },
        missed = missed.map { it.value },
        mastered = mastered.map { it.value },
        last = last?.let {
            UndoRecordDto(
                it.index, it.id.value, it.snapshot.toDto(), it.insertAt, it.previousResult?.name, it.missedAdded, it.masteredAdded,
                it.day.toString(), it.answer.name, it.combo, it.best,
            )
        },
        hintsLeft = hintsLeft,
        combo = combo,
        best = best,
        enterFrom = enterFrom.name,
    )

    fun SessionDto.toDomain(): Session {
        val q = queue.map { QueueItem(SignId(it.id), CardKind.valueOf(it.kind)) }
        return Session(
            queue = q,
            index = index.coerceIn(0, q.size),
            flipped = flipped,
            results = results.entries.associate { SignId(it.key) to Answer.valueOf(it.value) },
            seenCount = seenCount.entries.associate { SignId(it.key) to it.value },
            missed = missed.map(::SignId),
            mastered = mastered.map(::SignId),
            last = last?.let {
                UndoRecord(
                    it.index, SignId(it.id), it.snapshot.toDomain(), it.insertAt, it.previousResult?.let(Answer::valueOf),
                    it.missedAdded, it.masteredAdded, LocalDate.parse(it.day), Answer.valueOf(it.answer), it.combo, it.best,
                )
            },
            hintsLeft = hintsLeft.coerceIn(0, Session.HINT_CARDS),
            combo = combo.coerceAtLeast(0),
            best = best.coerceAtLeast(0),
            enterFrom = runCatching { EnterFrom.valueOf(enterFrom) }.getOrDefault(EnterFrom.BEHIND),
        )
    }

    fun AppFlags.toDto() = AppFlagsDto(onboardingDone, ttsWarned)
    fun AppFlagsDto.toDomain() = AppFlags(onboardingDone, ttsWarned)

    private fun dayOrNull(s: String): LocalDate? = runCatching { LocalDate.parse(s) }.getOrNull()
}
