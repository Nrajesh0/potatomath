package com.example

import com.example.cloud.canReuseBackupVersion
import com.example.rivals.*
import org.junit.Assert.*
import org.junit.Test

class BackendUsageTest {
    @Test fun unchangedProfileRetainsVersionButChangesAndBrokenPointersDoNot() {
        val saved = mapOf("updatedAt" to 7L, "xp" to 5L, "syncVersion" to 2L,
            "backupSnapshotId" to "abc", "backupSnapshotVersion" to 2L)
        val next = saved + mapOf("updatedAt" to 9L, "syncVersion" to 3L, "backupSnapshotVersion" to 3L)
        assertTrue(canReuseBackupVersion(saved, next, false))
        assertFalse(canReuseBackupVersion(saved, next, true))
        assertFalse(canReuseBackupVersion(saved, next + ("xp" to 6L), false))
        assertFalse(canReuseBackupVersion(saved, next + ("backupSnapshotId" to "def"), false))
        assertFalse(canReuseBackupVersion(saved - "backupSnapshotVersion", next, false))
        assertFalse(canReuseBackupVersion(saved + ("deletingAccount" to true), next, false))
    }

    @Test fun compactRoundReplacesQuestionsAndCannotLeakIntoAnotherGame() {
        val prior = mapOf("id" to "1", "mascot" to "pip", "phase" to "playing", "question" to "old")
        val frame = mapOf("liveOnly" to true, "id" to "1", "phase" to "playing", "score" to 4)
        val updated = prior.withRivalReply(frame)
        assertEquals("pip", updated["mascot"])
        assertFalse("question" in updated)
        assertEquals(4, updated["score"])
        assertTrue(runCatching { prior.withRivalReply(frame + ("id" to "2")) }.isFailure)
        val disabled = mapOf("enabled" to false)
        assertEquals(disabled, updated.withRivalReply(disabled))
    }

    @Test fun passivePollsBackOffDuringOutages() {
        assertEquals(listOf(0L, 2000L, 4000L, 8000L, 16000L, 32000L, 60000L, 60000L),
            (0..7).map(::rivalRetryDelay))
    }

    @Test fun answersSuppressDuplicatePollsButNeverDelayTheFinalCheck() {
        assertFalse(needsRivalPoll("playing", 200L, 8000L))
        assertFalse(needsRivalPoll("playing", 2200L, 8000L))
        assertTrue(needsRivalPoll("playing", 3500L, 8000L))
        assertTrue(needsRivalPoll("playing", 100L, 0L))
        assertTrue(needsRivalPoll("waiting", 100L, 5000L))
        assertEquals(12000L, rivalPollInterval("", true, false))
        assertEquals(30000L, rivalPollInterval("", false, false))
        assertEquals(40000L, rivalPollInterval("", false, true))
    }
}
