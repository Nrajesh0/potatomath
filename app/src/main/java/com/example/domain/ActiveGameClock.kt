package com.example.domain

/** Monotonic session time. Pauses preserve partial seconds and time already spent on a question. */
internal class ActiveGameClock(private val nowMs: () -> Long = { System.nanoTime() / 1_000_000L }) {
    private var origin = nowMs()
    private var pausedAt: Long? = null

    fun reset() {
        origin = nowMs()
        pausedAt = null
    }

    fun setPaused(paused: Boolean) {
        if (paused) {
            if (pausedAt == null) pausedAt = nowMs()
        } else {
            pausedAt?.let { origin += nowMs() - it }
            pausedAt = null
        }
    }

    fun elapsedMs(): Long = (pausedAt ?: nowMs()) - origin
    // Score against the clock even if the UI coroutine has not drawn its next tick.
    fun expired(durationSeconds: Int): Boolean = elapsedMs() >= durationSeconds * 1000L

    suspend fun awaitNextSecond(): Int {
        kotlinx.coroutines.delay(1000L - elapsedMs() % 1000L)
        return seconds()
    }

    fun seconds(): Int = (elapsedMs() / 1000L).toInt()
}

internal fun formatGameTime(seconds: Int): String =
    "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
