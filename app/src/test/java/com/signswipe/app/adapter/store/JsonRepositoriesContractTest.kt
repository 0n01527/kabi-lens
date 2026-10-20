package com.signswipe.app.adapter.store

import com.signswipe.core.fakes.StateRepositoriesContract
import kotlinx.coroutines.Dispatchers
import org.junit.Rule
import org.junit.rules.TemporaryFolder

/** The JSON adapters satisfy the same contract as the in-memory fakes (TC-A01, TC-A02). */
class JsonRepositoriesContractTest : StateRepositoriesContract() {
    @get:Rule val tmp = TemporaryFolder()
    private val dir by lazy { tmp.newFolder("state") }
    private var store: JsonFileStore? = null
    private fun store() = store ?: JsonFileStore(dir, Dispatchers.Unconfined).also { store = it }

    override fun settings() = JsonSettingsRepository(store())
    override fun progress() = JsonProgressRepository(store())
    override fun stats() = JsonStatsRepository(store())
    override fun session() = JsonSessionRepository(store())
    override fun flags() = JsonAppFlagsRepository(store())
    override fun reopen() { store = null }
}
