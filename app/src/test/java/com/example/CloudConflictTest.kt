package com.example

import com.example.cloud.AccountRequests
import com.example.cloud.DeviceAccess
import com.example.cloud.deviceAccess
import com.example.cloud.UserCloudBackup
import com.example.cloud.applyCloudRevocations
import com.example.cloud.inspectProgress
import com.example.cloud.requireWalletAcknowledgements
import com.example.data.local.CurrencyChangeEventEntity
import com.example.data.local.UserProfileEntity
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class CloudConflictTest {
    @Test fun onlyTheSameAccountsUnchangedCloudCanSkipTheOfflineChoice() {
        val local = UserProfileEntity(ownerUid = "alice", xp = 150, localRevision = 8)
        val cloud = UserCloudBackup(userId = "alice", xp = 100, syncVersion = 5)
        fun safe(user: String, version: Long, revision: Long) =
            com.example.cloud.onlyLocalProgressChanged(local, cloud, user, version, revision)
        assertTrue(safe("alice", 5, 7))
        assertFalse(safe("bob", 5, 7))
        assertFalse(safe("alice", 4, 7))
        assertFalse(safe("alice", 5, 8))
        assertFalse(safe("alice", 5, -1))
        assertFalse(com.example.cloud.onlyLocalProgressChanged(local, cloud.copy(userId = "bob"), "alice", 5, 7))
    }

    @Test fun onlyMatchingServerRewardCanSkipDuelRestorePrompt() {
        val local=UserProfileEntity(ownerUid="a",xp=90)
        val cloud=UserCloudBackup(userId="a",syncVersion=6,xp=125,level=2,rivalBaseXp=90,rivalRewardVersion=6)
        assertNull(inspectProgress(local,cloud,false).conflict)
        assertNotNull(inspectProgress(local,cloud,true).conflict)
        assertNotNull(inspectProgress(local.copy(totalSolved=5),cloud,false).conflict)
        assertNotNull(inspectProgress(local.copy(xp=95),cloud,false).conflict)
        assertNotNull(inspectProgress(local,cloud.copy(syncVersion=7),false).conflict)
        assertNotNull(inspectProgress(local,cloud.copy(userId="b"),false).conflict)
    }

    @Test fun missingOrIncompleteDeviceResponsesNeverOpenTheSave() {
        assertEquals(DeviceAccess.Retry, deviceAccess(emptyMap()))
        assertEquals(DeviceAccess.Retry, deviceAccess(mapOf("status" to "active")))
        assertEquals(DeviceAccess.Retry, deviceAccess(mapOf("status" to "confirm", "generation" to "")))
        assertEquals(DeviceAccess.Moved, deviceAccess(mapOf("status" to "moved")))
        assertEquals(DeviceAccess.Confirm("two"), deviceAccess(mapOf("status" to "confirm", "generation" to "two")))
    }

    @Test fun signInChecksTheVersionOfTheSaveShownToThePlayer() {
        val a = UserProfileEntity(ownerUid = "a", xp = 50, completedLessonIds = "1,2")
        val cloud = UserCloudBackup(userId = "a", syncVersion = 6, xp = 50, completedLessonIds = "2,1")
        assertEquals(0L, inspectProgress(a, null, false).version)
        assertNull(inspectProgress(UserProfileEntity(), cloud, false).conflict)
        assertNull(inspectProgress(a, cloud.copy(sparkCoins = 800), false).conflict)
        val inspection = inspectProgress(a, cloud.copy(completedLessonIds = "1,3"), false)
        assertEquals(6L, inspection.version)
        assertEquals(a, inspection.conflict?.localProfile)
        assertEquals(6L, inspection.conflict?.cloudBackup?.syncVersion)
        assertNotNull(inspectProgress(a, cloud.copy(dailyChallengeDay = 15), false).conflict)
        assertNotNull(inspectProgress(UserProfileEntity(), cloud, true).conflict)
    }

    @Test fun missingDuplicateAndForeignWalletAcknowledgementsAreRejected() {
        val sent = listOf("one", "two")
        requireWalletAcknowledgements(sent, listOf("two"), listOf("one"))
        for (response in listOf(listOf("one"), listOf("one","one"), listOf("one","other"))) {
            assertThrows(IllegalStateException::class.java) {
                requireWalletAcknowledgements(sent, response, emptyList())
            }
        }
        assertThrows(IllegalStateException::class.java) {
            requireWalletAcknowledgements(sent, sent, listOf("two"))
        }
    }

    @Test fun canceledWaitingSyncCannotRaceAnotherAccountOrLeaveQueueLocked() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val actions = mutableListOf<String>()
        val first = launch(start = CoroutineStart.UNDISPATCHED) {
            AccountRequests.serial {
                actions.add("payment")
                gate.await()
                actions.add("committed")
            }
        }
        val stale = launch(start = CoroutineStart.UNDISPATCHED) {
            AccountRequests.serial { actions.add("stale sync") }
        }
        val next = launch(start = CoroutineStart.UNDISPATCHED) {
            AccountRequests.serial { actions.add("refund") }
        }
        assertEquals(listOf("payment"), actions)
        stale.cancelAndJoin()
        gate.complete(Unit)
        first.join()
        next.join()
        assertEquals(listOf("payment","committed","refund"), actions)
    }

    @Test fun rollbackClearsEquippedItemAndPreservesNewOfflineSpend() {
        val profile = UserProfileEntity(equippedHatId = "hat_red", prestigeStars = 4)
        val remote = UserCloudBackup(prestigeStars = 2)
        val reverted = CurrencyChangeEventEntity("old","SPEND","PRESTIGE_STAR_BUY", syncStatus = "REVERTED")
        val fresh = reverted.copy(eventId = "fresh", syncStatus = "PENDING")
        val result = applyCloudRevocations(profile, remote, listOf(reverted), listOf(fresh), setOf("hat_red"))
        assertEquals("hat_none", result.equippedHatId)
        assertEquals(3, result.prestigeStars)
        assertEquals(result, applyCloudRevocations(result, remote, listOf(reverted), listOf(fresh), setOf("hat_red")))
    }
}
