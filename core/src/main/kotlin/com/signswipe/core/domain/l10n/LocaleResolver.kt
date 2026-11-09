package com.signswipe.core.domain.l10n

import com.signswipe.core.domain.model.Lang

/**
 * LR-01/02: which language the app shows.
 * saved choice (if supported) → first supported language in the device list → English.
 * The Korean UI (v1.14.1, for the developer's own checks) is never picked from the device: the app is for visitors,
 * so a Korean phone opens in English (LR-02) and Korean appears only when someone chooses it.
 */
object LocaleResolver {
    fun resolve(saved: Lang?, deviceTags: List<String>, supported: List<Lang>): Lang {
        if (saved != null && saved in supported) return saved
        // v1.12: a Traditional-Chinese device falls back to Simplified (not English) if Traditional is missing
        return deviceTags.map(Lang::of).map { if (it == Lang.ZH_TW && it !in supported) Lang.ZH else it }
            .firstOrNull { it in supported && it != Lang.KO } ?: Lang.EN
    }
}
