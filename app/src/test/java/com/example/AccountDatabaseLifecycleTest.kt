package com.example

import android.content.Context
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
}
