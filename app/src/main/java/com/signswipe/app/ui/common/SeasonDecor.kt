package com.signswipe.app.ui.common

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import com.signswipe.app.R
import com.signswipe.core.domain.model.Season

/**
 * v1.15 FR-201: the season shown as decoration, or null when "Seasonal touches" is off.
 * It only adds small touches (Kabi's outfit, confetti, the calendar ring, a home row) —
 * the language theme colors (LR-10) stay as they are.
 */
val LocalSeason = compositionLocalOf<Season?> { null }

fun Season.label(): Int = when (this) {
    Season.SPRING -> R.string.season_spring
    Season.SUMMER -> R.string.season_summer
    Season.AUTUMN -> R.string.season_autumn
    Season.WINTER -> R.string.season_winter
}

fun Season.emoji(): String = when (this) {
    Season.SPRING -> "🌸"
    Season.SUMMER -> "☀️"
    Season.AUTUMN -> "🍁"
    Season.WINTER -> "❄️"
}

/** Kabi's seasonal outfit drawn over the mascot (same canvas as every mood). */
fun Season.kabiOverlay(): Int = when (this) {
    Season.SPRING -> R.drawable.kkabi_season_spring
    Season.SUMMER -> R.drawable.kkabi_season_summer
    Season.AUTUMN -> R.drawable.kkabi_season_autumn
    Season.WINTER -> R.drawable.kkabi_season_winter
}

/** Accent for the calendar's today ring. */
fun Season.accent(): Color = when (this) {
    Season.SPRING -> Color(0xFFE8487A)
    Season.SUMMER -> Color(0xFF2A9D8F)
    Season.AUTUMN -> Color(0xFFE8743B)
    Season.WINTER -> Color(0xFF2A6F97)
}

/** Confetti colors: petals, drops, leaves, snow. */
fun Season.confetti(): List<Color> = when (this) {
    Season.SPRING -> listOf(Color(0xFFF9B4C8), Color(0xFFF48FB1), Color(0xFFFFD6E0), Color(0xFFE8487A))
    Season.SUMMER -> listOf(Color(0xFF4FC3F7), Color(0xFF2A9D8F), Color(0xFF80DEEA), Color(0xFFFFD66B))
    Season.AUTUMN -> listOf(Color(0xFFE8743B), Color(0xFFF2A33A), Color(0xFFC0392B), Color(0xFFB5651D))
    Season.WINTER -> listOf(Color(0xFFFFFFFF), Color(0xFFDDEFFF), Color(0xFFB3D4F0), Color(0xFF8FB8DE))
}
