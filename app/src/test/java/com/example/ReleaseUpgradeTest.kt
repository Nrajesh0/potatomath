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
    @Test fun fifteenActiveDaysSurviveReopeningWithoutPayingTwice() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val catalog = com.example.data.model.GameCatalog
        val freya = catalog.getMascotById(catalog.FROST_QUEEN_MASCOT_ID)
        val calendar = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 12)
            add(java.util.Calendar.DAY_OF_YEAR, -14)
        }
        for (owned in listOf(false, true)) {
            val name = "freya-$owned.db"
            fun open() = Room.databaseBuilder(context, NumSparkDatabase::class.java, name)
                .allowMainThreadQueries().build()
            context.deleteDatabase(name)
            try {
                val db = open()
                val expectedCoins = try {
                    val dao = db.numSparkDao()
                    val repo = com.example.data.repository.NumSparkRepository(dao, db, nowMillis = { calendar.timeInMillis })
                    repo.ensureInitialized()
                    if (owned) dao.insertUnlockedReward(UnlockedRewardEntity(freya.id))
                    repeat(14) {
                        assertTrue(repo.grantTrainingBonus(10, 5, 1))
                        calendar.add(java.util.Calendar.DAY_OF_YEAR, 1)
                    }
                    assertEquals(14, dao.freyaHistory().size)
                    assertTrue(if (owned) !repo.claimFreyaOwnerCoins() else !repo.buyOrEquipMascot(freya, false, claimFreyaStreak = true))
                    repo.recordCompletedSession(com.example.data.model.GameMode.SPEED_DRILL,
                        com.example.data.model.Difficulty.EASY, 60, 60, 2, 0, 20, 2, 1, emptyList())
                    assertEquals(15, dao.freyaHistory().size)
                    val before = requireNotNull(dao.getProfileOnce())
                    assertTrue(if (owned) repo.claimFreyaOwnerCoins() else repo.buyOrEquipMascot(freya, false, claimFreyaStreak = true))
                    before.sparkCoins + if (owned) 6000 else 0
                } finally {
                    db.close()
                }
                val reopened = open()
                try {
                    val dao = reopened.numSparkDao()
                    val repo = com.example.data.repository.NumSparkRepository(dao, reopened)
                    repo.ensureInitialized()
                    assertTrue(dao.isRewardUnlocked(freya.id))
                    assertTrue(dao.isRewardUnlocked(catalog.FROST_THEME_BOREALIS_ID))
                    assertTrue(!repo.claimFreyaOwnerCoins())
                    assertEquals(expectedCoins, requireNotNull(dao.getProfileOnce()).sparkCoins)
                    assertEquals(1, dao.getAllCurrencyEventsOnce().count { it.sourceType == "FREYA_STREAK" })
                } finally {
                    reopened.close()
                }
            } finally {
                calendar.add(java.util.Calendar.DAY_OF_YEAR, -14)
                context.deleteDatabase(name)
            }
        }
    }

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
