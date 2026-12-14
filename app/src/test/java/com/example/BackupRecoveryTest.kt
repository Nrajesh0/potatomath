package com.example

import com.example.cloud.WorkerApiException
import com.example.viewmodel.BackupRecovery
import com.example.viewmodel.backupError
import org.junit.Assert.*
import org.junit.Test

class BackupRecoveryTest {
    @Test fun automaticRetriesBackOffAndResetOnRecovery() {
        val retry = BackupRecovery()
        var now = 100L
        assertEquals(0L, retry.waitMillis(now))
        assertFalse(retry.justSynced(now, true))
        for (delay in listOf(30000L, 90000L, 300000L, 900000L, 900000L)) {
            retry.failed(now)
            assertEquals(delay, retry.waitMillis(now))
            now += delay
            assertEquals(1L, retry.waitMillis(now - 1))
            assertEquals(0L, retry.waitMillis(now))
        }
        retry.succeeded(now)
        assertTrue(retry.justSynced(now + 8000L, true))
        assertFalse(retry.justSynced(now + 8000L, false))
        assertFalse(retry.justSynced(now + 15000L, true))
        retry.failed(now + 20000L)
        assertEquals(30000L, retry.waitMillis(now + 20000L))
        assertEquals(0L, BackupRecovery().waitMillis(now))
    }

    @Test fun permissionOrServiceFailuresNeverAssumeTakeover() {
        for (code in listOf("permission-denied", "unauthenticated", "unavailable", "resource-exhausted")) {
            val text = backupError(IllegalStateException(WorkerApiException(code, "private detail")))
            assertFalse(text.contains("private detail"))
            assertFalse(text.contains("sign in", ignoreCase = true))
            assertFalse(text.contains("update", ignoreCase = true))
            assertTrue(text.contains("this device"))
        }
    }
}
