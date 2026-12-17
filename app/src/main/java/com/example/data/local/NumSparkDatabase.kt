package com.example.data.local

import android.content.Context
import androidx.annotation.VisibleForTesting
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.room.withTransaction
import java.security.MessageDigest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.example.data.model.GameCatalog
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserProfileEntity::class,
        SessionHistoryEntity::class,
        QuestProgressEntity::class,
        UnlockedRewardEntity::class,
        ClaimedChestEntity::class,
        DailyMissionEntity::class,
        OperationStatEntity::class,
        MemoryFactEntity::class,
        MistakeRecordEntity::class,
        CreditedPurchaseEntity::class,
        CurrencyChangeEventEntity::class,
        ClaimedRewardKeyEntity::class
    ],
    version = 23,
    exportSchema = false
)
abstract class NumSparkDatabase : RoomDatabase() {
    abstract fun numSparkDao(): NumSparkDao

    companion object {
        @Volatile
        private var INSTANCE: NumSparkDatabase? = null

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profile ADD COLUMN musicEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN musicVolume REAL NOT NULL DEFAULT 0.55")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN sfxVolume REAL NOT NULL DEFAULT 0.85")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN mascotVoicesEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN musicStyleId TEXT NOT NULL DEFAULT 'auto'")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profile ADD COLUMN soundPackId TEXT NOT NULL DEFAULT 'crystal'")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profile ADD COLUMN numpadCalculatorLayout INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `memory_fact_mastery` (
                        `factKey` TEXT NOT NULL,
                        `deckId` TEXT NOT NULL,
                        `attempts` INTEGER NOT NULL,
                        `correct` INTEGER NOT NULL,
                        `streak` INTEGER NOT NULL,
                        `avgResponseMs` INTEGER NOT NULL,
                        `bestResponseMs` INTEGER NOT NULL,
                        `nextReviewAtMillis` INTEGER NOT NULL,
                        `lastPracticedMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`factKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mistake_records` (
                        `expression` TEXT NOT NULL,
                        `correctAnswer` INTEGER NOT NULL,
                        `lastWrongAnswer` TEXT NOT NULL,
                        `hint` TEXT NOT NULL,
                        `operation` TEXT NOT NULL,
                        `missCount` INTEGER NOT NULL,
                        `redemptionStreak` INTEGER NOT NULL,
                        `mastered` INTEGER NOT NULL,
                        `lastMissedMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`expression`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE quest_progress ADD COLUMN consecutiveFailures INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profile ADD COLUMN frostEventFirstSeenEpochDay INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profile ADD COLUMN frostPromoPopupShownCount INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profile ADD COLUMN equippedThemeId TEXT NOT NULL DEFAULT 'theme_default'")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN frostThemeUpgradeChecked INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN frostThemeTourEligible INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN frostThemeTourCompleted INTEGER NOT NULL DEFAULT 0")
                // Move any previously equipped full-app UI skin from equippedFxId into equippedThemeId
                db.execSQL(
                    """
                    UPDATE user_profile
                    SET equippedThemeId = equippedFxId,
                        equippedFxId = 'fx_none'
                    WHERE equippedFxId IN ('fx_frost_blizzard', 'fx_glacier_palace', 'fx_sky_lanterns', 'fx_sundrop_bloom')
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profile ADD COLUMN aureliaPromoPopupShownCount INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profile ADD COLUMN sparkGems INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN lastStreakRewardEpochDay INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN claimedStreakMilestones TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN dailyArcadeBonusEpochDay INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN dailySplitDuelBonusEpochDay INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN weeklyGemBonusWeekKey TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN restoredFromLocalFile INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profile ADD COLUMN mascotSavedCoats TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `credited_purchases` (
                        `tokenHash` TEXT NOT NULL,
                        `productId` TEXT NOT NULL,
                        `coinsCredited` INTEGER NOT NULL,
                        `gemsCredited` INTEGER NOT NULL,
                        `creditedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`tokenHash`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profile ADD COLUMN purchasedCoinsSynced INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN earnedCoins INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN spentCoins INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN purchasedGemsSynced INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN earnedGems INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN spentGems INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    UPDATE user_profile
                    SET purchasedCoinsSynced = COALESCE((SELECT SUM(coinsCredited) FROM credited_purchases), 0),
                        purchasedGemsSynced = COALESCE((SELECT SUM(gemsCredited) FROM credited_purchases), 0),
                        earnedCoins = MAX(0, sparkCoins - 100 - COALESCE((SELECT SUM(coinsCredited) FROM credited_purchases), 0)),
                        spentCoins = MAX(0, 100 + COALESCE((SELECT SUM(coinsCredited) FROM credited_purchases), 0) - sparkCoins),
                        earnedGems = MAX(0, sparkGems - COALESCE((SELECT SUM(gemsCredited) FROM credited_purchases), 0)),
                        spentGems = MAX(0, COALESCE((SELECT SUM(gemsCredited) FROM credited_purchases), 0) - sparkGems)
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_19_20 = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profile ADD COLUMN ownerUid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN heldCoins INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN heldGems INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN heldReason TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN localRevision INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN pendingSpendConflict INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE credited_purchases ADD COLUMN purchaseState TEXT NOT NULL DEFAULT 'VERIFIED'")
                db.execSQL("ALTER TABLE credited_purchases ADD COLUMN verifiedAtMillis INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE credited_purchases ADD COLUMN refundedAtMillis INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `currency_events` (
                        `eventId` TEXT NOT NULL,
                        `direction` TEXT NOT NULL,
                        `sourceType` TEXT NOT NULL,
                        `sourceId` TEXT NOT NULL,
                        `claimKey` TEXT,
                        `coinsDelta` INTEGER NOT NULL,
                        `gemsDelta` INTEGER NOT NULL,
                        `epochDay` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `metadataJson` TEXT NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`eventId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `claimed_reward_keys` (
                        `claimKey` TEXT NOT NULL,
                        `claimedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`claimKey`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_20_21 = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Snapshot the portion of the old wallet that has no journal entries.
                // Verified Play purchases are accounted for separately.
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO currency_events (
                        eventId, direction, sourceType, sourceId, claimKey, coinsDelta, gemsDelta,
                        epochDay, createdAtMillis, metadataJson, syncStatus
                    )
                    WITH unrecorded AS (
                        SELECT
                            sparkCoins - 100 - MAX(purchasedCoinsSynced, COALESCE((
                                SELECT SUM(coinsCredited) FROM credited_purchases WHERE purchaseState = 'VERIFIED'
                            ), 0)) - COALESCE((
                                SELECT SUM(CASE direction WHEN 'EARN' THEN coinsDelta ELSE -coinsDelta END)
                                FROM currency_events WHERE syncStatus IN ('PENDING', 'ACCEPTED')
                            ), 0) AS coins,
                            sparkGems - MAX(purchasedGemsSynced, COALESCE((
                                SELECT SUM(gemsCredited) FROM credited_purchases WHERE purchaseState = 'VERIFIED'
                            ), 0)) - COALESCE((
                                SELECT SUM(CASE direction WHEN 'EARN' THEN gemsDelta ELSE -gemsDelta END)
                                FROM currency_events WHERE syncStatus IN ('PENDING', 'ACCEPTED')
                            ), 0) AS gems
                        FROM user_profile WHERE id = 1
                    )
                    SELECT 'wallet_legacy_v21', 'EARN', 'LEGACY_BALANCE', 'v21', 'legacy_wallet_v21',
                        MAX(0, coins), MAX(0, gems), CAST(strftime('%s', 'now') AS INTEGER) / 86400,
                        CAST(strftime('%s', 'now') AS INTEGER) * 1000, '{}', 'PENDING'
                    FROM unrecorded WHERE coins > 0 OR gems > 0
                    UNION ALL
                    SELECT 'legacy_spend_v21', 'SPEND', 'LEGACY_SPEND', 'v21', 'legacy_spend_v21',
                        MAX(0, -coins), MAX(0, -gems), CAST(strftime('%s', 'now') AS INTEGER) / 86400,
                        CAST(strftime('%s', 'now') AS INTEGER) * 1000, '{}', 'PENDING'
                    FROM unrecorded WHERE coins < 0 OR gems < 0
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_21_22 = object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_session_history_timestamp` ON `session_history` (`timestampMillis`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_session_history_epoch_day` ON `session_history` (`epochDay`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_session_history_mode` ON `session_history` (`mode`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_daily_missions_day_period` ON `daily_missions` (`epochDay`, `periodType`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_currency_events_sync_status` ON `currency_events` (`syncStatus`)")
            }
        }

        val MIGRATION_22_23 = object : Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_currency_events_source ON currency_events(sourceType, sourceId)")
            }
        }

        val ALL_MIGRATIONS = arrayOf(
            MIGRATION_7_8,
            MIGRATION_8_9,
            MIGRATION_9_10,
            MIGRATION_10_11,
            MIGRATION_11_12,
            MIGRATION_12_13,
            MIGRATION_13_14,
            MIGRATION_14_15,
            MIGRATION_15_16,
            MIGRATION_16_17,
            MIGRATION_17_18,
            MIGRATION_18_19,
            MIGRATION_19_20,
            MIGRATION_20_21,
            MIGRATION_21_22,
            MIGRATION_22_23
        )

        private val accountDatabases = mutableMapOf<String, NumSparkDatabase>()

        @OptIn(androidx.room.ExperimentalRoomApi::class)
        private fun accountDatabase(context: Context, key: String): NumSparkDatabase =
            synchronized(this) {
                accountDatabases.getOrPut(key) {
                    Room.databaseBuilder(
                        context.applicationContext,
                        NumSparkDatabase::class.java,
                        "numspark_${key}.db"
                    ).addMigrations(*ALL_MIGRATIONS)
                        // Retained account references can safely reopen without pinning idle connections.
                        .setAutoCloseTimeout(2, java.util.concurrent.TimeUnit.MINUTES)
                        .build()
                }
            }

        // A retired slot must never be assigned to a new UID after primary account deletion.
        private const val RETIRED_SLOT = "/retired"

        private fun accountKey(uid: String) = MessageDigest.getInstance("SHA-256")
            .digest(uid.toByteArray()).joinToString("") { "%02x".format(it) }

        private const val PRIVATE_GUEST = "local:private_guest"
        private val slotLock = Mutex()

        // Assign a whole Room database in one transaction. A signed-out player
        // then gets a different slot. No copy/delete window or second claim.
        private fun guestKey(index: Int) = if (index == 0) "guest" else "guest_$index"

        private suspend fun ownedSlot(context: Context, uid: String): NumSparkDatabase? {
            val key = accountKey(uid)
            if (context.getDatabasePath("numspark_$key.db").exists()) {
                val dedicated = accountDatabase(context, key)
                if (dedicated.numSparkDao().getProfileOnce()?.ownerUid == uid) return dedicated
            }
            val legacy = getInstance(context)
            if (legacy.numSparkDao().getProfileOnce()?.ownerUid == uid) return legacy
            for (file in context.databaseList()) {
                if (!file.matches(Regex("numspark_guest(_[0-9]+)?[.]db"))) continue
                val slot = accountDatabase(context, file.removePrefix("numspark_").removeSuffix(".db"))
                if (slot.numSparkDao().getProfileOnce()?.ownerUid == uid) return slot
            }
            return null
        }

        private suspend fun guestSlot(context: Context): NumSparkDatabase {
            val legacy = getInstance(context)
            if (legacy.numSparkDao().getProfileOnce()?.ownerUid.isNullOrBlank()) return legacy
            var index = 0
            while (true) {
                val slot = accountDatabase(context, guestKey(index++))
                if (slot.numSparkDao().getProfileOnce()?.ownerUid.isNullOrBlank()) return slot
            }
        }

        private suspend fun review(slot: NumSparkDatabase, uid: String): GuestReview? {
            val dao = slot.numSparkDao()
            val profile = dao.getProfileOnce() ?: return null
            if (profile.ownerUid.isNotBlank() || dao.isRewardKeyClaimed(PRIVATE_GUEST) || !hasProgress(dao)) return null
            val ids = dao.getAllUnlockedRewardsOnce().map { it.rewardId }.toSet()
            val tester = ids.any { it.startsWith("secret_unhide_") || it.startsWith("dev_grant_") || GameCatalog.isPreviewMascot(it) } ||
                dao.getAllCurrencyEventsOnce().any { it.sourceType == "TESTER_COINS" }
            val restricted = dao.getAllCreditedPurchasesOnce().isNotEmpty() ||
                profile.purchasedCoinsSynced != 0 || profile.purchasedGemsSynced != 0
            return GuestReview(uid, slot, profile, ids, tester, restricted, fingerprint(slot))
        }

        // A failed device check must never create an account slot or attach Guest data.
        internal suspend fun hasOwnedSave(context: Context, uid: String): Boolean = slotLock.withLock {
            uid.isNotBlank() && '/' !in uid && ownedSlot(context, uid) != null
        }

        internal suspend fun guestForImport(
            context: Context, uid: String, compareExisting: Boolean = false
        ): GuestReview? = slotLock.withLock {
            val existing = ownedSlot(context, uid)
            if (existing != null && !compareExisting) return@withLock null
            val slot = guestSlot(context)
            val candidate = slot.withTransaction { review(slot, uid) } ?: return@withLock null
            if (existing == null) candidate else candidate.copy(existingLocal = existing.numSparkDao().getProfileOnce())
        }

        internal suspend fun forAccount(
            context: Context, uid: String?, approvedGuest: GuestReview? = null
        ): NumSparkDatabase = slotLock.withLock {
            require(uid == null || (uid.isNotBlank() && '/' !in uid))
            if (uid == null) {
                require(approvedGuest == null)
                return@withLock guestSlot(context)
            }
            val existing = ownedSlot(context, uid)
            if (existing != null) {
                check(approvedGuest == null)
                return@withLock existing
            }
            val slot = guestSlot(context)
            val assigned = slot.withTransaction {
                val dao = slot.numSparkDao()
                val profile = dao.getProfileOnce()
                check(profile?.ownerUid.isNullOrBlank())
                when {
                    approvedGuest != null -> {
                        check(approvedGuest.canMove && approvedGuest == review(slot, uid)) {
                            "Guest progress changed. Review the save again."
                        }
                        dao.upsertProfile(approvedGuest.profile.copy(ownerUid = uid))
                        true
                    }
                    slot === getInstance(context) && profile == null &&
                        !dao.isRewardKeyClaimed(PRIVATE_GUEST) && !hasProgress(dao) -> {
                        dao.upsertProfile(UserProfileEntity(ownerUid = uid))
                        true
                    }
                    else -> {
                        if (hasProgress(dao)) dao.insertClaimedRewardKey(ClaimedRewardKeyEntity(PRIVATE_GUEST))
                        false
                    }
                }
            }
            if (assigned) return@withLock slot
            val account = accountDatabase(context, accountKey(uid))
            account.withTransaction {
                val dao = account.numSparkDao()
                val profile = dao.getProfileOnce() ?: UserProfileEntity()
                check(profile.ownerUid.isBlank() || profile.ownerUid == uid)
                if (profile.ownerUid.isBlank()) dao.upsertProfile(profile.copy(ownerUid = uid))
            }
            account
        }

        // Called inside the same Room transaction as the review or replacement.
        // Stream the stored columns so new fields and ledger-only changes count too.
        private fun fingerprint(slot: NumSparkDatabase): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = java.nio.ByteBuffer.allocate(8)
            fun number(value: Long) {
                buffer.putLong(0, value)
                digest.update(buffer.array())
            }
            fun bytes(value: ByteArray) {
                number(value.size.toLong())
                digest.update(value)
            }
            val db = slot.openHelper.writableDatabase
            for (table in listOf(
                "user_profile", "session_history", "quest_progress", "unlocked_rewards",
                "claimed_chests", "daily_missions", "operation_stats", "memory_fact_mastery",
                "mistake_records", "credited_purchases", "currency_events", "claimed_reward_keys"
            )) {
                bytes(table.toByteArray())
                db.query("SELECT * FROM $table ORDER BY rowid").use { rows ->
                    number(rows.columnCount.toLong())
                    while (rows.moveToNext()) {
                        for (column in 0 until rows.columnCount) {
                            val type = rows.getType(column)
                            digest.update(type.toByte())
                            when (type) {
                                android.database.Cursor.FIELD_TYPE_NULL -> Unit
                                android.database.Cursor.FIELD_TYPE_INTEGER -> number(rows.getLong(column))
                                android.database.Cursor.FIELD_TYPE_FLOAT -> number(rows.getDouble(column).toBits())
                                android.database.Cursor.FIELD_TYPE_BLOB -> bytes(rows.getBlob(column))
                                else -> bytes(rows.getString(column).toByteArray())
                            }
                        }
                    }
                    digest.update(0xff.toByte())
                }
            }
            return "v2:" + digest.digest().joinToString("") { "%02x".format(it) }
        }

        internal suspend fun guestFingerprint(context: Context): String = slotLock.withLock {
            val db = guestSlot(context)
            db.withTransaction { fingerprint(db) }
        }

        suspend fun hasSavedGuestProgress(context: Context): Boolean {
            val guest = forAccount(context, null)
            return guest.withTransaction { hasProgress(guest.numSparkDao()) }
        }

        private suspend fun hasProgress(dao: NumSparkDao): Boolean {
            val p = dao.getProfileOnce()
            return (p != null && (p.onboardingCompleted || p.xp > 0 || p.totalSolved > 0 || p.bestStreak > 0 || p.sparkCoins != 100 || p.sparkGems != 0)) ||
                    dao.getAllSessionsOnce().isNotEmpty() ||
                    dao.getAllMistakesOnce().isNotEmpty() ||
                    dao.getAllCreditedPurchasesOnce().isNotEmpty() ||
                    dao.getAllCurrencyEventsOnce().isNotEmpty() ||
                    dao.getAllClaimedRewardKeysOnce().any { it.claimKey != PRIVATE_GUEST } ||
                    dao.getAllMissionsOnce().any { it.claimed || it.currentCount > 0 } ||
                    dao.getAllOperationStatsOnce().isNotEmpty() ||
                    dao.getAllMemoryFactsOnce().isNotEmpty() ||
                    dao.getAllQuestProgressOnce().isNotEmpty() ||
                    dao.getAllClaimedChestsOnce().isNotEmpty() ||
                    dao.getAllUnlockedRewardsOnce().count {
                        it.rewardId !in listOf("mascot_pip", "title_spark", "theme_default", "hat_none", "color_default", "fx_none")
                    } > 0
        }

        /**
         * Preserves or erases a deleted cloud account's local database before signing out so
         * signed-out guest mode retains the player's local progress (with ownerUid cleared)
         * when no separate guest progress exists (or overwriteExistingGuest is explicitly set),
         * without clobbering an unrelated pre-existing guest save.
         */
        suspend fun handleDeletedCloudAccount(
            context: Context,
            deletedUid: String,
            eraseLocalData: Boolean = false,
            overwriteExistingGuest: Boolean = false,
            expectedGuest: String? = null
        ) = slotLock.withLock {
            if (deletedUid.isBlank()) return@withLock
            val account = ownedSlot(context, deletedUid) ?: return@withLock
            // Never recycle a former account slot as a transferable Guest save.
            val clearedOwner = RETIRED_SLOT
            val guest = guestSlot(context)
            check(account !== guest)

            if (eraseLocalData) {
                guest.withTransaction {
                    if (guest.numSparkDao().getProfileOnce() == null) guest.numSparkDao().upsertProfile(UserProfileEntity())
                }
                account.numSparkDao().resetForAccountSwitchAtomically(clearedOwner)
                return@withLock
            }

            fun checkConsent() {
                if (expectedGuest == null) return
                val current = fingerprint(guest)
                if (current != expectedGuest) throw GuestChangedException(current)
            }
            val guestAlreadyHasSave = guest.withTransaction {
                checkConsent()
                hasProgress(guest.numSparkDao())
            }
            if (guestAlreadyHasSave && !overwriteExistingGuest) {
                // A journal that requested an empty slot cannot authorize erasing
                // the account copy if Guest became occupied before it was recorded.
                if (expectedGuest != null) {
                    throw GuestChangedException(guest.withTransaction { fingerprint(guest) })
                }
                // Keep unrelated offline guest progress untouched in its own slot.
                account.numSparkDao().resetForAccountSwitchAtomically(clearedOwner)
                return@withLock
            }

            data class AccountSnapshot(
                val profile: UserProfileEntity,
                val sessions: List<SessionHistoryEntity>,
                val quests: List<QuestProgressEntity>,
                val rewards: List<UnlockedRewardEntity>,
                val chests: List<ClaimedChestEntity>,
                val missions: List<DailyMissionEntity>,
                val opStats: List<OperationStatEntity>,
                val memoryFacts: List<MemoryFactEntity>,
                val mistakes: List<MistakeRecordEntity>,
                val currencyEvents: List<CurrencyChangeEventEntity>,
                val claimedRewardKeys: List<ClaimedRewardKeyEntity>
            )

            val snapshot = account.withTransaction {
                val dao = account.numSparkDao()
                val rawProfile = dao.getProfileOnce() ?: UserProfileEntity()
                AccountSnapshot(
                    profile = rawProfile.copy(
                        id = 1,
                        ownerUid = "",
                        heldCoins = 0,
                        heldGems = 0,
                        heldReason = "",
                        pendingSpendConflict = false,
                        purchasedCoinsSynced = 0,
                        purchasedGemsSynced = 0
                    ),
                    sessions = dao.getAllSessionsOnce(),
                    quests = dao.getAllQuestProgressOnce(),
                    rewards = dao.getAllUnlockedRewardsOnce(),
                    chests = dao.getAllClaimedChestsOnce(),
                    missions = dao.getAllMissionsOnce(),
                    opStats = dao.getAllOperationStatsOnce(),
                    memoryFacts = dao.getAllMemoryFactsOnce(),
                    mistakes = dao.getAllMistakesOnce(),
                    currencyEvents = detachCurrencyEventsForOffline(dao.getAllCurrencyEventsOnce()),
                    claimedRewardKeys = dao.getAllClaimedRewardKeysOnce()
                )
            }

            guest.withTransaction {
                val guestDao = guest.numSparkDao()
                checkConsent()
                val reviewedGuest = guestDao.getProfileOnce() ?: UserProfileEntity()
                check(reviewedGuest.ownerUid.isBlank())
                check(overwriteExistingGuest || !hasProgress(guestDao))
                check(guestDao.replaceAllDataAtomically(
                    profile = snapshot.profile,
                    sessions = snapshot.sessions,
                    questProgress = snapshot.quests,
                    unlockedRewards = snapshot.rewards,
                    claimedChests = snapshot.chests,
                    dailyMissions = snapshot.missions,
                    operationStats = snapshot.opStats,
                    memoryFacts = snapshot.memoryFacts,
                    mistakes = snapshot.mistakes,
                    creditedPurchases = emptyList(),
                    currencyEvents = snapshot.currencyEvents,
                    claimedRewardKeys = snapshot.claimedRewardKeys.filterNot { it.claimKey == PRIVATE_GUEST } +
                        ClaimedRewardKeyEntity(PRIVATE_GUEST),
                    expectedProfile = reviewedGuest
                ))
            }
            account.numSparkDao().resetForAccountSwitchAtomically(clearedOwner)
            Unit
        }

        @VisibleForTesting
        internal fun clearCachedInstancesForTests() {
            synchronized(this) {
                INSTANCE?.close()
                INSTANCE = null
                accountDatabases.values.forEach { it.close() }
                accountDatabases.clear()
            }
        }

        fun getInstance(context: Context): NumSparkDatabase {
            return INSTANCE ?: synchronized(this) {
                // Non-destructive policy: never call fallbackToDestructiveMigration(dropAllTables = true).
                // Every future schema increment must add an explicit Migration(old, new) to ALL_MIGRATIONS
                // so user settings, stats, streaks, companions, and quest progress survive all app updates.
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NumSparkDatabase::class.java,
                    "numspark_offline.db"
                )
                    .addMigrations(*ALL_MIGRATIONS)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

internal class GuestChangedException(val fingerprint: String) : IllegalStateException("Guest progress changed. Review your local saves.")

internal data class GuestReview(
    val targetUid: String,
    val slot: NumSparkDatabase,
    val profile: UserProfileEntity,
    val rewards: Set<String>,
    val hasTestRewards: Boolean,
    val hasPurchases: Boolean,
    val saveFingerprint: String,
    val existingLocal: UserProfileEntity? = null
) {
    val canMove: Boolean get() = existingLocal == null && !hasPurchases && (!hasTestRewards || com.example.BuildConfig.DEVELOPER_FEATURES)
}
