package com.example.data.model

/**
 * 20-Chapter, 170-Stage (510★) Beginner -> Pro Competitive Speed-Math Campaign.
 *
 * Progression & Balance Design:
 * 1. Sliding 2-Ahead Window: Each unlocked chapter opens its first 2 stages; clearing any stage
 *    unlocks up to 2 stages ahead of your furthest clear in that chapter (so you can skip past
 *    a stubborn stage without opening the entire chapter at once).
 * 2. Star-Gated Chapters: Earn a target number of stars in the current chapter (6★ for 4-stage
 *    Chapters 1–2; 12★ for 9-stage Chapters 3–19) to unlock the next chapter.
 * 3. Smooth Difficulty Curve: Small, confidence-building numbers in Stage 1–4 scaling cleanly
 *    through 5 Arcs up to Expert Exam Pace.
 * 4. Adaptive 3-Try Assist: Every quest EXCEPT pure memorization stages (Tables, Squares, Cubes)
 *    automatically steps down question hardness & targets after 3 consecutive failed tries.
 *
 * Update-safety guarantees:
 * - Chapters 1 & 2 keep their exact 4-stage IDs (q_1_1..q_2_4) and chests (chest_c1..chest_c2).
 * - Legacy IDs q_3_1..q_3_4, q_4_1..q_4_4, chest_c3, chest_c4 (8★) are preserved.
 * - Any chapter or stage where a player already earned stars stays unlocked forever (zero regression).
 */
data class QuestCampaignRank(
    val title: String,
    val minStars: Int,
    val nextRankTitle: String?,
    val nextRankStars: Int?
)

object QuestCampaignCatalog {

    /** Number of quests unlocked ahead of the player's furthest cleared stage in each unlocked chapter. */
    const val UNLOCK_AHEAD_COUNT = 2

    /**
     * Season 2 (Arc IV · Exam Pace & Arc V · Pro Gauntlet, Chapters 13–20) feature gate.
     * Kept false for Season 1 launch so Ch 1–12 (98 stages · 294★) form the live campaign
     * while Ch 13–20 show a "Season 2 · Coming Soon" preview banner with zero data loss.
     */
    const val SEASON_2_ENABLED = false
    const val SEASON_1_MAX_CHAPTER = 12
    const val SEASON_2_STAGE_COUNT = 72
    const val SEASON_2_STAR_COUNT = 216

    val activeMaxChapter: Int get() = if (SEASON_2_ENABLED) 20 else SEASON_1_MAX_CHAPTER
    val activeNodes: List<QuestNode> get() = nodes.filter { it.chapter <= activeMaxChapter }
    val activeChests: List<ChapterChest> get() = chests.filter { it.chapter <= activeMaxChapter }

    private const val ARC_1 = "Arc I · Core Reflexes"
    private const val ARC_2 = "Arc II · Memory & Tables"
    private const val ARC_3 = "Arc III · Speed & Accuracy"
    private const val ARC_4 = "Arc IV · Exam Pace"
    private const val ARC_5 = "Arc V · Pro Gauntlet"

    /**
     * Stars required inside [chapter] to unlock [chapter] + 1.
     * - Chapters 1–2 (4 stages, 12★ max): 6★ unlocks next chapter (50% — e.g. 3★ on 2 stages or 2★ on 3).
     * - Chapters 3–19 (9 stages, 27★ max): 12★ unlocks next chapter (~44% — e.g. 3★ on 4 stages or 2★ on 6).
     * - Chapter 20: final chapter (0).
     */
    fun starsToUnlockNextChapter(chapter: Int): Int = when {
        chapter in 1..2 -> 6
        chapter in 3..19 -> 12
        else -> 0
    }

    /**
     * Stars required in the previous chapter ([chapter] - 1) to unlock [chapter].
     */
    fun starsRequiredForChapter(chapter: Int): Int =
        if (chapter <= 1) 0 else starsToUnlockNextChapter(chapter - 1)

    /**
     * Computes the full set of unlocked chapters (1..20) from a map of `nodeId -> starsEarned`.
     * - Chapter 1 is always unlocked.
     * - Chapter C unlocks once Chapter C-1 is unlocked AND has earned at least [starsToUnlockNextChapter](C-1).
     * - Backward-compatibility: if the player already earned >=1★ in chapter C or beyond, C stays unlocked.
     */
    fun computeUnlockedChapters(starsByNodeId: Map<String, Int>): Set<Int> {
        val starsByChapter = IntArray(21)
        var highestChapterWithStars = 1
        for (node in nodes) {
            val s = starsByNodeId[node.id] ?: 0
            if (s > 0) {
                starsByChapter[node.chapter] += s
                if (node.chapter > highestChapterWithStars) {
                    highestChapterWithStars = node.chapter
                }
            }
        }
        val unlocked = LinkedHashSet<Int>()
        unlocked.add(1)
        for (ch in 2..20) {
            val prevUnlocked = (ch - 1) in unlocked
            val meetsStarGate = prevUnlocked && starsByChapter[ch - 1] >= starsToUnlockNextChapter(ch - 1)
            if (ch <= highestChapterWithStars || meetsStarGate) {
                unlocked.add(ch)
            }
        }
        return unlocked
    }

    /**
     * Computes the exact set of unlocked quest node IDs using the 2-ahead sliding window:
     * - A freshly unlocked chapter opens ONLY its first 2 stages (indices 0 and 1).
     * - Clearing a stage at index `k` within an unlocked chapter unlocks up through `k + 2`
     *   (never opening the whole chapter at once).
     * - Any stage already cleared (`stars > 0`) always remains unlocked.
     */
    fun computeUnlockedNodeIds(starsByNodeId: Map<String, Int>): Set<String> {
        val unlockedChapters = computeUnlockedChapters(starsByNodeId)
        val unlockedIds = HashSet<String>(unlockedChapters.size * 6)
        val nodesByChapter = nodes.groupBy { it.chapter }
        for (ch in unlockedChapters) {
            val chNodes = nodesByChapter[ch] ?: continue
            var highestClearedIdx = -1
            for (i in chNodes.indices) {
                if ((starsByNodeId[chNodes[i].id] ?: 0) > 0) {
                    highestClearedIdx = i
                }
            }
            val maxUnlockedIdx = (
                if (highestClearedIdx < 0) UNLOCK_AHEAD_COUNT - 1
                else highestClearedIdx + UNLOCK_AHEAD_COUNT
            ).coerceAtMost(chNodes.lastIndex)
            for (i in 0..maxUnlockedIdx) {
                unlockedIds.add(chNodes[i].id)
            }
        }
        return unlockedIds
    }

    fun starsEarnedInChapter(chapter: Int, starsByNodeId: Map<String, Int>): Int =
        nodes.asSequence()
            .filter { it.chapter == chapter }
            .sumOf { starsByNodeId[it.id] ?: 0 }

    fun isChapterUnlocked(chapter: Int, starsByNodeId: Map<String, Int>): Boolean =
        chapter in computeUnlockedChapters(starsByNodeId)

    fun isNodeUnlocked(node: QuestNode, starsByNodeId: Map<String, Int>): Boolean =
        node.id in computeUnlockedNodeIds(starsByNodeId)

    /**
     * Returns a concise, actionable unlock hint when [node] is locked, or `null` if already unlocked.
     */
    fun lockedReasonForNode(node: QuestNode, starsByNodeId: Map<String, Int>): String? {
        val unlockedChapters = computeUnlockedChapters(starsByNodeId)
        if (node.chapter !in unlockedChapters) {
            val req = starsRequiredForChapter(node.chapter)
            if (req <= 0) return null
            val prevChapter = node.chapter - 1
            return if (prevChapter in unlockedChapters) {
                val earned = starsEarnedInChapter(prevChapter, starsByNodeId)
                "Earn $req★ in Ch $prevChapter ($earned/$req★)"
            } else {
                "Earn $req★ in Ch $prevChapter to unlock Ch ${node.chapter}"
            }
        }
        val unlockedIds = computeUnlockedNodeIds(starsByNodeId)
        if (node.id in unlockedIds) return null
        val chNodes = nodes.filter { it.chapter == node.chapter }
        val idxInCh = chNodes.indexOfFirst { it.id == node.id }
        val prereq = chNodes.getOrNull(idxInCh - UNLOCK_AHEAD_COUNT)
        return if (prereq != null) {
            "Clear Stage ${prereq.stageNumber} (${prereq.title}) to unlock"
        } else {
            "Clear earlier stages in Ch ${node.chapter} to unlock"
        }
    }

    /**
     * Pure memory-recall stages (Tables, Squares, and Cubes/Roots) keep fixed hardness so users
     * memorize the exact fact bank; every other quest decreases hardness after 3 failed tries.
     */
    private fun isTablesSquaresOrCubesStage(
        operation: OperationType,
        ruleType: QuestRuleType,
        tableRange: IntRange?,
        squareRange: IntRange?,
        cubeRange: IntRange?
    ): Boolean = tableRange != null ||
        squareRange != null ||
        cubeRange != null ||
        operation == OperationType.SQUARES ||
        operation == OperationType.ROOTS_CUBES ||
        ruleType == QuestRuleType.SQUARES

