package com.signswipe.app.adapter.platform

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.port.AppLocale
import java.util.Locale

/** Per-app language through AppCompat (Android 13+: synced with system app-language settings). LR-01. */
class AppCompatAppLocale : AppLocale {
    override fun current(): Lang? = AppCompatDelegate.getApplicationLocales().get(0)?.let { Lang.of(it.toLanguageTag()) }

    override fun apply(lang: Lang) {
        if (current() != lang) AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(lang.code))
    }

    override fun deviceLanguageTags(): List<String> {
        val list = LocaleListCompat.getAdjustedDefault()
        return (0 until list.size()).mapNotNull { list.get(it)?.toLanguageTag() }.ifEmpty { listOf(Locale.getDefault().toLanguageTag()) }
    }
}
