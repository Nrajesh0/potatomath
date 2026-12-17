package com.example.data.model

import kotlin.math.roundToInt

// Whole percentage thresholds must agree with the Worker's exact ratio checks.
// Rounding 26/29 up to 90 would incorrectly grant the accuracy bonus.
internal fun earnedAccuracyPercent(correct: Int, total: Int): Int =
    if (total <= 0) 0 else (correct.toLong() * 100 / total).coerceIn(0L, 100L).toInt()

enum class Difficulty(
    val label: String,
    val subtitle: String,
    val scoreMultiplier: Double,
    val baseXpPerCorrect: Int
) {
    EASY("Easy", "Warm-up & flow", 1.0, 4),
    MEDIUM("Medium", "Daily speed builder", 1.5, 7),
    HARD("Hard", "Rapid mental fire", 2.2, 11),
    EXPERT("Expert", "Grandmaster blitz", 3.0, 16)
}

enum class GameMode(val label: String) {
    SPEED_DRILL("Speed Sprint"),
    DAILY_CHALLENGE("Daily Challenge"),
    QUEST("Quest Stage"),
    BOT_DUEL("Bot Duel"),
    SURVIVAL("Endless Surge"),
    ARCADE_DROP("Math Drop"),
    ARCADE_TRUE_FALSE("True/False Blitz"),
    ARCADE_MATRIX("Target Matrix"),
    ARCADE_OPERATOR("Operator Rush")
}

enum class OperationType(val symbol: String, val label: String) {
    MIXED("Mix", "All Mix"),
    ADD("+", "Add"),
    SUB("−", "Sub"),
    MUL("×", "Mul"),
    DIV("÷", "Div"),
    SQUARES("x²", "Squares"),
    PERCENT("%", "Percent"),
    ROOTS_CUBES("√³", "Roots & Cubes"),
    MISSING("?=", "Missing"),
    CHAINS("2-Step", "Chains")
}

data class MathQuestion(
    val id: Int,
    val expression: String,
    val correctAnswer: Int,
    val operation: OperationType,
    val tier: Int,
    val tag: String = operation.label,
    val shortcutHint: String = "",
    val isReview: Boolean = false,
    val serverQid: String? = null
)

data class MissedQuestionReview(
    val expression: String,
    val correctAnswer: Int,
    val userAnswer: String?,
    val hint: String,
    val operation: OperationType
)

enum class BotPlayStyle(val badge: String) {
    STEADY("Steady Rhythm"),
    FAST_OPENER("Fast Opener"),
    BURST_WAVE("Burst Waves"),
    LATE_SURGE("Final-30s Surge"),
    PRECISION("Cold Sniper"),
    ADAPTIVE_BOSS("Adaptive Overclock")
}

data class BotOpponent(
    val id: String,
    val name: String,
    val title: String,
    val tagline: String,
    val elo: Int,
    val difficulty: Difficulty,
    val durationSeconds: Int,
    val avgSecondsPerQuestion: Double,
    val varianceSeconds: Double,
    val accuracyRate: Double,
    val rewardCoins: Int,
    val rewardXp: Int,
    val badgeSymbol: String,
    val accentHex: Long,
    val playStyle: BotPlayStyle = BotPlayStyle.STEADY
)

enum class QuestRuleType(val badge: String) {
    SPEED("Speed Goal"),
    PRECISION("Precision Trial"),
    SQUARES("Squares Mastery"),
    COMBO("Streak Trial"),
    BOSS("Chapter Boss")
}

enum class QuestTipKind {
    NONE,
    SHORTCUT,
    RECALL
}

enum class QuestDrillFocus {
    ADD_SUB_ONLY,
    NEAR_TEN_SUB,
    PERCENT_CORE,
    PERCENT_TEN_FIVE,
    PERCENT_QUARTERS,
    PERCENT_EIGHTHS,
    SQUARES_ENDING_5,
    CUBE_ROOT_ONLY,
    MISSING_ADD_SUB,
    MISSING_MUL_DIV,
    CHAIN_BRACKETS
}

