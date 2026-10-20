package com.signswipe.core

import com.signswipe.core.fakes.InMemoryAppFlagsRepository
import com.signswipe.core.fakes.InMemoryProgressRepository
import com.signswipe.core.fakes.InMemorySessionRepository
import com.signswipe.core.fakes.InMemorySettingsRepository
import com.signswipe.core.fakes.InMemoryStatsRepository
import com.signswipe.core.fakes.StateRepositoriesContract

class InMemoryRepositoriesContractTest : StateRepositoriesContract() {
    private val s = InMemorySettingsRepository()
    private val p = InMemoryProgressRepository()
    private val st = InMemoryStatsRepository()
    private val se = InMemorySessionRepository()
    private val f = InMemoryAppFlagsRepository()
    override fun settings() = s
    override fun progress() = p
    override fun stats() = st
    override fun session() = se
    override fun flags() = f
}
