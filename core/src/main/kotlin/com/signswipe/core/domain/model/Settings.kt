package com.signswipe.core.domain.model

import java.time.LocalTime

/** Pronunciation voice (FR-87, FR-100). */
enum class Voice(val key: String) {
    TYPECAST("typecast"),
    GEMINI("gemini"),
    DEVICE("device"),
    ;

    companion object {
        fun fromKey(key: String): Voice? = entries.firstOrNull { it.key == key }
    }
}

/** User settings (FR-80~89). topics empty = all topics. */
data class Settings(
    val lang: Lang,
    val sessionSize: Int = DEFAULT_SIZE,
    val highlight: Boolean = true,
    val showReading: Boolean = true,
    val topics: Set<Category> = emptySet(),
    val sound: Boolean = true,
    val autoPlay: Boolean = true,
    val voice: Voice = Voice.TYPECAST,
    val rate: Float = DEFAULT_RATE,
    val reminder: Boolean = false,
    val reminderTime: LocalTime = DEFAULT_REMINDER,
    /** v1.9 FR-170: age range for recommendations (UNSET = the app behaves exactly as before). */
    val ageGroup: AgeGroup = AgeGroup.UNSET,
    /** v1.15 FR-201: seasonal touches (Kabi's outfit, the "this season" row, seasonal celebrations). On by default. */
    val seasonal: Boolean = true,
) {
    companion object {
        val SIZES = listOf(5, 10, 15)
        const val DEFAULT_SIZE = 10
        val RATES = listOf(0.5f, 0.75f, 1.0f)
        const val DEFAULT_RATE = 0.75f
        val REMINDER_TIMES: List<LocalTime> = listOf(8, 12, 18, 20, 22).map { LocalTime.of(it, 0) }
        val DEFAULT_REMINDER: LocalTime = LocalTime.of(20, 0)
    }
}

/** One-off app flags (FR-03, FR-103). */
data class AppFlags(val onboardingDone: Boolean = false, val ttsWarned: Boolean = false)
