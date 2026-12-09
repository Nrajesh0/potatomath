package com.example.data.backup

import com.example.BuildConfig
import com.example.data.local.ClaimedChestEntity
import com.example.data.local.DailyMissionEntity
import com.example.data.local.MemoryFactEntity
import com.example.data.local.MistakeRecordEntity
import com.example.data.local.OperationStatEntity
import com.example.data.local.QuestProgressEntity
import com.example.data.local.SessionHistoryEntity
import com.example.data.local.UnlockedRewardEntity
import com.example.data.local.UserProfileEntity
import com.example.data.model.GameCatalog
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BackupMetadata(
    val appId: String = PotatoMathBackupCodec.APP_IDENTIFIER,
    val schemaVersion: Int = PotatoMathBackupCodec.CURRENT_SCHEMA_VERSION,
    val dbVersion: Int = PotatoMathBackupCodec.CURRENT_DB_VERSION,
    val appVersionName: String = BuildConfig.VERSION_NAME,
    val appVersionCode: Int = BuildConfig.VERSION_CODE,
    val exportedAtMillis: Long = System.currentTimeMillis()
)

data class BackupSnapshot(
    val metadata: BackupMetadata,
    val profile: UserProfileEntity,
    val sessions: List<SessionHistoryEntity>,
    val questProgress: List<QuestProgressEntity>,
    val unlockedRewards: List<UnlockedRewardEntity>,
    val claimedChests: List<ClaimedChestEntity>,
    val dailyMissions: List<DailyMissionEntity>,
    val operationStats: List<OperationStatEntity>,
    val memoryFacts: List<MemoryFactEntity>,
    val mistakes: List<MistakeRecordEntity>
) {
    fun toSummary(): BackupSummary {
        val unlockedIds = unlockedRewards.map { it.rewardId }.toSet()
        val mascotCount = GameCatalog.mascots.count { it.id in unlockedIds }
        val questClearedCount = questProgress.count { it.starsEarned > 0 }
        val totalQuestStars = questProgress.sumOf { it.starsEarned.coerceIn(0, 3) }
        return BackupSummary(
            displayName = profile.displayName,
            level = profile.level,
            xp = profile.xp,
            sparkCoins = profile.sparkCoins,
            currentStreak = profile.currentStreak,
            bestStreak = profile.bestStreak,
            mascotCount = mascotCount.coerceAtLeast(1),
            unlockedItemCount = unlockedRewards.size,
            questClearedCount = questClearedCount,
            totalQuestStars = totalQuestStars,
            sessionCount = sessions.size,
            memoryFactCount = memoryFacts.size,
            mistakeCount = mistakes.size,
            exportedAtMillis = metadata.exportedAtMillis,
            appVersionName = metadata.appVersionName
        )
    }
}

data class BackupSummary(
    val displayName: String,
    val level: Int,
    val xp: Int,
    val sparkCoins: Int,
    val currentStreak: Int,
    val bestStreak: Int,
    val mascotCount: Int,
    val unlockedItemCount: Int,
    val questClearedCount: Int,
    val totalQuestStars: Int,
    val sessionCount: Int,
    val memoryFactCount: Int,
    val mistakeCount: Int,
    val exportedAtMillis: Long,
    val appVersionName: String
)

sealed interface BackupParseResult {
    data class Valid(val snapshot: BackupSnapshot, val summary: BackupSummary) : BackupParseResult
    data class Invalid(val reason: String) : BackupParseResult
}

/**
 * Full-database backup serializer and SHA-256 validator for Potato Math.
 * Covers all 9 Room tables and limited-event markers with field-level range clamping.
 */
object PotatoMathBackupCodec {

    const val APP_IDENTIFIER = "potato_math"
    const val CURRENT_SCHEMA_VERSION = 1
    const val CURRENT_DB_VERSION = 15
    const val MAX_BACKUP_BYTES = 10 * 1024 * 1024 // 10 MB safety cap

