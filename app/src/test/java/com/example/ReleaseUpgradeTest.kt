package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseUpgradeTest {
    @Test fun allSupportedVersionsHaveAnUpgradePath() {
        val steps = NumSparkDatabase.ALL_MIGRATIONS.map { it.startVersion to it.endVersion }
        assertEquals((7 until 24).map { it to it + 1 }, steps)
    }

    @Test fun migratedWalletAndOwnedItemsSurviveTwoOpens() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "upgrade-fixture.db"
        fun open() = Room.databaseBuilder(context, NumSparkDatabase::class.java, name)
            .addMigrations(*NumSparkDatabase.ALL_MIGRATIONS).allowMainThreadQueries().build()
        suspend fun withDatabase(block: suspend (NumSparkDatabase) -> Unit) {
            val db = open()
            try { block(db) } finally { db.close() }
        }
        val profile = UserProfileEntity(ownerUid = "synthetic", level = 13, localRevision = 18,
            sparkCoins = 175, sparkGems = 7, purchasedCoinsSynced = 30, purchasedGemsSynced = 10)
        val receipt = CreditedPurchaseEntity("hash", "pack", 30, 10)
        val earned = CurrencyChangeEventEntity("daily", "EARN", "SESSION", coinsDelta = 20)
        val item = UnlockedRewardEntity("mascot_mochi")
        context.deleteDatabase(name)
        try {
            withDatabase { db ->
                val dao = db.numSparkDao()
                dao.upsertProfile(profile.copy(mascotBondXp = 387))
                dao.insertCreditedPurchase(receipt)
                dao.upsertCurrencyEvent(earned)
                dao.insertUnlockedReward(item)
                // Versions 20–23 share columns. Recreate the pre-index shape and journal.
                val sql = db.openHelper.writableDatabase
                listOf("session_history_timestamp", "session_history_epoch_day", "session_history_mode",
                    "daily_missions_day_period", "currency_events_sync_status", "currency_events_source")
                    .forEach { sql.execSQL("DROP INDEX idx_$it") }
                sql.execSQL("ALTER TABLE user_profile DROP COLUMN mascotBonds")
                sql.execSQL("DROP TABLE room_master_table")
                sql.version = 20
            }
            repeat(2) {
                withDatabase { db ->
                    val dao = db.numSparkDao()
                    assertEquals(profile.copy(mascotBondXp = 387, mascotBonds = "mascot_mochi=387,mascot_pip=387"), dao.getProfileOnce())
                    assertEquals(listOf(receipt), dao.getAllCreditedPurchasesOnce())
                    assertEquals(listOf(item), dao.getAllUnlockedRewardsOnce())
                    val events = dao.getAllCurrencyEventsOnce()
                    assertEquals(3, events.size)
                    assertTrue(earned in events)
                    val credit = events.single { it.eventId == "wallet_legacy_v21" }
                    val debit = events.single { it.eventId == "legacy_spend_v21" }
                    assertEquals(25 to 0, credit.coinsDelta to credit.gemsDelta)
                    assertEquals(0 to 3, debit.coinsDelta to debit.gemsDelta)
                    assertEquals(24, db.openHelper.readableDatabase.version)
                }
            }
        } finally {
            context.deleteDatabase(name)
        }
    }
}
