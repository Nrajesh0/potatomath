package com.example

import com.example.cloud.AccountRequests
import com.example.cloud.walletReceipt
import com.example.cloud.revokedPurchaseItems
import com.example.cloud.ConfirmedBackup
import com.example.cloud.mergeProfiles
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
    @Test fun onlyTheSameVerifiedSaveCanSkipTheOfflineChoice() {
        val changed = inspectProgress(phone, remote.copy(syncVersion = 5), false)
        assertNotNull(changed.conflict)
        assertNull(backup.reconcile(changed, "device1", 100).conflict)
        assertNotNull(backup.reconcile(changed, "device2", 100).conflict)
        assertNotNull(backup.copy(revision = -1).reconcile(changed, "device1", 100).conflict)
        assertNotNull(backup.copy(uid = "bob").reconcile(changed, "device1", 100).conflict)
    }

    private val backup = ConfirmedBackup("alice", version = 5, revision = 7, time = 200, generation = "device1")
    private val phone = UserProfileEntity(ownerUid = "alice", level = 13, xp = 7000, totalSolved = 401,
        localRevision = 8, sparkCoins = 125, completedLessonIds = "1,2")
    private val remote = UserCloudBackup(userId = "alice", level = 13, xp = 7010, totalSolved = 400,
        syncVersion = 6, sparkCoins = 120, earnedCoins = 20, completedLessonIds = "1,3")

    @Test fun routineSyncCombinesOfflinePlayAndCloudRewardsWithoutAnotherChoice() {
        val inspection = inspectProgress(phone, remote, hasPending = true)
        assertNotNull(inspection.conflict)
        val decision = backup.reconcile(inspection, "device1", 100)
        assertNull(decision.conflict)
        assertEquals(6L, decision.version)
        val pending = CurrencyChangeEventEntity("one","EARN","PRACTICE", coinsDelta = 5)
        val combined = mergeProfiles(phone, remote, "alice", listOf(pending))
        assertEquals(7010, combined.xp)
        assertEquals(401, combined.totalSolved)
        assertEquals(setOf("1","2","3"), combined.completedLessonIds.split(",").toSet())
        assertEquals(125, combined.sparkCoins)
    }

    @Test fun returningUserDoesNotSeeAnotherChoiceForHiddenProgressDifferences() {
        val local = phone.copy(localRevision = 7)
        val cloud = remote.copy(xp = 7000, completedLessonIds = "1,2")
        val changed = inspectProgress(local, cloud, false)
        assertNotNull(changed.conflict)
        assertNull(backup.reconcile(changed, "device1", 100).conflict)
        val legacy = backup.copy(generation = null)
        assertNull(legacy.reconcile(changed, "device1", 100).conflict)
        assertNotNull(legacy.reconcile(changed, "device1", 201).conflict)
        assertNotNull(legacy.reconcile(changed, null, 100).conflict)
    }

    @Test fun noAutomaticMergeAcrossAccountTransferOrRegressedSave() {
        val changed = inspectProgress(phone, remote, false)
        for (checkpoint in listOf(backup.copy(uid = "bob"), backup.copy(version = 0),
            backup.copy(version = 7), backup.copy(revision = -1), backup.copy(revision = 9))) {
            assertNotNull(checkpoint.reconcile(changed, "device1", 100).conflict)
        }
        assertNotNull(backup.reconcile(changed, null, 100).conflict)
        assertNotNull(backup.reconcile(changed, "device2", 100).conflict)
        val foreign = inspectProgress(phone, remote.copy(userId = "bob"), false)
        assertNotNull(backup.reconcile(foreign, "device1", 100).conflict)
        val guest = inspectProgress(phone.copy(ownerUid = ""), remote, false)
        assertNotNull(backup.reconcile(guest, "device1", 100).conflict)
    }

    @Test fun legacyLocalOnlyChangeStillNeedsEvidenceOfTheSameLogin() {
        val old = backup.copy(generation = null)
        val localOnly = inspectProgress(phone, remote.copy(syncVersion = 5), false)
        assertNotNull(localOnly.conflict)
        assertNull(old.reconcile(localOnly, "device1", 100).conflict)
        assertNotNull(old.reconcile(localOnly, "other", 201).conflict)
        assertNotNull(old.reconcile(localOnly, null, 100).conflict)
    }

    @Test fun overlappingRewardsRequireAnUnbrokenChainOfUnseenServerReceipts() {
        val common = backup.copy(xp = 6970)
        val awards = mapOf("rival_first" to 30L, "rival_second" to 10L)
        val paid = remote.copy(rivalBaseXp = 6970, rivalRewardVersion = 7, syncVersion = 7)
        fun extra(c: UserCloudBackup = paid, ids: Set<String> = emptySet(), generation: String = "device1") =
            common.unmergedDuelXp(phone, c, generation, awards, ids)
        assertEquals(40, extra())
        assertEquals(7040, mergeProfiles(phone, paid, "alice", emptyList(), extra()).xp)
        assertEquals(0, extra(ids = awards.keys))
        assertEquals(0, extra(ids = setOf("rival_first")))
        assertEquals(0, extra(generation = "other"))
        assertEquals(0, extra(paid.copy(syncVersion = 8)))
        assertEquals(0, extra(paid.copy(userId = "bob")))
        assertEquals(0, extra(paid.copy(xp = 7011)))
        assertEquals(0, extra(paid.copy(rivalBaseXp = 6980)))
        assertEquals(0, backup.unmergedDuelXp(phone, paid, "device1", awards, emptySet()))
        assertEquals(0, common.unmergedDuelXp(phone, paid, "device1", mapOf("rival_x" to 40L), emptySet()))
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

    @Test fun onlyConfirmedOrPendingPurchasesProtectAMascotAndHerGift() {
        val freya = "mascot_frost_queen"
        val gift = "fx_frost_blizzard"
        val returned = CurrencyChangeEventEntity("old", "SPEND", "MASCOT_PURCHASE",
            sourceId = freya, syncStatus = "REVERTED", createdAtMillis = 100L)
        val history = listOf(returned,
            returned.copy(eventId = "copy", syncStatus = "DUPLICATE_IGNORED", createdAtMillis = 200L),
            returned.copy(eventId = "held", syncStatus = "HELD", createdAtMillis = 300L))
        val fresh = returned.copy(eventId = "new", syncStatus = "PENDING", createdAtMillis = 10L)
        val removed = revokedPurchaseItems(history, emptyList(), emptyList())
        assertEquals(setOf(freya, gift), removed)
        assertEquals(setOf(freya), revokedPurchaseItems(history, emptyList(), listOf(gift)))
        assertTrue(revokedPurchaseItems(history, listOf(fresh), emptyList()).isEmpty())
        assertTrue(revokedPurchaseItems(history + fresh.copy(syncStatus = "ACCEPTED"), emptyList(), emptyList()).isEmpty())
        val claim = returned.copy(eventId = "streak", direction = "EARN",
            sourceType = "FREYA_STREAK", syncStatus = "ACCEPTED", coinsDelta = 6000)
        assertTrue(revokedPurchaseItems(history + claim, emptyList(), emptyList()).isEmpty())
        val p = UserProfileEntity(equippedMascotId = freya, equippedThemeId = gift)
        val result = applyCloudRevocations(p, UserCloudBackup(), history, emptyList(), removed)
        assertEquals("mascot_pip", result.equippedMascotId)
        assertEquals("theme_default", result.equippedThemeId)
    }

    @Test fun historicalCorrectionsMustAgreeWithThisChunk() {
        val sent = listOf("paid", "waiting")
        val good = mapOf("acceptedEventIds" to listOf("paid"), "heldEventIds" to listOf("waiting"),
            "resolvedRewardIds" to listOf("old"), "duplicateEventIds" to listOf("old", "paid"))
        assertEquals(setOf("old", "paid"), walletReceipt(sent, good).duplicates)
        for (bad in listOf(
            good + ("duplicateEventIds" to listOf("foreign")),
            good + ("resolvedRewardIds" to listOf("old", "waiting")),
            good + ("duplicateEventIds" to listOf("paid", "paid")),
            good + ("acceptedEventIds" to listOf("paid", 5)),
            good + ("resolvedRewardIds" to "old")
        )) assertThrows(IllegalStateException::class.java) { walletReceipt(sent, bad) }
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
