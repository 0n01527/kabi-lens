package com.signswipe.core.domain.l10n

import com.signswipe.core.domain.model.Lang

/**
 * LR-01/02: which language the app shows.
 * saved choice (if supported) → first supported language in the device list → English.
 */
object LocaleResolver {
    fun resolve(saved: Lang?, deviceTags: List<String>, supported: List<Lang>): Lang {
        if (saved != null && saved in supported) return saved
        // v1.12: a Traditional-Chinese device falls back to Simplified (not English) if Traditional is missing
        return deviceTags.map(Lang::of).map { if (it == Lang.ZH_TW && it !in supported) Lang.ZH else it }
            .firstOrNull { it in supported } ?: Lang.EN
    }
}
