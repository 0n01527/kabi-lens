package com.signswipe.app.ui.navigation

/** Route per screen ID (PRD §12.2). */
object Routes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val CATEGORIES = "categories"
    const val HOME = "home"
    const val SESSION = "session"
    const val RESULT = "result"
    const val SAVED = "saved"
    const val DETAIL = "detail"
    const val PROGRESS = "progress"
    const val SETTINGS = "settings"
    const val CHART = "chart"
    const val TOPICS = "topics"
    const val CREDITS = "credits"
    const val SCAN = "scan"
    const val MAP = "map"

    val TABS = listOf(HOME, SAVED, MAP, PROGRESS, SETTINGS) // v1.16.6: Map is its own tab, right of Saved

    fun onboarding(fromSettings: Boolean) = "$ONBOARDING?fromSettings=$fromSettings"
    fun detail(id: String, from: String) = "$DETAIL/$id?from=$from"
}