    fun suggestedFileName(nowMillis: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US)
        return "potato-math-backup-${fmt.format(Date(nowMillis))}.json"
    }

    fun encode(snapshot: BackupSnapshot): String {
        val payloadObj = encodePayload(snapshot)
        val canonicalPayload = BackupJsonCodec.encode(payloadObj, pretty = false)
        val checksum = sha256Hex(canonicalPayload)

        val root = JValue.JObject().apply {
            putString("app", APP_IDENTIFIER)
            putInt("schemaVersion", snapshot.metadata.schemaVersion)
            putInt("dbVersion", snapshot.metadata.dbVersion)
            putString("appVersionName", snapshot.metadata.appVersionName)
            putInt("appVersionCode", snapshot.metadata.appVersionCode)
            putLong("exportedAtMillis", snapshot.metadata.exportedAtMillis)
            putString("checksum", checksum)
            put("payload", payloadObj)
        }
        return BackupJsonCodec.encode(root, pretty = true)
    }

    fun decodeAndValidate(rawJson: String): BackupParseResult {
        if (rawJson.isBlank()) {
            return BackupParseResult.Invalid("Backup file is empty.")
        }
        if (rawJson.length > MAX_BACKUP_BYTES) {
            return BackupParseResult.Invalid("File is too large to be a Potato Math backup.")
        }

        val parsed = try {
            BackupJsonCodec.parse(rawJson)
        } catch (_: JsonParseException) {
            return BackupParseResult.Invalid("Not a valid JSON backup file.")
        } catch (_: Exception) {
            return BackupParseResult.Invalid("Could not read this backup file.")
        }

        val root = parsed as? JValue.JObject
            ?: return BackupParseResult.Invalid("Invalid backup format.")

        val appId = root.optString("app")
        if (appId != APP_IDENTIFIER) {
            return BackupParseResult.Invalid("This file is not a Potato Math backup.")
        }

        val schemaVersion = root.optInt("schemaVersion", default = -1)
        if (schemaVersion < 1) {
            return BackupParseResult.Invalid("Backup is missing a valid schema version.")
        }
        if (schemaVersion > CURRENT_SCHEMA_VERSION) {
            return BackupParseResult.Invalid(
                "This backup was created by a newer version of Potato Math. Please update the app first."
            )
        }

        val payloadObj = root.optObject("payload")
            ?: return BackupParseResult.Invalid("Backup payload is missing.")

        val storedChecksum = root.optString("checksum")
        if (storedChecksum.isBlank()) {
            return BackupParseResult.Invalid("Backup integrity checksum is missing.")
        }
        val expectedChecksum = sha256Hex(BackupJsonCodec.encode(payloadObj, pretty = false))
        if (!storedChecksum.equals(expectedChecksum, ignoreCase = true)) {
            return BackupParseResult.Invalid(
                "Backup file appears damaged or modified (integrity check failed)."
            )
        }

        val profileObj = payloadObj.optObject("profile")
            ?: return BackupParseResult.Invalid("Backup is missing player profile data.")

        val metadata = BackupMetadata(
            appId = appId,
            schemaVersion = schemaVersion,
            dbVersion = root.optInt("dbVersion", CURRENT_DB_VERSION),
            appVersionName = root.optString("appVersionName", "unknown"),
            appVersionCode = root.optInt("appVersionCode", 0),
            exportedAtMillis = root.optLong("exportedAtMillis", System.currentTimeMillis())
        )

        val snapshot = BackupSnapshot(
            metadata = metadata,
            profile = decodeProfile(profileObj),
            sessions = decodeList(payloadObj.optArray("sessions"), ::decodeSession),
            questProgress = decodeList(payloadObj.optArray("questProgress"), ::decodeQuestProgress),
            unlockedRewards = decodeList(payloadObj.optArray("unlockedRewards"), ::decodeUnlockedReward),
            claimedChests = decodeList(payloadObj.optArray("claimedChests"), ::decodeClaimedChest),
            dailyMissions = decodeList(payloadObj.optArray("dailyMissions"), ::decodeDailyMission),
            operationStats = decodeList(payloadObj.optArray("operationStats"), ::decodeOperationStat),
            memoryFacts = decodeList(payloadObj.optArray("memoryFacts"), ::decodeMemoryFact),
            mistakes = decodeList(payloadObj.optArray("mistakes"), ::decodeMistake)
        )

        return BackupParseResult.Valid(snapshot = snapshot, summary = snapshot.toSummary())
    }

    internal fun sha256Hex(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        val hex = StringBuilder(digest.size * 2)
        for (b in digest) {
            val v = b.toInt() and 0xFF
            hex.append(HEX_CHARS[v ushr 4])
            hex.append(HEX_CHARS[v and 0x0F])
        }
        return hex.toString()
    }

    private const val HEX_CHARS = "0123456789abcdef"

    private fun encodePayload(s: BackupSnapshot): JValue.JObject = JValue.JObject().apply {
        put("profile", encodeProfile(s.profile))
        put("sessions", encodeList(s.sessions, ::encodeSession))
        put("questProgress", encodeList(s.questProgress, ::encodeQuestProgress))
        put("unlockedRewards", encodeList(s.unlockedRewards, ::encodeUnlockedReward))
        put("claimedChests", encodeList(s.claimedChests, ::encodeClaimedChest))
        put("dailyMissions", encodeList(s.dailyMissions, ::encodeDailyMission))
        put("operationStats", encodeList(s.operationStats, ::encodeOperationStat))
        put("memoryFacts", encodeList(s.memoryFacts, ::encodeMemoryFact))
        put("mistakes", encodeList(s.mistakes, ::encodeMistake))
    }

    private inline fun <T> encodeList(items: List<T>, mapper: (T) -> JValue.JObject): JValue.JArray {
        val arr = JValue.JArray()
        for (item in items) arr.add(mapper(item))
        return arr
    }

    private inline fun <T> decodeList(arr: JValue.JArray?, mapper: (JValue.JObject) -> T?): List<T> {
        if (arr == null) return emptyList()
        val out = ArrayList<T>(arr.items.size)
        for (entry in arr.items) {
            val obj = entry as? JValue.JObject ?: continue
            mapper(obj)?.let { out.add(it) }
        }
        return out
    }

    private fun encodeProfile(p: UserProfileEntity): JValue.JObject = JValue.JObject().apply {
        putString("displayName", p.displayName)
        putInt("xp", p.xp)
        putInt("level", p.level)
        putInt("sparkCoins", p.sparkCoins)
        putInt("currentStreak", p.currentStreak)
        putInt("bestStreak", p.bestStreak)
        putLong("lastPlayedEpochDay", p.lastPlayedEpochDay)
        putInt("botElo", p.botElo)
        putInt("totalSolved", p.totalSolved)
        putInt("totalCorrect", p.totalCorrect)
        putDouble("bestQpm", p.bestQpm)
        putInt("bestScore", p.bestScore)
        putBoolean("autoSubmitEnabled", p.autoSubmitEnabled)
        putBoolean("hapticsEnabled", p.hapticsEnabled)
        putBoolean("soundEnabled", p.soundEnabled)
        putBoolean("musicEnabled", p.musicEnabled)
        putFloat("musicVolume", p.musicVolume)
        putFloat("sfxVolume", p.sfxVolume)
        putBoolean("mascotVoicesEnabled", p.mascotVoicesEnabled)
        putString("soundPackId", p.soundPackId)
        putString("musicStyleId", p.musicStyleId)
        putBoolean("darkThemeEnabled", p.darkThemeEnabled)
        putString("surfaceThemeId", p.surfaceThemeId)
        putString("accentColorId", p.accentColorId)
        putString("equippedMascotId", p.equippedMascotId)
        putString("equippedTitleId", p.equippedTitleId)
        putString("equippedHatId", p.equippedHatId)
        putString("equippedColorId", p.equippedColorId)
        putString("equippedFxId", p.equippedFxId)
        putInt("mascotBondXp", p.mascotBondXp)
        putLong("lastMascotGiftDay", p.lastMascotGiftDay)
        putInt("streakFreezes", p.streakFreezes)
        putInt("prestigeStars", p.prestigeStars)
        putLong("dailyBotWinsEpochDay", p.dailyBotWinsEpochDay)
        putString("dailyBotWinsIds", p.dailyBotWinsIds)
        putLong("dailyChallengeDay", p.dailyChallengeDay)
        putInt("dailyChallengeBestScore", p.dailyChallengeBestScore)
        putString("dailyChallengeMedal", p.dailyChallengeMedal)
        putBoolean("onboardingCompleted", p.onboardingCompleted)
        putInt("dailyGoalMinutes", p.dailyGoalMinutes)
        putBoolean("reminderEnabled", p.reminderEnabled)
        putInt("reminderHour", p.reminderHour)
        putInt("reminderMinute", p.reminderMinute)
        putLong("dailyWorkoutEpochDay", p.dailyWorkoutEpochDay)
        putInt("dailyWorkoutStepsMask", p.dailyWorkoutStepsMask)
        putString("completedLessonIds", p.completedLessonIds)
        putBoolean("numpadCalculatorLayout", p.numpadCalculatorLayout)
        putString("equippedThemeId", p.equippedThemeId)
        putLong("frostEventFirstSeenEpochDay", p.frostEventFirstSeenEpochDay)
        putInt("frostPromoPopupShownCount", p.frostPromoPopupShownCount)
        putBoolean("frostThemeUpgradeChecked", p.frostThemeUpgradeChecked)
        putBoolean("frostThemeTourEligible", p.frostThemeTourEligible)
        putBoolean("frostThemeTourCompleted", p.frostThemeTourCompleted)
        putInt("aureliaPromoPopupShownCount", p.aureliaPromoPopupShownCount)
    }

    private fun decodeProfile(o: JValue.JObject): UserProfileEntity {
        val d = UserProfileEntity()
        val rawName = o.optString("displayName", d.displayName).trim().take(24)
        return UserProfileEntity(
            id = 1,
            displayName = rawName.ifBlank { d.displayName },
            xp = o.optInt("xp", d.xp).coerceAtLeast(0),
            level = o.optInt("level", d.level).coerceAtLeast(1),
            sparkCoins = o.optInt("sparkCoins", d.sparkCoins).coerceAtLeast(0),
            currentStreak = o.optInt("currentStreak", d.currentStreak).coerceAtLeast(0),
            bestStreak = o.optInt("bestStreak", d.bestStreak).coerceAtLeast(0),
            lastPlayedEpochDay = o.optLong("lastPlayedEpochDay", d.lastPlayedEpochDay).coerceAtLeast(0L),
            botElo = o.optInt("botElo", d.botElo).coerceIn(100, 9999),
            totalSolved = o.optInt("totalSolved", d.totalSolved).coerceAtLeast(0),
            totalCorrect = o.optInt("totalCorrect", d.totalCorrect).coerceAtLeast(0),
            bestQpm = o.optDouble("bestQpm", d.bestQpm).coerceAtLeast(0.0),
            bestScore = o.optInt("bestScore", d.bestScore).coerceAtLeast(0),
            autoSubmitEnabled = o.optBoolean("autoSubmitEnabled", d.autoSubmitEnabled),
            hapticsEnabled = o.optBoolean("hapticsEnabled", d.hapticsEnabled),
            soundEnabled = o.optBoolean("soundEnabled", d.soundEnabled),
            musicEnabled = o.optBoolean("musicEnabled", d.musicEnabled),
            musicVolume = o.optFloat("musicVolume", d.musicVolume).coerceIn(0f, 1f),
            sfxVolume = o.optFloat("sfxVolume", d.sfxVolume).coerceIn(0f, 1f),
            mascotVoicesEnabled = o.optBoolean("mascotVoicesEnabled", d.mascotVoicesEnabled),
            soundPackId = o.optString("soundPackId", d.soundPackId).ifBlank { d.soundPackId },
            musicStyleId = o.optString("musicStyleId", d.musicStyleId).ifBlank { d.musicStyleId },
            darkThemeEnabled = o.optBoolean("darkThemeEnabled", d.darkThemeEnabled),
            surfaceThemeId = o.optString("surfaceThemeId", d.surfaceThemeId).ifBlank { d.surfaceThemeId },
            accentColorId = o.optString("accentColorId", d.accentColorId).ifBlank { d.accentColorId },
            equippedMascotId = o.optString("equippedMascotId", d.equippedMascotId).ifBlank { d.equippedMascotId },
            equippedTitleId = o.optString("equippedTitleId", d.equippedTitleId).ifBlank { d.equippedTitleId },
            equippedHatId = o.optString("equippedHatId", d.equippedHatId).ifBlank { d.equippedHatId },
            equippedColorId = o.optString("equippedColorId", d.equippedColorId).ifBlank { d.equippedColorId },
            equippedFxId = o.optString("equippedFxId", d.equippedFxId).ifBlank { d.equippedFxId },
            mascotBondXp = o.optInt("mascotBondXp", d.mascotBondXp).coerceAtLeast(0),
            lastMascotGiftDay = o.optLong("lastMascotGiftDay", d.lastMascotGiftDay).coerceAtLeast(0L),
            streakFreezes = o.optInt("streakFreezes", d.streakFreezes).coerceIn(0, GameCatalog.STREAK_FREEZE_MAX),
            prestigeStars = o.optInt("prestigeStars", d.prestigeStars).coerceAtLeast(0),
            dailyBotWinsEpochDay = o.optLong("dailyBotWinsEpochDay", d.dailyBotWinsEpochDay).coerceAtLeast(0L),
            dailyBotWinsIds = o.optString("dailyBotWinsIds", d.dailyBotWinsIds),
            dailyChallengeDay = o.optLong("dailyChallengeDay", d.dailyChallengeDay).coerceAtLeast(0L),
            dailyChallengeBestScore = o.optInt("dailyChallengeBestScore", d.dailyChallengeBestScore).coerceAtLeast(0),
            dailyChallengeMedal = o.optString("dailyChallengeMedal", d.dailyChallengeMedal),
            onboardingCompleted = o.optBoolean("onboardingCompleted", true),
            dailyGoalMinutes = o.optInt("dailyGoalMinutes", d.dailyGoalMinutes).coerceIn(5, 60),
            reminderEnabled = o.optBoolean("reminderEnabled", d.reminderEnabled),
            reminderHour = o.optInt("reminderHour", d.reminderHour).coerceIn(0, 23),
            reminderMinute = o.optInt("reminderMinute", d.reminderMinute).coerceIn(0, 59),
            dailyWorkoutEpochDay = o.optLong("dailyWorkoutEpochDay", d.dailyWorkoutEpochDay).coerceAtLeast(0L),
            dailyWorkoutStepsMask = o.optInt("dailyWorkoutStepsMask", d.dailyWorkoutStepsMask).coerceAtLeast(0),
            completedLessonIds = o.optString("completedLessonIds", d.completedLessonIds),
            numpadCalculatorLayout = o.optBoolean("numpadCalculatorLayout", d.numpadCalculatorLayout),
            equippedThemeId = o.optString("equippedThemeId", d.equippedThemeId).ifBlank { GameCatalog.DEFAULT_THEME_ID },
            frostEventFirstSeenEpochDay = o.optLong("frostEventFirstSeenEpochDay", d.frostEventFirstSeenEpochDay).coerceAtLeast(0L),
            frostPromoPopupShownCount = o.optInt("frostPromoPopupShownCount", d.frostPromoPopupShownCount).coerceAtLeast(0),
            frostThemeUpgradeChecked = o.optBoolean("frostThemeUpgradeChecked", d.frostThemeUpgradeChecked),
            frostThemeTourEligible = o.optBoolean("frostThemeTourEligible", d.frostThemeTourEligible),
            frostThemeTourCompleted = o.optBoolean("frostThemeTourCompleted", d.frostThemeTourCompleted),
            aureliaPromoPopupShownCount = o.optInt("aureliaPromoPopupShownCount", d.aureliaPromoPopupShownCount).coerceAtLeast(0)
        )
    }

    private fun encodeSession(s: SessionHistoryEntity): JValue.JObject = JValue.JObject().apply {
        putLong("id", s.id)
        putLong("timestampMillis", s.timestampMillis)
        putLong("epochDay", s.epochDay)
        putString("mode", s.mode)
        putString("difficulty", s.difficulty)
        putInt("durationSeconds", s.durationSeconds)
        putInt("totalAnswered", s.totalAnswered)
        putInt("correctCount", s.correctCount)
        putInt("wrongCount", s.wrongCount)
        putInt("accuracyPercent", s.accuracyPercent)
        putInt("score", s.score)
        putDouble("qpm", s.qpm)
        putInt("maxCombo", s.maxCombo)
        putInt("peakTier", s.peakTier)
        putInt("xpEarned", s.xpEarned)
        putInt("coinsEarned", s.coinsEarned)
        putString("botName", s.botName)
        putInt("botScore", s.botScore)
        putBoolean("wonBotMatch", s.wonBotMatch)
        putString("questNodeId", s.questNodeId)
    }

    private fun decodeSession(o: JValue.JObject): SessionHistoryEntity? {
        val mode = o.optString("mode")
        if (mode.isBlank()) return null
        return SessionHistoryEntity(
            id = o.optLong("id", 0L).coerceAtLeast(0L),
            timestampMillis = o.optLong("timestampMillis", System.currentTimeMillis()).coerceAtLeast(0L),
            epochDay = o.optLong("epochDay", 0L).coerceAtLeast(0L),
            mode = mode,
            difficulty = o.optString("difficulty", "EASY").ifBlank { "EASY" },
            durationSeconds = o.optInt("durationSeconds", 60).coerceAtLeast(0),
            totalAnswered = o.optInt("totalAnswered", 0).coerceAtLeast(0),
            correctCount = o.optInt("correctCount", 0).coerceAtLeast(0),
            wrongCount = o.optInt("wrongCount", 0).coerceAtLeast(0),
            accuracyPercent = o.optInt("accuracyPercent", 0).coerceIn(0, 100),
            score = o.optInt("score", 0).coerceAtLeast(0),
            qpm = o.optDouble("qpm", 0.0).coerceAtLeast(0.0),
            maxCombo = o.optInt("maxCombo", 0).coerceAtLeast(0),
            peakTier = o.optInt("peakTier", 1).coerceAtLeast(1),
            xpEarned = o.optInt("xpEarned", 0).coerceAtLeast(0),
            coinsEarned = o.optInt("coinsEarned", 0).coerceAtLeast(0),
            botName = o.optNullableString("botName"),
            botScore = o.optInt("botScore", 0).coerceAtLeast(0),
            wonBotMatch = o.optBoolean("wonBotMatch", false),
            questNodeId = o.optNullableString("questNodeId")
        )
    }

    private fun encodeQuestProgress(q: QuestProgressEntity): JValue.JObject = JValue.JObject().apply {
        putString("nodeId", q.nodeId)
        putInt("starsEarned", q.starsEarned)
        putInt("bestScore", q.bestScore)
        putInt("bestAccuracy", q.bestAccuracy)
        putLong("completedAtMillis", q.completedAtMillis)
        putInt("consecutiveFailures", q.consecutiveFailures)
    }

    private fun decodeQuestProgress(o: JValue.JObject): QuestProgressEntity? {
        val nodeId = o.optString("nodeId")
        if (nodeId.isBlank()) return null
        return QuestProgressEntity(
            nodeId = nodeId,
            starsEarned = o.optInt("starsEarned", 0).coerceIn(0, 3),
            bestScore = o.optInt("bestScore", 0).coerceAtLeast(0),
            bestAccuracy = o.optInt("bestAccuracy", 0).coerceIn(0, 100),
            completedAtMillis = o.optLong("completedAtMillis", System.currentTimeMillis()).coerceAtLeast(0L),
            consecutiveFailures = o.optInt("consecutiveFailures", 0).coerceAtLeast(0)
        )
    }

    private fun encodeUnlockedReward(r: UnlockedRewardEntity): JValue.JObject = JValue.JObject().apply {
        putString("rewardId", r.rewardId)
        putLong("unlockedAtMillis", r.unlockedAtMillis)
    }

    private fun decodeUnlockedReward(o: JValue.JObject): UnlockedRewardEntity? {
        val id = o.optString("rewardId")
        if (id.isBlank()) return null
        return UnlockedRewardEntity(
            rewardId = id,
            unlockedAtMillis = o.optLong("unlockedAtMillis", System.currentTimeMillis()).coerceAtLeast(0L)
        )
    }

    private fun encodeClaimedChest(c: ClaimedChestEntity): JValue.JObject = JValue.JObject().apply {
        putString("chestId", c.chestId)
        putLong("claimedAtMillis", c.claimedAtMillis)
    }

    private fun decodeClaimedChest(o: JValue.JObject): ClaimedChestEntity? {
        val id = o.optString("chestId")
        if (id.isBlank()) return null
        return ClaimedChestEntity(
            chestId = id,
            claimedAtMillis = o.optLong("claimedAtMillis", System.currentTimeMillis()).coerceAtLeast(0L)
        )
    }

    private fun encodeDailyMission(m: DailyMissionEntity): JValue.JObject = JValue.JObject().apply {
        putString("missionKey", m.missionKey)
        putLong("epochDay", m.epochDay)
        putString("periodType", m.periodType)
        putString("missionType", m.missionType)
        putString("title", m.title)
        putInt("targetCount", m.targetCount)
        putInt("currentCount", m.currentCount)
        putInt("rewardCoins", m.rewardCoins)
        putInt("rewardXp", m.rewardXp)
        putBoolean("claimed", m.claimed)
    }

    private fun decodeDailyMission(o: JValue.JObject): DailyMissionEntity? {
        val key = o.optString("missionKey")
        if (key.isBlank()) return null
        return DailyMissionEntity(
            missionKey = key,
            epochDay = o.optLong("epochDay", 0L).coerceAtLeast(0L),
            periodType = o.optString("periodType", "DAILY").ifBlank { "DAILY" },
            missionType = o.optString("missionType", "SOLVE"),
            title = o.optString("title", "Mission"),
            targetCount = o.optInt("targetCount", 1).coerceAtLeast(1),
            currentCount = o.optInt("currentCount", 0).coerceAtLeast(0),
            rewardCoins = o.optInt("rewardCoins", 0).coerceAtLeast(0),
            rewardXp = o.optInt("rewardXp", 0).coerceAtLeast(0),
            claimed = o.optBoolean("claimed", false)
        )
    }

    private fun encodeOperationStat(s: OperationStatEntity): JValue.JObject = JValue.JObject().apply {
        putString("operation", s.operation)
        putInt("totalAttempts", s.totalAttempts)
        putInt("correctAttempts", s.correctAttempts)
        putLong("totalResponseMs", s.totalResponseMs)
    }

    private fun decodeOperationStat(o: JValue.JObject): OperationStatEntity? {
        val op = o.optString("operation")
        if (op.isBlank()) return null
        return OperationStatEntity(
            operation = op,
            totalAttempts = o.optInt("totalAttempts", 0).coerceAtLeast(0),
            correctAttempts = o.optInt("correctAttempts", 0).coerceAtLeast(0),
            totalResponseMs = o.optLong("totalResponseMs", 0L).coerceAtLeast(0L)
        )
    }

    private fun encodeMemoryFact(f: MemoryFactEntity): JValue.JObject = JValue.JObject().apply {
        putString("factKey", f.factKey)
        putString("deckId", f.deckId)
        putInt("attempts", f.attempts)
        putInt("correct", f.correct)
        putInt("streak", f.streak)
        putLong("avgResponseMs", f.avgResponseMs)
        putLong("bestResponseMs", f.bestResponseMs)
        putLong("nextReviewAtMillis", f.nextReviewAtMillis)
        putLong("lastPracticedMillis", f.lastPracticedMillis)
    }

    private fun decodeMemoryFact(o: JValue.JObject): MemoryFactEntity? {
        val key = o.optString("factKey")
        if (key.isBlank()) return null
        return MemoryFactEntity(
            factKey = key,
            deckId = o.optString("deckId", ""),
            attempts = o.optInt("attempts", 0).coerceAtLeast(0),
            correct = o.optInt("correct", 0).coerceAtLeast(0),
            streak = o.optInt("streak", 0).coerceAtLeast(0),
            avgResponseMs = o.optLong("avgResponseMs", 0L).coerceAtLeast(0L),
            bestResponseMs = o.optLong("bestResponseMs", 0L).coerceAtLeast(0L),
            nextReviewAtMillis = o.optLong("nextReviewAtMillis", 0L).coerceAtLeast(0L),
            lastPracticedMillis = o.optLong("lastPracticedMillis", 0L).coerceAtLeast(0L)
        )
    }

    private fun encodeMistake(m: MistakeRecordEntity): JValue.JObject = JValue.JObject().apply {
        putString("expression", m.expression)
        putInt("correctAnswer", m.correctAnswer)
        putString("lastWrongAnswer", m.lastWrongAnswer)
        putString("hint", m.hint)
        putString("operation", m.operation)
        putInt("missCount", m.missCount)
        putInt("redemptionStreak", m.redemptionStreak)
        putBoolean("mastered", m.mastered)
        putLong("lastMissedMillis", m.lastMissedMillis)
    }

    private fun decodeMistake(o: JValue.JObject): MistakeRecordEntity? {
        val expr = o.optString("expression")
        if (expr.isBlank()) return null
        return MistakeRecordEntity(
            expression = expr,
            correctAnswer = o.optInt("correctAnswer", 0),
            lastWrongAnswer = o.optString("lastWrongAnswer", ""),
            hint = o.optString("hint", ""),
            operation = o.optString("operation", "MIXED").ifBlank { "MIXED" },
            missCount = o.optInt("missCount", 1).coerceAtLeast(1),
            redemptionStreak = o.optInt("redemptionStreak", 0).coerceAtLeast(0),
            mastered = o.optBoolean("mastered", false),
            lastMissedMillis = o.optLong("lastMissedMillis", System.currentTimeMillis()).coerceAtLeast(0L)
        )
    }
}
