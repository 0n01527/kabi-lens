package com.signswipe.core.port

import com.signswipe.core.domain.model.AppFlags
import com.signswipe.core.domain.model.CardProgress
import com.signswipe.core.domain.model.Session
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.domain.model.Stats

/** Persistent user state (FR-120, FR-121). Implementations must survive corrupt files by returning defaults. */
interface SettingsRepository {
    /** null when nothing was saved yet (the caller resolves the default language). */
    suspend fun load(): Settings?
    suspend fun save(settings: Settings)
}

interface ProgressRepository {
    suspend fun loadAll(): Map<SignId, CardProgress>
    suspend fun saveAll(progress: Map<SignId, CardProgress>)
}

interface StatsRepository {
    suspend fun load(): Stats
    suspend fun save(stats: Stats)
}

interface SessionRepository {
    suspend fun load(): Session?

    /** null deletes the saved session. */
    suspend fun save(session: Session?)
}

interface AppFlagsRepository {
    suspend fun load(): AppFlags
    suspend fun save(flags: AppFlags)
}
