package com.signswipe.core.application

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * One lock shared by every use case that reads-modifies-writes user state, so two quick taps
 * (e.g. answer + undo) can never interleave and lose an update. Injected (one instance per app).
 */
class StateLock {
    private val mutex = Mutex()
    suspend fun <T> write(block: suspend () -> T): T = mutex.withLock { block() }
}
