package com.signswipe.core.domain.model

import java.time.LocalDate

/**
 * v1.15 FR-201: the season, from the phone's date (northern hemisphere, as in Korea):
 * spring Mar–May, summer Jun–Aug, autumn Sep–Nov, winter Dec–Feb.
 * It only decorates the app (Kabi's outfit, a "this season" row, small celebrations); colours stay with the language theme.
 */
enum class Season(val key: String) {
    SPRING("spring"),
    SUMMER("summer"),
    AUTUMN("autumn"),
    WINTER("winter"),
    ;

    companion object {
        fun of(date: LocalDate): Season = when (date.monthValue) {
            in 3..5 -> SPRING
            in 6..8 -> SUMMER
            in 9..11 -> AUTUMN
            else -> WINTER
        }

        fun fromKey(key: String): Season? = entries.firstOrNull { it.key == key }
    }
}
