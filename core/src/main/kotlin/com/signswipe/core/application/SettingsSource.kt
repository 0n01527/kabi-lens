package com.signswipe.core.application

import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.port.SettingsRepository

/** Current settings, or defaults in the resolved first-run language when nothing is saved yet (LR-02). */
class SettingsSource(private val repo: SettingsRepository, private val defaultLang: () -> Lang) {
    suspend fun current(): Settings = repo.load() ?: Settings(lang = defaultLang())
    suspend fun save(settings: Settings) = repo.save(settings)
}
