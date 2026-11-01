package com.signswipe.app.adapter.store

import com.signswipe.app.adapter.store.StateMappers.toDomain
import com.signswipe.app.adapter.store.StateMappers.toDto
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
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.builtins.serializer

class JsonSettingsRepository(private val store: JsonFileStore) : SettingsRepository {
    override suspend fun load(): Settings? = store.read("settings", SettingsDto.serializer().nullable) { null }?.toDomain()
    override suspend fun save(settings: Settings) = store.write("settings", SettingsDto.serializer(), settings.toDto())
}

class JsonProgressRepository(private val store: JsonFileStore) : ProgressRepository {
    private val ser = MapSerializer(String.serializer(), CardProgressDto.serializer())
    override suspend fun loadAll(): Map<SignId, CardProgress> =
        store.read("progress", ser) { emptyMap() }.entries.associate { SignId(it.key) to it.value.toDomain() }

    override suspend fun saveAll(progress: Map<SignId, CardProgress>) =
        store.write("progress", ser, progress.entries.associate { it.key.value to it.value.toDto() })
}

class JsonStatsRepository(private val store: JsonFileStore) : StatsRepository {
    override suspend fun load(): Stats = store.read("stats", StatsDto.serializer()) { StatsDto() }.toDomain()
    override suspend fun save(stats: Stats) = store.write("stats", StatsDto.serializer(), stats.toDto())
}

class JsonSessionRepository(private val store: JsonFileStore) : SessionRepository {
    override suspend fun load(): Session? =
        runCatching { store.read("session", SessionDto.serializer().nullable) { null }?.toDomain() }.getOrNull()

    override suspend fun save(session: Session?) {
        if (session == null) store.delete("session") else store.write("session", SessionDto.serializer(), session.toDto())
    }
}

class JsonAppFlagsRepository(private val store: JsonFileStore) : AppFlagsRepository {
    override suspend fun load(): AppFlags = store.read("app", AppFlagsDto.serializer()) { AppFlagsDto() }.toDomain()
    override suspend fun save(flags: AppFlags) = store.write("app", AppFlagsDto.serializer(), flags.toDto())
}

/** v1.10 FR-181: AI usage for the day. A broken file just means "nothing used yet" (it only ever under-counts by a day). */
class JsonAiUsageRepository(private val store: JsonFileStore) : com.signswipe.core.port.AiUsageRepository {
    override suspend fun load(): com.signswipe.core.domain.scan.AiUsage = store.read("ai", AiUsageDto.serializer()) { AiUsageDto() }.let { d ->
        com.signswipe.core.domain.scan.AiUsage(
            day = d.day?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() },
            used = d.used.coerceIn(0, com.signswipe.core.domain.scan.AiQuota.LIMIT),
            cache = d.cache.mapValues { (_, r) -> com.signswipe.core.domain.scan.AiReading(r.hangul, r.romanization, r.meaning, r.explanation, r.lines.take(12)) },
        )
    }

    override suspend fun save(usage: com.signswipe.core.domain.scan.AiUsage) = store.write(
        "ai", AiUsageDto.serializer(),
        AiUsageDto(usage.day?.toString(), usage.used, usage.cache.mapValues { (_, r) -> AiReadingDto(r.hangul, r.romanization, r.meaning, r.explanation, r.lines) }),
    )
}