    private data class StageSpec(
        val title: String,
        val subtitle: String,
        val ruleType: QuestRuleType,
        val difficulty: Difficulty,
        val durationSeconds: Int,
        val targetCorrect: Int,
        val targetAccuracy: Int,
        val operation: OperationType,
        val rewardCoins: Int,
        val rewardXp: Int,
        val drillTag: String,
        val tipKind: QuestTipKind = QuestTipKind.NONE,
        val tip: String = "",
        val example: String = "",
        val targetCombo: Int = 0,
        val isBoss: Boolean = false,
        val idOverride: String? = null,
        val tableRange: IntRange? = null,
        val cubeRange: IntRange? = null,
        val squareRange: IntRange? = null,
        val drillFocus: QuestDrillFocus? = null
    )

    private fun balancedStageCoins(
        chapter: Int,
        stageIndex: Int,
        totalStages: Int,
        isBoss: Boolean
    ): Int {
        val base = 55 + (chapter - 1) * 10 + stageIndex * 4
        val raw = when {
            chapter == 20 && stageIndex == totalStages - 1 -> 500
            isBoss && stageIndex == totalStages - 1 -> (base * 1.50).toInt()
            isBoss -> (base * 1.25).toInt()
            else -> base
        }
        return ((raw + 2) / 5) * 5
    }

    private fun ch(
        chapter: Int,
        chapterName: String,
        arcName: String,
        startStageNumber: Int,
        specs: List<StageSpec>
    ): List<QuestNode> = specs.mapIndexed { idx, s ->
        QuestNode(
            id = s.idOverride ?: "q_${chapter}_${idx + 1}",
            chapter = chapter,
            chapterName = chapterName,
            stageNumber = startStageNumber + idx,
            title = s.title,
            subtitle = s.subtitle,
            ruleType = s.ruleType,
            difficulty = s.difficulty,
            durationSeconds = s.durationSeconds,
            targetCorrect = s.targetCorrect,
            targetAccuracy = s.targetAccuracy,
            targetCombo = s.targetCombo,
            operation = s.operation,
            isBoss = s.isBoss,
            rewardCoins = balancedStageCoins(chapter, idx, specs.size, s.isBoss),
            rewardXp = s.rewardXp,
            arcName = arcName,
            conceptTag = s.drillTag,
            learningTip = s.tip,
            exampleWalkthrough = s.example,
            tipKind = s.tipKind,
            tableRange = s.tableRange,
            cubeRange = s.cubeRange,
            squareRange = s.squareRange,
            drillFocus = s.drillFocus,
            assistEligible = !isTablesSquaresOrCubesStage(
                operation = s.operation,
                ruleType = s.ruleType,
                tableRange = s.tableRange,
                squareRange = s.squareRange,
                cubeRange = s.cubeRange
            )
        )
    }

    val ranks: List<QuestCampaignRank> = listOf(
        QuestCampaignRank("Spark Apprentice", 0, "Speed Builder", 30),
        QuestCampaignRank("Speed Builder", 30, "Fact-Recall Ace", 80),
        QuestCampaignRank("Fact-Recall Ace", 80, "Rapid Calculator", 150),
        QuestCampaignRank("Rapid Calculator", 150, "Exam Contender", 230),
        QuestCampaignRank("Exam Contender", 230, "Quant Sprinter", 320),
        QuestCampaignRank("Quant Sprinter", 320, "Speed Master", 420),
        QuestCampaignRank("Speed Master", 420, "Astral Legend", 490),
        QuestCampaignRank("Astral Legend", 490, null, null)
    )

    fun rankForStars(totalStars: Int): QuestCampaignRank =
        ranks.lastOrNull { totalStars >= it.minStars } ?: ranks.first()

    fun nextNodeAfter(nodeId: String): QuestNode? {
        val idx = nodes.indexOfFirst { it.id == nodeId }
        return if (idx in 0 until nodes.lastIndex) nodes[idx + 1] else null
    }

    fun nextActiveNodeAfter(nodeId: String): QuestNode? {
        val list = activeNodes
        val idx = list.indexOfFirst { it.id == nodeId }
        return if (idx in 0 until list.lastIndex) list[idx + 1] else null
    }

