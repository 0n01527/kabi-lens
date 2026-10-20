package com.signswipe.app.adapter.store

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.File
import java.io.FileOutputStream

/**
 * Small JSON document store for user state (FR-120, FR-121, DESIGN §5.2).
 *
 * - Each document is `{"schemaVersion": n, "data": {...}}` in `<dir>/<name>.json`.
 * - Writes are atomic: temp file → fsync → rename, so a crash mid-write keeps the previous file.
 * - Unreadable/corrupt documents are moved to `<name>.corrupt-<millis>` and the default is returned.
 * - All access is serialised by one mutex so saves land in call order.
 */
class JsonFileStore(
    private val dir: File,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val migrations: Map<String, Map<Int, (JsonElement) -> JsonElement>> = emptyMap(),
) {
    private val mutex = Mutex()

    suspend fun <T> read(name: String, serializer: KSerializer<T>, default: () -> T): T = withContext(io) {
        mutex.withLock {
            val file = file(name)
            if (!file.exists()) return@withLock default()
            runCatching {
                val root = json.parseToJsonElement(file.readText(Charsets.UTF_8)).jsonObject
                val version = root["schemaVersion"]?.jsonPrimitive?.int ?: error("missing schemaVersion")
                var data: JsonElement = root["data"] ?: error("missing data")
                require(version <= SCHEMA_VERSION) { "file is from a newer app version ($version)" }
                for (v in version until SCHEMA_VERSION) {
                    data = migrations[name]?.get(v)?.invoke(data) ?: data
                }
                json.decodeFromJsonElement(serializer, data)
            }.getOrElse {
                quarantine(file)
                default()
            }
        }
    }

    suspend fun <T> write(name: String, serializer: KSerializer<T>, value: T) = withContext(io) {
        mutex.withLock {
            dir.mkdirs()
            val doc: JsonObject = buildJsonObject {
                put("schemaVersion", SCHEMA_VERSION)
                put("data", json.encodeToJsonElement(serializer, value))
            }
            val target = file(name)
            val tmp = File(dir, "$name.json.tmp")
            FileOutputStream(tmp).use { out ->
                out.write(json.encodeToString(JsonObject.serializer(), doc).toByteArray(Charsets.UTF_8))
                out.fd.sync()
            }
            if (!tmp.renameTo(target)) {
                // Some filesystems refuse rename over an existing file; fall back to delete + rename.
                target.delete()
                check(tmp.renameTo(target)) { "could not replace $target" }
            }
        }
    }

    suspend fun delete(name: String) = withContext(io) { mutex.withLock { file(name).delete() } }

    private fun file(name: String) = File(dir, "$name.json")

    private fun quarantine(file: File) {
        file.renameTo(File(dir, "${file.nameWithoutExtension}.corrupt-${nowMillis()}"))
    }

    companion object {
        const val SCHEMA_VERSION = 1
        internal val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    }
}
