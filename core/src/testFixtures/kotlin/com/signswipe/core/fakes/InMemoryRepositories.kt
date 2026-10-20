package com.signswipe.core.fakes

import com.signswipe.core.domain.model.AppFlags
import com.signswipe.core.domain.model.CardProgress
import com.signswipe.core.domain.model.Session
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.domain.model.Stats
import com.signswipe.core.port.AppFlagsRepository
import com.signswipe.core.port.ProgressRepository
import com.signswipe.core.port.SessionRepository
import com.signswipe.core.port.SettingsRepository
import com.signswipe.core.port.StatsRepository

class InMemorySettingsRepository(var value: Settings? = null) : SettingsRepository {
    var saves = 0
    override suspend fun load() = value
    override suspend fun save(settings: Settings) { value = settings; saves++ }
}

class InMemoryProgressRepository(var value: Map<SignId, CardProgress> = emptyMap()) : ProgressRepository {
    var saves = 0
    override suspend fun loadAll() = value
    override suspend fun saveAll(progress: Map<SignId, CardProgress>) { value = progress.toMap(); saves++ }
}

class InMemoryStatsRepository(var value: Stats = Stats()) : StatsRepository {
    var saves = 0
    override suspend fun load() = value
    override suspend fun save(stats: Stats) { value = stats; saves++ }
}

class InMemorySessionRepository(var value: Session? = null) : SessionRepository {
    var saves = 0
    override suspend fun load() = value
    override suspend fun save(session: Session?) { value = session; saves++ }
}

class InMemoryAppFlagsRepository(var value: AppFlags = AppFlags()) : AppFlagsRepository {
    var saves = 0
    override suspend fun load() = value
    override suspend fun save(flags: AppFlags) { value = flags; saves++ }
}
