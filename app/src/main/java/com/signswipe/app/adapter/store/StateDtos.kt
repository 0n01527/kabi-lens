package com.signswipe.app.adapter.store

import kotlinx.serialization.Serializable

/** Persisted shapes (DR §11.5). Kept separate from domain types so the domain stays annotation-free. */
@Serializable
internal data class SettingsDto(
    val lang: String,
    val sessionSize: Int = 10,
    val highlight: Boolean = true,
    val showReading: Boolean = true,
    val topics: List<String> = emptyList(),
    val sound: Boolean = true,
    val autoPlay: Boolean = true,
    val voice: String = "typecast",
    val rate: Float = 0.75f,
    val reminder: Boolean = false,
    val reminderTime: String = "20:00",
    /** v1.9: an age range key ("20s"), never a birth date. */
    val ageGroup: String = "none",
    /** v1.15: seasonal touches on/off (older files without it read as on). */
    val seasonal: Boolean = true,
)

@Serializable
internal data class CardProgressDto(
    val box: Int = 0,
    val next: Long = 0,
    val seen: Int = 0,
    val known: Int = 0,
    val unknown: Int = 0,
    val mastered: Boolean = false,
    val saved: Boolean = false,
    val savedAt: Long = 0,
)

@Serializable
internal data class StatsDto(
    val streak: Int = 0,
    val lastDoneDay: String? = null,
    val sessions: Int = 0,
    val days: Map<String, Int> = emptyMap(),
    val doneDays: List<String> = emptyList(),
)

@Serializable
internal data class QueueItemDto(val id: String, val kind: String)

@Serializable
internal data class UndoRecordDto(
    val index: Int,
    val id: String,
    val snapshot: CardProgressDto,
    val insertAt: Int,
    val previousResult: String? = null,
    val missedAdded: Boolean,
    val masteredAdded: Boolean,
    val day: String,
    val answer: String,
    val combo: Int,
    val best: Int,
)

@Serializable
internal data class SessionDto(
    val queue: List<QueueItemDto>,
    val index: Int = 0,
    val flipped: Boolean = false,
    val results: Map<String, String> = emptyMap(),
    val seenCount: Map<String, Int> = emptyMap(),
    val missed: List<String> = emptyList(),
    val mastered: List<String> = emptyList(),
    val last: UndoRecordDto? = null,
    val hintsLeft: Int = 3,
    val combo: Int = 0,
    val best: Int = 0,
    val enterFrom: String = "BEHIND",
)

@Serializable
internal data class AppFlagsDto(val onboardingDone: Boolean = false, val ttsWarned: Boolean = false)

/** v1.10 FR-181: today's AI request count and cached answers (state/ai.json — not backed up). */
@Serializable
internal data class AiUsageDto(
    val day: String? = null,
    val used: Int = 0,
    val cache: Map<String, AiReadingDto> = emptyMap(),
)

@Serializable
internal data class AiReadingDto(val hangul: String, val romanization: String = "", val meaning: String = "", val explanation: String = "", val lines: List<String> = emptyList())
