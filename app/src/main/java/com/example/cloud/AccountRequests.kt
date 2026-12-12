package com.example.cloud

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * A sync, Play callback or deletion owns the device's account write queue until its
 * response is committed locally. Offline gameplay uses independent Room transactions.
 * A queued operation must re-check the session after waiting.
 */
internal object AccountRequests {
    private val writes = Mutex()

    suspend fun <T> serial(block: suspend () -> T): T = writes.withLock { block() }
}
