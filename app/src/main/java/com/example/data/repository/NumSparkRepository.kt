package com.example.data.repository

import androidx.room.withTransaction
import com.example.BuildConfig
import com.example.data.local.ClaimedChestEntity
import com.example.data.local.ClaimedRewardKeyEntity
import com.example.data.local.CreditedPurchaseEntity
import com.example.data.local.CurrencyChangeEventEntity
import com.example.data.local.DailyActivityCount
import com.example.data.local.DailyMissionEntity
import com.example.data.local.MemoryFactEntity
import com.example.data.local.MistakeRecordEntity
import com.example.data.local.ModeRecordSummary
import com.example.data.local.NumSparkDao
import com.example.data.local.NumSparkDatabase
import com.example.data.local.OperationStatEntity
import com.example.data.local.QuestProgressEntity
import com.example.data.local.SessionHistoryEntity
import com.example.data.local.UnlockedRewardEntity
import com.example.data.local.UserProfileEntity
import com.example.data.model.ChapterChest
import com.example.data.model.Difficulty
import com.example.data.model.GameCatalog
import com.example.data.model.GameMode
import com.example.data.model.MascotDefinition
import com.example.data.model.MissedQuestionReview
import com.example.data.model.OperationType
import com.example.data.model.RewardCategory
import com.example.data.model.RewardItem
import com.example.data.model.SessionSummaryResult
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.TimeZone
import java.util.UUID
import kotlin.math.pow
import com.example.data.model.earnedAccuracyPercent
import kotlin.math.roundToInt

data class OperationAttemptRecord(
    val operation: OperationType,
    val isCorrect: Boolean,
    val responseMs: Long
)

sealed class RedeemCodeResult {
    object AllMascotsGranted : RedeemCodeResult()
    data class CoinsGranted(val code: String, val message: String) : RedeemCodeResult()
    data class MascotUnlocked(val mascot: MascotDefinition, val alreadyOwned: Boolean) : RedeemCodeResult()
    data class Failed(val message: String) : RedeemCodeResult()
}

