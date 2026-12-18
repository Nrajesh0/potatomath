package com.example

import android.content.Context
import com.example.cloud.DeletionRecovery
import com.example.cloud.unresolvedPlayOrders
import com.example.cloud.restorePlayReceipts
import com.example.data.local.CreditedPurchaseEntity
import com.example.cloud.ConfirmedBackup
import com.example.cloud.UserCloudBackup
import com.example.cloud.mergeProfiles
import com.example.data.local.CurrencyChangeEventEntity
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.NumSparkDatabase
import com.example.data.local.UnlockedRewardEntity
import com.example.data.local.UserProfileEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AccountDatabaseLifecycleTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        NumSparkDatabase.clearCachedInstancesForTests()
        context.databaseList().forEach { dbName ->
            context.deleteDatabase(dbName)
        }
    }

    @After
    fun tearDown() {
        NumSparkDatabase.clearCachedInstancesForTests()
        context.databaseList().forEach { dbName ->
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun acceptedDeletionClearsOnlyThatPlayersLeagueMembership() = runBlocking {
        val owner = com.example.league.LeagueMembership.register("alice")
        val league = context.getSharedPreferences("league_membership", Context.MODE_PRIVATE)
        for (uid in listOf("alice", "bob")) {
            league.edit().putString("ticket:$uid", "demo-$uid")
                .putInt("week:$uid", 15).putLong("login:$uid", 400L).commit()
        }
        DeletionRecovery.begin(context, "alice", erase = true, replace = false)
        assertEquals("demo-alice", league.getString("ticket:alice", null))
        DeletionRecovery.accept(context, "alice")
        com.example.league.LeagueMembership.update("alice", owner) {
            league.edit().putString("ticket:alice", "late").apply()
        }
        for (key in listOf("ticket", "week", "login")) {
            assertFalse(league.contains("$key:alice"))
            assertTrue(league.contains("$key:bob"))
        }
        assertEquals("demo-bob", league.getString("ticket:bob", null))
    }

    @Test
    fun offlineLookupOnlyFindsTheOwnerAndLeavesGuestUnclaimed() = runBlocking {
        val guest = NumSparkDatabase.forAccount(context, null).numSparkDao()
        guest.upsertProfile(UserProfileEntity(xp = 450, onboardingCompleted = true))
        assertFalse(NumSparkDatabase.hasOwnedSave(context, "alice"))
        assertEquals(450, NumSparkDatabase.guestForImport(context, "alice")!!.profile.xp)
        NumSparkDatabase.forAccount(context, "alice").numSparkDao()
            .upsertProfile(UserProfileEntity(ownerUid = "alice", xp = 130))
        assertTrue(NumSparkDatabase.hasOwnedSave(context, "alice"))
        assertFalse(NumSparkDatabase.hasOwnedSave(context, "bob"))
        assertEquals(450, guest.getProfileOnce()!!.xp)
    }

    @Test
    fun developerCoinsFollowFirstAccountAndQueueSignedInGrants() = runBlocking {
        if (!BuildConfig.DEVELOPER_FEATURES) return@runBlocking
        val guest = NumSparkDatabase.forAccount(context, null)
        com.example.data.repository.NumSparkRepository(guest.numSparkDao(), guest).redeemCode("FRENCHFRIES")
        val a = NumSparkDatabase.forAccount(context, "alice", NumSparkDatabase.guestForImport(context, "alice"))
        assertEquals(99_999, a.numSparkDao().getProfileOnce()!!.sparkCoins)
        val signedIn = com.example.data.repository.NumSparkRepository(a.numSparkDao(), a)
        signedIn.redeemCode("FRENCHFRIES")
        val grants = signedIn.pendingCurrencyEvents().filter { it.sourceType == "TESTER_COINS" }
        assertEquals(listOf(10_000, 99_899), grants.map { it.coinsDelta }.sorted())
        assertEquals(109_999, a.numSparkDao().getProfileOnce()!!.sparkCoins)
    }

    @Test
    fun pendingDeletionSurvivesOtherAccountsAndLegacyMigration() = runBlocking {
        context.getSharedPreferences("pending_account_deletion", Context.MODE_PRIVATE).edit()
            .putString("uid", "alice").putBoolean("erase", true).commit()
        DeletionRecovery.begin(context, "bob", erase = true, replace = false)
        assertTrue(DeletionRecovery.pending(context, "alice"))
        assertTrue(DeletionRecovery.pending(context, "bob"))
        assertTrue(runCatching { DeletionRecovery.begin(context, "alice", false, true) }.isFailure)
        DeletionRecovery.forgetUnconfirmed(context, "bob")
        assertTrue(DeletionRecovery.pending(context, "alice"))
        DeletionRecovery.accept(context, "alice")
        assertTrue(DeletionRecovery.unresolved(context).isEmpty())
    }

    @Test
    fun importConsentExpiresWhenOnlyLedgerChanges() = runBlocking {
        val guest = NumSparkDatabase.forAccount(context, null).numSparkDao()
        guest.upsertProfile(UserProfileEntity(xp = 55))
        val review = requireNotNull(NumSparkDatabase.guestForImport(context, "alice"))
        guest.upsertCurrencyEvent(CurrencyChangeEventEntity("new", "EARN", "PRACTICE", coinsDelta = 5))
        assertTrue(runCatching { NumSparkDatabase.forAccount(context, "alice", review) }.isFailure)
        assertEquals("", guest.getProfileOnce()!!.ownerUid)
    }

    @Test
    fun deletionCannotDiscardALateReceipt() = runBlocking {
        NumSparkDatabase.forAccount(context, "alice")
        val guest = NumSparkDatabase.forAccount(context, null).numSparkDao()
        guest.upsertProfile(UserProfileEntity())
        DeletionRecovery.begin(context, "alice", erase = false, replace = true)
        guest.recordPendingPlayPurchaseAtomically("late", "pack_gems_starter")
        val result = runCatching { DeletionRecovery.accept(context, "alice") }
        assertTrue(result.exceptionOrNull() is com.example.data.local.GuestChangedException)
        assertTrue(NumSparkDatabase.hasSavedGuestProgress(context))
        assertEquals(1, guest.getAllCreditedPurchasesOnce().size)
        assertTrue(NumSparkDatabase.hasOwnedSave(context, "alice"))
    }

    @Test
    fun legacyReplacementNeedsGuestReview() = runBlocking {
        NumSparkDatabase.forAccount(context, "alice")
        val guest = NumSparkDatabase.forAccount(context, null).numSparkDao()
        guest.upsertProfile(UserProfileEntity(xp = 42))
        context.getSharedPreferences("pending_account_deletion", Context.MODE_PRIVATE).edit()
            .putString("uid", "alice").putBoolean("accepted", true).putBoolean("replace", true).commit()
        val result = runCatching { DeletionRecovery.finishConfirmed(context) }
        assertTrue(result.exceptionOrNull() is DeletionRecovery.GuestConflict)
        assertEquals(42, guest.getProfileOnce()!!.xp)
    }

    @Test
    fun recoveryChoiceOnlyChangesTheReviewedJournal() = runBlocking {
        NumSparkDatabase.forAccount(context, "alice")
        NumSparkDatabase.forAccount(context, "bob")
        val guest = NumSparkDatabase.forAccount(context, null).numSparkDao()
        guest.upsertProfile(UserProfileEntity(xp = 10))
        for (uid in listOf("alice", "bob")) {
            DeletionRecovery.begin(context, uid, erase = false, replace = true)
        }
        guest.upsertProfile(UserProfileEntity(xp = 11))
        for (uid in listOf("alice", "bob")) {
            val failed = runCatching { DeletionRecovery.accept(context, uid) }
            assertTrue(failed.exceptionOrNull() is com.example.data.local.GuestChangedException)
        }
        val first = runCatching { DeletionRecovery.finishConfirmed(context) }.exceptionOrNull()
            as DeletionRecovery.GuestConflict
        val other = if (first.uid == "alice") "bob" else "alice"
        val prefs = context.getSharedPreferences("pending_account_deletion", Context.MODE_PRIVATE)
        val second = DeletionRecovery.GuestConflict(other, requireNotNull(prefs.getString("op:$other", null)), first.fingerprint)
        DeletionRecovery.reviewGuest(context, second, replace = false)
        assertFalse(prefs.getBoolean("erase:${first.uid}", false))
        assertTrue(prefs.getBoolean("erase:$other", false))
    }

    @Test
    fun occupiedGuestBeforeJournalCannotSilentlyEraseAccountCopy() = runBlocking {
        NumSparkDatabase.forAccount(context, "alice")
        val guest = NumSparkDatabase.forAccount(context, null).numSparkDao()
        guest.upsertProfile(UserProfileEntity(xp = 70))
        DeletionRecovery.begin(context, "alice", erase = false, replace = false)
        val result = runCatching { DeletionRecovery.accept(context, "alice") }
        assertTrue(result.exceptionOrNull() is com.example.data.local.GuestChangedException)
        assertTrue(NumSparkDatabase.hasOwnedSave(context, "alice"))
        assertEquals(70, guest.getProfileOnce()!!.xp)
    }

    @Test
    fun lateDeletionCannotOverwriteNewGuestProgress() = runBlocking {
        val account = NumSparkDatabase.forAccount(context, "alice").numSparkDao()
        account.upsertProfile(UserProfileEntity(ownerUid = "alice", xp = 160))
        val guest = NumSparkDatabase.forAccount(context, null).numSparkDao()
        guest.upsertProfile(UserProfileEntity(xp = 30))
        DeletionRecovery.begin(context, "alice", erase = false, replace = true)
        guest.upsertProfile(UserProfileEntity(xp = 55))
        val result = runCatching { DeletionRecovery.accept(context, "alice") }
        assertTrue(result.exceptionOrNull() is com.example.data.local.GuestChangedException)
        assertEquals(55, guest.getProfileOnce()!!.xp)
        assertEquals(160, account.getProfileOnce()!!.xp)
        val conflict = runCatching { DeletionRecovery.finishConfirmed(context) }.exceptionOrNull()
            as DeletionRecovery.GuestConflict
        guest.upsertProfile(UserProfileEntity(xp = 56))
        DeletionRecovery.reviewGuest(context, conflict, replace = true)
        val refreshed = runCatching { DeletionRecovery.finishConfirmed(context) }.exceptionOrNull()
            as DeletionRecovery.GuestConflict
        assertEquals(56, guest.getProfileOnce()!!.xp)
        DeletionRecovery.reviewGuest(context, refreshed, replace = false)
        assertEquals("alice", DeletionRecovery.finishConfirmed(context))
        DeletionRecovery.begin(context, "alice", erase = true, replace = false)
        assertTrue(runCatching { DeletionRecovery.reviewGuest(context, refreshed, replace = true) }.isFailure)
        DeletionRecovery.forgetUnconfirmed(context, "alice")
        assertEquals(56, guest.getProfileOnce()!!.xp)
    }

    @Test
    fun interruptedDeletionWaitsForConfirmationAndRespectsTheSavedChoice() = runBlocking {
        val dao = NumSparkDatabase.forAccount(context, "alice").numSparkDao()
        dao.upsertProfile(UserProfileEntity(ownerUid = "alice", xp = 280))
        DeletionRecovery.begin(context, "alice", erase = false, replace = false)
        NumSparkDatabase.clearCachedInstancesForTests()
        assertTrue(DeletionRecovery.finishConfirmed(context) == null)
        assertFalse(DeletionRecovery.pending(context, "bob"))
        assertEquals(280, NumSparkDatabase.forAccount(context, "alice").numSparkDao().getProfileOnce()!!.xp)
        DeletionRecovery.accept(context, "alice")
        assertEquals(280, NumSparkDatabase.forAccount(context, null).numSparkDao().getProfileOnce()!!.xp)
        assertTrue(DeletionRecovery.finishConfirmed(context) == null)
    }

    @Test
    fun repeatedStartupPreservesOwnedRewardsAndOriginalUnlockTimes() = runBlocking {
        val database = NumSparkDatabase.forAccount(context, null)
        val dao = database.numSparkDao()
        val starter = UnlockedRewardEntity("mascot_pip", 123L)
        val earned = UnlockedRewardEntity("mascot_mochi", 456L)
        dao.insertUnlockedReward(starter)
        dao.insertUnlockedReward(earned)
        val repository = com.example.data.repository.NumSparkRepository(dao, database)
        repository.ensureInitialized()
        val first = dao.getAllUnlockedRewardsOnce().toSet()
        assertTrue(first.containsAll(listOf(starter, earned)))
        assertTrue(first.any { it.rewardId == "title_spark" })
        repository.ensureInitialized()
        assertEquals(first, dao.getAllUnlockedRewardsOnce().toSet())
    }

    @Test
    fun deletePrimaryAccount_keepsLocalProgressInOfflineGuestProfile() = runBlocking {
        // User plays offline, then signs into Account A (claims numspark_offline.db).
        val accountADb = NumSparkDatabase.forAccount(context, "uid_alice")
        accountADb.numSparkDao().upsertProfile(
            UserProfileEntity(
                ownerUid = "uid_alice",
                displayName = "Alice",
                xp = 950,
                level = 8,
                sparkCoins = 640,
                onboardingCompleted = true
            )
        )
        accountADb.numSparkDao().insertUnlockedReward(UnlockedRewardEntity("mascot_mochi"))

        // Account deletion without "erase local" keeps local progress as guest save.
        NumSparkDatabase.handleDeletedCloudAccount(
            context = context,
            deletedUid = "uid_alice",
            eraseLocalData = false
        )

        val guestAfterDelete = NumSparkDatabase.forAccount(context, null)
        val guestProfile = guestAfterDelete.numSparkDao().getProfileOnce()!!
        assertEquals("", guestProfile.ownerUid)
        assertEquals("Alice", guestProfile.displayName)
        assertEquals(950, guestProfile.xp)
        assertEquals(8, guestProfile.level)
        assertEquals(640, guestProfile.sparkCoins)
        assertTrue(guestProfile.onboardingCompleted)
        assertTrue(guestAfterDelete.numSparkDao().isRewardUnlocked("mascot_mochi"))
    }

    @Test
    fun deletePrimaryAccount_withEraseLocal_resetsOfflineProfileToFreshStart() = runBlocking {
        val accountADb = NumSparkDatabase.forAccount(context, "uid_alice")
        accountADb.numSparkDao().upsertProfile(
            UserProfileEntity(
                ownerUid = "uid_alice",
                displayName = "Alice",
                xp = 950,
                level = 8,
                sparkCoins = 640,
                onboardingCompleted = true
            )
        )
        accountADb.numSparkDao().insertUnlockedReward(UnlockedRewardEntity("mascot_mochi"))

        NumSparkDatabase.handleDeletedCloudAccount(
            context = context,
            deletedUid = "uid_alice",
            eraseLocalData = true
        )

        val guestAfterErase = NumSparkDatabase.forAccount(context, null)
        val guestProfile = guestAfterErase.numSparkDao().getProfileOnce()!!
        assertEquals("", guestProfile.ownerUid)
        assertEquals(0, guestProfile.xp)
        assertEquals(1, guestProfile.level)
        assertEquals(100, guestProfile.sparkCoins)
        assertFalse(guestProfile.onboardingCompleted)
        assertFalse(guestAfterErase.numSparkDao().isRewardUnlocked("mascot_mochi"))
    }

    @Test
    fun signOutAndSwitchAccounts_keepsAccountsAndGuestCompletelyIsolated() = runBlocking {
        val dbA = NumSparkDatabase.forAccount(context, "uid_alice")
        dbA.numSparkDao().upsertProfile(
            UserProfileEntity(
                ownerUid = "uid_alice",
                displayName = "Alice",
                xp = 1200,
                onboardingCompleted = true
            )
        )
        dbA.numSparkDao().insertUnlockedReward(UnlockedRewardEntity("mascot_mochi"))

        // Sign out -> switches to separate guest DB without exposing Alice's mascots or XP.
        val guestDb = NumSparkDatabase.forAccount(context, null)
        assertEquals(null, guestDb.numSparkDao().getProfileOnce()?.xp)
        assertFalse(guestDb.numSparkDao().isRewardUnlocked("mascot_mochi"))
        guestDb.numSparkDao().upsertProfile(
            UserProfileEntity(ownerUid = "", displayName = "GuestPlayer", xp = 75, onboardingCompleted = true)
        )

        // User B signs in -> isolated DB for B, zero data from Alice or Guest.
        val dbB = NumSparkDatabase.forAccount(context, "uid_bob")
        val profileB = dbB.numSparkDao().getProfileOnce()!!
        assertEquals("uid_bob", profileB.ownerUid)
        assertEquals(0, profileB.xp)
        assertFalse(dbB.numSparkDao().isRewardUnlocked("mascot_mochi"))
        dbB.numSparkDao().upsertProfile(profileB.copy(displayName = "Bob", xp = 330, onboardingCompleted = true))

        // Alice signs back in -> restores Alice's exact DB.
        val dbARestored = NumSparkDatabase.forAccount(context, "uid_alice")
        val profileA = dbARestored.numSparkDao().getProfileOnce()!!
        assertEquals("Alice", profileA.displayName)
        assertEquals(1200, profileA.xp)
        assertTrue(dbARestored.numSparkDao().isRewardUnlocked("mascot_mochi"))

        // Now Bob deletes Bob's account -> preserves Guest's existing 75 XP save & Alice's 1200 XP save.
        NumSparkDatabase.handleDeletedCloudAccount(context, "uid_bob", eraseLocalData = false)
        val guestAfterBobDelete = NumSparkDatabase.forAccount(context, null)
        val postDeleteGuestProfile = guestAfterBobDelete.numSparkDao().getProfileOnce()!!
        assertEquals("", postDeleteGuestProfile.ownerUid)
        assertEquals("GuestPlayer", postDeleteGuestProfile.displayName)
        assertEquals(75, postDeleteGuestProfile.xp)

        val aliceStillIntact = NumSparkDatabase.forAccount(context, "uid_alice").numSparkDao().getProfileOnce()!!
        assertEquals(1200, aliceStillIntact.xp)
    }

    @Test
    fun deleteSecondaryAccount_explicitOverwriteImportsIntoGuestOnlyWhenChosen() = runBlocking {
        val guestDb = NumSparkDatabase.forAccount(context, null)
        guestDb.numSparkDao().upsertProfile(
            UserProfileEntity(ownerUid = "", displayName = "GuestPlayer", xp = 75, onboardingCompleted = true)
        )
        val dbB = NumSparkDatabase.forAccount(context, "uid_bob")
        val profileB = dbB.numSparkDao().getProfileOnce()!!
        dbB.numSparkDao().upsertProfile(profileB.copy(displayName = "Bob", xp = 330, onboardingCompleted = true))

        NumSparkDatabase.handleDeletedCloudAccount(
            context = context,
            deletedUid = "uid_bob",
            eraseLocalData = false,
            overwriteExistingGuest = true
        )

        val guestAfterOverwrite = NumSparkDatabase.forAccount(context, null).numSparkDao().getProfileOnce()!!
        assertEquals("", guestAfterOverwrite.ownerUid)
        assertEquals("Bob", guestAfterOverwrite.displayName)
        assertEquals(330, guestAfterOverwrite.xp)
    }

    @Test
    fun laterGuestSavesCanMoveOnlyOnceAndNeverIntoAnExistingAccount() = runBlocking {
        suspend fun dao(uid: String?) = NumSparkDatabase.forAccount(context, uid).numSparkDao()
        suspend fun play(xp: Int, id: String) {
            val guest = dao(null)
            guest.upsertProfile(UserProfileEntity(xp = xp, onboardingCompleted = true))
            guest.insertUnlockedReward(UnlockedRewardEntity(id))
        }
        play(100, "mascot_mochi")
        val first = requireNotNull(NumSparkDatabase.guestForImport(context, "a"))
        assertTrue(runCatching { NumSparkDatabase.forAccount(context, "b", first) }.isFailure)
        NumSparkDatabase.forAccount(context, "a", first)
        assertFalse(dao(null).isRewardUnlocked("mascot_mochi"))
        play(200, "mascot_b")
        val existing = requireNotNull(NumSparkDatabase.guestForImport(context, "a", compareExisting = true))
        assertFalse(existing.canMove)
        assertTrue(runCatching { NumSparkDatabase.forAccount(context, "a", existing) }.isFailure)
        val second = requireNotNull(NumSparkDatabase.guestForImport(context, "b"))
        NumSparkDatabase.forAccount(context, "b", second)
        assertTrue(runCatching { NumSparkDatabase.forAccount(context, "c", second) }.isFailure)
        play(300, "mascot_c")
        NumSparkDatabase.forAccount(context, "c", requireNotNull(NumSparkDatabase.guestForImport(context, "c")))
        NumSparkDatabase.clearCachedInstancesForTests()
        assertEquals(100, dao("a").getProfileOnce()!!.xp)
        assertEquals(200, dao("b").getProfileOnce()!!.xp)
        assertEquals(300, dao("c").getProfileOnce()!!.xp)
        assertTrue(dao("b").isRewardUnlocked("mascot_b"))
        assertFalse(dao("b").isRewardUnlocked("mascot_mochi"))
        assertFalse(dao("c").isRewardUnlocked("mascot_b"))
        assertFalse(dao(null).isRewardUnlocked("mascot_c"))
        NumSparkDatabase.handleDeletedCloudAccount(context, "b")
        assertEquals(200, dao(null).getProfileOnce()!!.xp)
        assertEquals(null, NumSparkDatabase.guestForImport(context, "d"))
        assertEquals(300, dao("c").getProfileOnce()!!.xp)
    }

    @Test
    fun rewardChangesInvalidateConsentAndPurchasesNeverMove() = runBlocking {
        val guest = NumSparkDatabase.forAccount(context, null).numSparkDao()
        guest.upsertProfile(UserProfileEntity(xp = 10))
        val before = requireNotNull(NumSparkDatabase.guestForImport(context, "a"))
        guest.insertUnlockedReward(UnlockedRewardEntity("mascot_mochi"))
        assertTrue(runCatching { NumSparkDatabase.forAccount(context, "a", before) }.isFailure)
        guest.insertCreditedPurchase(com.example.data.local.CreditedPurchaseEntity("order", "pack", 0, 80))
        val after = requireNotNull(NumSparkDatabase.guestForImport(context, "a"))
        assertFalse(after.canMove)
        assertTrue(runCatching { NumSparkDatabase.forAccount(context, "a", after) }.isFailure)
        assertEquals("", guest.getProfileOnce()!!.ownerUid)
    }

    @Test
    fun aChangedGuestSaveRequiresFreshApproval() = runBlocking {
        val guest = NumSparkDatabase.forAccount(context, null).numSparkDao()
        guest.upsertProfile(UserProfileEntity(xp = 10))
        val shown = requireNotNull(NumSparkDatabase.guestForImport(context, "alice"))
        guest.upsertProfile(shown.profile.copy(xp = 20))
        val result = runCatching { NumSparkDatabase.forAccount(context, "alice", shown) }
        assertTrue(result.exceptionOrNull() is IllegalStateException)
        assertEquals("", guest.getProfileOnce()!!.ownerUid)
        assertEquals(20, NumSparkDatabase.guestForImport(context, "alice")?.profile?.xp)
    }

    @Test
    fun keepingGuestSeparateSurvivesRestartAndAccountDeletion() = runBlocking {
        val guest = NumSparkDatabase.forAccount(context, null).numSparkDao()
        guest.upsertProfile(UserProfileEntity(displayName = "Sam", xp = 320, onboardingCompleted = true))
        assertEquals(320, NumSparkDatabase.guestForImport(context, "alice")?.profile?.xp)
        assertEquals("", guest.getProfileOnce()!!.ownerUid)
        val account = NumSparkDatabase.forAccount(context, "alice").numSparkDao()
        assertEquals(0, account.getProfileOnce()!!.xp)
        NumSparkDatabase.clearCachedInstancesForTests()
        assertTrue(NumSparkDatabase.hasSavedGuestProgress(context))
        assertEquals(null, NumSparkDatabase.guestForImport(context, "bob"))
        NumSparkDatabase.handleDeletedCloudAccount(context, "alice")
        assertEquals(320, NumSparkDatabase.forAccount(context, null).numSparkDao().getProfileOnce()!!.xp)
        assertEquals(0, NumSparkDatabase.forAccount(context, "bob").numSparkDao().getProfileOnce()!!.xp)
    }

    @Test
    fun firstLoginClaimsOfflineSaveThenDeletingPrimaryPreservesGuestAndOtherUsers() = runBlocking {
        suspend fun dao(uid: String?) = NumSparkDatabase.forAccount(context, uid).numSparkDao()
        dao(null).upsertProfile(UserProfileEntity(xp = 420, onboardingCompleted = true))
        val review = requireNotNull(NumSparkDatabase.guestForImport(context, "alice"))
        NumSparkDatabase.forAccount(context, "alice", review)
        assertEquals(420, dao("alice").getProfileOnce()!!.xp)
        dao(null).upsertProfile(UserProfileEntity(xp = 91, onboardingCompleted = true))
        assertEquals(0, dao("bob").getProfileOnce()!!.xp)
        dao("bob").upsertProfile(UserProfileEntity(ownerUid = "bob", xp = 210, onboardingCompleted = true))
        assertEquals(420, dao("alice").getProfileOnce()!!.xp)
        NumSparkDatabase.handleDeletedCloudAccount(context, "alice", eraseLocalData = false)
        NumSparkDatabase.clearCachedInstancesForTests()
        assertEquals(91, dao(null).getProfileOnce()!!.xp)
        assertEquals(210, dao("bob").getProfileOnce()!!.xp)
        assertEquals(0, dao("charlie").getProfileOnce()!!.xp)
        assertEquals(91, dao(null).getProfileOnce()!!.xp)
    }

    @Test
    fun offlineXpAndDuelAwardSurviveRestartBeforeBackupPush() = runBlocking {
        val db = NumSparkDatabase.forAccount(context, "alice")
        val dao = db.numSparkDao()
        val phone = UserProfileEntity(ownerUid = "alice", xp = 115, level = 1, localRevision = 8)
        dao.upsertProfile(phone)
        val checkpoint = ConfirmedBackup("alice", 5, 7, 200, "session", xp = 100)
        val cloud = UserCloudBackup(userId = "alice", xp = 110, level = 1, syncVersion = 6,
            rivalBaseXp = 100, rivalRewardVersion = 6, earnedCoins = 5, sparkCoins = 105)
        val award = CurrencyChangeEventEntity("rival_one", "EARN", "RIVALS_REWARD",
            coinsDelta = 5, syncStatus = "ACCEPTED")
        suspend fun restore(current: UserProfileEntity, ids: List<String>): UserProfileEntity {
            val extra = checkpoint.unmergedDuelXp(current, cloud, "session",
                mapOf(award.eventId to 10L), ids.toSet())
            return mergeProfiles(current, cloud, "alice", emptyList(), extra)
        }
        val merged = restore(phone, dao.appliedRivalEventIds())
        assertEquals(125, merged.xp)
        assertEquals(2, merged.level)
        assertTrue(dao.replaceAllDataAtomically(
            profile = merged, sessions = emptyList(), questProgress = emptyList(),
            unlockedRewards = emptyList(), claimedChests = emptyList(), dailyMissions = emptyList(),
            operationStats = emptyList(), memoryFacts = emptyList(), mistakes = emptyList(),
            currencyEvents = listOf(award), expectedProfile = phone
        ))
        NumSparkDatabase.clearCachedInstancesForTests()
        val reopened = NumSparkDatabase.forAccount(context, "alice").numSparkDao()
        val retried = restore(reopened.getProfileOnce()!!, reopened.appliedRivalEventIds())
        assertEquals(125, retried.xp)
        assertEquals(105, retried.sparkCoins)
    }

    @Test
    fun staleRestoreAfterAccountDeletionCannotReplaceTheGuestOrRetiredSlot() = runBlocking {
        val dao = NumSparkDatabase.forAccount(context, "alice").numSparkDao()
        val expected = dao.getProfileOnce()!!.copy(xp = 70, onboardingCompleted = true)
        dao.upsertProfile(expected)
        NumSparkDatabase.handleDeletedCloudAccount(context, "alice", eraseLocalData = false)
        assertFalse(dao.replaceAllDataAtomically(
            profile = expected.copy(xp = 999), sessions = emptyList(), questProgress = emptyList(),
            unlockedRewards = emptyList(), claimedChests = emptyList(), dailyMissions = emptyList(),
            operationStats = emptyList(), memoryFacts = emptyList(), mistakes = emptyList(),
            expectedProfile = expected
        ))
        assertEquals(70, NumSparkDatabase.forAccount(context, null).numSparkDao().getProfileOnce()!!.xp)
        assertEquals(0, NumSparkDatabase.forAccount(context, "bob").numSparkDao().getProfileOnce()!!.xp)
    }

    @Test
    fun historicalRewardCorrectionsDoNotAcknowledgeUnsentEarnings() = runBlocking {
        val dao = NumSparkDatabase.forAccount(context, "alice").numSparkDao()
        dao.upsertProfile(UserProfileEntity(ownerUid = "alice"))
        val mastery = com.example.data.local.CurrencyChangeEventEntity(
            "mastered", "EARN", "MISTAKE_MASTERY", "2 + 3", coinsDelta = 10, syncStatus = "HELD"
        )
        dao.upsertCurrencyEvents(listOf(mastery, mastery.copy(eventId = "duplicate"),
            mastery.copy(eventId = "new", syncStatus = "PENDING")))
        dao.reconcileServerWalletAtomically(
            dao.getProfileOnce()!!.localRevision, emptySet(), emptySet(), 110, 0, 0, 0,
            10, 0, 0, 0, 0, 0, "", false,
            resolvedRewardIds = setOf("mastered", "duplicate", "new"), duplicateEventIds = setOf("duplicate")
        )
        val rows = dao.getAllCurrencyEventsOnce().associateBy { it.eventId }
        assertEquals("ACCEPTED", rows.getValue("mastered").syncStatus)
        assertEquals("DUPLICATE_IGNORED", rows.getValue("duplicate").syncStatus)
        assertEquals(0, rows.getValue("duplicate").coinsDelta)
        assertEquals("PENDING", rows.getValue("new").syncStatus)
        assertEquals(120, dao.getProfileOnce()!!.sparkCoins)
    }

    @Test
    fun lateBillingCallbacksCannotCreateCreditOrRefundOnAnotherSave() = runBlocking {
        val dao = NumSparkDatabase.forAccount(context, "bob").numSparkDao()
        val before = UserProfileEntity(ownerUid = "bob", sparkGems = 120, purchasedGemsSynced = 120)
        dao.upsertProfile(before)
        val sku = "pack_gems_starter"
        val purchase = CreditedPurchaseEntity("late", sku, 0, 80)
        val pending = runCatching { dao.recordPendingPlayPurchaseAtomically("late", sku, expectedOwnerUid = "alice") }
        val credit = runCatching { dao.applyVerifiedPlayPurchaseAtomically(purchase,100,80,0,80,expectedOwnerUid = "alice") }
        val refund = runCatching { dao.applyRefundedPlayPurchaseAtomically("late", sku, expectedOwnerUid = "alice") }
        assertTrue(listOf(pending, credit, refund).all { it.exceptionOrNull() is IllegalStateException })
        assertEquals(null, dao.getCreditedPurchaseOnce("late"))
        assertEquals(before, dao.getProfileOnce())
        dao.recordPendingPlayPurchaseAtomically("late", sku, expectedOwnerUid = "bob")
        assertTrue(dao.applyVerifiedPlayPurchaseAtomically(purchase,100,200,0,200,expectedOwnerUid = "bob"))
        assertEquals(200, dao.getProfileOnce()!!.sparkGems)
    }

    @Test
    fun cloudGameplayRestoreRetainsUnresolvedOrdersUntilServerReceiptsArrive() {
        val a = CreditedPurchaseEntity("a", "pack_gems_starter", 0, 0, purchaseState = "PENDING")
        val b = a.copy(tokenHash = "b", purchaseState = "CHECKING")
        val old = a.copy(tokenHash = "old", purchaseState = "VERIFIED", gemsCredited = 80)
        assertEquals(listOf(a,b), restorePlayReceipts(listOf(a,b,old), emptyList(), useCloud = true))
        val receipt = b.copy(purchaseState = "VERIFIED", gemsCredited = 80)
        assertEquals(listOf(a,receipt), restorePlayReceipts(listOf(a,b,old), listOf(receipt), useCloud = true))
        assertEquals(listOf(a,receipt,old), restorePlayReceipts(listOf(a,b,old), listOf(receipt), useCloud = false))
    }

    @Test
    fun oneCompletedOrderCannotClearAnotherPendingOrderForTheSamePack() {
        val pending = CreditedPurchaseEntity("a", "pack_gems_starter", 0, 0, purchaseState = "PENDING")
        val orders = listOf(pending, pending.copy(tokenHash = "b", purchaseState = "CHECKING"))
        val unresolved = unresolvedPlayOrders(orders, setOf("b"), emptySet())
        assertEquals(setOf(pending.productId), unresolved.products)
        assertFalse(unresolved.requiresVerification)
        assertTrue(unresolvedPlayOrders(orders, setOf("a"), emptySet()).requiresVerification)
        val confirmed = unresolvedPlayOrders(orders, setOf("a"), setOf("b"))
        assertFalse(confirmed.requiresVerification)
        assertEquals(setOf(pending.productId), confirmed.products)
        assertTrue(unresolvedPlayOrders(orders, setOf("a","b"), emptySet()).products.isEmpty())
    }

    @Test
    fun consumedBeforeReplyRecoversOnceAfterRestart() = runBlocking {
        val sku = "pack_gems_starter"
        val first = NumSparkDatabase.forAccount(context, "alice").numSparkDao()
        first.upsertProfile(UserProfileEntity(ownerUid = "alice"))
        first.recordPendingPlayPurchaseAtomically("order", sku)
        first.recordPendingPlayPurchaseAtomically("order", sku, checking = true)
        first.recordPendingPlayPurchaseAtomically("order", sku)
        NumSparkDatabase.clearCachedInstancesForTests()
        val dao = NumSparkDatabase.forAccount(context, "alice").numSparkDao()
        val pending = dao.getCreditedPurchaseOnce("order")!!
        assertEquals("CHECKING", pending.purchaseState)
        assertEquals(0, dao.getProfileOnce()!!.sparkGems)
        val verified = pending.copy(purchaseState = "VERIFIED", gemsCredited = 80)
        repeat(2) {
            dao.reconcileServerWalletAtomically(
                dao.getProfileOnce()!!.localRevision, emptySet(), emptySet(), 100, 80, 0, 80,
                0, 0, 0, 0, 0, 0, "", false, recoveredOrders = listOf(verified)
            )
        }
        assertFalse(dao.applyVerifiedPlayPurchaseAtomically(verified,100,80,0,80))
        assertEquals(80, dao.getProfileOnce()!!.sparkGems)
        assertEquals("VERIFIED", dao.getCreditedPurchaseOnce("order")!!.purchaseState)
        assertEquals(null, NumSparkDatabase.forAccount(context, "bob").numSparkDao().getCreditedPurchaseOnce("order"))
    }

    @Test
    fun receiptAdjustmentCannotIncreaseAPartialRefundOrReviveAFullyRefundedReceipt() = runBlocking {
        val dao = NumSparkDatabase.forAccount(context, "alice").numSparkDao()
        val initial = com.example.data.local.CreditedPurchaseEntity("token","pack_gems_starter",0,240)
        dao.applyVerifiedPlayPurchaseAtomically(initial, 100, 240, 0, 240)
        suspend fun reconcile(quantity: Int, receipt: Int, full: Boolean = false) {
            dao.reconcileServerWalletAtomically(
                dao.getProfileOnce()!!.localRevision, emptySet(), emptySet(), 100, quantity, 0, quantity,
                0, 0, 0, 0, 0, 0, "", false, if (full) listOf("token") else emptyList(),
                listOf(initial.copy(gemsCredited = receipt))
            )
        }
        reconcile(80,80)
        reconcile(80,160)
        assertEquals(80,dao.getCreditedPurchaseOnce("token")!!.gemsCredited)
        reconcile(0,80,true)
        reconcile(0,80)
        assertEquals("REFUNDED",dao.getCreditedPurchaseOnce("token")!!.purchaseState)
        assertEquals(0,dao.getProfileOnce()!!.sparkGems)
        assertFalse(dao.applyVerifiedPlayPurchaseAtomically(initial,100,240,0,240))
    }
}
