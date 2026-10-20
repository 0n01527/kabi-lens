package com.signswipe.core.domain.l10n

import com.signswipe.core.domain.model.Lang

/**
 * LR-01/02: which language the app shows.
 * saved choice (if supported) → first supported language in the device list → English.
 */
object LocaleResolver {
    fun resolve(saved: Lang?, deviceTags: List<String>, supported: List<Lang>): Lang {
        if (saved != null && saved in supported) return saved
        return deviceTags.map(Lang::of).firstOrNull { it in supported } ?: Lang.EN
    }
}