class NumSparkRepository(
    private val dao: NumSparkDao,
    private val database: NumSparkDatabase? = null,
    val league: com.example.league.LeagueClient? = null
) {
    private suspend fun <T> walletMutation(block: suspend () -> T): T =
        if (database == null) block() else database.withTransaction(block)


    val localDao: NumSparkDao get() = dao

    /**
     * Atomically records [tokenHash] once in `credited_purchases` and reconciles local balances
     * with the server-verified Google Play purchase reward. Returns `true` if newly credited on
     * this device, `false` if this token was already processed locally or synced from cloud.
     */
    suspend fun applyVerifiedPlayPurchase(
        tokenHash: String,
        productId: String,
        coinsForToken: Int,
        gemsForToken: Int,
        serverSparkCoins: Int,
        serverSparkGems: Int,
        serverPurchasedCoins: Int,
        serverPurchasedGems: Int,
        expectedOwnerUid: String? = null
    ): Boolean {
        if (tokenHash.isBlank()) return false
        val safeCoins = coinsForToken.coerceAtLeast(0)
        val safeGems = gemsForToken.coerceAtLeast(0)
        if (safeCoins <= 0 && safeGems <= 0) return false
        ensureInitialized()
        return dao.applyVerifiedPlayPurchaseAtomically(
            purchase = CreditedPurchaseEntity(
                tokenHash = tokenHash,
                productId = productId,
                coinsCredited = safeCoins,
                gemsCredited = safeGems
            ),
            serverSparkCoins = serverSparkCoins,
            serverSparkGems = serverSparkGems,
            serverPurchasedCoins = serverPurchasedCoins,
            serverPurchasedGems = serverPurchasedGems,
            expectedOwnerUid = expectedOwnerUid
        )
    }

    suspend fun recordPendingPlayPurchase(tokenHash: String, productId: String, checking: Boolean = false, expectedOwnerUid: String? = null) {
        if (tokenHash.isBlank()) return
        ensureInitialized()
        dao.recordPendingPlayPurchaseAtomically(tokenHash = tokenHash, productId = productId, checking = checking, expectedOwnerUid = expectedOwnerUid)
    }

    suspend fun applyRefundedPlayPurchase(tokenHash: String, productId: String, expectedOwnerUid: String? = null): Boolean {
        if (tokenHash.isBlank()) return false
        ensureInitialized()
        return dao.applyRefundedPlayPurchaseAtomically(tokenHash = tokenHash, productId = productId, expectedOwnerUid = expectedOwnerUid)
    }

    suspend fun pendingCurrencyEvents(): List<CurrencyChangeEventEntity> =
        dao.getPendingCurrencyEventsOnce()

    suspend fun resetLocalForAccountSwitch(newOwnerUid: String) {
        dao.resetForAccountSwitchAtomically(newOwnerUid)
        ensureMissions()
    }

    suspend fun reconcileServerWallet(
        expectedRevision: Long,
        acceptedEventIds: Set<String>,
        heldEventIds: Set<String>,
        serverSparkCoins: Int,
        serverSparkGems: Int,
        serverPurchasedCoins: Int,
        serverPurchasedGems: Int,
        serverEarnedCoins: Int,
        serverSpentCoins: Int,
        serverEarnedGems: Int,
        serverSpentGems: Int,
        serverHeldCoins: Int,
        serverHeldGems: Int,
        serverHeldReason: String,
        hasOverspendConflict: Boolean
    ): Boolean = dao.reconcileServerWalletAtomically(
        expectedRevision = expectedRevision,
        acceptedEventIds = acceptedEventIds,
        heldEventIds = heldEventIds,
        serverSparkCoins = serverSparkCoins,
        serverSparkGems = serverSparkGems,
        serverPurchasedCoins = serverPurchasedCoins,
        serverPurchasedGems = serverPurchasedGems,
        serverEarnedCoins = serverEarnedCoins,
        serverSpentCoins = serverSpentCoins,
        serverEarnedGems = serverEarnedGems,
        serverSpentGems = serverSpentGems,
        serverHeldCoins = serverHeldCoins,
        serverHeldGems = serverHeldGems,
        serverHeldReason = serverHeldReason,
        hasOverspendConflict = hasOverspendConflict
    )

    suspend fun rollbackConflictingSpends(
        revertedEventIds: Set<String>,
        revokedRewardIds: Set<String>,
        streakFreezeRefundCount: Int,
        prestigeStarRefundCount: Int,
        serverSparkCoins: Int,
        serverSparkGems: Int,
        serverPurchasedCoins: Int,
        serverPurchasedGems: Int,
        serverEarnedCoins: Int,
        serverSpentCoins: Int,
        serverEarnedGems: Int,
        serverSpentGems: Int
    ) {
        dao.rollbackSpentEventsAtomically(
            revertedEventIds = revertedEventIds,
            revokedRewardIds = revokedRewardIds,
            streakFreezeRefundCount = streakFreezeRefundCount,
            prestigeStarRefundCount = prestigeStarRefundCount,
            serverSparkCoins = serverSparkCoins,
            serverSparkGems = serverSparkGems,
            serverPurchasedCoins = serverPurchasedCoins,
            serverPurchasedGems = serverPurchasedGems,
            serverEarnedCoins = serverEarnedCoins,
            serverSpentCoins = serverSpentCoins,
            serverEarnedGems = serverEarnedGems,
            serverSpentGems = serverSpentGems
        )
    }

    suspend fun reconcileCloudWallet(
        serverSparkCoins: Int,
        serverSparkGems: Int,
        serverPurchasedCoins: Int,
        serverPurchasedGems: Int,
        serverEarnedCoins: Int,
        serverSpentCoins: Int,
        serverEarnedGems: Int,
        serverSpentGems: Int
    ) = walletMutation {
        val p = dao.getProfileOnce() ?: return@walletMutation
        val updated = p.copy(
            purchasedCoinsSynced = maxOf(p.purchasedCoinsSynced, serverPurchasedCoins),
            purchasedGemsSynced = maxOf(p.purchasedGemsSynced, serverPurchasedGems),
            earnedCoins = maxOf(p.earnedCoins, serverEarnedCoins),
            spentCoins = maxOf(p.spentCoins, serverSpentCoins),
            earnedGems = maxOf(p.earnedGems, serverEarnedGems),
            spentGems = maxOf(p.spentGems, serverSpentGems),
            sparkCoins = serverSparkCoins.coerceAtLeast(0),
            sparkGems = serverSparkGems.coerceAtLeast(0)
        )
        if (updated != p) {
            dao.upsertLocalProfileMutation(updated)
        }
    }

    private fun escapeJson(value: String): String =
        buildString(value.length + 8) {
            value.forEach { ch ->
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(ch)
                }
            }
        }

    private fun buildMetadataJson(vararg entries: Pair<String, Any?>): String {
        val parts = entries.mapNotNull { (k, v) ->
            if (v == null) null
            else {
                val rendered = when (v) {
                    is Number, is Boolean -> v.toString()
                    else -> "\"${escapeJson(v.toString())}\""
                }
                "\"${escapeJson(k)}\":$rendered"
            }
        }
        return "{${parts.joinToString(",")}}"
    }

    private suspend fun claimSingleKey(claimKey: String): Boolean =
        dao.insertClaimedRewardKey(ClaimedRewardKeyEntity(claimKey)) != -1L

    private suspend fun recordCurrencyEvent(
        direction: String,
        sourceType: String,
        sourceId: String = "",
        claimKey: String? = null,
        coinsDelta: Int = 0,
        gemsDelta: Int = 0,
        epochDay: Long = currentEpochDay(),
        metadataJson: String = "{}"
    ) {
        if (coinsDelta <= 0 && gemsDelta <= 0) return
        val id = if (!claimKey.isNullOrBlank()) {
            "ev_${claimKey.replace(Regex("[^a-zA-Z0-9_:\\-]"), "_")}_${UUID.randomUUID().toString().take(8)}"
        } else {
            "ev_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        }
        dao.upsertCurrencyEvent(
            CurrencyChangeEventEntity(
                eventId = id,
                direction = direction,
                sourceType = sourceType,
                sourceId = sourceId,
                claimKey = claimKey,
                coinsDelta = coinsDelta.coerceAtLeast(0),
                gemsDelta = gemsDelta.coerceAtLeast(0),
                epochDay = epochDay,
                createdAtMillis = System.currentTimeMillis(),
                metadataJson = metadataJson,
                syncStatus = "PENDING"
            )
        )
    }

    fun currentEpochDay(): Long {
        val now = System.currentTimeMillis()
        val tzOffset = TimeZone.getDefault().getOffset(now)
        return (now + tzOffset) / 86_400_000L
    }

    fun currentEpochWeek(): Long = (currentEpochDay() + 3L) / 7L

    fun weekEpochDayRange(weekNumber: Long = currentEpochWeek()): Pair<Long, Long> {
        val startEpochDay = weekNumber * 7L - 3L
        return startEpochDay to (startEpochDay + 6L)
    }

    fun observeCurrentWeekXp(): Flow<Int> {
        val (startDay, endDay) = weekEpochDayRange()
        return dao.observeWeeklyXp(startDay, endDay)
    }

    private val starterRewards = setOf(
        "mascot_pip", "title_spark", "hat_none", "color_default", "fx_none",
        GameCatalog.DEFAULT_THEME_ID
    )
    private val collectibleIds = GameCatalog.mascots.filter { GameCatalog.isMascotEnabled(it.id) }.map { it.id }.toSet() +
        GameCatalog.rewards.filter { it.exclusiveMascotId?.let(GameCatalog::isMascotEnabled) != false }
            .map { it.id } + starterRewards +
        if (BuildConfig.DEVELOPER_FEATURES) setOf(
            GameCatalog.UNHIDE_LIMITED_2_MARKER,
            GameCatalog.UNHIDE_LIMITED_3_MARKER,
            GameCatalog.UNHIDE_LIMITED_4_MARKER,
            GameCatalog.UNHIDE_LIMITED_6_MARKER,
            GameCatalog.UNHIDE_LIMITED_5_MARKER
        ) else emptySet()

    private fun parseSavedCoats(raw: String): MutableMap<String, String> {
        val result = LinkedHashMap<String, String>()
        if (raw.isBlank()) return result
        raw.split(';').forEach { entry ->
            val parts = entry.split('=', limit = 2)
            if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                result[parts[0]] = parts[1]
            }
        }
        return result
    }

    private fun encodeSavedCoats(map: Map<String, String>): String =
        map.entries
            .filter { it.key.isNotBlank() && it.value.isNotBlank() }
            .joinToString(";") { "${it.key}=${it.value}" }

    private fun isCoatValidForMascot(coatId: String, mascotId: String): Boolean {
        if (coatId == "color_default") return true
        val reward = GameCatalog.rewards.firstOrNull {
            it.id == coatId && it.category == RewardCategory.COLOR
        } ?: return false
        if (reward.exclusiveMascotId != null && !GameCatalog.isMascotEnabled(reward.exclusiveMascotId)) return false
        return reward.exclusiveMascotId == null || reward.exclusiveMascotId == mascotId
    }

    private suspend fun UserProfileEntity.withAvailableEquipment(): UserProfileEntity =
        withAvailableEquipment(starterRewards + dao.getAllUnlockedRewardsOnce().map { it.rewardId })

    private fun UserProfileEntity.withAvailableEquipment(owned: Set<String>): UserProfileEntity {
        fun available(id: String) = GameCatalog.isMascotEnabled(id) &&
            (!id.startsWith("mascot_dev_") || id in owned) &&
            (id != GameCatalog.RIO_MASCOT_ID || (GameCatalog.UNHIDE_LIMITED_6_MARKER in owned && id in owned)) &&
            (id != GameCatalog.AKARI_MASCOT_ID || (GameCatalog.UNHIDE_LIMITED_5_MARKER in owned && id in owned))
        fun rewardId(id: String, category: RewardCategory, fallback: String): String =
            id.takeIf { it == fallback || it in owned && GameCatalog.rewards.any { reward ->
                reward.id == id && reward.category == category &&
                    reward.exclusiveMascotId?.let(::available) != false
            } } ?: fallback

        val safeMascotId = equippedMascotId.takeIf { id ->
            id in owned && available(id) &&
                GameCatalog.mascots.any { it.id == id }
        } ?: "mascot_pip"
        val savedCoats = parseSavedCoats(mascotSavedCoats)
        val safeColorId = when {
            equippedColorId in owned && isCoatValidForMascot(equippedColorId, safeMascotId) -> equippedColorId
            else -> savedCoats[safeMascotId]?.takeIf { it in owned && isCoatValidForMascot(it, safeMascotId) } ?: "color_default"
        }

        return copy(
            equippedMascotId = safeMascotId,
            equippedHatId = rewardId(equippedHatId, RewardCategory.HAT, "hat_none"),
            equippedColorId = safeColorId,
            equippedFxId = if (equippedFxId in GameCatalog.fullAppThemeRewardIds) "fx_none"
                else rewardId(equippedFxId, RewardCategory.FX, "fx_none"),
            equippedThemeId = if (
                equippedThemeId.isBlank() || equippedThemeId == GameCatalog.DEFAULT_THEME_ID
            ) {
                rewardId(equippedFxId, RewardCategory.THEME, GameCatalog.DEFAULT_THEME_ID)
            } else {
                rewardId(equippedThemeId, RewardCategory.THEME, GameCatalog.DEFAULT_THEME_ID)
            },
            equippedTitleId = rewardId(equippedTitleId, RewardCategory.TITLE, "title_spark")
        )
    }

    val profile: Flow<UserProfileEntity> = combine(dao.observeProfile(), dao.observeUnlockedRewards()) { p, items ->
        (p ?: UserProfileEntity()).withAvailableEquipment(starterRewards + items.map { it.rewardId })
    }
    // Two consecutive 90-day periods, including today.
    fun observePracticeDays(today: Long) = dao.observePracticeDays(today - 179, today)

    val recentSessions: Flow<List<SessionHistoryEntity>> = dao.observeRecentSessions()
    val modeRecords: Flow<Map<String, ModeRecordSummary>> =
        dao.observeModeRecords().map { list -> list.associateBy { it.mode } }
    val beatenBotNames: Flow<Set<String>> =
        dao.observeBeatenBotNames().map { it.toSet() }
    val questProgress: Flow<Map<String, QuestProgressEntity>> =
        dao.observeQuestProgress().map { list -> list.associateBy { it.nodeId } }
    val unlockedRewardIds: Flow<Set<String>> =
        dao.observeUnlockedRewards().map { list ->
            val rawSet = list.map { it.rewardId }.filter { it in collectibleIds }.toSet()
            GameCatalog.aureliaUnhiddenByCode = GameCatalog.UNHIDE_LIMITED_2_MARKER in rawSet
            GameCatalog.cinderellaUnhiddenByCode = GameCatalog.UNHIDE_LIMITED_3_MARKER in rawSet
            GameCatalog.wukongUnhiddenByCode = GameCatalog.UNHIDE_LIMITED_4_MARKER in rawSet
            GameCatalog.rioUnhiddenByCode = GameCatalog.UNHIDE_LIMITED_6_MARKER in rawSet
            GameCatalog.akariUnhiddenByCode = GameCatalog.UNHIDE_LIMITED_5_MARKER in rawSet
            rawSet + setOf(
                "mascot_pip",
                "title_spark",
                "hat_none",
                "color_default",
                "fx_none",
                GameCatalog.DEFAULT_THEME_ID
            )
        }
    val claimedChestIds: Flow<Set<String>> =
        dao.observeClaimedChests().map { list -> list.map { it.chestId }.toSet() }
    val operationStats: Flow<List<OperationStatEntity>> = dao.observeOperationStats()
    val memoryFacts: Flow<Map<String, MemoryFactEntity>> =
        dao.observeMemoryFacts().map { list -> list.associateBy { it.factKey } }
    val activeMistakeCount = dao.observeActiveMistakeCount()
    val instantFactCount = dao.observeInstantFactCount()
    val mistakes: Flow<List<MistakeRecordEntity>> = dao.observeMistakes().map { rows -> rows.filter { it.missCount > 0 } }

    private fun observePeriod(period: Long, type: String) =
        dao.observeMissions(period, type).map { rows -> rows.filter { it.isActiveObjective() } }

    fun observeDailyMissions(): Flow<List<DailyMissionEntity>> =
        observePeriod(currentEpochDay(), "DAILY")

    fun observeWeeklyMissions(): Flow<List<DailyMissionEntity>> =
        observePeriod(currentEpochWeek(), "WEEKLY")

    fun observeHeatmapActivity(days: Int = 35): Flow<Map<Long, Int>> {
        val since = currentEpochDay() - (days - 1)
        return dao.observeDailyActivitySince(since).map { rows: List<DailyActivityCount> ->
            rows.associate { it.epochDay to it.totalSolved }
        }
    }

    suspend fun ensureInitialized(): Unit = walletMutation {
        val today = currentEpochDay()
        val owned = dao.getAllUnlockedRewardsOnce().mapTo(mutableSetOf()) { it.rewardId }
        val grants = starterRewards.toMutableSet()
        GameCatalog.aureliaUnhiddenByCode = GameCatalog.UNHIDE_LIMITED_2_MARKER in owned
        GameCatalog.cinderellaUnhiddenByCode = GameCatalog.UNHIDE_LIMITED_3_MARKER in owned
        GameCatalog.wukongUnhiddenByCode = GameCatalog.UNHIDE_LIMITED_4_MARKER in owned
        GameCatalog.rioUnhiddenByCode = GameCatalog.UNHIDE_LIMITED_6_MARKER in owned
        GameCatalog.akariUnhiddenByCode = GameCatalog.UNHIDE_LIMITED_5_MARKER in owned
        val saved = dao.getProfileOnce()
        val existing = saved?.withAvailableEquipment(owned + starterRewards)
        if (existing != null && existing != saved) dao.upsertLocalProfileMutation(existing)
        if (existing == null) {
            dao.upsertLocalProfileMutation(
                UserProfileEntity(
                    frostEventFirstSeenEpochDay = today,
                    frostThemeUpgradeChecked = true,
                    frostThemeTourEligible = false
                )
            )
        } else {
            val removedMascots = buildSet {
                add("mascot_nyx")
                add("mascot_shen")
                add("mascot_kuro")
                add("mascot_solenne")
                add("mascot_lyra")
                add("mascot_seraphina")
                add("mascot_pebble")
                if (!GameCatalog.isAureliaEventActive) add(GameCatalog.AURELIA_MASCOT_ID)
                if (!GameCatalog.isCinderellaEventActive) add(GameCatalog.CINDERELLA_MASCOT_ID)
                if (!GameCatalog.isWukongEventActive) add(GameCatalog.WUKONG_MASCOT_ID)
            }
            val removedHats = buildSet {
                add("hat_nyx_eclipse")
                add("hat_shen_celestial")
                add("hat_kuro_kitsune")
                add("hat_pebble_chef")
                if (!GameCatalog.isAureliaEventActive) {
                    add("hat_sun_diadem")
                    add("hat_floral_braid_crown")
                    add("hat_pascal_pal")
                }
                if (!GameCatalog.isCinderellaEventActive) {
                    add("hat_glass_tiara")
                    add("hat_bibbidi_fascinator")
                }
                if (!GameCatalog.isWukongEventActive) {
                    add("hat_phoenix_crown")
                    add("hat_sage_headband")
                }
            }
            val removedThemes = buildSet {
                if (!GameCatalog.isAureliaEventActive) {
                    add("fx_sky_lanterns")
                    add("fx_sundrop_bloom")
                }
                if (!GameCatalog.isCinderellaEventActive) {
                    add(GameCatalog.CINDERELLA_THEME_MIDNIGHT_BALL_ID)
                    add(GameCatalog.CINDERELLA_THEME_GLASS_SLIPPER_ID)
                }
                if (!GameCatalog.isWukongEventActive) {
                    add(GameCatalog.WUKONG_THEME_HEAVEN_HAVOC_ID)
                    add(GameCatalog.WUKONG_THEME_HUAGUOSHAN_ID)
                }
            }
            val removedFx = buildSet {
                if (!GameCatalog.isAureliaEventActive) {
                    add("fx_lantern_flotilla")
                    add("fx_sundrop_petals")
                }
                if (!GameCatalog.isCinderellaEventActive) {
                    add("fx_fairy_godmother")
                    add("fx_midnight_chime")
                }
                if (!GameCatalog.isWukongEventActive) {
                    add("fx_jindouyun_cloud")
                    add("fx_ruyi_orbit")
                }
            }
            val removedTitles = buildSet {
                if (!GameCatalog.isAureliaEventActive) {
                    add("title_sundrop_luminary")
                }
                if (!GameCatalog.isCinderellaEventActive) {
                    add("title_midnight_royalty")
                }
                if (!GameCatalog.isWukongEventActive) {
                    add("title_great_sage")
                }
            }
            val removedColors = buildSet {
                if (!GameCatalog.isAureliaEventActive) {
                    add("color_sundrop_silk")
                    add("color_twilight_lagoon")
                    add("color_aurelia_celestial_gold")
                }
                if (!GameCatalog.isCinderellaEventActive) {
                    add("color_midnight_waltz")
                    add("color_pink_blossom_gown")
                    add("color_ella_diamond_gala")
                }
                if (!GameCatalog.isWukongEventActive) {
                    add("color_sage_armor")
                    add("color_jade_pilgrim")
                    add("color_wukong_celestial_ember")
                }
            }
            val cleanMascot = if (existing.equippedMascotId in removedMascots) "mascot_pip" else existing.equippedMascotId
            val cleanHat = if (existing.equippedHatId in removedHats) "hat_none" else existing.equippedHatId
            val cleanColor = if (existing.equippedColorId in removedColors) "color_default" else existing.equippedColorId
            val cleanTitle = if (existing.equippedTitleId in removedTitles) "title_spark" else existing.equippedTitleId
            val rawMigratedTheme = if (existing.equippedFxId in GameCatalog.fullAppThemeRewardIds) {
                existing.equippedFxId
            } else {
                existing.equippedThemeId.ifBlank { GameCatalog.DEFAULT_THEME_ID }
            }
            val cleanTheme = if (rawMigratedTheme in removedThemes) GameCatalog.DEFAULT_THEME_ID else rawMigratedTheme
            val cleanFx = when {
                existing.equippedFxId in GameCatalog.fullAppThemeRewardIds -> "fx_none"
                existing.equippedFxId in removedThemes -> "fx_none"
                existing.equippedFxId in removedFx -> "fx_none"
                else -> existing.equippedFxId
            }
            val firstSeenFrost = if (existing.frostEventFirstSeenEpochDay <= 0L) today else existing.frostEventFirstSeenEpochDay

            val ownsFreya = GameCatalog.FROST_QUEEN_MASCOT_ID in owned
            val shouldGiftFrostThemes = ownsFreya || GameCatalog.FROST_THEME_BOREALIS_ID in owned ||
                GameCatalog.FROST_THEME_GLACIER_ID in owned || cleanTheme in GameCatalog.frostThemeIds
            if (shouldGiftFrostThemes) grants.addAll(GameCatalog.frostGiftThemeIds)

            val nextUpgradeChecked = true
            val nextTourEligible = if (!existing.frostThemeUpgradeChecked) {
                shouldGiftFrostThemes
            } else {
                existing.frostThemeTourEligible || ownsFreya
            }

            if (cleanMascot != existing.equippedMascotId ||
                cleanHat != existing.equippedHatId ||
                cleanColor != existing.equippedColorId ||
                cleanTitle != existing.equippedTitleId ||
                cleanFx != existing.equippedFxId ||
                cleanTheme != existing.equippedThemeId ||
                firstSeenFrost != existing.frostEventFirstSeenEpochDay ||
                nextUpgradeChecked != existing.frostThemeUpgradeChecked ||
                nextTourEligible != existing.frostThemeTourEligible
            ) {
                dao.upsertLocalProfileMutation(
                    existing.copy(
                        equippedMascotId = cleanMascot,
                        equippedHatId = cleanHat,
                        equippedColorId = cleanColor,
                        equippedTitleId = cleanTitle,
                        equippedFxId = cleanFx,
                        equippedThemeId = cleanTheme,
                        frostEventFirstSeenEpochDay = firstSeenFrost,
                        frostThemeUpgradeChecked = nextUpgradeChecked,
                        frostThemeTourEligible = nextTourEligible
                    )
                )
            }
        }
        grants.removeAll(owned)
        if (grants.isNotEmpty()) dao.insertMissingRewards(grants.map { UnlockedRewardEntity(it) })
        ensureMissions()
    }

    suspend fun markFrostThemeTourCompleted(): Unit = walletMutation {
        val p = dao.getProfileOnce() ?: return@walletMutation
        if (!p.frostThemeTourCompleted) {
            dao.upsertLocalProfileMutation(p.copy(frostThemeTourCompleted = true))
        }
    }

    /**
     * Checks whether the limited-time Freya launch popup should appear on this app open.
     * Shows at most [GameCatalog.FROST_PROMO_MAX_POPUPS] (3) times after updating,
     * never once Freya is owned, and never after the 30-day window expires.
     */
    internal suspend fun consumeFrostPromoPopupIfEligible(): Boolean = walletMutation {
        val profile = dao.getProfileOnce() ?: return@walletMutation false
        if (!profile.onboardingCompleted) return@walletMutation false
        val isOwned = dao.isRewardUnlocked(GameCatalog.FROST_QUEEN_MASCOT_ID)
        val eligible = GameCatalog.shouldShowFrostPromoPopup(
            isOwned = isOwned,
            shownCount = profile.frostPromoPopupShownCount,
            firstSeenEpochDay = profile.frostEventFirstSeenEpochDay,
            todayEpochDay = currentEpochDay()
        )
        if (!eligible) return@walletMutation false
        dao.upsertLocalProfileMutation(
            profile.copy(frostPromoPopupShownCount = profile.frostPromoPopupShownCount + 1)
        )
        return@walletMutation true
    }

    /**
     * Checks whether the limited-time Aurelia pop-up banner should appear on this app open.
     * In preview mode ([GameCatalog.AURELIA_ENFORCE_SCHEDULE_DATES] == false), shows on launch
     * without permanently exhausting the counter. Once dates are enforced (Dec 15 – Jan 15),
     * shows at most 3 times and hides once Aurelia is owned.
     */
    internal suspend fun consumeAureliaPromoPopupIfEligible(): Boolean = walletMutation {
        val profile = dao.getProfileOnce() ?: return@walletMutation false
        if (!profile.onboardingCompleted) return@walletMutation false
        val isOwned = dao.isRewardUnlocked(GameCatalog.AURELIA_MASCOT_ID)
        val (month, day, hour) = GameCatalog.currentCalendarDateTime()
        val eligible = GameCatalog.shouldShowAureliaPromoPopup(
            isOwned = isOwned,
            shownCount = profile.aureliaPromoPopupShownCount,
            month = month,
            dayOfMonth = day,
            hourOfDay = hour
        )
        if (!eligible) return@walletMutation false
        if (GameCatalog.AURELIA_ENFORCE_SCHEDULE_DATES) {
            dao.upsertLocalProfileMutation(
                profile.copy(aureliaPromoPopupShownCount = profile.aureliaPromoPopupShownCount + 1)
            )
        }
        return@walletMutation true
    }

    // Only the six current mission IDs can support Worker reward evidence.
    // Keep legacy rows on disk for backup history, outside active progress.
    private fun DailyMissionEntity.isActiveObjective(): Boolean = when (periodType) {
        "DAILY" -> missionKey in setOf("D_${epochDay}_1_solve", "D_${epochDay}_2_accuracy", "D_${epochDay}_3_game")
        "WEEKLY" -> missionKey in setOf("W_${epochDay}_1_solve", "W_${epochDay}_2_games", "W_${epochDay}_3_quests")
        else -> false
    }

    private suspend fun objectives(period: Long, type: String) =
        dao.getMissionsOnce(period, type).filter { it.isActiveObjective() }

    suspend fun ensureMissions() = walletMutation {
        val today = currentEpochDay()
        val existingDaily = objectives(today, "DAILY")
        if (existingDaily.size < 3) {
            val daily = listOf(
                DailyMissionEntity(
                    missionKey = "D_${today}_1_solve",
                    epochDay = today,
                    periodType = "DAILY",
                    missionType = "SOLVE_COUNT",
                    title = "Solve 40 calculations today",
                    targetCount = 40,
                    rewardCoins = 40,
                    rewardXp = 65
                ),
                DailyMissionEntity(
                    missionKey = "D_${today}_2_accuracy",
                    epochDay = today,
                    periodType = "DAILY",
                    missionType = "HIGH_ACCURACY",
                    title = "Answer 5+ questions with 88%+ accuracy in one run",
                    targetCount = 1,
                    rewardCoins = 50,
                    rewardXp = 80
                ),
                DailyMissionEntity(
                    missionKey = "D_${today}_3_game",
                    epochDay = today,
                    periodType = "DAILY",
                    missionType = "PLAY_ARCADE_OR_QUEST",
                    title = "Play any Arcade Game or Quest",
                    targetCount = 1,
                    rewardCoins = 55,
                    rewardXp = 90
                )
            )
            dao.upsertDailyMissions(daily.filterNot { item -> existingDaily.any { it.missionKey == item.missionKey } })
        }

        val week = (today + 3L) / 7L
        val existingWeekly = objectives(week, "WEEKLY")
        if (existingWeekly.size < 3) {
            val weekly = listOf(
                DailyMissionEntity(
                    missionKey = "W_${week}_1_solve",
                    epochDay = week,
                    periodType = "WEEKLY",
                    missionType = "WEEKLY_SOLVE",
                    title = "Solve 300 calculations this week",
                    targetCount = 300,
                    rewardCoins = 180,
                    rewardXp = 320
                ),
                DailyMissionEntity(
                    missionKey = "W_${week}_2_games",
                    epochDay = week,
                    periodType = "WEEKLY",
                    missionType = "WEEKLY_GAMES",
                    title = "Play 5 Arcade or Bot games with 3+ answers each",
                    targetCount = 5,
                    rewardCoins = 210,
                    rewardXp = 360
                ),
                DailyMissionEntity(
                    missionKey = "W_${week}_3_quests",
                    epochDay = week,
                    periodType = "WEEKLY",
                    missionType = "WEEKLY_QUESTS",
                    title = "Clear 3 Quest stages this week",
                    targetCount = 3,
                    rewardCoins = 240,
                    rewardXp = 420
                )
            )
            dao.upsertDailyMissions(weekly.filterNot { item -> existingWeekly.any { it.missionKey == item.missionKey } })
        }
    }

    suspend fun recordCompletedSession(
        mode: GameMode,
        difficulty: Difficulty,
        durationSeconds: Int,
        elapsedSeconds: Int,
        correctCount: Int,
        wrongCount: Int,
        score: Int,
        maxCombo: Int,
        peakTier: Int,
        attempts: List<OperationAttemptRecord>,
        questNodeId: String? = null,
        questAssistApplied: Boolean = false,
        botId: String? = null,
        botScore: Int = 0,
        missedQuestions: List<MissedQuestionReview> = emptyList(),
        ranked: Boolean = false
    ): SessionSummaryResult = walletMutation {
        ensureInitialized()
        val profile = dao.getProfileOnce() ?: UserProfileEntity()
        val today = currentEpochDay()
        val week = (today + 3L) / 7L
        val totalAnswered = correctCount + wrongCount
        if (totalAnswered == 0) {
            val botNameIdle = if (mode == GameMode.BOT_DUEL && botId != null) GameCatalog.getBotById(botId).name else null
            return@walletMutation SessionSummaryResult(
                mode = mode,
                difficulty = difficulty,
                durationSeconds = durationSeconds,
                totalAnswered = 0,
                correctCount = 0,
                wrongCount = 0,
                accuracyPercent = 0,
                score = 0,
                qpm = 0.0,
                maxCombo = 0,
                peakTier = peakTier,
                xpEarned = 0,
                coinsEarned = 0,
                leveledUp = false,
                newLevel = profile.level,
                isNewPersonalBest = false,
                questNodeId = questNodeId,
                botName = botNameIdle,
                botScore = botScore,
                wonBotMatch = false,
                missedQuestions = missedQuestions
            )
        }
        val accuracy = earnedAccuracyPercent(correctCount, totalAnswered)

        val effectiveMinutes = (elapsedSeconds.coerceAtLeast(5)) / 60.0
        val qpm = if (correctCount > 0) (correctCount / effectiveMinutes) else 0.0

        var xpEarned = (correctCount * difficulty.baseXpPerCorrect) +
            (maxCombo * 2) +
            if (accuracy >= 90 && totalAnswered >= 8) 25 else 0
        // Balanced long-term economy: ~650–850 coins/day at 30 mins/day -> 5–6 weeks to 100% vault
        var baseSessionCoins = (correctCount * 0.85 * difficulty.scoreMultiplier).roundToInt() +
            (maxCombo / 3)

        // Apply active Mascot Companion passive perk!
        val sessionItems = starterRewards + dao.getAllUnlockedRewardsOnce().map { it.rewardId }
        val activeMascotId = profile.withAvailableEquipment(sessionItems).equippedMascotId
        when (activeMascotId) {
            "mascot_pip" -> if (mode == GameMode.SPEED_DRILL) xpEarned = (xpEarned * 1.10).roundToInt()
            "mascot_mochi" -> if (maxCombo >= 5) baseSessionCoins = (baseSessionCoins * 1.15).roundToInt()
            "mascot_kibo" -> if (attempts.any { it.operation == OperationType.SQUARES }) xpEarned = (xpEarned * 1.20).roundToInt()
            "mascot_astro" -> if (mode == GameMode.QUEST) baseSessionCoins = (baseSessionCoins * 1.15).roundToInt()
            "mascot_bloop" -> if (mode == GameMode.ARCADE_DROP || mode == GameMode.ARCADE_TRUE_FALSE || mode == GameMode.ARCADE_MATRIX || mode == GameMode.ARCADE_OPERATOR) {
                baseSessionCoins = (baseSessionCoins * 1.20).roundToInt()
            }
            GameCatalog.FROST_QUEEN_MASCOT_ID,
            GameCatalog.CINDERELLA_MASCOT_ID,
            GameCatalog.AURELIA_MASCOT_ID,
            GameCatalog.RIO_MASCOT_ID,
            GameCatalog.AKARI_MASCOT_ID,
            GameCatalog.WUKONG_MASCOT_ID -> {
                xpEarned = (xpEarned * 1.25).roundToInt()
                baseSessionCoins = (baseSessionCoins * 1.25).roundToInt()
            }
        }
        if (BuildConfig.DEVELOPER_FEATURES && activeMascotId.startsWith("mascot_dev_")) {
            val rate = sessionItems.firstOrNull { it.startsWith("devrate:$activeMascotId:") }
                ?.substringAfterLast(':')?.toDoubleOrNull()?.takeIf { it in 1.0..2.0 } ?: 1.0
            baseSessionCoins = (baseSessionCoins * rate).roundToInt()
        }
        var coinsEarned = baseSessionCoins
        val sessionEvents = mutableListOf<CurrencyChangeEventEntity>()
        val sessionTimestamp = System.currentTimeMillis()
        val sessionMetadata = buildMetadataJson(
            "leagueTicket" to if (ranked) null else league?.ticket(),
            "ranked" to ranked,
            "mode" to mode.name,
            "difficulty" to difficulty.name,
            "correctCount" to correctCount,
            "wrongCount" to wrongCount,
            "maxCombo" to maxCombo,
            "elapsedSeconds" to elapsedSeconds.coerceAtLeast(5),
            "mascotId" to activeMascotId
        )
        if (baseSessionCoins > 0) {
            sessionEvents += CurrencyChangeEventEntity(
                eventId = "ev_ses_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                direction = "EARN",
                sourceType = "SESSION",
                sourceId = mode.name,
                claimKey = null,
                coinsDelta = baseSessionCoins,
                gemsDelta = 0,
                epochDay = today,
                createdAtMillis = System.currentTimeMillis(),
                metadataJson = sessionMetadata,
                syncStatus = "PENDING"
            )
        }

        // Quest progression (respecting precision, combo, squares, speed, boss, and 3-fail adaptive assist rules)
        var questStars = 0
        var questCleared = false
        var questAssistActive = false
        var questAssistNextRun = false
        if (mode == GameMode.QUEST && questNodeId != null) {
            val baseNode = GameCatalog.getQuestById(questNodeId)
            val prev = dao.getQuestProgressOnce(questNodeId)
            val previouslyCleared = (prev?.starsEarned ?: 0) > 0
            val assistActiveNow = baseNode.assistEligible && !previouslyCleared &&
                (questAssistApplied || (prev?.consecutiveFailures ?: 0) >= 3)
            questAssistActive = assistActiveNow
            val effectiveNode = baseNode.withAdaptiveAssist(assistActiveNow)

            val normalStars = baseNode.evaluateStars(
                correctCount = correctCount,
                accuracyPercent = accuracy,
                maxCombo = maxCombo
            )
            val assistedStars = if (assistActiveNow) {
                effectiveNode.evaluateStars(
                    correctCount = correctCount,
                    accuracyPercent = accuracy,
                    maxCombo = maxCombo
                ).coerceAtMost(1)
            } else 0
            val earnedStars = maxOf(normalStars, assistedStars)

            if (earnedStars > 0) {
                questCleared = true
                questStars = earnedStars
                val questClaimKey = "quest_first:$questNodeId"
                if (!previouslyCleared && claimSingleKey(questClaimKey)) {
                    xpEarned += baseNode.rewardXp
                    coinsEarned += baseNode.rewardCoins
                    sessionEvents += CurrencyChangeEventEntity(
                        eventId = "ev_qf_${questNodeId}_${UUID.randomUUID().toString().take(8)}",
                        direction = "EARN",
                        sourceType = "QUEST_FIRST_CLEAR",
                        sourceId = questNodeId,
                        claimKey = questClaimKey,
                        coinsDelta = baseNode.rewardCoins,
                        gemsDelta = 0,
                        epochDay = today,
                        createdAtMillis = System.currentTimeMillis(),
                        metadataJson = buildMetadataJson("nodeId" to questNodeId, "stars" to earnedStars),
                        syncStatus = "PENDING"
                    )
                } else {
                    val replayCoins = GameCatalog.questReplayCoins(baseNode.rewardCoins)
                    xpEarned += baseNode.rewardXp / 3
                    coinsEarned += replayCoins
                    sessionEvents += CurrencyChangeEventEntity(
                        eventId = "ev_qr_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                        direction = "EARN",
                        sourceType = "QUEST_REPLAY",
                        sourceId = questNodeId,
                        claimKey = null,
                        coinsDelta = replayCoins,
                        gemsDelta = 0,
                        epochDay = today,
                        createdAtMillis = System.currentTimeMillis(),
                        metadataJson = buildMetadataJson("nodeId" to questNodeId, "stars" to earnedStars),
                        syncStatus = "PENDING"
                    )
                }
                dao.upsertQuestProgress(
                    QuestProgressEntity(
                        nodeId = questNodeId,
                        starsEarned = maxOf(prev?.starsEarned ?: 0, questStars),
                        bestScore = maxOf(prev?.bestScore ?: 0, score),
                        bestAccuracy = maxOf(prev?.bestAccuracy ?: 0, accuracy),
                        consecutiveFailures = 0
                    )
                )
            } else if (!previouslyCleared && baseNode.assistEligible) {
                val nextFailures = (prev?.consecutiveFailures ?: 0) + 1
                questAssistNextRun = nextFailures >= 3
                dao.upsertQuestProgress(
                    QuestProgressEntity(
                        nodeId = questNodeId,
                        starsEarned = 0,
                        bestScore = maxOf(prev?.bestScore ?: 0, score),
                        bestAccuracy = maxOf(prev?.bestAccuracy ?: 0, accuracy),
                        consecutiveFailures = nextFailures
                    )
                )
            }
        }

        // Bot Arena ELO & First-Win-Per-Day Bounty Cap (up to 3 unique bots/day at 100%, repeat wins at 25%)
        var wonBot = false
        var eloDelta = 0
        var botName: String? = null
        var isFirstDailyBotWin = false
        var nextDailyBotDay = profile.dailyBotWinsEpochDay
        val beatenTodaySet = if (profile.dailyBotWinsEpochDay == today && profile.dailyBotWinsIds.isNotBlank()) {
            profile.dailyBotWinsIds.split(",").filter { it.isNotBlank() }.toMutableSet()
        } else {
            mutableSetOf()
        }
        if (mode == GameMode.BOT_DUEL && botId != null) {
            val bot = GameCatalog.getBotById(botId)
            botName = bot.name
            wonBot = elapsedSeconds >= durationSeconds && (score > botScore || (score == botScore && accuracy >= 90))
            val expected = 1.0 / (1.0 + 10.0.pow((bot.elo - profile.botElo) / 400.0))
            val actual = if (wonBot) 1.0 else 0.0
            eloDelta = (32.0 * (actual - expected)).roundToInt()
            if (wonBot) {
                if (eloDelta < 8) eloDelta = 8
                val botClaimKey = "bot_daily:$today:${bot.id}"
                isFirstDailyBotWin = !beatenTodaySet.contains(bot.id) &&
                    beatenTodaySet.size < GameCatalog.BOT_DAILY_FIRST_WIN_CAP &&
                    claimSingleKey(botClaimKey)
                if (isFirstDailyBotWin) {
                    xpEarned += bot.rewardXp
                    coinsEarned += bot.rewardCoins
                    beatenTodaySet.add(bot.id)
                    nextDailyBotDay = today
                    sessionEvents += CurrencyChangeEventEntity(
                        eventId = "ev_bd_${today}_${bot.id}_${UUID.randomUUID().toString().take(6)}",
                        direction = "EARN",
                        sourceType = "BOT_DAILY_WIN",
                        sourceId = bot.id,
                        claimKey = botClaimKey,
                        coinsDelta = bot.rewardCoins,
                        gemsDelta = 0,
                        epochDay = today,
                        createdAtMillis = System.currentTimeMillis(),
                        metadataJson = buildMetadataJson("botId" to bot.id, "epochDay" to today),
                        syncStatus = "PENDING"
                    )
                } else {
                    val repeatCoins = GameCatalog.botRepeatCoins(bot.rewardCoins)
                    xpEarned += (bot.rewardXp * 0.35).roundToInt()
                    coinsEarned += repeatCoins
                    sessionEvents += CurrencyChangeEventEntity(
                        eventId = "ev_br_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                        direction = "EARN",
                        sourceType = "BOT_REPEAT_WIN",
                        sourceId = bot.id,
                        claimKey = null,
                        coinsDelta = repeatCoins,
                        gemsDelta = 0,
                        epochDay = today,
                        createdAtMillis = System.currentTimeMillis(),
                        metadataJson = buildMetadataJson("botId" to bot.id),
                        syncStatus = "PENDING"
                    )
                }
            } else {
                if (eloDelta > -4) eloDelta = -4
            }
        }

        // Daily Seeded Challenge Medal & Best Score Tracking
        var earnedDailyMedal: String? = null
        var nextDailyChallengeDay = profile.dailyChallengeDay
        var nextDailyChallengeBest = if (profile.dailyChallengeDay == today) profile.dailyChallengeBestScore else 0
        var nextDailyChallengeMedal = if (profile.dailyChallengeDay == today) profile.dailyChallengeMedal else ""
        if (mode == GameMode.DAILY_CHALLENGE) {
            nextDailyChallengeDay = today
            val runMedal = GameCatalog.dailyChallengeMedalForScore(score)
            if (runMedal.isNotEmpty()) {
                earnedDailyMedal = runMedal
                val prevRank = GameCatalog.dailyChallengeMedalRank(nextDailyChallengeMedal)
                val newRank = GameCatalog.dailyChallengeMedalRank(runMedal)
                if (newRank > prevRank) {
                    val bonus = GameCatalog.dailyChallengeMedalBonus(runMedal) -
                        GameCatalog.dailyChallengeMedalBonus(nextDailyChallengeMedal)
                    val medalClaimKey = "daily_medal:$today:$runMedal"
                    if (bonus > 0 && claimSingleKey(medalClaimKey)) {
                        coinsEarned += bonus
                        sessionEvents += CurrencyChangeEventEntity(
                            eventId = "ev_dm_${today}_${runMedal}_${UUID.randomUUID().toString().take(6)}",
                            direction = "EARN",
                            sourceType = "DAILY_CHALLENGE_MEDAL",
                            sourceId = runMedal,
                            claimKey = medalClaimKey,
                            coinsDelta = bonus,
                            gemsDelta = 0,
                            epochDay = today,
                            createdAtMillis = System.currentTimeMillis(),
                            metadataJson = buildMetadataJson("medal" to runMedal, "prevMedal" to nextDailyChallengeMedal, "epochDay" to today),
                            syncStatus = "PENDING"
                        )
                    }
                    nextDailyChallengeMedal = runMedal
                }
            }
            nextDailyChallengeBest = maxOf(nextDailyChallengeBest, score)
        }

        // Daily Arcade first-win bonus (+60 Coins once per day across Arcade modes)
        var nextDailyArcadeDay = profile.dailyArcadeBonusEpochDay
        val isSoloArcade = mode == GameMode.ARCADE_DROP ||
            mode == GameMode.ARCADE_TRUE_FALSE ||
            mode == GameMode.ARCADE_MATRIX ||
            mode == GameMode.ARCADE_OPERATOR
        val arcadeClaimKey = "daily_arcade:$today"
        if (isSoloArcade && correctCount >= 3 && profile.dailyArcadeBonusEpochDay != today && claimSingleKey(arcadeClaimKey)) {
            coinsEarned += GameCatalog.DAILY_ARCADE_FIRST_WIN_COINS
            nextDailyArcadeDay = today
            sessionEvents += CurrencyChangeEventEntity(
                eventId = "ev_arc_${today}_${UUID.randomUUID().toString().take(6)}",
                direction = "EARN",
                sourceType = "DAILY_ARCADE_BONUS",
                sourceId = mode.name,
                claimKey = arcadeClaimKey,
                coinsDelta = GameCatalog.DAILY_ARCADE_FIRST_WIN_COINS,
                gemsDelta = 0,
                epochDay = today,
                createdAtMillis = System.currentTimeMillis(),
                metadataJson = buildMetadataJson("epochDay" to today),
                syncStatus = "PENDING"
            )
        }

        // Streak update with Automatic Streak Freeze Protection!
        val streak = profile.streakAfterPractice(today)
        val streakFreezeUsed = streak.usedFreeze
        var nextStreakFreezes = streak.freezes
        val newStreak = streak.days
        val newBestStreak = maxOf(profile.bestStreak, newStreak)

        // Gem faucets (never multiplied by +25% limited mascot perk)
        var gemsEarned = 0
        var nextStreakRewardDay = profile.lastStreakRewardEpochDay
        var dailyStreakRewardLabel: String? = null
        val claimedMilestonesSet = profile.claimedStreakMilestones
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .toMutableSet()

        val streakDayClaimKey = "streak_day:$today"
        if (correctCount > 0 && profile.canClaimStreak(today) && claimSingleKey(streakDayClaimKey)) {
            val dayReward = GameCatalog.streakRewardForStreak(newStreak)
            coinsEarned += dayReward.coins
            gemsEarned += dayReward.gems
            nextStreakRewardDay = today
            sessionEvents += CurrencyChangeEventEntity(
                eventId = "ev_sd_${today}_${UUID.randomUUID().toString().take(6)}",
                direction = "EARN",
                sourceType = "STREAK_DAY",
                sourceId = dayReward.dayInCycle.toString(),
                claimKey = streakDayClaimKey,
                coinsDelta = dayReward.coins,
                gemsDelta = dayReward.gems,
                epochDay = today,
                createdAtMillis = System.currentTimeMillis(),
                metadataJson = buildMetadataJson("streak" to newStreak, "dayInCycle" to dayReward.dayInCycle, "epochDay" to today),
                syncStatus = "PENDING"
            )
            val rewardParts = buildList {
                if (dayReward.gems > 0) add("+${dayReward.gems} Gems")
                if (dayReward.coins > 0) add("+${dayReward.coins}c")
            }
            dailyStreakRewardLabel = "Day ${dayReward.dayInCycle} Streak · ${rewardParts.joinToString(" & ")}"
        } else if (correctCount > 0 && profile.canClaimStreak(today)) {
            nextStreakRewardDay = today
        }
        if (correctCount > 0) {
            GameCatalog.streakMilestones.forEach { milestone ->
                val milestoneClaimKey = "streak_milestone:${milestone.streakDays}"
                if (newStreak >= milestone.streakDays &&
                    claimedMilestonesSet.add(milestone.streakDays) &&
                    claimSingleKey(milestoneClaimKey)
                ) {
                    gemsEarned += milestone.gems
                    val addedFreezes = minOf(milestone.bonusFreezes,
                        (GameCatalog.STREAK_FREEZE_MAX - nextStreakFreezes).coerceAtLeast(0))
                    nextStreakFreezes += addedFreezes
                    sessionEvents += CurrencyChangeEventEntity(
                        eventId = "ev_sm_${milestone.streakDays}_${UUID.randomUUID().toString().take(6)}",
                        direction = "EARN",
                        sourceType = "STREAK_MILESTONE",
                        sourceId = milestone.streakDays.toString(),
                        claimKey = milestoneClaimKey,
                        coinsDelta = 0,
                        gemsDelta = milestone.gems,
                        epochDay = today,
                        createdAtMillis = System.currentTimeMillis(),
                        metadataJson = buildMetadataJson("streakDays" to milestone.streakDays),
                        syncStatus = "PENDING"
                    )
                    dailyStreakRewardLabel = "${milestone.streakDays}-Day Streak Milestone! +${milestone.gems} Gems" +
                        if (addedFreezes > 0) " & +$addedFreezes Freeze" else ""
                }
            }
        }

        // Level update (+50c/level + 10 Gems every 5th account level)
        val oldLevel = profile.level
        val newXp = profile.xp + xpEarned
        val (newLevel, _) = GameCatalog.calculateLevelFromXp(newXp)
        val leveledUp = newLevel > oldLevel
        val (lvCoins, lvGems) = grantLevelUpRewards(oldLevel, newLevel, today, sessionEvents)
        coinsEarned += lvCoins
        gemsEarned += lvGems

        val isNewBest = score > profile.bestScore && score > 0
        val newBestScore = maxOf(profile.bestScore, score)
        val newBestQpm = maxOf(profile.bestQpm, qpm)
        val newElo = (profile.botElo + eloDelta).coerceAtLeast(600)

        val bondGain = if (correctCount > 0) (correctCount / 2).coerceIn(1, 35) else 0
        // Auto-mark Daily Workout steps (bit 0 = Sprint/Daily/Survival, bit 1 = Quest/Focus, bit 2 = Arcade/Bot Duel)
        val existingWorkoutMask = if (profile.dailyWorkoutEpochDay == today) profile.dailyWorkoutStepsMask else 0
        val workoutBit = when (mode) {
            GameMode.SPEED_DRILL, GameMode.DAILY_CHALLENGE, GameMode.SURVIVAL -> 1
            GameMode.QUEST -> 2
            GameMode.ARCADE_DROP, GameMode.ARCADE_TRUE_FALSE, GameMode.ARCADE_MATRIX,
            GameMode.ARCADE_OPERATOR, GameMode.BOT_DUEL -> 4
        }
        val nextWorkoutMask = existingWorkoutMask or workoutBit

        if (sessionEvents.isNotEmpty()) {
            val sessionLink = buildMetadataJson("sessionTimestamp" to sessionTimestamp, "sessionMode" to mode.name)
            dao.upsertCurrencyEvents(sessionEvents.map { event ->
                val metadata = if (event.metadataJson == "{}") sessionLink
                    else event.metadataJson.dropLast(1) + "," + sessionLink.drop(1)
                event.copy(metadataJson = metadata)
            })
        }

        dao.upsertLocalProfileMutation(
            profile.copy(
                xp = newXp,
                level = newLevel,
                sparkCoins = profile.sparkCoins + coinsEarned,
                earnedCoins = profile.earnedCoins + coinsEarned.coerceAtLeast(0),
                sparkGems = profile.sparkGems + gemsEarned,
                earnedGems = profile.earnedGems + gemsEarned.coerceAtLeast(0),
                currentStreak = newStreak,
                bestStreak = newBestStreak,
                lastPlayedEpochDay = streak.day,
                botElo = newElo,
                totalSolved = profile.totalSolved + totalAnswered,
                totalCorrect = profile.totalCorrect + correctCount,
                bestQpm = newBestQpm,
                bestScore = newBestScore,
                mascotBondXp = (profile.mascotBondXp + bondGain).coerceAtMost(9999),
                streakFreezes = nextStreakFreezes,
                dailyBotWinsEpochDay = nextDailyBotDay,
                dailyBotWinsIds = beatenTodaySet.joinToString(","),
                dailyChallengeDay = nextDailyChallengeDay,
                dailyChallengeBestScore = nextDailyChallengeBest,
                dailyChallengeMedal = nextDailyChallengeMedal,
                dailyWorkoutEpochDay = today,
                dailyWorkoutStepsMask = nextWorkoutMask,
                lastStreakRewardEpochDay = nextStreakRewardDay,
                claimedStreakMilestones = claimedMilestonesSet.sorted().joinToString(","),
                dailyArcadeBonusEpochDay = nextDailyArcadeDay
            )
        )

        dao.insertSession(
            SessionHistoryEntity(
                timestampMillis = sessionTimestamp,
                epochDay = today,
                mode = mode.name,
                difficulty = difficulty.name,
                durationSeconds = durationSeconds,
                totalAnswered = totalAnswered,
                correctCount = correctCount,
                wrongCount = wrongCount,
                accuracyPercent = accuracy,
                score = score,
                qpm = qpm,
                maxCombo = maxCombo,
                peakTier = peakTier,
                xpEarned = xpEarned,
                coinsEarned = coinsEarned,
                botName = botName,
                botScore = botScore,
                wonBotMatch = wonBot,
                questNodeId = questNodeId
            )
        )

        // Per-Operation Stats (including SQUARES!)
        val grouped = attempts.groupBy { it.operation }
        for ((op, records) in grouped) {
            if (op == OperationType.MIXED) continue
            val prev = dao.getOperationStatOnce(op.name) ?: OperationStatEntity(op.name)
            val addCorrect = records.count { it.isCorrect }
            val addMs = records.sumOf { it.responseMs.coerceIn(100L, 15_000L) }
            dao.upsertOperationStat(
                prev.copy(
                    totalAttempts = prev.totalAttempts + records.size,
                    correctAttempts = prev.correctAttempts + addCorrect,
                    totalResponseMs = prev.totalResponseMs + addMs
                )
            )
        }

        // Persist missed questions into the Mistake Notebook for spaced redemption drills
        if (missedQuestions.isNotEmpty()) {
            val nowMs = System.currentTimeMillis()
            missedQuestions.forEach { missed ->
                val existing = dao.getMistakeOnce(missed.expression)
                dao.upsertMistake(
                    MistakeRecordEntity(
                        expression = missed.expression,
                        correctAnswer = missed.correctAnswer,
                        lastWrongAnswer = missed.userAnswer ?: existing?.lastWrongAnswer.orEmpty(),
                        hint = missed.hint.ifBlank { existing?.hint.orEmpty() },
                        operation = missed.operation.name,
                        missCount = (existing?.missCount ?: 0) + 1,
                        redemptionStreak = 0,
                        mastered = false,
                        lastMissedMillis = nowMs
                    )
                )
            }
        }

        val isArcadeOrBot = mode == GameMode.BOT_DUEL ||
            mode == GameMode.ARCADE_DROP ||
            mode == GameMode.ARCADE_TRUE_FALSE ||
            mode == GameMode.ARCADE_MATRIX ||
            mode == GameMode.ARCADE_OPERATOR

        // Update Daily Missions
        val dailyList = objectives(today, "DAILY")
        val updatedDaily = dailyList.map { m ->
            when (m.missionType) {
                "SOLVE_COUNT" -> m.copy(currentCount = (m.currentCount + correctCount).coerceAtMost(m.targetCount))
                "HIGH_ACCURACY" -> if (accuracy >= 88 && totalAnswered >= 5) m.copy(currentCount = m.targetCount) else m
                "PLAY_ARCADE_OR_QUEST" -> if (isArcadeOrBot || mode == GameMode.QUEST) m.copy(currentCount = m.targetCount) else m
                else -> m
            }
        }
        if (updatedDaily.isNotEmpty()) dao.upsertDailyMissions(updatedDaily)

        // Update Weekly Missions
        val weeklyList = objectives(week, "WEEKLY")
        val updatedWeekly = weeklyList.map { m ->
            when (m.missionType) {
                "WEEKLY_SOLVE" -> m.copy(currentCount = (m.currentCount + correctCount).coerceAtMost(m.targetCount))
                "WEEKLY_GAMES" -> if (isArcadeOrBot && totalAnswered >= 3) {
                    m.copy(currentCount = (m.currentCount + 1).coerceAtMost(m.targetCount))
                } else m
                "WEEKLY_QUESTS" -> if (questCleared) {
                    m.copy(currentCount = (m.currentCount + 1).coerceAtMost(m.targetCount))
                } else m
                else -> m
            }
        }
        if (updatedWeekly.isNotEmpty()) dao.upsertDailyMissions(updatedWeekly)

        return@walletMutation SessionSummaryResult(
            mode = mode,
            difficulty = difficulty,
            durationSeconds = durationSeconds,
            totalAnswered = totalAnswered,
            correctCount = correctCount,
            wrongCount = wrongCount,
            accuracyPercent = accuracy,
            score = score,
            qpm = qpm,
            maxCombo = maxCombo,
            peakTier = peakTier,
            xpEarned = xpEarned,
            coinsEarned = coinsEarned,
            gemsEarned = gemsEarned,
            dailyStreakRewardLabel = dailyStreakRewardLabel,
            leveledUp = leveledUp,
            levelCoins = lvCoins,
            levelGems = lvGems,
            newLevel = newLevel,
            isNewPersonalBest = isNewBest,
            questNodeId = questNodeId,
            questStarsEarned = questStars,
            questCleared = questCleared,
            questAssistActive = questAssistActive,
            questAssistNextRun = questAssistNextRun,
            botName = botName,
            botScore = botScore,
            wonBotMatch = wonBot,
            eloDelta = eloDelta,
            isFirstDailyBotWin = isFirstDailyBotWin,
            streakFreezeUsed = streakFreezeUsed,
            dailyChallengeMedal = earnedDailyMedal,
            missedQuestions = missedQuestions
        )
    }

    /**
     * Collects today's 7-day streak reward directly from the Home screen streak bar.
     * Returns a toast summary string if claimed, or `null` if already claimed today.
     */
    suspend fun claimDailyStreakReward(): String? = walletMutation {
        val profile = dao.getProfileOnce() ?: UserProfileEntity()
        val today = currentEpochDay()
        if (!profile.canClaimStreak(today)) return@walletMutation null
        val streakClaimKey = "streak_day:$today"
        if (!claimSingleKey(streakClaimKey)) {
            dao.upsertLocalProfileMutation(profile.copy(lastStreakRewardEpochDay = today))
            return@walletMutation null
        }

        val streak = profile.streakAfterPractice(today)
        var nextStreakFreezes = streak.freezes
        val newStreak = streak.days
        val newBestStreak = maxOf(profile.bestStreak, newStreak)
        val dayReward = GameCatalog.streakRewardForStreak(newStreak)
        val coinsEarned = dayReward.coins
        var gemsEarned = dayReward.gems
        val claimedMilestonesSet = profile.claimedStreakMilestones
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .toMutableSet()

        recordCurrencyEvent(
            direction = "EARN",
            sourceType = "STREAK_DAY",
            sourceId = dayReward.dayInCycle.toString(),
            claimKey = streakClaimKey,
            coinsDelta = dayReward.coins,
            gemsDelta = dayReward.gems,
            epochDay = today,
            metadataJson = buildMetadataJson("streak" to newStreak, "dayInCycle" to dayReward.dayInCycle, "epochDay" to today)
        )

        val rewardParts = buildList {
            if (dayReward.gems > 0) add("+${dayReward.gems} Gems")
            if (dayReward.coins > 0) add("+${dayReward.coins}c")
        }
        var label = "Day ${dayReward.dayInCycle} Streak · ${rewardParts.joinToString(" & ")}"

        GameCatalog.streakMilestones.forEach { milestone ->
            val milestoneClaimKey = "streak_milestone:${milestone.streakDays}"
            if (newStreak >= milestone.streakDays &&
                claimedMilestonesSet.add(milestone.streakDays) &&
                claimSingleKey(milestoneClaimKey)
            ) {
                gemsEarned += milestone.gems
                if (milestone.bonusFreezes > 0) {
                    nextStreakFreezes = (nextStreakFreezes + milestone.bonusFreezes).coerceAtMost(GameCatalog.STREAK_FREEZE_MAX)
                }
                recordCurrencyEvent(
                    direction = "EARN",
                    sourceType = "STREAK_MILESTONE",
                    sourceId = milestone.streakDays.toString(),
                    claimKey = milestoneClaimKey,
                    coinsDelta = 0,
                    gemsDelta = milestone.gems,
                    epochDay = today,
                    metadataJson = buildMetadataJson("streakDays" to milestone.streakDays)
                )
                label = "${milestone.streakDays}-Day Streak! +${milestone.gems} Gems"
            }
        }

        dao.upsertLocalProfileMutation(
            profile.copy(
                currentStreak = newStreak,
                bestStreak = newBestStreak,
                lastPlayedEpochDay = streak.day,
                lastStreakRewardEpochDay = today,
                claimedStreakMilestones = claimedMilestonesSet.sorted().joinToString(","),
                sparkCoins = profile.sparkCoins + coinsEarned,
                earnedCoins = profile.earnedCoins + coinsEarned.coerceAtLeast(0),
                sparkGems = profile.sparkGems + gemsEarned,
                earnedGems = profile.earnedGems + gemsEarned.coerceAtLeast(0),
                streakFreezes = nextStreakFreezes
            )
        )
        return@walletMutation label
    }

    suspend fun claimMission(mission: DailyMissionEntity): Boolean =
        claimMissionWithBonus(mission).first

    /**
     * Claims a completed Daily or Weekly mission.
     * Returns `(claimedSuccessfully, bonusGemsEarned)` where `bonusGemsEarned` includes
     * the +10 Gem Weekly Completion bonus when all 3 weekly missions are claimed.
     */
    suspend fun claimMissionWithBonus(mission: DailyMissionEntity): Pair<Boolean, Int> = walletMutation {
        val activePeriod = when (mission.periodType) {
            "DAILY" -> currentEpochDay()
            "WEEKLY" -> currentEpochWeek()
            else -> return@walletMutation false to 0
        }
        if (mission.epochDay != activePeriod || !mission.isActiveObjective()) return@walletMutation false to 0
        val latest = objectives(mission.epochDay, mission.periodType)
            .firstOrNull { it.missionKey == mission.missionKey }
            ?: return@walletMutation false to 0
        if (latest.claimed || latest.currentCount < latest.targetCount) return@walletMutation false to 0
        val missionClaimKey = "mission:${latest.missionKey}"
        if (!claimSingleKey(missionClaimKey)) return@walletMutation false to 0

        val profile = dao.getProfileOnce() ?: UserProfileEntity()
        val oldLevel = profile.level
        val newXp = profile.xp + latest.rewardXp
        val (newLevel, _) = GameCatalog.calculateLevelFromXp(newXp)
        dao.upsertDailyMission(latest.copy(claimed = true))

        val sourceType = if (latest.periodType == "WEEKLY") "WEEKLY_MISSION" else "DAILY_MISSION"
        recordCurrencyEvent(
            direction = "EARN",
            sourceType = sourceType,
            sourceId = latest.missionKey,
            claimKey = missionClaimKey,
            coinsDelta = latest.rewardCoins,
            gemsDelta = 0,
            epochDay = currentEpochDay(),
            metadataJson = buildMetadataJson("missionType" to latest.missionType, "periodId" to latest.epochDay)
        )

        val (lvCoins, lvGems) = grantLevelUpRewards(oldLevel, newLevel, currentEpochDay())
        var bonusGems = lvGems

        var nextWeeklyGemKey = profile.weeklyGemBonusWeekKey
        if (latest.periodType == "WEEKLY") {
            val weekKey = latest.epochDay.toString()
            val allWeekly = objectives(latest.epochDay, "WEEKLY")
            val weeklyClaimKey = "weekly_all_missions:$weekKey"
            if (allWeekly.size >= 3 &&
                allWeekly.all { it.claimed } &&
                profile.weeklyGemBonusWeekKey != weekKey &&
                claimSingleKey(weeklyClaimKey)
            ) {
                bonusGems += GameCatalog.WEEKLY_ALL_MISSIONS_GEMS
                nextWeeklyGemKey = weekKey
                recordCurrencyEvent(
                    direction = "EARN",
                    sourceType = "WEEKLY_ALL_MISSIONS_GEM",
                    sourceId = weekKey,
                    claimKey = weeklyClaimKey,
                    coinsDelta = 0,
                    gemsDelta = GameCatalog.WEEKLY_ALL_MISSIONS_GEMS,
                    epochDay = currentEpochDay(),
                    metadataJson = buildMetadataJson("weekKey" to weekKey)
                )
            }
        }

        dao.upsertLocalProfileMutation(
            profile.copy(
                xp = newXp,
                level = newLevel,
                sparkCoins = profile.sparkCoins + latest.rewardCoins + lvCoins,
                earnedCoins = profile.earnedCoins + latest.rewardCoins.coerceAtLeast(0) + lvCoins,
                sparkGems = profile.sparkGems + bonusGems,
                earnedGems = profile.earnedGems + bonusGems.coerceAtLeast(0),
                weeklyGemBonusWeekKey = nextWeeklyGemKey
            )
        )
        return@walletMutation true to bonusGems
    }

    suspend fun claimChapterChest(chest: ChapterChest): Boolean = walletMutation {
        if (chest !in GameCatalog.activeChapterChests) return@walletMutation false
        val nodes = GameCatalog.activeQuestNodes.filter { it.chapter == chest.chapter }.map { it.id }.toSet()
        val stars = dao.getAllQuestProgressOnce().filter { it.nodeId in nodes }
            .sumOf { it.starsEarned.coerceIn(0, 3) }
        if (stars < chest.requiredStars) return@walletMutation false
        val insertedRowId = dao.insertClaimedChest(ClaimedChestEntity(chest.chestId))
        if (insertedRowId == -1L) return@walletMutation false
        val chestClaimKey = "chapter_chest:${chest.chestId}"
        if (!claimSingleKey(chestClaimKey)) return@walletMutation false

        val profile = dao.getProfileOnce() ?: UserProfileEntity()
        val oldLevel = profile.level
        val newXp = profile.xp + chest.rewardXp
        val (newLevel, _) = GameCatalog.calculateLevelFromXp(newXp)
        val (lvCoins, bonusLevelGems) = grantLevelUpRewards(oldLevel, newLevel, currentEpochDay())
        recordCurrencyEvent(
            direction = "EARN",
            sourceType = "CHAPTER_CHEST",
            sourceId = chest.chestId,
            claimKey = chestClaimKey,
            coinsDelta = chest.rewardCoins,
            gemsDelta = chest.rewardGems,
            epochDay = currentEpochDay(),
            metadataJson = buildMetadataJson("chapter" to chest.chapter, "chestId" to chest.chestId)
        )
        dao.upsertLocalProfileMutation(
            profile.copy(
                xp = newXp,
                level = newLevel,
                sparkCoins = profile.sparkCoins + chest.rewardCoins + lvCoins,
                earnedCoins = profile.earnedCoins + chest.rewardCoins.coerceAtLeast(0) + lvCoins,
                sparkGems = profile.sparkGems + chest.rewardGems + bonusLevelGems,
                earnedGems = profile.earnedGems + (chest.rewardGems + bonusLevelGems).coerceAtLeast(0)
            )
        )
        return@walletMutation true
    }

    suspend fun buyOrEquipMascot(mascot: MascotDefinition, alreadyUnlocked: Boolean): Boolean = walletMutation {
        if (mascot !in GameCatalog.mascots || !GameCatalog.isMascotEnabled(mascot.id)) return@walletMutation false
        if (mascot.id == GameCatalog.RIO_MASCOT_ID &&
            (!dao.isRewardUnlocked(GameCatalog.UNHIDE_LIMITED_6_MARKER) || !dao.isRewardUnlocked(mascot.id))) return@walletMutation false
        if (mascot.id == GameCatalog.AKARI_MASCOT_ID &&
            (!dao.isRewardUnlocked(GameCatalog.UNHIDE_LIMITED_5_MARKER) || !dao.isRewardUnlocked(mascot.id))) return@walletMutation false
        // Visibility flags are shared by the UI. Only this save can authorize a hidden event.
        if (mascot.id == GameCatalog.WUKONG_MASCOT_ID && !GameCatalog.SHOW_WUKONG_EVENT &&
            !dao.isRewardUnlocked(GameCatalog.UNHIDE_LIMITED_4_MARKER)) return@walletMutation false
        if (mascot.id == GameCatalog.CINDERELLA_MASCOT_ID && !GameCatalog.SHOW_CINDERELLA_EVENT &&
            !dao.isRewardUnlocked(GameCatalog.UNHIDE_LIMITED_3_MARKER)) return@walletMutation false
        if (!GameCatalog.isAureliaEventActive && mascot.id == GameCatalog.AURELIA_MASCOT_ID) return@walletMutation false
        if (!GameCatalog.isCinderellaEventActive && mascot.id == GameCatalog.CINDERELLA_MASCOT_ID) return@walletMutation false
        if (!GameCatalog.isWukongEventActive && mascot.id == GameCatalog.WUKONG_MASCOT_ID) return@walletMutation false
        val profile = dao.getProfileOnce() ?: UserProfileEntity()
        val isOwnedInDb = dao.isRewardUnlocked(mascot.id) || mascot.id == "mascot_pip"
        if ((alreadyUnlocked || mascot.id.startsWith("mascot_dev_")) && !isOwnedInDb) return@walletMutation false
        val giftThemeIds = GameCatalog.giftThemeIdsForMascot(mascot.id)
        val isFreya = mascot.id == GameCatalog.FROST_QUEEN_MASCOT_ID

        // Persist the outgoing mascot's currently equipped coat and restore the target mascot's saved coat.
        val savedCoats = parseSavedCoats(profile.mascotSavedCoats)
        if (isCoatValidForMascot(profile.equippedColorId, profile.equippedMascotId)) {
            savedCoats[profile.equippedMascotId] = profile.equippedColorId
        }
        val savedForIncoming = savedCoats[mascot.id]
        val restoredColorId = if (
            savedForIncoming != null &&
            isCoatValidForMascot(savedForIncoming, mascot.id) &&
            (savedForIncoming == "color_default" || dao.isRewardUnlocked(savedForIncoming))
        ) {
            savedForIncoming
        } else {
            "color_default"
        }
        savedCoats[mascot.id] = restoredColorId
        val encodedSavedCoats = encodeSavedCoats(savedCoats)

        if (!isOwnedInDb) {
            if (mascot.isLimitedTime) {
                val windowOpen = if (mascot.id == GameCatalog.AURELIA_MASCOT_ID) {
                    GameCatalog.isAureliaBannerOpenNow()
                } else {
                    GameCatalog.limitedEventDaysRemaining(
                        firstSeenEpochDay = profile.frostEventFirstSeenEpochDay,
                        todayEpochDay = currentEpochDay(),
                        durationDays = mascot.limitedDurationDays
                    ) > 0
                }
                if (!windowOpen) return@walletMutation false
            }
            if (mascot.costCoins > 0 && (profile.pendingSpendConflict || profile.sparkCoins < mascot.costCoins)) return@walletMutation false
            val inserted = dao.insertUnlockedReward(UnlockedRewardEntity(mascot.id))
            giftThemeIds.forEach { giftId ->
                dao.insertUnlockedReward(UnlockedRewardEntity(giftId))
            }
            if (inserted == -1L) {
                dao.upsertLocalProfileMutation(
                    profile.copy(
                        equippedMascotId = mascot.id,
                        equippedColorId = restoredColorId,
                        mascotSavedCoats = encodedSavedCoats,
                        frostThemeTourEligible = profile.frostThemeTourEligible || isFreya
                    )
                )
                return@walletMutation true
            }
            val mascotSpend = mascot.costCoins.coerceAtLeast(0).coerceAtMost(profile.sparkCoins.coerceAtLeast(0))
            if (mascotSpend > 0) {
                recordCurrencyEvent(
                    direction = "SPEND",
                    sourceType = "MASCOT_PURCHASE",
                    sourceId = mascot.id,
                    claimKey = "unlock:${mascot.id}",
                    coinsDelta = mascotSpend,
                    gemsDelta = 0,
                    epochDay = currentEpochDay(),
                    metadataJson = buildMetadataJson("itemId" to mascot.id, "category" to "MASCOT")
                )
            }
            dao.upsertLocalProfileMutation(
                profile.copy(
                    sparkCoins = (profile.sparkCoins - mascotSpend).coerceAtLeast(0),
                    spentCoins = profile.spentCoins + mascotSpend,
                    equippedMascotId = mascot.id,
                    equippedColorId = restoredColorId,
                    mascotSavedCoats = encodedSavedCoats,
                    frostThemeTourEligible = profile.frostThemeTourEligible || isFreya
                )
            )
            return@walletMutation true
        } else {
            giftThemeIds.forEach { giftId ->
                dao.insertUnlockedReward(UnlockedRewardEntity(giftId))
            }
            dao.upsertLocalProfileMutation(
                profile.copy(
                    equippedMascotId = mascot.id,
                    equippedColorId = restoredColorId,
                    mascotSavedCoats = encodedSavedCoats,
                    frostThemeTourEligible = profile.frostThemeTourEligible || isFreya
                )
            )
            return@walletMutation true
        }
    }

    suspend fun purchaseOrEquipReward(item: RewardItem, alreadyUnlocked: Boolean): Boolean = walletMutation {
        if (item !in GameCatalog.rewards) return@walletMutation false
        if (item.exclusiveMascotId == GameCatalog.RIO_MASCOT_ID &&
            (!dao.isRewardUnlocked(GameCatalog.UNHIDE_LIMITED_6_MARKER) || !dao.isRewardUnlocked(item.id))) return@walletMutation false
        if (item.exclusiveMascotId == GameCatalog.AKARI_MASCOT_ID &&
            (!dao.isRewardUnlocked(GameCatalog.UNHIDE_LIMITED_5_MARKER) || !dao.isRewardUnlocked(item.id))) return@walletMutation false
        if (!GameCatalog.isAureliaEventActive && item.exclusiveMascotId == GameCatalog.AURELIA_MASCOT_ID) return@walletMutation false
        if (!GameCatalog.isCinderellaEventActive && item.exclusiveMascotId == GameCatalog.CINDERELLA_MASCOT_ID) return@walletMutation false
        if (!GameCatalog.isWukongEventActive && item.exclusiveMascotId == GameCatalog.WUKONG_MASCOT_ID) return@walletMutation false
        val profile = dao.getProfileOnce() ?: UserProfileEntity()
        val isOwnedInDb = dao.isRewardUnlocked(item.id) || item.id in starterRewards
        if ((alreadyUnlocked || GameCatalog.isDeveloperGear(item.id)) && !isOwnedInDb) return@walletMutation false
        val requiredMascotId = item.exclusiveMascotId
        if (requiredMascotId != null && requiredMascotId != "mascot_pip") {
            val isUnlocked = dao.isRewardUnlocked(requiredMascotId)
            if (!isUnlocked) return@walletMutation false
        }

        fun applyColorEquip(baseProfile: UserProfileEntity): UserProfileEntity {
            val targetMascotId = item.exclusiveMascotId ?: baseProfile.equippedMascotId
            val savedCoats = parseSavedCoats(baseProfile.mascotSavedCoats)
            if (targetMascotId != baseProfile.equippedMascotId &&
                isCoatValidForMascot(baseProfile.equippedColorId, baseProfile.equippedMascotId)
            ) {
                savedCoats[baseProfile.equippedMascotId] = baseProfile.equippedColorId
            }
            savedCoats[targetMascotId] = item.id
            return baseProfile.copy(
                equippedMascotId = targetMascotId,
                equippedColorId = item.id,
                mascotSavedCoats = encodeSavedCoats(savedCoats)
            )
        }

        if (!isOwnedInDb) {
            if (profile.pendingSpendConflict && (item.costCoins > 0 || item.costGems > 0)) return@walletMutation false
            if (item.costCoins > 0 && profile.sparkCoins < item.costCoins) return@walletMutation false
            if (item.costGems > 0 && profile.sparkGems < item.costGems) return@walletMutation false
            val inserted = dao.insertUnlockedReward(UnlockedRewardEntity(item.id))
            val coinsToDeduct = (if (inserted == -1L) 0 else item.costCoins)
                .coerceAtLeast(0)
                .coerceAtMost(profile.sparkCoins.coerceAtLeast(0))
            val gemsToDeduct = (if (inserted == -1L) 0 else item.costGems)
                .coerceAtLeast(0)
                .coerceAtMost(profile.sparkGems.coerceAtLeast(0))
            if (coinsToDeduct > 0 || gemsToDeduct > 0) {
                recordCurrencyEvent(
                    direction = "SPEND",
                    sourceType = "REWARD_PURCHASE",
                    sourceId = item.id,
                    claimKey = "unlock:${item.id}",
                    coinsDelta = coinsToDeduct,
                    gemsDelta = gemsToDeduct,
                    epochDay = currentEpochDay(),
                    metadataJson = buildMetadataJson("itemId" to item.id, "category" to item.category.name)
                )
            }
            val paidProfile = profile.copy(
                sparkCoins = (profile.sparkCoins - coinsToDeduct).coerceAtLeast(0),
                spentCoins = profile.spentCoins + coinsToDeduct,
                sparkGems = (profile.sparkGems - gemsToDeduct).coerceAtLeast(0),
                spentGems = profile.spentGems + gemsToDeduct
            )
            val updated = when (item.category) {
                RewardCategory.TITLE -> paidProfile.copy(equippedTitleId = item.id)
                RewardCategory.HAT -> paidProfile.copy(equippedHatId = item.id)
                RewardCategory.COLOR -> applyColorEquip(paidProfile)
                RewardCategory.FX -> paidProfile.copy(equippedFxId = item.id)
                RewardCategory.THEME -> paidProfile.copy(equippedThemeId = item.id)
                RewardCategory.MASCOT, RewardCategory.BOOST -> paidProfile
            }
            dao.upsertLocalProfileMutation(updated)
            return@walletMutation true
        } else {
            val updated = when (item.category) {
                RewardCategory.TITLE -> profile.copy(equippedTitleId = item.id)
                RewardCategory.HAT -> profile.copy(equippedHatId = item.id)
                RewardCategory.COLOR -> applyColorEquip(profile)
                RewardCategory.FX -> profile.copy(equippedFxId = item.id)
                RewardCategory.THEME -> profile.copy(equippedThemeId = item.id)
                RewardCategory.MASCOT, RewardCategory.BOOST -> profile
            }
            dao.upsertLocalProfileMutation(updated)
            return@walletMutation true
        }
    }

    suspend fun buyStreakFreeze(): Pair<Boolean, String> = walletMutation {
        val p = dao.getProfileOnce() ?: UserProfileEntity()
        if (p.pendingSpendConflict) return@walletMutation false to "Spending is paused. Keep practicing and sync your rewards."
        if (p.streakFreezes >= GameCatalog.STREAK_FREEZE_MAX) {
            return@walletMutation false to "You already hold the max (${GameCatalog.STREAK_FREEZE_MAX}) Streak Freezes!"
        }
        if (p.sparkCoins < GameCatalog.STREAK_FREEZE_COST) {
            return@walletMutation false to "Need ${GameCatalog.STREAK_FREEZE_COST} coins for a Streak Freeze"
        }
        recordCurrencyEvent(
            direction = "SPEND",
            sourceType = "STREAK_FREEZE_BUY",
            sourceId = "streak_freeze",
            claimKey = null,
            coinsDelta = GameCatalog.STREAK_FREEZE_COST,
            gemsDelta = 0,
            epochDay = currentEpochDay(),
            metadataJson = buildMetadataJson("newCount" to (p.streakFreezes + 1))
        )
        dao.upsertLocalProfileMutation(
            p.copy(
                sparkCoins = p.sparkCoins - GameCatalog.STREAK_FREEZE_COST,
                spentCoins = p.spentCoins + GameCatalog.STREAK_FREEZE_COST,
                streakFreezes = p.streakFreezes + 1
            )
        )
        return@walletMutation true to "Streak Freeze stocked! (${p.streakFreezes + 1}/${GameCatalog.STREAK_FREEZE_MAX})"
    }

    suspend fun buyPrestigeStar(): Triple<Boolean, String, Int> = walletMutation {
        val p = dao.getProfileOnce() ?: UserProfileEntity()
        if (p.pendingSpendConflict) return@walletMutation Triple(false, "Spending is paused. Keep practicing and sync your rewards.", p.prestigeStars)
        if (p.sparkCoins < GameCatalog.PRESTIGE_STAR_COST) {
            return@walletMutation Triple(false, "Need ${GameCatalog.PRESTIGE_STAR_COST} coins for a Mastery Prestige Star", p.prestigeStars)
        }
        val nextStars = p.prestigeStars + 1
        recordCurrencyEvent(
            direction = "SPEND",
            sourceType = "PRESTIGE_STAR_BUY",
            sourceId = "prestige_star",
            claimKey = null,
            coinsDelta = GameCatalog.PRESTIGE_STAR_COST,
            gemsDelta = 0,
            epochDay = currentEpochDay(),
            metadataJson = buildMetadataJson("star" to nextStars)
        )
        dao.upsertLocalProfileMutation(
            p.copy(
                sparkCoins = p.sparkCoins - GameCatalog.PRESTIGE_STAR_COST,
                spentCoins = p.spentCoins + GameCatalog.PRESTIGE_STAR_COST,
                prestigeStars = nextStars,
                mascotBondXp = (p.mascotBondXp + 60).coerceAtMost(9999)
            )
        )
        return@walletMutation Triple(true, "Mastery Star ★$nextStars unlocked! (+60 Companion Bond)", nextStars)
    }

    suspend fun updateAutoSubmit(enabled: Boolean): Unit = walletMutation {
        val p = dao.getProfileOnce() ?: UserProfileEntity()
        dao.upsertLocalProfileMutation(p.copy(autoSubmitEnabled = enabled))
    }

    suspend fun updateHaptics(enabled: Boolean): Unit = walletMutation {
        val p = dao.getProfileOnce() ?: UserProfileEntity()
        dao.upsertLocalProfileMutation(p.copy(hapticsEnabled = enabled))
    }

    suspend fun updateSoundEnabled(enabled: Boolean): Unit = walletMutation {
        val p = dao.getProfileOnce() ?: UserProfileEntity()
        dao.upsertLocalProfileMutation(p.copy(soundEnabled = enabled))
    }

    suspend fun updateSfxVolume(volume: Float): Unit = walletMutation {
        val p = dao.getProfileOnce() ?: UserProfileEntity()
        dao.upsertLocalProfileMutation(p.copy(sfxVolume = volume.coerceIn(0f, 1f)))
    }

    suspend fun updateMascotVoicesEnabled(enabled: Boolean): Unit = walletMutation {
        val p = dao.getProfileOnce() ?: UserProfileEntity()
        dao.upsertLocalProfileMutation(p.copy(mascotVoicesEnabled = enabled))
    }

    suspend fun updateSoundPack(packId: String): Unit = walletMutation {
        val p = dao.getProfileOnce() ?: UserProfileEntity()
        dao.upsertLocalProfileMutation(p.copy(soundPackId = packId))
    }

    suspend fun updateDarkTheme(enabled: Boolean): Unit = walletMutation {
        val p = dao.getProfileOnce() ?: UserProfileEntity()
        val nextSurface = if (enabled) {
            if (p.surfaceThemeId.startsWith("dark_")) p.surfaceThemeId else "dark_navy"
        } else {
            if (p.surfaceThemeId.startsWith("light_")) p.surfaceThemeId else "light_paper"
        }
        dao.upsertLocalProfileMutation(
            p.copy(
                darkThemeEnabled = enabled,
                surfaceThemeId = nextSurface,
                equippedThemeId = GameCatalog.DEFAULT_THEME_ID
            )
        )
    }

    suspend fun updateSurfaceTheme(themeId: String): Unit = walletMutation {
        val p = dao.getProfileOnce() ?: UserProfileEntity()
        val isDark = themeId.startsWith("dark_")
        dao.upsertLocalProfileMutation(
            p.copy(
                surfaceThemeId = themeId,
                darkThemeEnabled = isDark,
                equippedThemeId = GameCatalog.DEFAULT_THEME_ID
            )
        )
    }

    suspend fun updateAccentColor(accentId: String): Unit = walletMutation {
        val p = dao.getProfileOnce() ?: UserProfileEntity()
        dao.upsertLocalProfileMutation(
            p.copy(
                accentColorId = accentId,
                equippedThemeId = GameCatalog.DEFAULT_THEME_ID
            )
        )
    }

    suspend fun updateDisplayName(name: String): Unit = walletMutation {
        val trimmed = name.trim().take(20).ifEmpty { "Speedster" }
        val p = dao.getProfileOnce() ?: UserProfileEntity()
        dao.upsertLocalProfileMutation(p.copy(displayName = trimmed))
    }

    /**
     * Companion High-Five / Daily Treat: always boosts Bond XP slightly, and once per day
     * rewards a cheerful Spark Coins bonus!
     */
    suspend fun highFiveMascot(): Pair<Boolean, Int> = walletMutation {
        ensureInitialized()
        val p = dao.getProfileOnce() ?: UserProfileEntity()
        val today = currentEpochDay()
        val firstToday = p.lastMascotGiftDay != today && claimSingleKey("high_five:$today")
        val bonusCoins = if (firstToday) GameCatalog.DAILY_HIGH_FIVE_COINS else 0
        val bondAdd = if (firstToday) 20 else 3
        recordCurrencyEvent("EARN", "HIGH_FIVE", claimKey = "high_five:$today", coinsDelta = bonusCoins, epochDay = today)
        dao.upsertLocalProfileMutation(
            p.copy(
                sparkCoins = p.sparkCoins + bonusCoins,
                earnedCoins = p.earnedCoins + bonusCoins.coerceAtLeast(0),
                mascotBondXp = (p.mascotBondXp + bondAdd).coerceAtMost(9999),
                lastMascotGiftDay = today
            )
        )
        return@walletMutation firstToday to bonusCoins
    }

    suspend fun completeOnboarding(
        displayName: String,
        dailyGoalMinutes: Int,
        reminderEnabled: Boolean,
        reminderHour: Int,
        reminderMinute: Int,
        welcomeCoins: Int = 60,
        welcomeXp: Int = 40
    ): Boolean = walletMutation {
        ensureInitialized()
        val p = dao.getProfileOnce() ?: UserProfileEntity()
        val firstCompletion = !p.onboardingCompleted
        val trimmed = displayName.trim().take(20).ifEmpty { p.displayName.ifBlank { "Speedster" } }
        val welcomeGranted = firstCompletion && claimSingleKey("onboarding")
        val bonusCoins = if (welcomeGranted) welcomeCoins else 0
        val bonusXp = if (welcomeGranted) welcomeXp else 0
        val newXp = p.xp + bonusXp
        val (newLv, _) = GameCatalog.calculateLevelFromXp(newXp)
        val (lvCoins, lvGems) = grantLevelUpRewards(p.level, newLv, currentEpochDay())
        recordCurrencyEvent("EARN", "ONBOARDING_WELCOME", claimKey = "onboarding", coinsDelta = bonusCoins)
        dao.upsertLocalProfileMutation(
            p.copy(
                displayName = trimmed,
                dailyGoalMinutes = dailyGoalMinutes.coerceIn(5, 30),
                reminderEnabled = reminderEnabled,
                reminderHour = reminderHour.coerceIn(0, 23),
                reminderMinute = reminderMinute.coerceIn(0, 59),
                onboardingCompleted = true,
                sparkCoins = p.sparkCoins + bonusCoins + lvCoins,
                earnedCoins = p.earnedCoins + bonusCoins.coerceAtLeast(0) + lvCoins,
                sparkGems = p.sparkGems + lvGems,
                earnedGems = p.earnedGems + lvGems,
                xp = newXp,
                level = newLv
            )
        )
        return@walletMutation firstCompletion
    }

    suspend fun resetOnboardingForReplay(): Unit = walletMutation {
        val p = dao.getProfileOnce() ?: UserProfileEntity()
        if (p.onboardingCompleted) claimSingleKey("onboarding")
        dao.upsertLocalProfileMutation(p.copy(onboardingCompleted = false))
    }

    suspend fun updateDailyGoalMinutes(minutes: Int): Unit = walletMutation {
        val p = dao.getProfileOnce() ?: UserProfileEntity()
        dao.upsertLocalProfileMutation(p.copy(dailyGoalMinutes = minutes.coerceIn(5, 30)))
    }

    suspend fun updateReminderSettings(enabled: Boolean, hour: Int, minute: Int): Unit = walletMutation {
        val p = dao.getProfileOnce() ?: UserProfileEntity()
        dao.upsertLocalProfileMutation(
            p.copy(
                reminderEnabled = enabled,
                reminderHour = hour.coerceIn(0, 23),
                reminderMinute = minute.coerceIn(0, 59)
            )
        )
    }

    suspend fun claimDailyMilestoneChest(tier: Int, rewardCoins: Int, rewardXp: Int): Boolean = walletMutation {
        val today = currentEpochDay()
        val chest = com.example.data.model.dailyMilestoneChests.firstOrNull { it.tier == tier }
            ?: return@walletMutation false
        if (rewardCoins != chest.coins || rewardXp != chest.xp) return@walletMutation false
        val p = dao.getProfileOnce() ?: return@walletMutation false
        val steps = if (p.dailyWorkoutEpochDay == today) Integer.bitCount(p.dailyWorkoutStepsMask and 7) else 0
        val completed = objectives(today, "DAILY").count { it.currentCount >= it.targetCount }
        if (maxOf(steps, completed) < chest.requiredSteps) return@walletMutation false
        val chestId = "daily_milestone_${today}_$tier"
        if (!claimSingleKey("daily_milestone:$today:$tier")) return@walletMutation false
        if (dao.insertClaimedChest(ClaimedChestEntity(chestId)) == -1L) return@walletMutation false
        val newXp = p.xp + rewardXp
        val (newLevel, _) = GameCatalog.calculateLevelFromXp(newXp)
        val (lvCoins, lvGems) = grantLevelUpRewards(p.level, newLevel, today)
        recordCurrencyEvent(
            "EARN", "DAILY_MILESTONE_CHEST", tier.toString(), "daily_milestone:$today:$tier",
            coinsDelta = rewardCoins, epochDay = today
        )
        dao.upsertLocalProfileMutation(
            p.copy(
                xp = newXp,
                level = newLevel,
                sparkCoins = p.sparkCoins + rewardCoins + lvCoins,
                earnedCoins = p.earnedCoins + rewardCoins.coerceAtLeast(0) + lvCoins,
                sparkGems = p.sparkGems + lvGems,
                earnedGems = p.earnedGems + lvGems,
                mascotBondXp = (p.mascotBondXp + 12).coerceAtMost(9999)
            )
        )
        return@walletMutation true
    }

    suspend fun markDailyWorkoutStep(stepBit: Int): Unit = walletMutation {
        val today = currentEpochDay()
        val p = dao.getProfileOnce() ?: UserProfileEntity()
        val curMask = if (p.dailyWorkoutEpochDay == today) p.dailyWorkoutStepsMask else 0
        dao.upsertLocalProfileMutation(
            p.copy(
                dailyWorkoutEpochDay = today,
                dailyWorkoutStepsMask = curMask or stepBit
            )
        )
    }

    /**
     * Marks Split Duel daily workout step and awards a once-per-day +40 Coin bonus
     * so head-to-head Split Duels feel rewarding without enabling coin farming.
     */
    suspend fun claimSplitDuelDailyBonus(): Int = walletMutation {
        ensureInitialized()
        val today = currentEpochDay()
        val p = dao.getProfileOnce() ?: UserProfileEntity()
        val curMask = if (p.dailyWorkoutEpochDay == today) p.dailyWorkoutStepsMask else 0
        val bonus = if (p.dailySplitDuelBonusEpochDay != today && claimSingleKey("split_duel:$today")) {
            GameCatalog.DAILY_SPLIT_DUEL_BONUS_COINS
        } else 0
        recordCurrencyEvent("EARN", "SPLIT_DUEL_BONUS", claimKey = "split_duel:$today", coinsDelta = bonus, epochDay = today)
        dao.upsertLocalProfileMutation(
            p.copy(
                sparkCoins = p.sparkCoins + bonus,
                earnedCoins = p.earnedCoins + bonus.coerceAtLeast(0),
                dailyWorkoutEpochDay = today,
                dailyWorkoutStepsMask = curMask or 4,
                dailySplitDuelBonusEpochDay = if (bonus > 0) today else p.dailySplitDuelBonusEpochDay
            )
        )
        return@walletMutation bonus
    }

    suspend fun completeExamLesson(lessonId: String, rewardCoins: Int, rewardXp: Int): Boolean = walletMutation {
        ensureInitialized()
        val today = currentEpochDay()
        val p = dao.getProfileOnce() ?: UserProfileEntity()
        val completed = p.completedLessonIds
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toMutableSet()
        val firstTime = completed.add(lessonId)
        val key = if (firstTime) "exam_first:$lessonId" else "exam_replay:$lessonId:$today"
        if (!claimSingleKey(key)) return@walletMutation false
        val grantedCoins = if (firstTime) rewardCoins else 15
        val grantedXp = if (firstTime) rewardXp else 20
        val newXp = p.xp + grantedXp
        val (newLevel, _) = GameCatalog.calculateLevelFromXp(newXp)
        val (lvCoins, lvGems) = grantLevelUpRewards(p.level, newLevel, today)
        val curMask = if (p.dailyWorkoutEpochDay == today) p.dailyWorkoutStepsMask else 0
        recordCurrencyEvent(
            "EARN", if (firstTime) "EXAM_LESSON_FIRST" else "EXAM_LESSON_REPLAY",
            sourceId = lessonId, claimKey = key,
            coinsDelta = grantedCoins, epochDay = today,
            metadataJson = buildMetadataJson("leagueTicket" to league?.ticket())
        )
        dao.upsertLocalProfileMutation(
            p.copy(
                completedLessonIds = completed.joinToString(","),
                sparkCoins = p.sparkCoins + grantedCoins + lvCoins,
                earnedCoins = p.earnedCoins + grantedCoins.coerceAtLeast(0) + lvCoins,
                sparkGems = p.sparkGems + lvGems,
                earnedGems = p.earnedGems + lvGems,
                xp = newXp,
                level = newLevel,
                mascotBondXp = (p.mascotBondXp + if (firstTime) 25 else 8).coerceAtMost(9999),
                dailyWorkoutEpochDay = today,
                dailyWorkoutStepsMask = curMask or 2
            )
        )
        return@walletMutation firstTime
    }

    /**
     * Promo & Tester Redeem Codes:
     * - "FRENCHFRIES": grants Spark Coins without bypassing unlocks.
     * - "GETFREYA": unlocks Freya in developer builds even after the public event.
     * - "GETLIMITED2": unhides & unlocks Limited Character #2 (Aurelia) and all her collectibles/themes/quips/sounds.
     * - "GETLIMITED3": unhides & unlocks Limited Character #3 (Ella) and all her collectibles/themes/quips/sounds.
     */
    suspend fun redeemCode(rawCode: String): RedeemCodeResult = walletMutation {
        if (!BuildConfig.DEVELOPER_FEATURES) {
            return@walletMutation RedeemCodeResult.Failed("Invalid code.")
        }
        ensureInitialized()
        val normalized = GameCatalog.normalizeDeveloperCode(rawCode)
        val p = dao.getProfileOnce() ?: UserProfileEntity()
        val result = when (normalized) {
            "GETALLMASCOTS" -> {
                // Explicit built-ins only. Firebase-managed characters require server approval.
                val builtIns = setOf("mascot_pip", "mascot_mochi", "mascot_kibo", "mascot_astro",
                    "mascot_bloop", GameCatalog.FROST_QUEEN_MASCOT_ID, GameCatalog.AURELIA_MASCOT_ID,
                    GameCatalog.CINDERELLA_MASCOT_ID, GameCatalog.WUKONG_MASCOT_ID,
                    GameCatalog.AKARI_MASCOT_ID, GameCatalog.RIO_MASCOT_ID)
                val markers = setOf("dev_grant_freya", GameCatalog.UNHIDE_LIMITED_2_MARKER,
                    GameCatalog.UNHIDE_LIMITED_3_MARKER, GameCatalog.UNHIDE_LIMITED_4_MARKER,
                    GameCatalog.UNHIDE_LIMITED_5_MARKER, GameCatalog.UNHIDE_LIMITED_6_MARKER)
                val gear = GameCatalog.rewards.filter { it.exclusiveMascotId in builtIns }.map { it.id }
                val owned = dao.getAllUnlockedRewardsOnce().mapTo(mutableSetOf()) { it.rewardId }
                val missing = (builtIns + markers + gear) - owned
                if (missing.isNotEmpty()) {
                    dao.insertUnlockedRewards(missing.map { UnlockedRewardEntity(it) })
                    dao.upsertLocalProfileMutation(p)
                }
                GameCatalog.aureliaUnhiddenByCode = true
                GameCatalog.cinderellaUnhiddenByCode = true
                GameCatalog.wukongUnhiddenByCode = true
                GameCatalog.akariUnhiddenByCode = true
                GameCatalog.rioUnhiddenByCode = true
                RedeemCodeResult.AllMascotsGranted
            }
            "FRENCHFRIES" -> {
                val grantedCoins = if (p.sparkCoins < 99_999) 99_999 else p.sparkCoins + 10_000
                val deltaCoins = (grantedCoins - p.sparkCoins).coerceAtLeast(0)
                dao.upsertLocalProfileMutation(
                    p.copy(
                        sparkCoins = grantedCoins,
                        earnedCoins = p.earnedCoins + deltaCoins
                    )
                )
                recordCurrencyEvent("EARN", "TESTER_COINS", coinsDelta = deltaCoins)
                RedeemCodeResult.CoinsGranted(
                    code = normalized,
                    message = "Test coins added locally. Cloud credit requires an approved tester account."
                )
            }
            GameCatalog.FROST_PROMO_CODE -> {
                val freya = GameCatalog.getMascotById(GameCatalog.FROST_QUEEN_MASCOT_ID)
                val alreadyOwned = dao.isRewardUnlocked(freya.id)
                if (alreadyOwned) {
                    dao.insertUnlockedReward(UnlockedRewardEntity("dev_grant_freya_extras"))
                    GameCatalog.rewards
                        .filter { it.exclusiveMascotId == freya.id }
                        .forEach { item -> dao.insertUnlockedReward(UnlockedRewardEntity(item.id)) }
                    dao.upsertLocalProfileMutation(
                        p.copy(
                            equippedMascotId = freya.id,
                            frostThemeTourEligible = true
                        )
                    )
                    return@walletMutation RedeemCodeResult.MascotUnlocked(mascot = freya, alreadyOwned = true)
                }
                dao.insertUnlockedReward(UnlockedRewardEntity("dev_grant_freya"))
                dao.insertUnlockedReward(UnlockedRewardEntity(freya.id))
                GameCatalog.rewards
                    .filter { it.exclusiveMascotId == freya.id }
                    .forEach { item -> dao.insertUnlockedReward(UnlockedRewardEntity(item.id)) }
                dao.upsertLocalProfileMutation(
                    p.copy(
                        equippedMascotId = freya.id,
                        equippedColorId = "color_default",
                        frostThemeTourEligible = true
                    )
                )
                RedeemCodeResult.MascotUnlocked(mascot = freya, alreadyOwned = false)
            }
            GameCatalog.LIMITED_2_PROMO_CODE -> {
                if (!GameCatalog.unreleasedCompanionsEnabled) return@walletMutation RedeemCodeResult.Failed("Invalid code.")
                val alreadyUnhidden = dao.isRewardUnlocked(GameCatalog.UNHIDE_LIMITED_2_MARKER)
                GameCatalog.aureliaUnhiddenByCode = true
                dao.insertUnlockedReward(UnlockedRewardEntity(GameCatalog.UNHIDE_LIMITED_2_MARKER))
                val aurelia = GameCatalog.getMascotById(GameCatalog.AURELIA_MASCOT_ID)
                dao.insertUnlockedReward(UnlockedRewardEntity(aurelia.id))
                GameCatalog.rewards
                    .filter { it.exclusiveMascotId == aurelia.id }
                    .forEach { item -> dao.insertUnlockedReward(UnlockedRewardEntity(item.id)) }
                dao.upsertLocalProfileMutation(
                    p.copy(
                        equippedMascotId = aurelia.id,
                        equippedColorId = "color_default"
                    )
                )
                RedeemCodeResult.MascotUnlocked(mascot = aurelia, alreadyOwned = alreadyUnhidden)
            }
            GameCatalog.LIMITED_3_PROMO_CODE -> {
                if (!GameCatalog.unreleasedCompanionsEnabled) return@walletMutation RedeemCodeResult.Failed("Invalid code.")
                val alreadyUnhidden = dao.isRewardUnlocked(GameCatalog.UNHIDE_LIMITED_3_MARKER)
                GameCatalog.cinderellaUnhiddenByCode = true
                dao.insertUnlockedReward(UnlockedRewardEntity(GameCatalog.UNHIDE_LIMITED_3_MARKER))
                val ella = GameCatalog.getMascotById(GameCatalog.CINDERELLA_MASCOT_ID)
                dao.insertUnlockedReward(UnlockedRewardEntity(ella.id))
                GameCatalog.rewards
                    .filter { it.exclusiveMascotId == ella.id }
                    .forEach { item -> dao.insertUnlockedReward(UnlockedRewardEntity(item.id)) }
                dao.upsertLocalProfileMutation(
                    p.copy(
                        equippedMascotId = ella.id,
                        equippedColorId = "color_default"
                    )
                )
                RedeemCodeResult.MascotUnlocked(mascot = ella, alreadyOwned = alreadyUnhidden)
            }
            GameCatalog.LIMITED_5_PROMO_CODE, GameCatalog.LIMITED_6_PROMO_CODE -> {
                val rio = normalized == GameCatalog.LIMITED_6_PROMO_CODE
                val companion = GameCatalog.getMascotById(if (rio) GameCatalog.RIO_MASCOT_ID else GameCatalog.AKARI_MASCOT_ID)
                val marker = if (rio) GameCatalog.UNHIDE_LIMITED_6_MARKER else GameCatalog.UNHIDE_LIMITED_5_MARKER
                val alreadyOwned = dao.isRewardUnlocked(marker)
                val kit = GameCatalog.rewards.filter { it.exclusiveMascotId == companion.id }
                dao.insertUnlockedRewards((listOf(marker, companion.id) + kit.map { it.id }).map { UnlockedRewardEntity(it) })
                if (rio) GameCatalog.rioUnhiddenByCode = true else GameCatalog.akariUnhiddenByCode = true
                if (!alreadyOwned) {
                    val coats = parseSavedCoats(p.mascotSavedCoats)
                    coats[p.equippedMascotId] = p.equippedColorId
                    dao.upsertLocalProfileMutation(p.copy(
                        equippedMascotId = companion.id, equippedColorId = "color_default",
                        equippedHatId = "hat_none", equippedFxId = "fx_none",
                        mascotSavedCoats = encodeSavedCoats(coats)
                    ))
                }
                RedeemCodeResult.MascotUnlocked(mascot = companion, alreadyOwned = alreadyOwned)
            }
            GameCatalog.LIMITED_4_PROMO_CODE -> {
                if (!GameCatalog.unreleasedCompanionsEnabled) return@walletMutation RedeemCodeResult.Failed("Invalid code.")
                val alreadyUnhidden = dao.isRewardUnlocked(GameCatalog.UNHIDE_LIMITED_4_MARKER)
                GameCatalog.wukongUnhiddenByCode = true
                dao.insertUnlockedReward(UnlockedRewardEntity(GameCatalog.UNHIDE_LIMITED_4_MARKER))
                val wukong = GameCatalog.getMascotById(GameCatalog.WUKONG_MASCOT_ID)
                dao.insertUnlockedReward(UnlockedRewardEntity(wukong.id))
                GameCatalog.rewards
                    .filter { it.exclusiveMascotId == wukong.id }
                    .forEach { item -> dao.insertUnlockedReward(UnlockedRewardEntity(item.id)) }
                dao.upsertLocalProfileMutation(
                    p.copy(
                        equippedMascotId = wukong.id,
                        equippedColorId = "color_default"
                    )
                )
                RedeemCodeResult.MascotUnlocked(mascot = wukong, alreadyOwned = alreadyUnhidden)
            }
            else -> RedeemCodeResult.Failed("Invalid code.")
        }
        result
    }

    suspend fun updateNumpadCalculatorLayout(calculatorLayout: Boolean): Unit = walletMutation {
        val p = dao.getProfileOnce() ?: UserProfileEntity()
        dao.upsertLocalProfileMutation(p.copy(numpadCalculatorLayout = calculatorLayout))
    }

    suspend fun recordMemoryFactAttempt(
        factKey: String,
        deckId: String,
        isCorrect: Boolean,
        responseMs: Long
    ): Unit = walletMutation {
        val now = System.currentTimeMillis()
        val clampedMs = responseMs.coerceIn(200L, 15_000L)
        val prev = dao.getMemoryFactOnce(factKey)
        val nextAttempts = (prev?.attempts ?: 0) + 1
        val nextCorrect = (prev?.correct ?: 0) + if (isCorrect) 1 else 0
        val nextStreak = if (isCorrect) (prev?.streak ?: 0) + 1 else 0
        val nextAvg = if (prev == null || prev.avgResponseMs <= 0L) {
            clampedMs
        } else {
            ((prev.avgResponseMs * 65L) + (clampedMs * 35L)) / 100L
        }
        val nextBest = if (!isCorrect) {
            prev?.bestResponseMs ?: 0L
        } else if (prev == null || prev.bestResponseMs <= 0L) {
            clampedMs
        } else {
            minOf(prev.bestResponseMs, clampedMs)
        }
        val intervalMs = when {
            !isCorrect -> 60_000L // 1 minute retry
            nextStreak == 1 -> 4L * 3_600_000L // 4 hours
            nextStreak == 2 -> 24L * 3_600_000L // 1 day
            nextStreak == 3 -> 3L * 24L * 3_600_000L // 3 days
            else -> 7L * 24L * 3_600_000L // 7 days
        }
        dao.upsertMemoryFact(
            MemoryFactEntity(
                factKey = factKey,
                deckId = deckId,
                attempts = nextAttempts,
                correct = nextCorrect,
                streak = nextStreak,
                avgResponseMs = nextAvg,
                bestResponseMs = nextBest,
                nextReviewAtMillis = now + intervalMs,
                lastPracticedMillis = now
            )
        )
        dao.getProfileOnce()?.let { dao.upsertLocalProfileMutation(it) }
    }

    suspend fun recordMistakeRedemptionAttempt(
        expression: String,
        isCorrect: Boolean
    ): Boolean = walletMutation {
        val existing = dao.getMistakeOnce(expression)?.takeIf { it.missCount > 0 } ?: return@walletMutation false
        val nextStreak = if (isCorrect) existing.redemptionStreak + 1 else 0
        val newlyMastered = isCorrect && !existing.mastered && nextStreak >= 2
        dao.upsertMistake(
            existing.copy(
                redemptionStreak = nextStreak.coerceAtMost(2),
                mastered = existing.mastered || newlyMastered,
                lastMissedMillis = if (isCorrect) existing.lastMissedMillis else System.currentTimeMillis()
            )
        )
        // The Worker credits mastery only once per expression, even after a later miss.
        if (newlyMastered && claimSingleKey("mastery:$expression") &&
            !dao.hasMasteryReward(expression)
        ) {
            grantTrainingBonus(
                coins = GameCatalog.MISTAKE_MASTERY_COINS,
                xp = 20,
                solvedCount = 1,
                workoutStepBit = 2,
                masteredExpression = expression
            )
        }
        dao.getProfileOnce()?.let { dao.upsertLocalProfileMutation(it) }
        return@walletMutation newlyMastered
    }

    suspend fun deleteMistakeRecord(expression: String) = walletMutation {
        val record = dao.getMistakeOnce(expression) ?: return@walletMutation
        // Zero misses marks a deletion. Keep mastery evidence for outstanding offline rewards.
        dao.upsertMistake(record.copy(missCount = 0, lastWrongAnswer = "",
            lastMissedMillis = maxOf(System.currentTimeMillis(), record.lastMissedMillis)))
        dao.getProfileOnce()?.let { dao.upsertLocalProfileMutation(it) }
        Unit
    }

    suspend fun grantTrainingBonus(
        coins: Int,
        xp: Int,
        solvedCount: Int,
        workoutStepBit: Int = 1,
        masteredExpression: String? = null
    ): Boolean = walletMutation {
        val grantedCoins = GameCatalog.trainingCoins(coins, solvedCount, warmup = workoutStepBit == 3)
        if (grantedCoins == 0) return@walletMutation false
        ensureInitialized()
        val today = currentEpochDay()
        val warmupKey = if (workoutStepBit == 3) "training_warmup:$today" else null
        if (warmupKey != null && !claimSingleKey(warmupKey)) return@walletMutation false
        val p = dao.getProfileOnce() ?: UserProfileEntity()
        val newXp = p.xp + xp.coerceAtLeast(0)
        val (newLv, _) = GameCatalog.calculateLevelFromXp(newXp)
        val (lvCoins, lvGems) = grantLevelUpRewards(p.level, newLv, today)
        val curMask = if (p.dailyWorkoutEpochDay == today) p.dailyWorkoutStepsMask else 0
        val streak = p.streakAfterPractice(today)
        val nextStreakFreezes = streak.freezes
        val newStreak = streak.days
        recordCurrencyEvent(
            "EARN", if (masteredExpression == null) "TRAINING_BONUS" else "MISTAKE_MASTERY",
            sourceId = masteredExpression.orEmpty(),
            claimKey = masteredExpression?.let { "mastery:$it" } ?: warmupKey,
            coinsDelta = grantedCoins, epochDay = today,
            metadataJson = buildMetadataJson("leagueTicket" to league?.ticket(), "solvedCount" to solvedCount, "workoutStepBit" to workoutStepBit)
        )
        dao.upsertLocalProfileMutation(
            p.copy(
                xp = newXp,
                level = newLv,
                sparkCoins = p.sparkCoins + grantedCoins + lvCoins,
                earnedCoins = p.earnedCoins + grantedCoins + lvCoins,
                sparkGems = p.sparkGems + lvGems,
                earnedGems = p.earnedGems + lvGems,
                totalSolved = p.totalSolved + solvedCount.coerceAtLeast(0),
                totalCorrect = p.totalCorrect + solvedCount.coerceAtLeast(0),
                currentStreak = newStreak,
                bestStreak = maxOf(p.bestStreak, newStreak),
                lastPlayedEpochDay = streak.day,
                streakFreezes = nextStreakFreezes,
                mascotBondXp = (p.mascotBondXp + (xp / 8).coerceIn(2, 25)).coerceAtMost(9999),
                dailyWorkoutEpochDay = today,
                dailyWorkoutStepsMask = curMask or workoutStepBit
            )
        )
        true
    }

    private suspend fun grantLevelUpRewards(
        oldLevel: Int,
        newLevel: Int,
        today: Long,
        sink: MutableList<CurrencyChangeEventEntity>? = null
    ): Pair<Int, Int> {
        var coins = 0
        var gems = 0
        for (lv in (oldLevel + 1)..minOf(newLevel, GameCatalog.MAX_REWARDED_LEVEL)) {
            val lvlClaimKey = "level_up:$lv"
            if (claimSingleKey(lvlClaimKey)) {
                val claimMilestoneGems = if (lv % 5 == 0) claimSingleKey("level_gem:$lv") else false
                val bonusGems = if (claimMilestoneGems) GameCatalog.LEVEL_FIVE_MILESTONE_GEMS else 0
                coins += 50
                gems += bonusGems
                val event = CurrencyChangeEventEntity(
                    eventId = "ev_lv_${lv}_${UUID.randomUUID().toString().take(6)}",
                    direction = "EARN",
                    sourceType = "LEVEL_UP",
                    sourceId = lv.toString(),
                    claimKey = lvlClaimKey,
                    coinsDelta = 50,
                    gemsDelta = bonusGems,
                    epochDay = today,
                    createdAtMillis = System.currentTimeMillis(),
                    metadataJson = buildMetadataJson("level" to lv),
                    syncStatus = "PENDING"
                )
                if (sink != null) {
                    sink += event
                } else {
                    dao.upsertCurrencyEvent(event)
                }
            }
        }
        return coins to gems
    }
}