    val nodes: List<QuestNode> = buildList {
        // Arc I: Core Reflexes (Chapters 1–4)

        // Chapter 1: Spark Valley (4 Stages · Preserved IDs · Cozy small-number start)
        addAll(
            listOf(
                QuestNode(
                    id = "q_1_1", chapter = 1, chapterName = "Spark Valley", stageNumber = 1,
                    title = "First Ignition", subtitle = "Warm up with small, clean sums",
                    ruleType = QuestRuleType.SPEED, difficulty = Difficulty.EASY,
                    durationSeconds = 60, targetCorrect = 9, targetAccuracy = 78,
                    operation = OperationType.ADD, rewardCoins = 45, rewardXp = 85,
                    arcName = ARC_1, conceptTag = "Add Left-to-Right",
                    tipKind = QuestTipKind.SHORTCUT,
                    learningTip = "Add tens first, then ones — or make a clean 10 with small numbers.",
                    exampleWalkthrough = "14 + 9  →  14 + 10 − 1 = 23  ·  8 + 7 → 10 + 5 = 15",
                    assistEligible = true
                ),
                QuestNode(
                    id = "q_1_2", chapter = 1, chapterName = "Spark Valley", stageNumber = 2,
                    title = "Clean Subtracts", subtitle = "Quick small-number subtraction",
                    ruleType = QuestRuleType.SPEED, difficulty = Difficulty.EASY,
                    durationSeconds = 60, targetCorrect = 10, targetAccuracy = 78,
                    operation = OperationType.SUB, rewardCoins = 50, rewardXp = 95,
                    arcName = ARC_1, conceptTag = "Count Up",
                    tipKind = QuestTipKind.SHORTCUT,
                    learningTip = "Count up from the smaller number to 10, then up to the target.",
                    exampleWalkthrough = "17 − 8  →  8→10 (+2) + 7 = 9",
                    assistEligible = true
                ),
                QuestNode(
                    id = "q_1_3", chapter = 1, chapterName = "Spark Valley", stageNumber = 3,
                    title = "Sniper Trial", subtitle = "86%+ accuracy on mixed +/−",
                    ruleType = QuestRuleType.PRECISION, difficulty = Difficulty.EASY,
                    durationSeconds = 60, targetCorrect = 11, targetAccuracy = 86,
                    operation = OperationType.MIXED, rewardCoins = 60, rewardXp = 115,
                    arcName = ARC_1, conceptTag = "Accuracy 86%",
                    drillFocus = QuestDrillFocus.ADD_SUB_ONLY,
                    assistEligible = true
                ),
                QuestNode(
                    id = "q_1_4", chapter = 1, chapterName = "Spark Valley", stageNumber = 4,
                    title = "Valley Guardian", subtitle = "Chapter Boss · 15 solves in 75s",
                    ruleType = QuestRuleType.BOSS, difficulty = Difficulty.EASY,
                    durationSeconds = 75, targetCorrect = 15, targetAccuracy = 82,
                    operation = OperationType.MIXED, isBoss = true, rewardCoins = 100, rewardXp = 190,
                    arcName = ARC_1, conceptTag = "Chapter Boss",
                    assistEligible = true
                )
            )
        )

        // Chapter 2: Cloud Foundry (4 Stages · Preserved IDs)
        addAll(
            listOf(
                QuestNode(
                    id = "q_2_1", chapter = 2, chapterName = "Cloud Foundry", stageNumber = 5,
                    title = "Table 9", subtitle = "Memorize the full 9 times table",
                    ruleType = QuestRuleType.SPEED, difficulty = Difficulty.EASY,
                    durationSeconds = 60, targetCorrect = 12, targetAccuracy = 82,
                    operation = OperationType.MUL, rewardCoins = 65, rewardXp = 135,
                    arcName = ARC_1, conceptTag = "Table 9",
                    tipKind = QuestTipKind.RECALL,
                    learningTip = "Glance over all 8 facts — answer on sight without counting:",
                    exampleWalkthrough = "9×2=18 · 9×3=27 · 9×4=36 · 9×5=45 · 9×6=54 · 9×7=63 · 9×8=72 · 9×9=81",
                    tableRange = 9..9,
                    assistEligible = false
                ),
                QuestNode(
                    id = "q_2_2", chapter = 2, chapterName = "Cloud Foundry", stageNumber = 6,
                    title = "Fever Ignition", subtitle = "Hit a 5× streak on division",
                    ruleType = QuestRuleType.COMBO, difficulty = Difficulty.EASY,
                    durationSeconds = 60, targetCorrect = 11, targetAccuracy = 80, targetCombo = 5,
                    operation = OperationType.DIV, rewardCoins = 75, rewardXp = 155,
                    arcName = ARC_1, conceptTag = "Reverse Tables",
                    tipKind = QuestTipKind.SHORTCUT,
                    learningTip = "Don't divide from scratch — recall the multiplication triplet directly.",
                    exampleWalkthrough = "42 ÷ 6 → think 6 × ? = 42 → 7",
                    assistEligible = true
                ),
                QuestNode(
                    id = "q_2_3", chapter = 2, chapterName = "Cloud Foundry", stageNumber = 7,
                    title = "Square Sparks", subtitle = "Pure recall on 11² through 15²",
                    ruleType = QuestRuleType.SQUARES, difficulty = Difficulty.EASY,
                    durationSeconds = 60, targetCorrect = 12, targetAccuracy = 82,
                    operation = OperationType.SQUARES, rewardCoins = 85, rewardXp = 175,
                    arcName = ARC_1, conceptTag = "Squares 11–15",
                    tipKind = QuestTipKind.RECALL,
                    learningTip = "Memorize these 5 until you answer on sight — no multiplying:",
                    exampleWalkthrough = "11²=121 · 12²=144 · 13²=169 · 14²=196 · 15²=225",
                    squareRange = 11..15,
                    assistEligible = false
                ),
                QuestNode(
                    id = "q_2_4", chapter = 2, chapterName = "Cloud Foundry", stageNumber = 8,
                    title = "Foundry Overlord", subtitle = "Chapter Boss · Medium Mix",
                    ruleType = QuestRuleType.BOSS, difficulty = Difficulty.MEDIUM,
                    durationSeconds = 90, targetCorrect = 18, targetAccuracy = 82,
                    operation = OperationType.MIXED, isBoss = true, rewardCoins = 130, rewardXp = 290,
                    arcName = ARC_1, conceptTag = "Chapter Boss",
                    assistEligible = true
                )
            )
        )

        // Chapter 3: Cobalt Forge (9 Stages · Easy -> Medium · Fast +/− & Interleaved Tables 12 & 13)
        // Preserves legacy IDs q_3_1..q_3_4
        addAll(
            ch(
                chapter = 3, chapterName = "Cobalt Forge", arcName = ARC_1, startStageNumber = 9,
                specs = listOf(
                    StageSpec("Two-Digit Warmup", "Build steady addition rhythm", QuestRuleType.SPEED, Difficulty.EASY, 60, 11, 80, OperationType.ADD, 100, 140, "Speed Drill", idOverride = "q_3_1"),
                    StageSpec("Near-Ten Subtract", "Subtract 9, 19, 29 in one step", QuestRuleType.SPEED, Difficulty.EASY, 60, 11, 80, OperationType.SUB, 105, 150, "Round & Adjust", tipKind = QuestTipKind.SHORTCUT, tip = "When subtracting a number ending in 8 or 9, subtract the next ten and add back 1 or 2.", example = "44 − 19  →  44 − 20 + 1 = 25", idOverride = "q_3_2", drillFocus = QuestDrillFocus.NEAR_TEN_SUB),
                    StageSpec("Table 12", "Memorize the full 12 times table", QuestRuleType.SPEED, Difficulty.EASY, 60, 12, 82, OperationType.MUL, 115, 160, "Table 12", tipKind = QuestTipKind.RECALL, tip = "Study all 8 facts before starting — aim for instant recall:", example = "12×2=24 · 12×3=36 · 12×4=48 · 12×5=60 · 12×6=72 · 12×7=84 · 12×8=96 · 12×9=108", idOverride = "q_3_3", tableRange = 12..12),
                    StageSpec("Streak Builder 6×", "6 clean answers in a row", QuestRuleType.COMBO, Difficulty.EASY, 75, 13, 82, OperationType.SUB, 125, 175, "6× Streak", targetCombo = 6, idOverride = "q_3_4"),
                    StageSpec("Forge Gatekeeper", "Mid-Boss · Fast +/− Mix", QuestRuleType.BOSS, Difficulty.MEDIUM, 75, 14, 82, OperationType.MIXED, 165, 230, "Mid-Boss", isBoss = true, idOverride = "q_3_5"),
                    StageSpec("Medium Sums", "Step up to Medium addition", QuestRuleType.SPEED, Difficulty.MEDIUM, 75, 14, 82, OperationType.ADD, 130, 185, "Speed Drill", idOverride = "q_3_6"),
                    StageSpec("Table 13", "Memorize the full 13 times table", QuestRuleType.SPEED, Difficulty.MEDIUM, 60, 12, 82, OperationType.MUL, 135, 190, "Table 13", tipKind = QuestTipKind.RECALL, tip = "Lock in all 8 facts for Table 13 — no calculating on the spot:", example = "13×2=26 · 13×3=39 · 13×4=52 · 13×5=65 · 13×6=78 · 13×7=91 · 13×8=104 · 13×9=117", idOverride = "q_3_7", tableRange = 13..13),
                    StageSpec("Clean Carry 87%", "87%+ accuracy on Medium +", QuestRuleType.PRECISION, Difficulty.MEDIUM, 75, 14, 87, OperationType.ADD, 145, 205, "Accuracy 87%", idOverride = "q_3_8"),
                    StageSpec("Cobalt Smith", "Chapter Boss · 90s +/− Flow", QuestRuleType.BOSS, Difficulty.MEDIUM, 90, 19, 84, OperationType.MIXED, 230, 320, "Chapter Boss", isBoss = true, idOverride = "q_3_9")
                )
            )
        )

        // Chapter 4: Jade Basin (9 Stages · Easy -> Medium · Everyday % & Interleaved Tables 14 & 15)
        // Preserves legacy IDs q_4_1..q_4_4
        addAll(
            ch(
                chapter = 4, chapterName = "Jade Basin", arcName = ARC_1, startStageNumber = 18,
                specs = listOf(
                    StageSpec("Core % Fractions", "Recognize 50%, 25%, 20%, 10%", QuestRuleType.SPEED, Difficulty.EASY, 60, 10, 80, OperationType.PERCENT, 115, 160, "Core Fractions", tipKind = QuestTipKind.RECALL, tip = "Never multiply out basic percentages — divide directly:", example = "50% = ÷2 · 25% = ÷4 · 20% = ÷5 · 10% = ÷10", idOverride = "q_4_1", drillFocus = QuestDrillFocus.PERCENT_CORE),
                    StageSpec("10% & 5% Split", "Build 15%, 30%, 35% fast", QuestRuleType.SPEED, Difficulty.EASY, 60, 11, 82, OperationType.PERCENT, 125, 175, "10% + 5% Split", tipKind = QuestTipKind.SHORTCUT, tip = "Find 10% by dropping a zero, then take half of that for 5%.", example = "15% of 80  →  10% (8) + 5% (4) = 12", idOverride = "q_4_2", drillFocus = QuestDrillFocus.PERCENT_TEN_FIVE),
                    StageSpec("Table 14", "Memorize the full 14 times table", QuestRuleType.SPEED, Difficulty.MEDIUM, 60, 12, 82, OperationType.MUL, 135, 190, "Table 14", tipKind = QuestTipKind.RECALL, tip = "Scan all 8 facts — drill Table 14 until it's automatic:", example = "14×2=28 · 14×3=42 · 14×4=56 · 14×5=70 · 14×6=84 · 14×7=98 · 14×8=112 · 14×9=126", idOverride = "q_4_3", tableRange = 14..14),
                    StageSpec("Percent Streak 6×", "6 consecutive clean % solves", QuestRuleType.COMBO, Difficulty.EASY, 75, 13, 82, OperationType.PERCENT, 145, 205, "6× Streak", targetCombo = 6, idOverride = "q_4_4"),
                    StageSpec("Jade Keeper", "Mid-Boss · Mixed & %", QuestRuleType.BOSS, Difficulty.MEDIUM, 90, 17, 83, OperationType.PERCENT, 190, 265, "Mid-Boss", isBoss = true, idOverride = "q_4_5"),
                    StageSpec("Tables 9–14 Mix", "Mix & match tables 9 through 14", QuestRuleType.SPEED, Difficulty.MEDIUM, 75, 15, 83, OperationType.MUL, 150, 210, "Tables 9–14 Mix", idOverride = "q_4_6", tableRange = 9..14),
                    StageSpec("Quarter & Fifths", "Lock in 75%, 40%, 60%, 80%", QuestRuleType.SPEED, Difficulty.MEDIUM, 75, 14, 83, OperationType.PERCENT, 155, 220, "Fraction Multiples", tipKind = QuestTipKind.RECALL, tip = "Use simple fraction multiples instead of long multiplication:", example = "75% = ¾ · 40% = ⅖ · 60% = ⅗ · 80% = ⅘", idOverride = "q_4_7", drillFocus = QuestDrillFocus.PERCENT_QUARTERS),
                    StageSpec("Table 15", "Memorize the full 15 times table", QuestRuleType.SPEED, Difficulty.MEDIUM, 60, 12, 83, OperationType.MUL, 165, 235, "Table 15", tipKind = QuestTipKind.RECALL, tip = "Lock in Table 15 — it speeds up percentages and time math too:", example = "15×2=30 · 15×3=45 · 15×4=60 · 15×5=75 · 15×6=90 · 15×7=105 · 15×8=120 · 15×9=135", idOverride = "q_4_8", tableRange = 15..15),
                    StageSpec("Jade Sovereign", "Chapter Boss · Arc I Finale", QuestRuleType.BOSS, Difficulty.MEDIUM, 90, 20, 84, OperationType.MIXED, 250, 355, "Chapter Boss", isBoss = true, idOverride = "q_4_9")
                )
            )
        )

        // Arc II: Memory & Tables (Chapters 5–8)

        // Chapter 5: Amber Canyon (9 Stages · Single-Table 16, 17, 18, 19 with Breathers & Full 9–20 Mix)
        addAll(
            ch(
                chapter = 5, chapterName = "Amber Canyon", arcName = ARC_2, startStageNumber = 27,
                specs = listOf(
                    StageSpec("Table 16", "Memorize the full 16 times table", QuestRuleType.SPEED, Difficulty.MEDIUM, 60, 12, 82, OperationType.MUL, 140, 200, "Table 16", tipKind = QuestTipKind.RECALL, tip = "Study all 8 facts for Table 16 — answer on sight:", example = "16×2=32 · 16×3=48 · 16×4=64 · 16×5=80 · 16×6=96 · 16×7=112 · 16×8=128 · 16×9=144", tableRange = 16..16),
                    StageSpec("Tables 9–15 Mix", "Mix & match tables 9 through 15", QuestRuleType.SPEED, Difficulty.MEDIUM, 75, 16, 83, OperationType.MUL, 145, 205, "Tables 9–15 Mix", tableRange = 9..15),
                    StageSpec("Division Breather", "Flip your tables into quick ÷", QuestRuleType.SPEED, Difficulty.MEDIUM, 75, 14, 83, OperationType.DIV, 155, 220, "Reverse Tables"),
                    StageSpec("Table 17", "Memorize the full 17 times table", QuestRuleType.SPEED, Difficulty.MEDIUM, 60, 12, 82, OperationType.MUL, 160, 225, "Table 17", tipKind = QuestTipKind.RECALL, tip = "Most students calculate 17× on the spot — memorize all 8 instead:", example = "17×2=34 · 17×3=51 · 17×4=68 · 17×5=85 · 17×6=102 · 17×7=119 · 17×8=136 · 17×9=153", tableRange = 17..17),
                    StageSpec("Canyon Crusher", "Mid-Boss · Tables 12–17 Mix", QuestRuleType.BOSS, Difficulty.MEDIUM, 90, 19, 84, OperationType.MUL, 210, 295, "Tables 12–17 Boss", isBoss = true, tableRange = 12..17),
                    StageSpec("Table 18", "Memorize the full 18 times table", QuestRuleType.SPEED, Difficulty.MEDIUM, 60, 12, 82, OperationType.MUL, 165, 235, "Table 18", tipKind = QuestTipKind.RECALL, tip = "Glance over all 8 facts for Table 18 before starting:", example = "18×2=36 · 18×3=54 · 18×4=72 · 18×5=90 · 18×6=108 · 18×7=126 · 18×8=144 · 18×9=162", tableRange = 18..18),
                    StageSpec("Canyon Mix Breather", "Quick mixed mental reset", QuestRuleType.SPEED, Difficulty.MEDIUM, 75, 16, 83, OperationType.MIXED, 175, 245, "Mixed Breather"),
                    StageSpec("Table 19", "Memorize the full 19 times table", QuestRuleType.SPEED, Difficulty.MEDIUM, 60, 12, 82, OperationType.MUL, 185, 260, "Table 19", tipKind = QuestTipKind.RECALL, tip = "Use 20×n − n at first until all 8 facts become instant recall:", example = "19×2=38 · 19×3=57 · 19×4=76 · 19×5=95 · 19×6=114 · 19×7=133 · 19×8=152 · 19×9=171", tableRange = 19..19),
                    StageSpec("Amber Titan", "Chapter Boss · Full Tables 9–20", QuestRuleType.BOSS, Difficulty.MEDIUM, 90, 20, 84, OperationType.MUL, 275, 385, "Tables 9–20 Boss", isBoss = true, tableRange = 9..20)
                )
            )
        )

        // Chapter 6: Crimson Ridge (9 Stages · Targeted Squares 11²–30² + Spaced Tables 16–20 Refresh)
        addAll(
            ch(
                chapter = 6, chapterName = "Crimson Ridge", arcName = ARC_2, startStageNumber = 36,
                specs = listOf(
                    StageSpec("Squares 11²–15²", "Pure recall on 11² through 15²", QuestRuleType.SQUARES, Difficulty.EASY, 60, 12, 83, OperationType.SQUARES, 155, 220, "Memorize 11²–15²", tipKind = QuestTipKind.RECALL, tip = "Review these 5 squares before starting — aim for instant recall:", example = "11²=121 · 12²=144 · 13²=169 · 14²=196 · 15²=225", squareRange = 11..15),
                    StageSpec("Squares 16²–20²", "Pure recall on 16² through 20²", QuestRuleType.SQUARES, Difficulty.MEDIUM, 75, 14, 83, OperationType.SQUARES, 165, 235, "Memorize 16²–20²", tipKind = QuestTipKind.RECALL, tip = "Notice 16²=256 and 17²=289 — study these 5 before hitting Start:", example = "16²=256 · 17²=289 · 18²=324 · 19²=361 · 20²=400", squareRange = 16..20),
                    StageSpec("Ending in 5", "1-second squares for 25², 35², 45²", QuestRuleType.SQUARES, Difficulty.MEDIUM, 75, 15, 84, OperationType.SQUARES, 175, 245, "Ending in 5", tipKind = QuestTipKind.SHORTCUT, tip = "Multiply the first digit by the next number up, then stick 25 at the end.", example = "25² → 2×3|25 = 625  ·  35² → 3×4|25 = 1225", drillFocus = QuestDrillFocus.SQUARES_ENDING_5),
                    StageSpec("Squares 21²–25²", "Pure recall on 21² through 25²", QuestRuleType.SQUARES, Difficulty.MEDIUM, 75, 15, 83, OperationType.SQUARES, 180, 255, "Memorize 21²–25²", tipKind = QuestTipKind.RECALL, tip = "Notice the mirror pair 21²=441 (12²=144) — commit these 5 to memory:", example = "21²=441 · 22²=484 · 23²=529 · 24²=576 · 25²=625", squareRange = 21..25),
                    StageSpec("Ridge Knight", "Mid-Boss · Squares 2²–25²", QuestRuleType.BOSS, Difficulty.MEDIUM, 90, 19, 85, OperationType.SQUARES, 235, 330, "Mid-Boss", isBoss = true, squareRange = 2..25),
                    StageSpec("Squares 26²–30²", "Pure recall on 26² through 30²", QuestRuleType.SQUARES, Difficulty.MEDIUM, 75, 15, 83, OperationType.SQUARES, 190, 270, "Memorize 26²–30²", tipKind = QuestTipKind.RECALL, tip = "Every exam topper knows up to 30² cold — memorize these final 5:", example = "26²=676 · 27²=729 · 28²=784 · 29²=841 · 30²=900", squareRange = 26..30),
                    StageSpec("Tables 16–20 Refresh", "88%+ spaced recall on 16–20 tables", QuestRuleType.PRECISION, Difficulty.MEDIUM, 75, 16, 88, OperationType.MUL, 200, 285, "Tables 16–20", tableRange = 16..20),
                    StageSpec("Square Streak 9×", "9 consecutive instant 11²–30²", QuestRuleType.COMBO, Difficulty.MEDIUM, 90, 17, 85, OperationType.SQUARES, 210, 295, "9× Streak", targetCombo = 9, squareRange = 11..30),
                    StageSpec("Crimson Warden", "Chapter Boss · Squares & Mix", QuestRuleType.BOSS, Difficulty.MEDIUM, 90, 20, 85, OperationType.MIXED, 305, 430, "Chapter Boss", isBoss = true)
                )
            )
        )

        // Chapter 7: Obsidian Cavern (9 Stages · Missing Numbers ?= Reflex + Tables 9–20 Retention)
        addAll(
            ch(
                chapter = 7, chapterName = "Obsidian Cavern", arcName = ARC_2, startStageNumber = 45,
                specs = listOf(
                    StageSpec("Missing Basics", "Find the blank in + and −", QuestRuleType.SPEED, Difficulty.EASY, 60, 11, 82, OperationType.MISSING, 175, 245, "Flip the Sign", tipKind = QuestTipKind.SHORTCUT, tip = "Move the known number to the other side by flipping + ↔ −.", example = "12 + ? = 29  →  29 − 12 = 17", drillFocus = QuestDrillFocus.MISSING_ADD_SUB),
                    StageSpec("Missing Factors", "Find the blank in × and ÷", QuestRuleType.SPEED, Difficulty.EASY, 60, 11, 82, OperationType.MISSING, 185, 260, "Table Triplets", drillFocus = QuestDrillFocus.MISSING_MUL_DIV),
                    StageSpec("Clean Blanks", "88%+ accuracy on Easy ?=", QuestRuleType.PRECISION, Difficulty.EASY, 75, 14, 88, OperationType.MISSING, 195, 275, "Accuracy 88%"),
                    StageSpec("Blank Streak 7×", "7× streak on missing numbers", QuestRuleType.COMBO, Difficulty.MEDIUM, 75, 14, 83, OperationType.MISSING, 205, 290, "7× Streak", targetCombo = 7),
                    StageSpec("Cavern Golem", "Mid-Boss · Missing Ops", QuestRuleType.BOSS, Difficulty.MEDIUM, 90, 18, 85, OperationType.MISSING, 265, 375, "Mid-Boss", isBoss = true),
                    StageSpec("Medium Blanks", "Faster Medium ?= sprint", QuestRuleType.SPEED, Difficulty.MEDIUM, 90, 18, 84, OperationType.MISSING, 215, 305, "Speed Drill"),
                    StageSpec("Tables 9–20 Streak", "8× unbroken recall across 9–20", QuestRuleType.COMBO, Difficulty.MEDIUM, 90, 18, 85, OperationType.MUL, 225, 320, "Tables 9–20", targetCombo = 8, tableRange = 9..20),
                    StageSpec("Blank Streak 9×", "9× clean Medium ?= run", QuestRuleType.COMBO, Difficulty.MEDIUM, 90, 17, 85, OperationType.MISSING, 235, 335, "9× Streak", targetCombo = 9),
                    StageSpec("Obsidian Shade", "Chapter Boss · Missing & Mix", QuestRuleType.BOSS, Difficulty.MEDIUM, 105, 22, 85, OperationType.MIXED, 335, 475, "Chapter Boss", isBoss = true)
                )
            )
        )

        // Chapter 8: Frost Spire (9 Stages · Memorize Cubes 1³–12³ & Roots)
        addAll(
            ch(
                chapter = 8, chapterName = "Frost Spire", arcName = ARC_2, startStageNumber = 54,
                specs = listOf(
                    StageSpec("Cubes 1³–6³", "Pure recall drill on 1³ through 6³", QuestRuleType.SPEED, Difficulty.EASY, 60, 12, 82, OperationType.ROOTS_CUBES, 195, 275, "Memorize 1³–6³", tipKind = QuestTipKind.RECALL, tip = "Learn these 6 cubes cold — they show up constantly in exams:", example = "1³=1 · 2³=8 · 3³=27 · 4³=64 · 5³=125 · 6³=216", cubeRange = 1..6),
                    StageSpec("Cubes 7³–12³", "Pure recall drill on 7³ through 12³", QuestRuleType.SPEED, Difficulty.MEDIUM, 75, 13, 82, OperationType.ROOTS_CUBES, 205, 290, "Memorize 7³–12³", tipKind = QuestTipKind.RECALL, tip = "Study these 6 cubes before hitting Start — recall on sight:", example = "7³=343 · 8³=512 · 9³=729 · 10³=1000 · 11³=1331 · 12³=1728", cubeRange = 7..12),
                    StageSpec("Cube Root Trick", "Instant ³√ using the last digit", QuestRuleType.SPEED, Difficulty.MEDIUM, 75, 14, 83, OperationType.ROOTS_CUBES, 215, 305, "Last-Digit Swap", tipKind = QuestTipKind.SHORTCUT, tip = "Last digit matches the cube root except 2↔8 and 3↔7.", example = "³√1728 → ends 8→2, left 1→1  ⇒  12", drillFocus = QuestDrillFocus.CUBE_ROOT_ONLY),
                    StageSpec("Cubes 1³–12³ Recall", "Rapid pure recall across all 1³–12³", QuestRuleType.SPEED, Difficulty.MEDIUM, 75, 15, 84, OperationType.ROOTS_CUBES, 225, 320, "Cubes 1³–12³", cubeRange = 1..12),
                    StageSpec("Frost Yeti", "Mid-Boss · Roots & Cubes", QuestRuleType.BOSS, Difficulty.MEDIUM, 90, 18, 85, OperationType.ROOTS_CUBES, 295, 420, "Mid-Boss", isBoss = true),
                    StageSpec("Root Accuracy 89%", "89%+ on Medium √ and ³√", QuestRuleType.PRECISION, Difficulty.MEDIUM, 90, 17, 89, OperationType.ROOTS_CUBES, 235, 335, "Accuracy 89%"),
                    StageSpec("Root Streak 8×", "8× unbroken streak on √ / ³√", QuestRuleType.COMBO, Difficulty.MEDIUM, 90, 17, 85, OperationType.ROOTS_CUBES, 245, 350, "8× Streak", targetCombo = 8),
                    StageSpec("Memory Mix", "Test tables, squares & roots together", QuestRuleType.SPEED, Difficulty.MEDIUM, 105, 22, 85, OperationType.MIXED, 260, 370, "Mixed Recall"),
                    StageSpec("Frost Monarch", "Chapter Boss · Arc II Finale", QuestRuleType.BOSS, Difficulty.MEDIUM, 120, 25, 86, OperationType.MIXED, 375, 530, "Chapter Boss", isBoss = true)
                )
            )
        )

        // Arc III: Speed & Accuracy (Chapters 9–12)

        // Chapter 9: Volt Harbor (9 Stages · 2-Step Chains Speed)
        addAll(
            ch(
                chapter = 9, chapterName = "Volt Harbor", arcName = ARC_3, startStageNumber = 63,
                specs = listOf(
                    StageSpec("Chain Warmup", "Solve 2-step expressions cleanly", QuestRuleType.SPEED, Difficulty.EASY, 60, 11, 82, OperationType.CHAINS, 220, 315, "Multiply First", tipKind = QuestTipKind.SHORTCUT, tip = "Do ×, ÷, or brackets first, keep that one result, then add or subtract.", example = "4 × 6 + 7  →  24 + 7 = 31"),
                    StageSpec("Bracket Flow", "Practice (a ± b) × c smoothly", QuestRuleType.SPEED, Difficulty.EASY, 75, 13, 83, OperationType.CHAINS, 230, 330, "Speed Drill", drillFocus = QuestDrillFocus.CHAIN_BRACKETS),
                    StageSpec("Chain Accuracy", "88%+ on Easy 2-step chains", QuestRuleType.PRECISION, Difficulty.EASY, 75, 13, 88, OperationType.CHAINS, 240, 340, "Accuracy 88%"),
                    StageSpec("Medium Chains", "Step up to Medium 2-step speed", QuestRuleType.SPEED, Difficulty.MEDIUM, 90, 17, 84, OperationType.CHAINS, 250, 355, "Speed Drill"),
                    StageSpec("Harbor Kraken", "Mid-Boss · 2-Step Chains", QuestRuleType.BOSS, Difficulty.MEDIUM, 90, 18, 85, OperationType.CHAINS, 325, 460, "Mid-Boss", isBoss = true),
                    StageSpec("Chain Streak 8×", "8× clean Medium chain streak", QuestRuleType.COMBO, Difficulty.MEDIUM, 90, 17, 84, OperationType.CHAINS, 265, 375, "8× Streak", targetCombo = 8),
                    StageSpec("Zero-Slip Chains", "89%+ precision on Medium chains", QuestRuleType.PRECISION, Difficulty.MEDIUM, 90, 17, 89, OperationType.CHAINS, 275, 390, "Accuracy 89%"),
                    StageSpec("2-Min Chain Run", "120s steady 2-step endurance", QuestRuleType.SPEED, Difficulty.MEDIUM, 120, 23, 85, OperationType.CHAINS, 290, 410, "2-Min Stamina"),
                    StageSpec("Volt Captain", "Chapter Boss · Chains & Mix", QuestRuleType.BOSS, Difficulty.MEDIUM, 120, 26, 86, OperationType.MIXED, 410, 585, "Chapter Boss", isBoss = true)
                )
            )
        )

        // Chapter 10: Prism Peak (9 Stages · First Hard Chapter & Base-50 Squares)
        addAll(
            ch(
                chapter = 10, chapterName = "Prism Peak", arcName = ARC_3, startStageNumber = 72,
                specs = listOf(
                    StageSpec("Hard + Warmup", "First Hard addition sprint", QuestRuleType.SPEED, Difficulty.HARD, 90, 16, 83, OperationType.ADD, 255, 360, "Hard Speed"),
                    StageSpec("Hard − Warmup", "First Hard subtraction sprint", QuestRuleType.SPEED, Difficulty.HARD, 90, 15, 83, OperationType.SUB, 265, 375, "Hard Speed"),
                    StageSpec("Hard × Warmup", "Bigger 2×1 products at speed", QuestRuleType.SPEED, Difficulty.HARD, 90, 15, 83, OperationType.MUL, 275, 390, "Hard Speed"),
                    StageSpec("Hard ÷ Warmup", "Clean Hard exact divisions", QuestRuleType.SPEED, Difficulty.HARD, 90, 15, 84, OperationType.DIV, 290, 410, "Chunk 10× / 20×", tipKind = QuestTipKind.SHORTCUT, tip = "Pull out a clean 10× or 20× chunk first, then divide the small leftover.", example = "238 ÷ 14  →  140 (10×) + 98 (7×) = 17"),
                    StageSpec("Prism Sentinel", "Mid-Boss · First Hard Boss", QuestRuleType.BOSS, Difficulty.HARD, 120, 22, 85, OperationType.MIXED, 370, 525, "Mid-Boss", isBoss = true),
                    StageSpec("Base-50 Squares", "Instant squares from 41²–50²", QuestRuleType.SQUARES, Difficulty.HARD, 90, 16, 84, OperationType.SQUARES, 305, 435, "Base-50 Trick", tipKind = QuestTipKind.SHORTCUT, tip = "For numbers near 50: subtract the gap from 25, then attach gap².", example = "48² (gap 2) → 25−2 = 23, 2²=04 ⇒ 2304", squareRange = 41..50),
                    StageSpec("Hard Percentages", "Faster Hard % sprints", QuestRuleType.SPEED, Difficulty.HARD, 90, 15, 84, OperationType.PERCENT, 320, 455, "Hard Speed"),
                    StageSpec("Hard Streak 9×", "Hold a 9× streak on Hard Mix", QuestRuleType.COMBO, Difficulty.HARD, 120, 21, 85, OperationType.MIXED, 335, 475, "9× Streak", targetCombo = 9),
                    StageSpec("Prism Archon", "Chapter Boss · Hard Graduation", QuestRuleType.BOSS, Difficulty.HARD, 120, 24, 86, OperationType.MIXED, 465, 660, "Chapter Boss", isBoss = true)
                )
            )
        )

        // Chapter 11: Solar Bastion (9 Stages · Hard Precision & Fever Discipline)
        addAll(
            ch(
                chapter = 11, chapterName = "Solar Bastion", arcName = ARC_3, startStageNumber = 81,
                specs = listOf(
                    StageSpec("Sniper 89% · +", "89%+ accuracy on Hard +", QuestRuleType.PRECISION, Difficulty.HARD, 90, 16, 89, OperationType.ADD, 295, 420, "Accuracy 89%"),
                    StageSpec("Sniper 89% · −", "89%+ accuracy on Hard −", QuestRuleType.PRECISION, Difficulty.HARD, 90, 15, 89, OperationType.SUB, 310, 440, "Accuracy 89%"),
                    StageSpec("Fever Run 9×", "9× unbroken streak on Hard ×", QuestRuleType.COMBO, Difficulty.HARD, 120, 20, 86, OperationType.MUL, 325, 460, "9× Streak", targetCombo = 9),
                    StageSpec("Sniper 89% · ÷", "89%+ accuracy on Hard ÷", QuestRuleType.PRECISION, Difficulty.HARD, 90, 15, 89, OperationType.DIV, 340, 480, "Accuracy 89%"),
                    StageSpec("Solar Paladin", "Mid-Boss · 88% Precision", QuestRuleType.BOSS, Difficulty.HARD, 120, 22, 88, OperationType.MIXED, 425, 605, "Mid-Boss", isBoss = true),
                    StageSpec("Fever Run 10×", "10× unbroken streak on Hard Mix", QuestRuleType.COMBO, Difficulty.HARD, 120, 21, 86, OperationType.MIXED, 355, 505, "10× Streak", targetCombo = 10),
                    StageSpec("Sniper 90% · %", "90%+ accuracy on Hard %", QuestRuleType.PRECISION, Difficulty.HARD, 90, 15, 90, OperationType.PERCENT, 370, 525, "Accuracy 90%"),
                    StageSpec("Hyper-Fever 13×", "Hit a 13× streak on Medium Mix", QuestRuleType.COMBO, Difficulty.MEDIUM, 120, 24, 86, OperationType.MIXED, 390, 555, "13× Streak", targetCombo = 13),
                    StageSpec("Solar Commander", "Chapter Boss · High-Accuracy Hard", QuestRuleType.BOSS, Difficulty.HARD, 120, 24, 87, OperationType.MIXED, 530, 755, "Chapter Boss", isBoss = true)
                )
            )
        )

        // Chapter 12: Horizon Citadel (9 Stages · Hard Volume & 3-Min Stamina)
        addAll(
            ch(
                chapter = 12, chapterName = "Horizon Citadel", arcName = ARC_3, startStageNumber = 90,
                specs = listOf(
                    StageSpec("3-Digit Sprint", "Fast Hard 3-digit sums", QuestRuleType.SPEED, Difficulty.HARD, 120, 22, 86, OperationType.ADD, 345, 490, "Speed Drill"),
                    StageSpec("3-Digit Gaps", "Fast Hard 3-digit subtractions", QuestRuleType.SPEED, Difficulty.HARD, 120, 21, 86, OperationType.SUB, 360, 510, "Speed Drill"),
                    StageSpec("Hard Tables Blitz", "High-tempo Hard multiplication", QuestRuleType.SPEED, Difficulty.HARD, 120, 21, 86, OperationType.MUL, 375, 535, "Speed Drill"),
                    StageSpec("3-Min Addition", "180s nonstop Hard + stamina", QuestRuleType.SPEED, Difficulty.HARD, 180, 33, 86, OperationType.ADD, 395, 560, "3-Min Stamina"),
                    StageSpec("Citadel Guardian", "Mid-Boss · 2.5-Min Hard", QuestRuleType.BOSS, Difficulty.HARD, 150, 28, 87, OperationType.MIXED, 495, 705, "Mid-Boss", isBoss = true),
                    StageSpec("3-Min Subtraction", "180s nonstop Hard − stamina", QuestRuleType.SPEED, Difficulty.HARD, 180, 32, 86, OperationType.SUB, 415, 590, "3-Min Stamina"),
                    StageSpec("Zero-Tilt 90%", "90%+ accuracy under Hard speed", QuestRuleType.PRECISION, Difficulty.HARD, 120, 21, 90, OperationType.MIXED, 435, 615, "Accuracy 90%"),
                    StageSpec("3-Min Mixed Run", "180s full Hard endurance sprint", QuestRuleType.SPEED, Difficulty.HARD, 180, 34, 86, OperationType.MIXED, 455, 645, "3-Min Stamina"),
                    StageSpec("Horizon Emperor", "Chapter Boss · Arc III Finale", QuestRuleType.BOSS, Difficulty.HARD, 150, 30, 87, OperationType.MIXED, 610, 865, "Chapter Boss", isBoss = true)
                )
            )
        )

        // Arc IV: Exam Pace (Chapters 13–16)

        // Chapter 13: Nimbus Spire (9 Stages · 2×2 Multiply, Big ÷ & Exam %)
        addAll(
            ch(
                chapter = 13, chapterName = "Nimbus Spire", arcName = ARC_4, startStageNumber = 99,
                specs = listOf(
                    StageSpec("Fast 2×1 Drill", "High-speed Hard multiplication", QuestRuleType.SPEED, Difficulty.HARD, 120, 22, 86, OperationType.MUL, 410, 580, "Speed Drill"),
                    StageSpec("First 2×2 Products", "Step up to Expert 2×2", QuestRuleType.SPEED, Difficulty.EXPERT, 120, 14, 85, OperationType.MUL, 440, 625, "Round & Adjust", tipKind = QuestTipKind.SHORTCUT, tip = "Round one number to the nearest ten, multiply, then add or subtract the gap.", example = "28 × 17  →  30×17 (510) − 2×17 (34) = 476"),
                    StageSpec("Exam % Eighths", "Memorize 12.5%, 37.5%, 62.5%", QuestRuleType.SPEED, Difficulty.HARD, 120, 18, 86, OperationType.PERCENT, 465, 660, "Eighths Recall", tipKind = QuestTipKind.RECALL, tip = "Classic CAT/SSC exam fractions — spot them instantly:", example = "12.5% = ⅛ · 37.5% = ⅜ · 62.5% = ⅝ · 87.5% = ⅞", drillFocus = QuestDrillFocus.PERCENT_EIGHTHS),
                    StageSpec("Big Divisions", "89%+ on larger Hard divisions", QuestRuleType.PRECISION, Difficulty.HARD, 120, 19, 89, OperationType.DIV, 490, 695, "Accuracy 89%"),
                    StageSpec("Nimbus Duelist", "Mid-Boss · Expert Products", QuestRuleType.BOSS, Difficulty.EXPERT, 120, 16, 86, OperationType.MUL, 595, 845, "Mid-Boss", isBoss = true),
                    StageSpec("Expert % Streak", "9× streak on Expert %", QuestRuleType.COMBO, Difficulty.EXPERT, 120, 16, 86, OperationType.PERCENT, 515, 730, "9× Streak", targetCombo = 9),
                    StageSpec("Expert ÷ Sniper", "89%+ accuracy on Expert ÷", QuestRuleType.PRECISION, Difficulty.EXPERT, 120, 16, 89, OperationType.DIV, 540, 765, "Accuracy 89%"),
                    StageSpec("3-Min Quant Pace", "180s high-volume Hard sprint", QuestRuleType.SPEED, Difficulty.HARD, 180, 34, 87, OperationType.MIXED, 565, 800, "3-Min Stamina"),
                    StageSpec("Nimbus Emperor", "Chapter Boss · Exam Speed", QuestRuleType.BOSS, Difficulty.EXPERT, 150, 26, 87, OperationType.MIXED, 735, 1045, "Chapter Boss", isBoss = true)
                )
            )
        )

        // Chapter 14: Emerald Vault (9 Stages · Full 1²–50² & Cubes 13³–20³)
        addAll(
            ch(
                chapter = 14, chapterName = "Emerald Vault", arcName = ARC_4, startStageNumber = 108,
                specs = listOf(
                    StageSpec("Squares 31²–40²", "Pure recall on 31² through 40²", QuestRuleType.SQUARES, Difficulty.EXPERT, 120, 18, 85, OperationType.SQUARES, 470, 665, "Memorize 31²–40²", tipKind = QuestTipKind.RECALL, tip = "Complete the 31²–40² band:", example = "31²=961 · 32²=1024 · 33²=1089 · 34²=1156 · 35²=1225 · 36²=1296 · 37²=1369 · 38²=1444 · 39²=1521 · 40²=1600", squareRange = 31..40),
                    StageSpec("Full 50² Sprint", "Fast recall across 1²–50²", QuestRuleType.SQUARES, Difficulty.EXPERT, 120, 19, 86, OperationType.SQUARES, 495, 700, "Squares Recall"),
                    StageSpec("Cubes 13³–16³", "Pure recall drill on 13³ through 16³", QuestRuleType.SPEED, Difficulty.HARD, 90, 14, 85, OperationType.ROOTS_CUBES, 520, 735, "Memorize 13³–16³", tipKind = QuestTipKind.RECALL, tip = "Lock these 4 upper cubes into reflex memory:", example = "13³=2197 · 14³=2744 · 15³=3375 · 16³=4096", cubeRange = 13..16),
                    StageSpec("Cubes 17³–20³", "Pure recall drill on 17³ through 20³", QuestRuleType.SPEED, Difficulty.EXPERT, 90, 14, 85, OperationType.ROOTS_CUBES, 545, 775, "Memorize 17³–20³", tipKind = QuestTipKind.RECALL, tip = "Finish the 1³–20³ cube bank — commit these final 4 anchors:", example = "17³=4913 · 18³=5832 · 19³=6859 · 20³=8000", cubeRange = 17..20),
                    StageSpec("Vault Guardian", "Mid-Boss · Squares 1²–50²", QuestRuleType.BOSS, Difficulty.EXPERT, 120, 20, 87, OperationType.SQUARES, 655, 930, "Mid-Boss", isBoss = true),
                    StageSpec("Cubes 1³–20³ Blitz", "Full 1³–20³ pure cube recall sprint", QuestRuleType.SPEED, Difficulty.EXPERT, 120, 19, 86, OperationType.ROOTS_CUBES, 575, 815, "Cubes 1³–20³", cubeRange = 1..20),
                    StageSpec("Root Sniper 90%", "90%+ accuracy on Expert roots", QuestRuleType.PRECISION, Difficulty.EXPERT, 120, 17, 90, OperationType.ROOTS_CUBES, 600, 850, "Accuracy 90%"),
                    StageSpec("Square Streak 11×", "11× unbroken Expert squares", QuestRuleType.COMBO, Difficulty.EXPERT, 150, 21, 87, OperationType.SQUARES, 630, 895, "11× Streak", targetCombo = 11),
                    StageSpec("Emerald Monarch", "Chapter Boss · Recall Mastery", QuestRuleType.BOSS, Difficulty.EXPERT, 150, 26, 87, OperationType.MIXED, 810, 1150, "Chapter Boss", isBoss = true)
                )
            )
        )

        // Chapter 15: Titan Quarry (9 Stages · Hard -> Expert Algebra & Chains)
        addAll(
            ch(
                chapter = 15, chapterName = "Titan Quarry", arcName = ARC_4, startStageNumber = 117,
                specs = listOf(
                    StageSpec("Hard Blanks Sprint", "Fast Hard missing ?= drill", QuestRuleType.SPEED, Difficulty.HARD, 120, 20, 86, OperationType.MISSING, 520, 735, "Speed Drill"),
                    StageSpec("Expert Blanks 89%", "89%+ on Expert missing ?=", QuestRuleType.PRECISION, Difficulty.EXPERT, 120, 17, 89, OperationType.MISSING, 550, 780, "Accuracy 89%"),
                    StageSpec("Chain Streak 9×", "9× streak on Hard chains", QuestRuleType.COMBO, Difficulty.HARD, 120, 18, 87, OperationType.CHAINS, 575, 815, "9× Streak", targetCombo = 9),
                    StageSpec("Expert Chains", "Fast Expert 2-step expressions", QuestRuleType.SPEED, Difficulty.EXPERT, 120, 16, 86, OperationType.CHAINS, 605, 860, "Speed Drill"),
                    StageSpec("Quarry Golem", "Mid-Boss · Expert Chains", QuestRuleType.BOSS, Difficulty.EXPERT, 120, 17, 87, OperationType.CHAINS, 715, 1015, "Mid-Boss", isBoss = true),
                    StageSpec("Expert % Sniper", "89%+ accuracy on Expert %", QuestRuleType.PRECISION, Difficulty.EXPERT, 120, 16, 89, OperationType.PERCENT, 635, 900, "Accuracy 89%"),
                    StageSpec("Big Sums Sprint", "Fast Expert addition drill", QuestRuleType.SPEED, Difficulty.EXPERT, 120, 20, 87, OperationType.ADD, 665, 945, "Speed Drill"),
                    StageSpec("3-Min All-Ops", "180s Expert mixed endurance", QuestRuleType.SPEED, Difficulty.EXPERT, 180, 30, 87, OperationType.MIXED, 700, 995, "3-Min Stamina"),
                    StageSpec("Titan Sovereign", "Chapter Boss · All-9-Ops", QuestRuleType.BOSS, Difficulty.EXPERT, 180, 32, 88, OperationType.MIXED, 885, 1255, "Chapter Boss", isBoss = true)
                )
            )
        )

        // Chapter 16: Nova Summit (9 Stages · Expert Readiness & 5-Min Marathon)
        addAll(
            ch(
                chapter = 16, chapterName = "Nova Summit", arcName = ARC_4, startStageNumber = 126,
                specs = listOf(
                    StageSpec("Nova Sums", "High-tempo Expert addition", QuestRuleType.SPEED, Difficulty.EXPERT, 120, 20, 87, OperationType.ADD, 575, 815, "Speed Drill"),
                    StageSpec("5-Min Marathon", "Full 5-minute Hard endurance", QuestRuleType.SPEED, Difficulty.HARD, 300, 52, 86, OperationType.MIXED, 635, 900, "5-Min Stamina"),
                    StageSpec("Unbroken 9×", "9× streak on Expert Mix", QuestRuleType.COMBO, Difficulty.EXPERT, 120, 18, 87, OperationType.MIXED, 655, 930, "9× Streak", targetCombo = 9),
                    StageSpec("Nova Subtracts", "89%+ on Expert subtraction", QuestRuleType.PRECISION, Difficulty.EXPERT, 120, 18, 89, OperationType.SUB, 680, 965, "Accuracy 89%"),
                    StageSpec("Apex Singularity", "Mid-Boss · 3-Min Expert Mix", QuestRuleType.BOSS, Difficulty.EXPERT, 180, 31, 88, OperationType.MIXED, 815, 1155, "Mid-Boss", isBoss = true),
                    StageSpec("Nova Products", "Rapid Expert 2×2 sprint", QuestRuleType.SPEED, Difficulty.EXPERT, 120, 16, 86, OperationType.MUL, 705, 1000, "Speed Drill"),
                    StageSpec("Nova Quotients", "89%+ on Expert division", QuestRuleType.PRECISION, Difficulty.EXPERT, 120, 17, 89, OperationType.DIV, 735, 1045, "Accuracy 89%"),
                    StageSpec("Fever Push 11×", "11× Expert mixed streak", QuestRuleType.COMBO, Difficulty.EXPERT, 150, 23, 87, OperationType.MIXED, 770, 1095, "11× Streak", targetCombo = 11),
                    StageSpec("Nova Warden", "Chapter Boss · Arc IV Finale", QuestRuleType.BOSS, Difficulty.EXPERT, 180, 33, 88, OperationType.MIXED, 955, 1355, "Chapter Boss", isBoss = true)
                )
            )
        )

        // Arc V: Pro Gauntlet (Chapters 17–20)

        // Chapter 17: Eclipse Keep (9 Stages · Expert Stamina & Hyper-Fever)
        addAll(
            ch(
                chapter = 17, chapterName = "Eclipse Keep", arcName = ARC_5, startStageNumber = 135,
                specs = listOf(
                    StageSpec("3-Min Sums", "180s Expert addition pace", QuestRuleType.SPEED, Difficulty.EXPERT, 180, 30, 87, OperationType.ADD, 640, 910, "3-Min Stamina"),
                    StageSpec("3-Min Subtracts", "90%+ across 180s Expert −", QuestRuleType.PRECISION, Difficulty.EXPERT, 180, 28, 90, OperationType.SUB, 675, 960, "Accuracy 90%"),
                    StageSpec("Streak 9× · ×", "9× streak on Expert ×", QuestRuleType.COMBO, Difficulty.EXPERT, 150, 19, 87, OperationType.MUL, 705, 1005, "9× Streak", targetCombo = 9),
                    StageSpec("3-Min Chains", "180s Expert 2-step focus", QuestRuleType.SPEED, Difficulty.EXPERT, 180, 24, 87, OperationType.CHAINS, 740, 1050, "3-Min Stamina"),
                    StageSpec("Eclipse Sentinel", "Mid-Boss · 3-Min Expert", QuestRuleType.BOSS, Difficulty.EXPERT, 180, 32, 88, OperationType.MIXED, 890, 1265, "Mid-Boss", isBoss = true),
                    StageSpec("Hyper-Fever 11×", "11× streak on Expert Mix", QuestRuleType.COMBO, Difficulty.EXPERT, 150, 24, 88, OperationType.MIXED, 775, 1100, "11× Streak", targetCombo = 11),
                    StageSpec("3-Min Precision", "90%+ over 180s Expert Mix", QuestRuleType.PRECISION, Difficulty.EXPERT, 180, 30, 90, OperationType.MIXED, 810, 1150, "Accuracy 90%"),
                    StageSpec("4-Min Crucible", "240s nonstop Expert sprint", QuestRuleType.SPEED, Difficulty.EXPERT, 240, 41, 88, OperationType.MIXED, 850, 1210, "4-Min Stamina"),
                    StageSpec("Eclipse Lord", "Chapter Boss · Stamina Peak", QuestRuleType.BOSS, Difficulty.EXPERT, 180, 34, 88, OperationType.MIXED, 1040, 1480, "Chapter Boss", isBoss = true)
                )
            )
        )

        // Chapter 18: Mirage Observatory (9 Stages · Expert Missing & Chains)
        addAll(
            ch(
                chapter = 18, chapterName = "Mirage Observatory", arcName = ARC_5, startStageNumber = 144,
                specs = listOf(
                    StageSpec("Expert Blanks", "Fast Expert missing +/−/×/÷", QuestRuleType.SPEED, Difficulty.EXPERT, 120, 18, 88, OperationType.MISSING, 700, 995, "Speed Drill"),
                    StageSpec("Blanks 91%", "91%+ on Expert missing ?=", QuestRuleType.PRECISION, Difficulty.EXPERT, 120, 17, 91, OperationType.MISSING, 735, 1045, "Accuracy 91%"),
                    StageSpec("Blanks Streak 10×", "10× streak on Expert ?=", QuestRuleType.COMBO, Difficulty.EXPERT, 150, 21, 88, OperationType.MISSING, 770, 1095, "10× Streak", targetCombo = 10),
                    StageSpec("Rapid Chains", "Fast Expert 2-step drill", QuestRuleType.SPEED, Difficulty.EXPERT, 120, 17, 88, OperationType.CHAINS, 805, 1145, "Speed Drill"),
                    StageSpec("Observatory Seer", "Mid-Boss · Expert Algebra", QuestRuleType.BOSS, Difficulty.EXPERT, 150, 22, 88, OperationType.MISSING, 950, 1350, "Mid-Boss", isBoss = true),
                    StageSpec("Chains 91%", "91%+ on Expert 2-step chains", QuestRuleType.PRECISION, Difficulty.EXPERT, 120, 16, 91, OperationType.CHAINS, 840, 1195, "Accuracy 91%"),
                    StageSpec("Blanks Fever 11×", "11× streak on Expert ?=", QuestRuleType.COMBO, Difficulty.EXPERT, 150, 22, 88, OperationType.MISSING, 880, 1250, "11× Streak", targetCombo = 11),
                    StageSpec("3-Min Chains", "180s Expert chain endurance", QuestRuleType.SPEED, Difficulty.EXPERT, 180, 25, 88, OperationType.CHAINS, 920, 1310, "3-Min Stamina"),
                    StageSpec("Mirage Astronomer", "Chapter Boss · Expert Flow", QuestRuleType.BOSS, Difficulty.EXPERT, 180, 34, 89, OperationType.MIXED, 1120, 1590, "Chapter Boss", isBoss = true)
                )
            )
        )

        // Chapter 19: Singularity Gate (9 Stages · Pro Precision & 12× Streak)
        addAll(
            ch(
                chapter = 19, chapterName = "Singularity Gate", arcName = ARC_5, startStageNumber = 153,
                specs = listOf(
                    StageSpec("91% Addition", "Expert addition at 91%+", QuestRuleType.PRECISION, Difficulty.EXPERT, 120, 20, 91, OperationType.ADD, 770, 1095, "Accuracy 91%"),
                    StageSpec("91% Subtraction", "Expert subtraction at 91%+", QuestRuleType.PRECISION, Difficulty.EXPERT, 120, 19, 91, OperationType.SUB, 805, 1145, "Accuracy 91%"),
                    StageSpec("2×2 Speed Run", "High-tempo Expert 2×2", QuestRuleType.SPEED, Difficulty.EXPERT, 120, 17, 88, OperationType.MUL, 845, 1200, "Speed Drill"),
                    StageSpec("91% Division", "Expert exact division at 91%+", QuestRuleType.PRECISION, Difficulty.EXPERT, 120, 17, 91, OperationType.DIV, 880, 1250, "Accuracy 91%"),
                    StageSpec("Gate Herald", "Mid-Boss · 90% Gate", QuestRuleType.BOSS, Difficulty.EXPERT, 150, 27, 90, OperationType.MIXED, 1040, 1480, "Mid-Boss", isBoss = true),
                    StageSpec("91% Percentages", "Expert % precision at 91%+", QuestRuleType.PRECISION, Difficulty.EXPERT, 120, 17, 91, OperationType.PERCENT, 920, 1310, "Accuracy 91%"),
                    StageSpec("Unbroken 12×", "12× clean streak on Expert Mix", QuestRuleType.COMBO, Difficulty.EXPERT, 150, 24, 89, OperationType.MIXED, 965, 1370, "12× Streak", targetCombo = 12),
                    StageSpec("4-Min Pro Push", "240s high-volume Expert run", QuestRuleType.SPEED, Difficulty.EXPERT, 240, 42, 89, OperationType.MIXED, 1020, 1450, "4-Min Stamina"),
                    StageSpec("Singularity Arbiter", "Chapter Boss · Final Gate", QuestRuleType.BOSS, Difficulty.EXPERT, 180, 35, 90, OperationType.MIXED, 1240, 1765, "Chapter Boss", isBoss = true)
                )
            )
        )

        // Chapter 20: Astral Crown (9 Stages · Grandmaster Finale)
        addAll(
            ch(
                chapter = 20, chapterName = "Astral Crown", arcName = ARC_5, startStageNumber = 162,
                specs = listOf(
                    StageSpec("Crown Sums", "Top-speed Expert addition", QuestRuleType.SPEED, Difficulty.EXPERT, 120, 21, 89, OperationType.ADD, 850, 1210, "Pro Speed"),
                    StageSpec("Crown Gaps 11×", "11× streak on Expert −", QuestRuleType.COMBO, Difficulty.EXPERT, 150, 23, 89, OperationType.SUB, 895, 1270, "11× Streak", targetCombo = 11),
                    StageSpec("Crown Products", "91%+ Expert 2×2 trial", QuestRuleType.PRECISION, Difficulty.EXPERT, 150, 20, 91, OperationType.MUL, 940, 1335, "Accuracy 91%"),
                    StageSpec("Crown Quotients", "Top-speed Expert division", QuestRuleType.SPEED, Difficulty.EXPERT, 150, 21, 89, OperationType.DIV, 985, 1400, "Pro Speed"),
                    StageSpec("Crown Herald", "Mid-Boss · Pro Gauntlet", QuestRuleType.BOSS, Difficulty.EXPERT, 180, 35, 90, OperationType.MIXED, 1160, 1650, "Mid-Boss", isBoss = true),
                    StageSpec("Crown Squares 11×", "11× streak across 1²–50²", QuestRuleType.COMBO, Difficulty.EXPERT, 150, 22, 89, OperationType.SQUARES, 1030, 1465, "11× Streak", targetCombo = 11),
                    StageSpec("Crown Roots 91%", "91%+ on Expert √ & ³√", QuestRuleType.PRECISION, Difficulty.EXPERT, 150, 21, 91, OperationType.ROOTS_CUBES, 1085, 1540, "Accuracy 91%"),
                    StageSpec("5-Min Olympiad", "Full 5-minute Expert marathon", QuestRuleType.SPEED, Difficulty.EXPERT, 300, 52, 89, OperationType.MIXED, 1180, 1680, "5-Min Stamina"),
                    StageSpec("Omega Potato", "Final Boss · All 9 Operations", QuestRuleType.BOSS, Difficulty.EXPERT, 240, 44, 90, OperationType.MIXED, 1600, 2300, "Final Boss", isBoss = true)
                )
            )
        )
    }