data class QuestNode(
    val id: String,
    val chapter: Int,
    val chapterName: String,
    val stageNumber: Int,
    val title: String,
    val subtitle: String,
    val ruleType: QuestRuleType,
    val difficulty: Difficulty,
    val durationSeconds: Int,
    val targetCorrect: Int,
    val targetAccuracy: Int,
    val targetCombo: Int = 0,
    val operation: OperationType,
    val isBoss: Boolean = false,
    val rewardCoins: Int,
    val rewardXp: Int,
    val arcName: String = "",
    val conceptTag: String = "",
    val learningTip: String = "",
    val exampleWalkthrough: String = "",
    val tipKind: QuestTipKind = QuestTipKind.NONE,
    val tableRange: IntRange? = null,
    val cubeRange: IntRange? = null,
    val squareRange: IntRange? = null,
    val drillFocus: QuestDrillFocus? = null,
    val assistEligible: Boolean = false,
    val assistActive: Boolean = false
) {
    val twoStarTarget: Int get() = (targetCorrect * 1.14).roundToInt().coerceAtLeast(targetCorrect + 1)
    val threeStarTarget: Int get() = (targetCorrect * 1.28).roundToInt().coerceAtLeast(twoStarTarget + 1)
    val twoStarAccuracy: Int get() = (targetAccuracy + 4).coerceIn(82, 94)
    val threeStarAccuracy: Int get() = (targetAccuracy + 8).coerceIn(88, 96)

    fun withAdaptiveAssist(enabled: Boolean): QuestNode {
        if (!enabled || !assistEligible) return this
        val easedDifficulty = when (difficulty) {
            Difficulty.EXPERT -> Difficulty.HARD
            Difficulty.HARD -> Difficulty.MEDIUM
            Difficulty.MEDIUM -> Difficulty.EASY
            Difficulty.EASY -> Difficulty.EASY
        }
        val reduction = maxOf(2, (targetCorrect * 0.18).roundToInt())
        val easedCorrect = (targetCorrect - reduction).coerceAtLeast(6)
        val easedAcc = (targetAccuracy - 4).coerceAtLeast(72)
        val easedCombo = if (targetCombo > 0) (targetCombo - 2).coerceAtLeast(4) else 0
        return copy(
            difficulty = easedDifficulty,
            targetCorrect = easedCorrect,
            targetAccuracy = easedAcc,
            targetCombo = easedCombo,
            assistActive = true
        )
    }

    fun evaluateStars(correctCount: Int, accuracyPercent: Int, maxCombo: Int): Int {
        val passedCount = correctCount >= targetCorrect
        val passedAcc = accuracyPercent >= targetAccuracy
        val passedCombo = targetCombo <= 0 || maxCombo >= targetCombo
        if (!passedCount || !passedAcc || !passedCombo) return 0
        return when {
            correctCount >= threeStarTarget && accuracyPercent >= threeStarAccuracy -> 3
            correctCount >= twoStarTarget && accuracyPercent >= twoStarAccuracy -> 2
            else -> 1
        }
    }
}

data class ChapterChest(
    val chestId: String,
    val chapter: Int,
    val chapterName: String,
    val requiredStars: Int,
    val rewardCoins: Int,
    val rewardXp: Int,
    val rewardGems: Int = 0
)

data class StreakDayReward(
    val dayInCycle: Int,
    val label: String,
    val coins: Int = 0,
    val gems: Int = 0
)

data class StreakMilestoneReward(
    val streakDays: Int,
    val title: String,
    val gems: Int,
    val bonusFreezes: Int = 0
)

data class MascotDefinition(
    val id: String,
    val name: String,
    val speciesLabel: String,
    val personality: String,
    val perkLabel: String,
    val costCoins: Int,
    val defaultColorHex: Long,
    val accentHex: Long,
    val isLimitedTime: Boolean = false,
    val limitedDurationDays: Int = 0,
    val limitedTagline: String = "",
    val isTrial: Boolean = false,
    val trialTagline: String = ""
)

enum class RewardCategory(val label: String) {
    MASCOT("Mascots"),
    HAT("Hats"),
    FX("Effects"),
    THEME("Themes"),
    COLOR("Coats"),
    TITLE("Titles"),
    BOOST("Boosts")
}

data class RewardItem(
    val id: String,
    val name: String,
    val description: String,
    val category: RewardCategory,
    val costCoins: Int,
    val accentHex: Long,
    val iconKey: String,
    val exclusiveMascotId: String? = null, // Non-null restricts this item to a specific mascot
    val isGift: Boolean = false,
    val costGems: Int = 0
)

data class MathTrick(
    val id: String,
    val title: String,
    val tag: String,
    val summary: String,
    val exampleProblem: String,
    val steps: List<String>
)

data class SessionSummaryResult(
    val mode: GameMode,
    val difficulty: Difficulty,
    val durationSeconds: Int,
    val totalAnswered: Int,
    val correctCount: Int,
    val wrongCount: Int,
    val accuracyPercent: Int,
    val score: Int,
    val qpm: Double,
    val maxCombo: Int,
    val peakTier: Int,
    val xpEarned: Int,
    val coinsEarned: Int,
    val leveledUp: Boolean,
    val newLevel: Int,
    val isNewPersonalBest: Boolean,
    val questNodeId: String? = null,
    val questStarsEarned: Int = 0,
    val questCleared: Boolean = false,
    val questAssistActive: Boolean = false,
    val questAssistNextRun: Boolean = false,
    val botName: String? = null,
    val botScore: Int = 0,
    val wonBotMatch: Boolean = false,
    val eloDelta: Int = 0,
    val isFirstDailyBotWin: Boolean = false,
    val streakFreezeUsed: Boolean = false,
    val dailyChallengeMedal: String? = null,
    val missedQuestions: List<MissedQuestionReview> = emptyList(),
    val gemsEarned: Int = 0,
    val dailyStreakRewardLabel: String? = null,
    val levelCoins: Int = 0,
    val levelGems: Int = 0
)
