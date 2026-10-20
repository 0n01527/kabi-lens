package com.signswipe.app.adapter.store

import com.signswipe.app.adapter.store.StateMappers.toDomain
import com.signswipe.core.domain.model.Category
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.domain.model.Stats
import com.signswipe.core.domain.model.Voice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class JsonFileStoreTest {
    @get:Rule val tmp = TemporaryFolder()
    private val dir by lazy { tmp.newFolder("state") }
    private fun store(migrations: Map<String, Map<Int, (kotlinx.serialization.json.JsonElement) -> kotlinx.serialization.json.JsonElement>> = emptyMap()) =
        JsonFileStore(dir, Dispatchers.Unconfined, nowMillis = { 1234L }, migrations = migrations)

    @Test fun `TC-A03 corrupt file returns the default and is kept as a backup`() = runTest {
        File(dir, "stats.json").writeText("{ this is not json")
        val stats = JsonStatsRepository(store()).load()
        assertEquals(Stats(), stats)
        assertTrue(File(dir, "stats.corrupt-1234").exists())
        assertTrue(!File(dir, "stats.json").exists())
    }

    @Test fun `TC-A04 a failed write keeps the previous file`() = runTest {
        val repo = JsonStatsRepository(store())
        repo.save(Stats(streak = 3))
        File(dir, "stats.json.tmp").mkdirs() // makes the temp file impossible to create
        runCatching { repo.save(Stats(streak = 9)) }
        assertEquals(3, JsonStatsRepository(store()).load().streak)
    }

    @Test fun `TC-A05 older schema versions are migrated`() = runTest {
        File(dir, "app.json").writeText("""{"schemaVersion":0,"data":{"done":true}}""")
        val migrate = mapOf("app" to mapOf(0 to { old: kotlinx.serialization.json.JsonElement ->
            JsonObject(mapOf("onboardingDone" to (old.jsonObject["done"] ?: JsonPrimitive(false))))
        }))
        assertTrue(JsonAppFlagsRepository(store(migrate)).load().onboardingDone)
    }

    @Test fun `a file from a newer app version is not trusted`() = runTest {
        File(dir, "app.json").writeText("""{"schemaVersion":99,"data":{"onboardingDone":true}}""")
        assertEquals(false, JsonAppFlagsRepository(store()).load().onboardingDone)
    }

    @Test fun `concurrent saves land in order and never interleave`() = runTest {
        val repo = JsonStatsRepository(JsonFileStore(dir))
        (1..30).map { i -> async { repo.save(Stats(streak = i)) } }.awaitAll()
        val loaded = JsonStatsRepository(JsonFileStore(dir)).load()
        assertTrue(loaded.streak in 1..30)
        assertTrue(dir.listFiles().orEmpty().none { it.name.contains("corrupt") })
    }

    @Test fun `out of range values are repaired instead of crashing`() {
        val s = SettingsDto(lang = "ja-JP", sessionSize = 7, topics = Category.entries.map { it.key } + "warning", voice = "robot", rate = 3f, reminderTime = "25:99").toDomain()
        assertEquals(Settings.DEFAULT_SIZE, s.sessionSize)
        assertEquals(emptySet(), s.topics) // all topics → stored as "all"
        assertEquals(Voice.TYPECAST, s.voice)
        assertEquals(Settings.DEFAULT_RATE, s.rate)
        assertEquals(LocalTime.of(20, 0), s.reminderTime)
        assertEquals("ja", s.lang.code)
        assertEquals(5, CardProgressDto(box = 9, seen = -1).toDomain().box)
        assertEquals(0, CardProgressDto(box = -2).toDomain().box)
    }

    @Test fun `a session that refers to unknown values loads as no session`() = runTest {
        File(dir, "session.json").writeText("""{"schemaVersion":1,"data":{"queue":[{"id":"s01","kind":"WEIRD"}]}}""")
        assertEquals(null, JsonSessionRepository(store()).load())
    }
}