    /**
     * 20 Chapter Milestone Chests.
     * Ch 1–4 keep legacy IDs (chest_c1..chest_c4) and 8★ threshold so existing players never lose progress.
     */
    val chests: List<ChapterChest> = listOf(
        ChapterChest("chest_c1", 1, "Spark Valley Chest", 8, 150, 250, rewardGems = 10),
        ChapterChest("chest_c2", 2, "Cloud Foundry Chest", 8, 200, 400, rewardGems = 10),
        ChapterChest("chest_c3", 3, "Cobalt Forge Chest", 8, 240, 500, rewardGems = 10),
        ChapterChest("chest_c4", 4, "Jade Basin Chest", 8, 280, 580, rewardGems = 10),
        ChapterChest("chest_c5", 5, "Amber Canyon Chest", 16, 320, 680, rewardGems = 10),
        ChapterChest("chest_c6", 6, "Crimson Ridge Chest", 16, 360, 780, rewardGems = 10),
        ChapterChest("chest_c7", 7, "Obsidian Cavern Chest", 16, 400, 880, rewardGems = 10),
        ChapterChest("chest_c8", 8, "Frost Spire Chest", 16, 440, 980, rewardGems = 10),
        ChapterChest("chest_c9", 9, "Volt Harbor Chest", 16, 480, 1100, rewardGems = 10),
        ChapterChest("chest_c10", 10, "Prism Peak Chest", 16, 520, 1240, rewardGems = 10),
        ChapterChest("chest_c11", 11, "Solar Bastion Chest", 16, 560, 1400, rewardGems = 10),
        ChapterChest("chest_c12", 12, "Horizon Citadel Chest", 16, 600, 1560, rewardGems = 10),
        ChapterChest("chest_c13", 13, "Nimbus Spire Chest", 16, 650, 1740, rewardGems = 10),
        ChapterChest("chest_c14", 14, "Emerald Vault Chest", 16, 700, 1920, rewardGems = 10),
        ChapterChest("chest_c15", 15, "Titan Quarry Chest", 16, 750, 2120, rewardGems = 10),
        ChapterChest("chest_c16", 16, "Nova Summit Chest", 16, 800, 2340, rewardGems = 10),
        ChapterChest("chest_c17", 17, "Eclipse Keep Chest", 16, 850, 2580, rewardGems = 10),
        ChapterChest("chest_c18", 18, "Mirage Observatory Chest", 16, 900, 2840, rewardGems = 10),
        ChapterChest("chest_c19", 19, "Singularity Gate Chest", 16, 950, 3140, rewardGems = 10),
        ChapterChest("chest_c20", 20, "Astral Crown Vault", 18, 1200, 4000, rewardGems = 15)
    )
}
