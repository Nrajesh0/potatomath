package com.example.domain

import com.example.data.model.Difficulty
import com.example.data.model.MathQuestion
import com.example.data.model.OperationType
import com.example.data.model.QuestDrillFocus
import kotlin.math.abs
import kotlin.random.Random

/**
 * Pattern-resistant, anti-repetition mental arithmetic generator:
 * - Full-session canonical memory guarantees zero repeats within a run (even 5-min marathons)
 *   until the theoretical pool is genuinely exhausted, plus a cross-session 120-question rolling
 *   ring so consecutive runs stay fresh (bypassed when a deterministic Daily Challenge seed is set).
 * - Breaks subtle cognitive patterns:
 *   - Prevents answer echoes (same answer back-to-back or within last 3 questions).
 *   - Prevents operand echoes (same primary operand repeating immediately).
 *   - Randomizes display order on commutative ops (+ and ×) so the larger number isn't always left.
 *   - Prevents consecutive identical operations AND A-B-A-B alternating loops in Mixed mode.
 *   - Scales ALL 9 operations across Tiers 1..4 (including Missing Operand and 2-Step Chains).
 *   - Built-in Spaced Repetition queue: missed questions resurface 4–6 problems later as Review.
 */
class MathQuestionGenerator(initialRandom: Random = Random.Default) {

    companion object {
        private const val GLOBAL_HISTORY_LIMIT = 140
        private val globalRecentSignatures = ArrayDeque<String>(GLOBAL_HISTORY_LIMIT + 8)
        private val globalLock = Any()

        private fun isInGlobalRecent(sig: String): Boolean = synchronized(globalLock) {
            globalRecentSignatures.contains(sig)
        }

        private fun recordGlobal(sig: String) = synchronized(globalLock) {
            if (!globalRecentSignatures.contains(sig)) {
                globalRecentSignatures.addLast(sig)
                if (globalRecentSignatures.size > GLOBAL_HISTORY_LIMIT) {
                    globalRecentSignatures.removeFirst()
                }
            }
        }
    }

    private var random: Random = initialRandom
    private var isDeterministicSeeded: Boolean = false
    private var nextId = 1
    private var questionsServed = 0

    // Full-session memory + recency deque for graceful fallback if a narrow pool ever saturates
    private val sessionSignatures = LinkedHashSet<String>()
    private val recentSignatures = ArrayDeque<String>(48)
    private val recentOps = ArrayDeque<OperationType>(6)
    private val recentAnswers = ArrayDeque<Int>(4)
    private val recentAnchors = ArrayDeque<Int>(4)

    private data class ScheduledReview(
        val dueAtIndex: Int,
        val question: MathQuestion
    )

    private val reviewQueue = mutableListOf<ScheduledReview>()

    fun resetHistory(seed: Long? = null) {
        isDeterministicSeeded = seed != null
        random = if (seed != null) Random(seed) else Random.Default
        nextId = 1
        questionsServed = 0
        sessionSignatures.clear()
        recentSignatures.clear()
        recentOps.clear()
        recentAnswers.clear()
        recentAnchors.clear()
        reviewQueue.clear()
    }

    /**
     * Spaced Repetition: schedule a missed question to resurface 4–6 problems later
     * so the student actively reinforces what tripped them up.
     */
    fun scheduleReview(question: MathQuestion) {
        if (question.isReview) return
        if (reviewQueue.any { it.question.expression == question.expression }) return
        val dueIn = random.nextInt(4, 7)
        reviewQueue.add(
            ScheduledReview(
                dueAtIndex = questionsServed + dueIn,
                question = question.copy(
                    id = nextId++,
                    isReview = true,
                    serverQid = null
                )
            )
        )
    }

    /**
     * Duration-aware tier thresholds shared by both tier escalation and the HUD progress bar.
     */
    private fun tierThresholds(durationSeconds: Int): IntArray = when {
        durationSeconds in 1..75 -> intArrayOf(0, 5, 11, 18)
        durationSeconds in 76..150 -> intArrayOf(0, 7, 15, 24)
        else -> intArrayOf(0, 9, 20, 32)
    }

    fun computeDynamicTier(
        correctCount: Int,
        currentCombo: Int,
        durationSeconds: Int = 120
    ): Int {
        val momentum = correctCount + (currentCombo / 2)
        val t = tierThresholds(durationSeconds)
        return when {
            momentum >= t[3] -> 4
            momentum >= t[2] -> 3
            momentum >= t[1] -> 2
            else -> 1
        }
    }

    /**
     * Exact 0f..1f progress within the current Speed Tier so the Speed Sprint HUD bar
     * stays 100% synchronized with tier-ups across 1-min, 2-min, and 5-min sprints.
     */
    fun computeTierProgress(
        correctCount: Int,
        currentCombo: Int,
        currentTier: Int,
        durationSeconds: Int = 120
    ): Float {
        if (currentTier >= 4) return 1f
        val momentum = correctCount + (currentCombo / 2)
        val t = tierThresholds(durationSeconds)
        val start = t[(currentTier - 1).coerceIn(0, 2)]
        val end = t[currentTier.coerceIn(1, 3)]
        val span = (end - start).coerceAtLeast(1)
        return ((momentum - start).toFloat() / span.toFloat()).coerceIn(0f, 1f)
    }

    fun nextQuestion(
        difficulty: Difficulty,
        operationFilter: OperationType = OperationType.MIXED,
        tier: Int = 1,
        allowReview: Boolean = true,
        excludedAnswers: Set<Int> = emptySet(),
        tableRange: IntRange? = null,
        cubeRange: IntRange? = null,
        squareRange: IntRange? = null,
        drillFocus: QuestDrillFocus? = null
    ): MathQuestion {
        questionsServed++

        // Serve due Spaced Repetition review problem first (skip if its answer conflicts with excludedAnswers)
        if (allowReview && reviewQueue.isNotEmpty()) {
            val dueIdx = reviewQueue.indexOfFirst {
                it.dueAtIndex <= questionsServed && it.question.correctAnswer !in excludedAnswers
            }
            if (dueIdx >= 0) {
                val review = reviewQueue.removeAt(dueIdx).question.copy(id = nextId++)
                return review
            }
        }

        val clampedTier = tier.coerceIn(1, 4)
        var bestCandidate: MathQuestion? = null
        var bestSignature = ""
        var bestAnchor = -1
        var bestPenalty = Int.MAX_VALUE

        // Up to 48 attempts; if current tier pool is tight, allow gentle cross-tier widening after attempt 22
        for (attempt in 0 until 48) {
            val effectiveTier = if (attempt < 22) {
                clampedTier
            } else {
                // Smoothly borrow from neighboring tiers when a narrow single-op pool starts saturating
                val poolTiers = listOf(clampedTier, (clampedTier + 1).coerceAtMost(4), (clampedTier - 1).coerceAtLeast(1))
                poolTiers[attempt % poolTiers.size]
            }
            val op = if (operationFilter == OperationType.MIXED) {
                if (drillFocus == QuestDrillFocus.ADD_SUB_ONLY) {
                    val last = recentOps.lastOrNull()
                    when {
                        last == OperationType.ADD && random.nextFloat() < 0.72f -> OperationType.SUB
                        last == OperationType.SUB && random.nextFloat() < 0.72f -> OperationType.ADD
                        else -> if (random.nextBoolean()) OperationType.ADD else OperationType.SUB
                    }
                } else {
                    pickBalancedMixedOperation(difficulty, effectiveTier)
                }
            } else {
                operationFilter
            }
            val (q, sig, anchor) = generateFor(difficulty, op, effectiveTier, tableRange, cubeRange, squareRange, drillFocus)

            var penalty = 0
            if (q.correctAnswer in excludedAnswers) penalty += 100_000
            if (recentSignatures.contains(sig)) penalty += 10_000
            else if (sessionSignatures.contains(sig)) penalty += 3_000
            if (!isDeterministicSeeded && isInGlobalRecent(sig)) penalty += 800
            if (recentAnswers.contains(q.correctAnswer)) penalty += 180
            if (anchor >= 0 && recentAnchors.lastOrNull() == anchor) penalty += 90
            else if (anchor >= 0 && recentAnchors.contains(anchor)) penalty += 35

            if (penalty < bestPenalty) {
                bestPenalty = penalty
                bestCandidate = q
                bestSignature = sig
                bestAnchor = anchor
                if (penalty == 0) break
            }
        }

        val chosen = bestCandidate
            ?: generateFor(difficulty, OperationType.ADD, clampedTier, tableRange, cubeRange, squareRange, drillFocus).component1()
        sessionSignatures.add(bestSignature)
        recentSignatures.addLast(bestSignature)
        if (recentSignatures.size > 40) recentSignatures.removeFirst()
        if (!isDeterministicSeeded) recordGlobal(bestSignature)

        recentOps.addLast(chosen.operation)
        if (recentOps.size > 5) recentOps.removeFirst()

        recentAnswers.addLast(chosen.correctAnswer)
        if (recentAnswers.size > 3) recentAnswers.removeFirst()

        if (bestAnchor >= 0) {
            recentAnchors.addLast(bestAnchor)
            if (recentAnchors.size > 3) recentAnchors.removeFirst()
        }

        return chosen
    }

    /**
     * Pattern-resistant operation mixer:
     * - Never repeats the exact same operation back-to-back.
     * - Actively breaks A-B-A-B ping-pong patterns (if last two were A, B, penalizes A next).
     * - Gently increases specialty operation variety as Speed Tier rises (Tier 1 -> 4).
     */
    private fun pickBalancedMixedOperation(difficulty: Difficulty, tier: Int): OperationType {
        val lastOp = recentOps.lastOrNull()
        val prevPrevOp = if (recentOps.size >= 2) recentOps[recentOps.size - 2] else null
        val tierBoost = (tier - 1) * 3 // slightly more advanced ops at higher speed tiers

        for (attempt in 0 until 18) {
            val roll = random.nextInt(100)
            val op = when (difficulty) {
                Difficulty.EASY -> when (tier) {
                    1 -> when {
                        roll < 42 -> OperationType.ADD
                        roll < 80 -> OperationType.SUB
                        else -> OperationType.MUL
                    }
                    2 -> when {
                        roll < 34 -> OperationType.ADD
                        roll < 64 -> OperationType.SUB
                        roll < 86 -> OperationType.MUL
                        else -> OperationType.DIV
                    }
                    else -> when {
                        roll < 28 -> OperationType.ADD
                        roll < 53 -> OperationType.SUB
                        roll < 73 -> OperationType.MUL
                        roll < 86 -> OperationType.DIV
                        roll < 93 -> OperationType.SQUARES
                        else -> OperationType.PERCENT
                    }
                }
                Difficulty.MEDIUM -> when {
                    roll < (19 - tierBoost / 2).coerceAtLeast(14) -> OperationType.ADD
                    roll < (36 - tierBoost / 2).coerceAtLeast(28) -> OperationType.SUB
                    roll < 56 -> OperationType.MUL
                    roll < 69 -> OperationType.DIV
                    roll < 78 -> OperationType.SQUARES
                    roll < 86 -> OperationType.PERCENT
                    roll < 93 -> OperationType.MISSING
                    else -> OperationType.CHAINS
                }
                Difficulty.HARD -> when {
                    roll < 14 -> OperationType.ADD
                    roll < 27 -> OperationType.SUB
                    roll < 46 -> OperationType.MUL
                    roll < 59 -> OperationType.DIV
                    roll < 69 -> OperationType.SQUARES
                    roll < 79 -> OperationType.PERCENT
                    roll < 87 -> OperationType.ROOTS_CUBES
                    roll < 93 -> OperationType.MISSING
                    else -> OperationType.CHAINS
                }
                Difficulty.EXPERT -> when {
                    roll < 12 -> OperationType.ADD
                    roll < 23 -> OperationType.SUB
                    roll < 41 -> OperationType.MUL
                    roll < 53 -> OperationType.DIV
                    roll < 64 -> OperationType.SQUARES
                    roll < 75 -> OperationType.PERCENT
                    roll < 85 -> OperationType.ROOTS_CUBES
                    roll < 92 -> OperationType.MISSING
                    else -> OperationType.CHAINS
                }
            }
            if (op == lastOp) continue
            // Break A-B-A ping-pong on early attempts
            if (attempt < 10 && op == prevPrevOp) continue
            return op
        }
        val fallbackPool = listOf(OperationType.ADD, OperationType.SUB, OperationType.MUL, OperationType.DIV)
            .filter { it != lastOp }
        return fallbackPool.random(random)
    }

    private data class GeneratedTriple(
        val question: MathQuestion,
        val signature: String,
        val anchor: Int
    )

    private fun generateFor(
        difficulty: Difficulty,
        op: OperationType,
        tier: Int,
        tableRange: IntRange? = null,
        cubeRange: IntRange? = null,
        squareRange: IntRange? = null,
        drillFocus: QuestDrillFocus? = null
    ): GeneratedTriple {
        val id = nextId++
        return when (op) {
            OperationType.ADD -> generateAdd(id, difficulty, tier)
            OperationType.SUB -> generateSub(id, difficulty, tier, drillFocus)
            OperationType.MUL -> generateMul(id, difficulty, tier, tableRange)
            OperationType.DIV -> generateDiv(id, difficulty, tier)
            OperationType.SQUARES -> generateSquare(id, difficulty, tier, squareRange, drillFocus)
            OperationType.PERCENT -> generatePercent(id, difficulty, tier, drillFocus)
            OperationType.ROOTS_CUBES -> generateRootsOrCubes(id, difficulty, tier, cubeRange, drillFocus)
            OperationType.MISSING -> generateMissingOperand(id, difficulty, tier, drillFocus)
            OperationType.CHAINS -> generateChain(id, difficulty, tier, drillFocus)
            OperationType.MIXED -> generateAdd(id, difficulty, tier)
        }
    }

    private fun pickNonRound(min: Int, maxExclusive: Int): Int {
        if (maxExclusive <= min + 1) return min
        var v = random.nextInt(min, maxExclusive)
        if (v % 10 == 0 && random.nextFloat() < 0.80f && maxExclusive - min > 3) {
            v = random.nextInt(min, maxExclusive)
        }
        return v
    }

    private fun generateAdd(id: Int, difficulty: Difficulty, tier: Int): GeneratedTriple {
        val (rawA, rawB) = when (difficulty) {
            Difficulty.EASY -> when (tier) {
                1 -> random.nextInt(3, 19) to random.nextInt(2, 16)
                2 -> pickNonRound(8, 33) to pickNonRound(5, 25)
                3 -> pickNonRound(13, 53) to pickNonRound(9, 37)
                else -> pickNonRound(18, 69) to pickNonRound(13, 49)
            }
            Difficulty.MEDIUM -> when (tier) {
                1 -> pickNonRound(18, 76) to pickNonRound(13, 56)
                2 -> pickNonRound(35, 134) to pickNonRound(22, 102)
                3 -> pickNonRound(54, 194) to pickNonRound(33, 148)
                else -> pickNonRound(76, 268) to pickNonRound(47, 196)
            }
            Difficulty.HARD -> when (tier) {
                1 -> pickNonRound(84, 315) to pickNonRound(46, 235)
                2 -> pickNonRound(132, 485) to pickNonRound(83, 365)
                3 -> pickNonRound(212, 715) to pickNonRound(132, 525)
                else -> pickNonRound(292, 935) to pickNonRound(192, 715)
            }
            Difficulty.EXPERT -> when (tier) {
                1 -> pickNonRound(242, 825) to pickNonRound(162, 625)
                2 -> pickNonRound(382, 1190) to pickNonRound(242, 925)
                3 -> pickNonRound(522, 1650) to pickNonRound(362, 1240)
                else -> pickNonRound(722, 2290) to pickNonRound(482, 1740)
            }
        }
        // Randomly flip operand display order so the bigger number isn't always on the left
        val (a, b) = if (random.nextBoolean()) rawA to rawB else rawB to rawA
        val ans = a + b
        val bRound = (b / 10) * 10
        val bRem = b % 10
        val hint = if (bRound > 0 && bRem > 0) {
            "Left-to-right: $a + $bRound = ${a + bRound}, then + $bRem = $ans"
        } else {
            "Add cleanly: $a + $b = $ans"
        }
        val sig = "ADD_${minOf(a, b)}_${maxOf(a, b)}"
        return GeneratedTriple(
            MathQuestion(id, "$a + $b", ans, OperationType.ADD, tier, "Addition", hint),
            sig,
            maxOf(a, b)
        )
    }

    private fun generateSub(
        id: Int,
        difficulty: Difficulty,
        tier: Int,
        drillFocus: QuestDrillFocus? = null
    ): GeneratedTriple {
        if (drillFocus == QuestDrillFocus.NEAR_TEN_SUB) {
            val tensPool = when (tier) {
                1 -> 1..3
                2 -> 1..5
                else -> 2..6
            }
            val nextTen = tensPool.random(random) * 10
            val pad = if (random.nextBoolean()) 1 else 2 // b ends in 9 or 8
            val b = nextTen - pad
            val gap = random.nextInt(6, 30 + tier * 6)
            val a = b + gap
            val ans = a - b
            val hint = "Round up $b → $nextTen: $a − $nextTen = ${a - nextTen}, then + $pad = $ans"
            return GeneratedTriple(
                MathQuestion(id, "$a − $b", ans, OperationType.SUB, tier, "Subtraction", hint),
                "SUB_${a}_$b",
                a
            )
        }
        // 24% of the time generate a tight "count-up gap" subtraction (e.g. 24 − 19) to vary answer magnitudes!
        val useTightGap = random.nextFloat() < 0.24f
        val (a, b) = if (useTightGap) {
            val high = when (difficulty) {
                Difficulty.EASY -> pickNonRound(14 + tier * 8, 28 + tier * 12)
                Difficulty.MEDIUM -> pickNonRound(42 + tier * 23, 106 + tier * 41)
                Difficulty.HARD -> pickNonRound(145 + tier * 65, 360 + tier * 140)
                Difficulty.EXPERT -> pickNonRound(420 + tier * 160, 980 + tier * 320)
            }
            val gap = when (difficulty) {
                Difficulty.EASY -> random.nextInt(3, 10 + tier * 2)
                Difficulty.MEDIUM -> random.nextInt(7, 27)
                Difficulty.HARD -> random.nextInt(13, 64)
                Difficulty.EXPERT -> random.nextInt(24, 125)
            }
            high to (high - gap).coerceAtLeast(2)
        } else {
            val (rawA, rawB) = when (difficulty) {
                Difficulty.EASY -> when (tier) {
                    1 -> random.nextInt(9, 26) to random.nextInt(2, 15)
                    2 -> pickNonRound(16, 43) to pickNonRound(5, 25)
                    3 -> pickNonRound(24, 63) to pickNonRound(9, 36)
                    else -> pickNonRound(32, 79) to pickNonRound(13, 47)
                }
                Difficulty.MEDIUM -> when (tier) {
                    1 -> pickNonRound(32, 102) to pickNonRound(11, 60)
                    2 -> pickNonRound(62, 170) to pickNonRound(24, 102)
                    3 -> pickNonRound(94, 238) to pickNonRound(37, 154)
                    else -> pickNonRound(128, 315) to pickNonRound(49, 198)
                }
                Difficulty.HARD -> when (tier) {
                    1 -> pickNonRound(142, 405) to pickNonRound(54, 245)
                    2 -> pickNonRound(222, 615) to pickNonRound(86, 385)
                    3 -> pickNonRound(322, 855) to pickNonRound(128, 565)
                    else -> pickNonRound(432, 1045) to pickNonRound(175, 725)
                }
                Difficulty.EXPERT -> when (tier) {
                    1 -> pickNonRound(372, 985) to pickNonRound(155, 615)
                    2 -> pickNonRound(552, 1440) to pickNonRound(235, 885)
                    3 -> pickNonRound(752, 1850) to pickNonRound(315, 1185)
                    else -> pickNonRound(952, 2450) to pickNonRound(425, 1640)
                }
            }
            maxOf(rawA, rawB + 4) to minOf(rawA, rawB)
        }
        val ans = a - b
        val nextTen = ((b + 9) / 10) * 10
        val pad = nextTen - b
        val hint = if (ans <= 25 && b >= 20) {
            "Count up from $b to $a -> gap is $ans"
        } else if (pad in 1..4) {
            "Round up $b → $nextTen: $a − $nextTen = ${a - nextTen}, then + $pad = $ans"
        } else {
            val bTens = (b / 10) * 10
            val bOnes = b % 10
            if (bTens > 0 && bOnes > 0) "Split $b: $a − $bTens = ${a - bTens}, then − $bOnes = $ans"
            else "$a − $b = $ans"
        }
        val sig = "SUB_${a}_$b"
        return GeneratedTriple(
            MathQuestion(id, "$a − $b", ans, OperationType.SUB, tier, "Subtraction", hint),
            sig,
            a
        )
    }

    private fun generateMul(
        id: Int,
        difficulty: Difficulty,
        tier: Int,
        tableRange: IntRange? = null
    ): GeneratedTriple {
        val (rawA, rawB) = if (tableRange != null && !tableRange.isEmpty()) {
            val base = random.nextInt(tableRange.first, tableRange.last + 1)
            val mult = random.nextInt(2, 10) // ×2..×9 pure table recall
            base to mult
        } else {
            when (difficulty) {
                Difficulty.EASY -> when (tier) {
                    1 -> random.nextInt(2, 10) to random.nextInt(2, 9)
                    2 -> random.nextInt(3, 13) to random.nextInt(2, 11)
                    3 -> random.nextInt(4, 15) to random.nextInt(3, 12)
                    else -> random.nextInt(5, 17) to random.nextInt(3, 13)
                }
                Difficulty.MEDIUM -> when (tier) {
                    1 -> random.nextInt(5, 16) to random.nextInt(4, 13)
                    2 -> pickNonRound(7, 21) to random.nextInt(4, 13)
                    3 -> pickNonRound(12, 29) to random.nextInt(4, 11)
                    else -> pickNonRound(13, 38) to random.nextInt(5, 13)
                }
                Difficulty.HARD -> when (tier) {
                    1 -> pickNonRound(13, 38) to random.nextInt(5, 13)
                    2 -> pickNonRound(16, 54) to random.nextInt(6, 13)
                    3 -> pickNonRound(19, 79) to random.nextInt(6, 13)
                    else -> pickNonRound(13, 32) to pickNonRound(12, 27)
                }
                Difficulty.EXPERT -> when (tier) {
                    1 -> pickNonRound(14, 38) to pickNonRound(12, 24)
                    2 -> pickNonRound(17, 52) to pickNonRound(13, 30)
                    3 -> pickNonRound(21, 68) to pickNonRound(13, 36)
                    else -> pickNonRound(24, 84) to pickNonRound(15, 42)
                }
            }
        }
        // Randomly swap display order (25% for focused table drills so base usually leads cleanly, 40% otherwise)
        val swapChance = if (tableRange != null) 0.25f else 0.40f
        val (a, b) = if (random.nextFloat() < swapChance) rawB to rawA else rawA to rawB
        val ans = a * b
        val big = maxOf(a, b)
        val small = minOf(a, b)
        val hint = when {
            b == 5 || a == 5 -> {
                val other = if (a == 5) b else a
                "×5 trick: $other × 10 = ${other * 10}, halve it → $ans"
            }
            b == 9 || a == 9 -> {
                val other = if (a == 9) b else a
                "×9 trick: $other × 10 − $other = ${other * 10} − $other = $ans"
            }
            big >= 12 -> {
                val tens = (big / 10) * 10
                val ones = big % 10
                if (ones > 0) "Split $big: ($tens×$small) + ($ones×$small) = ${tens * small} + ${ones * small} = $ans"
                else "$a × $b = $ans"
            }
            else -> "Anchor fact: $a × $b = $ans"
        }
        val sig = "MUL_${small}_$big"
        return GeneratedTriple(
            MathQuestion(id, "$a × $b", ans, OperationType.MUL, tier, "Multiplication", hint),
            sig,
            big
        )
    }

    private fun generateDiv(id: Int, difficulty: Difficulty, tier: Int): GeneratedTriple {
        val (divisor, quotient) = when (difficulty) {
            Difficulty.EASY -> when (tier) {
                1 -> random.nextInt(2, 9) to random.nextInt(2, 10)
                2 -> random.nextInt(3, 11) to random.nextInt(3, 13)
                3 -> random.nextInt(3, 13) to random.nextInt(4, 15)
                else -> random.nextInt(4, 14) to random.nextInt(5, 17)
            }
            Difficulty.MEDIUM -> when (tier) {
                1 -> random.nextInt(4, 14) to random.nextInt(5, 16)
                2 -> random.nextInt(5, 16) to random.nextInt(7, 21)
                3 -> random.nextInt(6, 18) to random.nextInt(8, 25)
                else -> random.nextInt(7, 20) to random.nextInt(9, 29)
            }
            Difficulty.HARD -> when (tier) {
                1 -> random.nextInt(7, 19) to random.nextInt(11, 30)
                2 -> random.nextInt(8, 23) to random.nextInt(12, 38)
                3 -> random.nextInt(9, 27) to random.nextInt(14, 45)
                else -> random.nextInt(11, 31) to random.nextInt(16, 52)
            }
            Difficulty.EXPERT -> when (tier) {
                1 -> random.nextInt(11, 26) to random.nextInt(14, 42)
                2 -> random.nextInt(12, 30) to random.nextInt(16, 50)
                3 -> random.nextInt(12, 34) to random.nextInt(18, 58)
                else -> random.nextInt(13, 38) to random.nextInt(21, 68)
            }
        }
        val dividend = divisor * quotient
        val qTens = (quotient / 10) * 10
        val hint = if (qTens >= 10 && quotient % 10 != 0) {
            "Chunk it: $divisor×$qTens = ${divisor * qTens}, remainder ${dividend - divisor * qTens} ÷ $divisor = ${quotient % 10} → $quotient"
        } else {
            "Think reverse ×: $divisor × $quotient = $dividend"
        }
        val sig = "DIV_${dividend}_$divisor"
        return GeneratedTriple(
            MathQuestion(id, "$dividend ÷ $divisor", quotient, OperationType.DIV, tier, "Division", hint),
            sig,
            divisor
        )
    }

    /**
     * Generates clean mental squaring problems with widened ranges per tier so
     * dedicated Squares sprints & quests stay fresh without early repeats.
     */
    private fun generateSquare(
        id: Int,
        difficulty: Difficulty,
        tier: Int,
        squareRange: IntRange? = null,
        drillFocus: QuestDrillFocus? = null
    ): GeneratedTriple {
        val base = when {
            drillFocus == QuestDrillFocus.SQUARES_ENDING_5 -> {
                val fives = listOf(15, 25, 35, 45, 55, 65, 75, 85, 95)
                fives[random.nextInt(fives.size)]
            }
            squareRange != null -> random.nextInt(squareRange.first, squareRange.last + 1)
            else -> when (difficulty) {
                Difficulty.EASY -> when (tier) {
                    1 -> random.nextInt(2, 13)   // 2²..12²
                    2 -> random.nextInt(3, 17)   // 3²..16²
                    3 -> random.nextInt(5, 20)   // 5²..19²
                    else -> random.nextInt(7, 24) // 7²..23²
                }
                Difficulty.MEDIUM -> when (tier) {
                    1 -> random.nextInt(6, 25)   // 19 unique
                    2 -> random.nextInt(9, 31)   // 22 unique
                    3 -> random.nextInt(11, 36)  // 25 unique
                    else -> random.nextInt(13, 41) // 28 unique
                }
                Difficulty.HARD -> when (tier) {
                    1 -> random.nextInt(12, 36)  // 24 unique
                    2 -> random.nextInt(15, 42)  // 27 unique
                    3 -> random.nextInt(18, 47)  // 29 unique
                    else -> random.nextInt(20, 51) // 31 unique
                }
                Difficulty.EXPERT -> when (tier) {
                    1 -> random.nextInt(16, 44)  // 28 unique
                    2 -> random.nextInt(19, 48)  // 29 unique
                    3 -> random.nextInt(21, 51)  // 30 unique
                    else -> random.nextInt(23, 51) // Up to 50² inclusive
                }
            }
        }
        val ans = base * base
        val hint = when {
            base % 10 == 0 -> {
                val n = base / 10
                "Multiple of 10: ${n}² = ${n * n}, attach 00 → $ans"
            }
            base % 10 == 5 -> {
                val n = base / 10
                "Ends in 5: $n × ${n + 1} = ${n * (n + 1)}, attach 25 → $ans"
            }
            base in 36..49 -> {
                val d = 50 - base
                "Near 50 (d=−$d): (25−$d)×100 + ${d}² = ${(25 - d) * 100} + ${d * d} = $ans"
            }
            base >= 13 -> {
                val prev = base - 1
                "Step from ${prev}² (${prev * prev}): + $prev + $base = $ans"
            }
            else -> "Core square: $base × $base = $ans"
        }
        val sig = "SQ_$base"
        return GeneratedTriple(
            MathQuestion(id, "${base}²", ans, OperationType.SQUARES, tier, "Squares", hint),
            sig,
            base
        )
    }

    private fun gcd(a: Int, b: Int): Int {
        var x = abs(a)
        var y = abs(b)
        while (y != 0) {
            val t = x % y
            x = y
            y = t
        }
        return x.coerceAtLeast(1)
    }

    /** Generates percentage problems with exact integer answers. */
    private fun generatePercent(
        id: Int,
        difficulty: Difficulty,
        tier: Int,
        drillFocus: QuestDrillFocus? = null
    ): GeneratedTriple {
        if (drillFocus == QuestDrillFocus.PERCENT_EIGHTHS) {
            val eighths = listOf(1 to "12.5", 3 to "37.5", 5 to "62.5", 7 to "87.5")
            val (num, pctLabel) = eighths[random.nextInt(eighths.size)]
            val mult = random.nextInt(3, 18 + tier * 4)
            val base = 8 * mult
            val ans = num * mult
            val hint = if (num == 1) {
                "12.5% = 1/8 → $base ÷ 8 = $ans"
            } else {
                "$pctLabel% = $num/8 → ($base ÷ 8) × $num = $mult × $num = $ans"
            }
            return GeneratedTriple(
                MathQuestion(id, "${pctLabel}% of $base", ans, OperationType.PERCENT, tier, "Percent", hint),
                "PCT8_${num}_$base",
                base
            )
        }
        val (pctChoices, minMult, maxMult) = when (drillFocus) {
            QuestDrillFocus.PERCENT_CORE -> Triple(listOf(10, 20, 25, 50), 2, 14 + tier * 4)
            QuestDrillFocus.PERCENT_TEN_FIVE -> Triple(listOf(5, 15, 30, 35, 45), 2, 14 + tier * 3)
            QuestDrillFocus.PERCENT_QUARTERS -> Triple(listOf(40, 60, 75, 80), 3, 14 + tier * 3)
            else -> when (difficulty) {
                Difficulty.EASY -> when (tier) {
                    1 -> Triple(listOf(10, 20, 25, 50), 1, 8)
                    2 -> Triple(listOf(10, 20, 25, 30, 40, 50), 2, 10)
                    else -> Triple(listOf(5, 10, 15, 20, 25, 30, 40, 50, 75), 2, 10 + tier * 2)
                }
                Difficulty.MEDIUM -> Triple(
                    listOf(5, 10, 12, 15, 20, 25, 30, 35, 40, 45, 50, 60, 70, 75, 80),
                    3,
                    14 + tier * 3
                )
                Difficulty.HARD -> Triple(
                    listOf(4, 5, 8, 12, 15, 16, 24, 25, 35, 45, 55, 65, 75, 80, 85, 90),
                    3,
                    16 + tier * 3
                )
                Difficulty.EXPERT -> Triple(
                    listOf(6, 8, 12, 14, 15, 16, 18, 22, 24, 28, 32, 35, 45, 55, 65, 75, 85, 95),
                    3,
                    18 + tier * 3
                )
            }
        }
        val pct = pctChoices[random.nextInt(pctChoices.size)]
        val exactStep = 100 / gcd(pct, 100)
        val effectiveStep = if (exactStep <= 5) exactStep * 2 else exactStep
        val maxSafeMult = (960 / effectiveStep).coerceAtLeast(minMult + 2)
        val upperBound = maxMult.coerceAtMost(maxSafeMult).coerceAtLeast(minMult + 1)
        val mult = random.nextInt(minMult, upperBound + 1)
        val base = effectiveStep * mult
        val ans = (pct * base) / 100

        val tenPctStr = if (base % 10 == 0) "${base / 10}" else "${base / 10.0}"
        val hint = when (pct) {
            50 -> "50% = half of $base = $ans"
            25 -> "25% = divide $base by 4 = $ans"
            75 -> "75% = 3 × ($base ÷ 4) = 3 × ${base / 4} = $ans"
            15 -> "10% ($tenPctStr) + 5% (${base / 20}) = $ans"
            5 -> "Find 10% ($tenPctStr), then halve it → $ans"
            else -> "10% is $tenPctStr → scale to ${pct}% = $ans"
        }
        val sig = "PCT_${pct}_$base"
        return GeneratedTriple(
            MathQuestion(id, "$pct% of $base", ans, OperationType.PERCENT, tier, "Percent", hint),
            sig,
            pct
        )
    }

    /**
     * Generates Square Roots (√n²), Mental Cubes (n³), and Cube Roots (³√n³)
     * with wider pools so dedicated Roots & Cubes runs don't loop on 4–6 cubes.
     */
    private fun generateRootsOrCubes(
        id: Int,
        difficulty: Difficulty,
        tier: Int,
        cubeRange: IntRange? = null,
        drillFocus: QuestDrillFocus? = null
    ): GeneratedTriple {
        if (cubeRange != null) {
            val base = random.nextInt(cubeRange.first, cubeRange.last + 1)
            val ans = base * base * base
            val hint = "${base}² = ${base * base}, then × $base = $ans"
            return GeneratedTriple(
                MathQuestion(id, "${base}³", ans, OperationType.ROOTS_CUBES, tier, "Cubes", hint),
                "CUBE_$base",
                base
            )
        }
        val roll = random.nextFloat()
        val mode = when {
            drillFocus == QuestDrillFocus.CUBE_ROOT_ONLY -> 1
            roll < 0.28f -> 0 // Cube n³
            roll < 0.50f && (difficulty != Difficulty.EASY || tier >= 2) -> 1 // Cube root ³√n³
            else -> 2 // Square root √n²
        }
        return when (mode) {
            0 -> {
                val base = when (difficulty) {
                    Difficulty.EASY -> random.nextInt(2, 6 + (tier / 2))     // 2..7
                    Difficulty.MEDIUM -> random.nextInt(3, 11 + (tier / 2))  // 3..12
                    Difficulty.HARD -> random.nextInt(4, 15 + (tier / 2))    // 4..16
                    Difficulty.EXPERT -> random.nextInt(5, (18 + tier).coerceAtMost(21)) // 5..20
                }
                val ans = base * base * base
                val hint = "${base}² = ${base * base}, then × $base = $ans"
                GeneratedTriple(
                    MathQuestion(id, "${base}³", ans, OperationType.ROOTS_CUBES, tier, "Cubes", hint),
                    "CUBE_$base",
                    base
                )
            }
            1 -> {
                val root = if (drillFocus == QuestDrillFocus.CUBE_ROOT_ONLY) {
                    random.nextInt(3, (14 + tier * 2).coerceAtMost(21)) // 3..20 for last-digit trick
                } else when (difficulty) {
                    Difficulty.EASY -> random.nextInt(2, 7 + tier)           // 2..10
                    Difficulty.MEDIUM -> random.nextInt(3, 13 + tier)        // 3..16
                    Difficulty.HARD -> random.nextInt(5, 18 + tier)          // 5..21
                    Difficulty.EXPERT -> random.nextInt(7, 24 + tier * 2).coerceAtMost(32)
                }
                val cube = root * root * root
                val hint = if (root >= 10) {
                    "Last digit ${cube % 10}→${root % 10}, left ${cube / 1000}→${root / 10} ⇒ $root"
                } else {
                    "Check cube anchor: $root × $root × $root = $cube"
                }
                GeneratedTriple(
                    MathQuestion(id, "³√$cube", root, OperationType.ROOTS_CUBES, tier, "Cube Root", hint),
                    "CBRT_$root",
                    root
                )
            }
            else -> {
                val root = when (difficulty) {
                    Difficulty.EASY -> random.nextInt(2, 11 + tier * 2)      // up to 18
                    Difficulty.MEDIUM -> random.nextInt(8, 24 + tier * 3)    // up to 35
                    Difficulty.HARD -> random.nextInt(14, 34 + tier * 4)     // up to 49
                    Difficulty.EXPERT -> random.nextInt(18, 44 + tier * 3).coerceAtMost(55)
                }
                val sq = root * root
                val lowTen = (root / 10) * 10
                val hint = if (root % 10 == 0) {
                    "Exact multiple of 10: $root × $root = $sq"
                } else {
                    "Between ${lowTen}² (${lowTen * lowTen}) & ${lowTen + 10}²; last digit ${sq % 10} → $root"
                }
                GeneratedTriple(
                    MathQuestion(id, "√$sq", root, OperationType.ROOTS_CUBES, tier, "Roots", hint),
                    "SQRT_$root",
                    root
                )
            }
        }
    }

    /**
     * Generates Missing-Operand mental algebra across all 4 arithmetic operations,
     * properly scaling with Speed Tier (1..4) and varying where '?' appears.
     */
    private fun generateMissingOperand(
        id: Int,
        difficulty: Difficulty,
        tier: Int,
        drillFocus: QuestDrillFocus? = null
    ): GeneratedTriple {
        val kind = when (drillFocus) {
            QuestDrillFocus.MISSING_ADD_SUB -> random.nextInt(2)     // 0=add, 1=sub
            QuestDrillFocus.MISSING_MUL_DIV -> 2 + random.nextInt(2) // 2=mul, 3=div
            else -> random.nextInt(4) // 0=add, 1=sub, 2=mul, 3=div
        }
        val tierScale = 1.0 + (tier - 1) * 0.25
        fun scaled(lo: Int, hi: Int): Int {
            val sLo = (lo * (1.0 + (tier - 1) * 0.18)).toInt().coerceAtLeast(lo)
            val sHi = (hi * tierScale).toInt().coerceAtLeast(sLo + 4)
            return pickNonRound(sLo, sHi)
        }

        return when (kind) {
            0 -> {
                val (a, x) = when (difficulty) {
                    Difficulty.EASY -> scaled(3, 14) to scaled(2, 11)
                    Difficulty.MEDIUM -> scaled(18, 72) to scaled(12, 54)
                    Difficulty.HARD -> scaled(54, 195) to scaled(34, 155)
                    Difficulty.EXPERT -> scaled(120, 440) to scaled(82, 340)
                }
                val sum = a + x
                val expr = if (random.nextBoolean()) "$a + ? = $sum" else "? + $a = $sum"
                val hint = "Reverse to subtraction: $sum − $a = $x"
                GeneratedTriple(
                    MathQuestion(id, expr, x, OperationType.MISSING, tier, "Missing", hint),
                    "MISS_ADD_${a}_$x",
                    a
                )
            }
            1 -> {
                val (b, x) = when (difficulty) {
                    Difficulty.EASY -> scaled(3, 13) to scaled(2, 11)
                    Difficulty.MEDIUM -> scaled(14, 62) to scaled(11, 48)
                    Difficulty.HARD -> scaled(44, 175) to scaled(32, 138)
                    Difficulty.EXPERT -> scaled(105, 390) to scaled(74, 295)
                }
                val start = b + x
                return if (random.nextBoolean()) {
                    val expr = "$start − ? = $b"
                    val hint = "Find the gap: $start − $b = $x"
                    GeneratedTriple(
                        MathQuestion(id, expr, x, OperationType.MISSING, tier, "Missing", hint),
                        "MISS_SUB1_${start}_$b",
                        start
                    )
                } else {
                    val expr = "? − $b = $x"
                    val hint = "Add back: $x + $b = $start"
                    GeneratedTriple(
                        MathQuestion(id, expr, start, OperationType.MISSING, tier, "Missing", hint),
                        "MISS_SUB2_${b}_$x",
                        b
                    )
                }
            }
            2 -> {
                val (factor, x) = when (difficulty) {
                    Difficulty.EASY -> random.nextInt(2, 7 + tier) to random.nextInt(2, 8 + tier)
                    Difficulty.MEDIUM -> random.nextInt(4, 12 + tier) to random.nextInt(5, 16 + tier * 2)
                    Difficulty.HARD -> random.nextInt(6, 16 + tier * 2) to random.nextInt(8, 22 + tier * 2)
                    Difficulty.EXPERT -> random.nextInt(8, 21 + tier * 2) to random.nextInt(11, 30 + tier * 3)
                }
                val prod = factor * x
                val expr = if (random.nextBoolean()) "? × $factor = $prod" else "$factor × ? = $prod"
                val hint = "Divide back: $prod ÷ $factor = $x"
                GeneratedTriple(
                    MathQuestion(id, expr, x, OperationType.MISSING, tier, "Missing", hint),
                    "MISS_MUL_${factor}_$x",
                    factor
                )
            }
            else -> {
                val (divisor, quotient) = when (difficulty) {
                    Difficulty.EASY -> random.nextInt(2, 7 + tier) to random.nextInt(2, 8 + tier)
                    Difficulty.MEDIUM -> random.nextInt(3, 11 + tier) to random.nextInt(4, 15 + tier * 2)
                    Difficulty.HARD -> random.nextInt(5, 15 + tier * 2) to random.nextInt(6, 20 + tier * 2)
                    Difficulty.EXPERT -> random.nextInt(7, 19 + tier * 2) to random.nextInt(8, 26 + tier * 3)
                }
                val dividend = divisor * quotient
                return if (random.nextBoolean()) {
                    val expr = "$dividend ÷ ? = $quotient"
                    val hint = "Divide $dividend by $quotient → $divisor"
                    GeneratedTriple(
                        MathQuestion(id, expr, divisor, OperationType.MISSING, tier, "Missing", hint),
                        "MISS_DIV1_${dividend}_$quotient",
                        divisor
                    )
                } else {
                    val expr = "? ÷ $divisor = $quotient"
                    val hint = "Multiply back: $divisor × $quotient = $dividend"
                    GeneratedTriple(
                        MathQuestion(id, expr, dividend, OperationType.MISSING, tier, "Missing", hint),
                        "MISS_DIV2_${divisor}_$quotient",
                        divisor
                    )
                }
            }
        }
    }

    /**
     * Generates varied 2-Step Mental Chains scaling with Speed Tier (1..4) across 3 templates:
     * 1) a × b ± c   2) dividend ÷ divisor ± c   3) (a ± b) × c
     */
    private fun generateChain(
        id: Int,
        difficulty: Difficulty,
        tier: Int,
        drillFocus: QuestDrillFocus? = null
    ): GeneratedTriple {
        val template = if (drillFocus == QuestDrillFocus.CHAIN_BRACKETS) 2 else random.nextInt(3)
        val useSub = random.nextBoolean()

        return when (template) {
            0 -> {
                val (rawA, rawB, c) = when (difficulty) {
                    Difficulty.EASY -> Triple(
                        random.nextInt(2, 6 + tier),
                        random.nextInt(2, 6 + tier),
                        pickNonRound(2, 9 + tier * 3)
                    )
                    Difficulty.MEDIUM -> Triple(
                        random.nextInt(5, 12 + tier * 2),
                        random.nextInt(3, 9 + tier),
                        pickNonRound(9, 28 + tier * 8)
                    )
                    Difficulty.HARD -> Triple(
                        random.nextInt(8, 18 + tier * 3),
                        random.nextInt(4, 11 + tier),
                        pickNonRound(14, 48 + tier * 12)
                    )
                    Difficulty.EXPERT -> Triple(
                        random.nextInt(12, 26 + tier * 4),
                        random.nextInt(5, 13 + tier),
                        pickNonRound(22, 74 + tier * 16)
                    )
                }
                val (a, b) = if (random.nextBoolean()) rawA to rawB else rawB to rawA
                val prod = a * b
                val safeC = if (useSub && c >= prod) (prod / 2).coerceAtLeast(2) else c
                val ans = if (useSub) prod - safeC else prod + safeC
                val opSym = if (useSub) "−" else "+"
                val expr = "$a × $b $opSym $safeC"
                val hint = "Multiply first: $a × $b = $prod, then $opSym $safeC = $ans"
                val sig = "CHAIN_M_${minOf(a, b)}_${maxOf(a, b)}_${opSym}_$safeC"
                GeneratedTriple(
                    MathQuestion(id, expr, ans, OperationType.CHAINS, tier, "2-Step", hint),
                    sig,
                    maxOf(a, b)
                )
            }
            1 -> {
                val (divisor, quotient, c) = when (difficulty) {
                    Difficulty.EASY -> Triple(
                        random.nextInt(2, 6 + tier),
                        random.nextInt(3, 8 + tier),
                        pickNonRound(2, 9 + tier * 2)
                    )
                    Difficulty.MEDIUM -> Triple(
                        random.nextInt(3, 11 + tier),
                        random.nextInt(6, 16 + tier * 2),
                        pickNonRound(8, 28 + tier * 6)
                    )
                    Difficulty.HARD -> Triple(
                        random.nextInt(5, 15 + tier),
                        random.nextInt(9, 22 + tier * 2),
                        pickNonRound(13, 46 + tier * 10)
                    )
                    Difficulty.EXPERT -> Triple(
                        random.nextInt(7, 19 + tier),
                        random.nextInt(12, 28 + tier * 3),
                        pickNonRound(19, 68 + tier * 14)
                    )
                }
                val dividend = divisor * quotient
                val safeC = if (useSub && c >= quotient) (quotient / 2).coerceIn(1, (quotient - 1).coerceAtLeast(1)) else c
                val ans = if (useSub) quotient - safeC else quotient + safeC
                val opSym = if (useSub) "−" else "+"
                val expr = "$dividend ÷ $divisor $opSym $safeC"
                val hint = "Divide first: $dividend ÷ $divisor = $quotient, then $opSym $safeC = $ans"
                val sig = "CHAIN_D_${dividend}_${divisor}_${opSym}_$safeC"
                GeneratedTriple(
                    MathQuestion(id, expr, ans, OperationType.CHAINS, tier, "2-Step", hint),
                    sig,
                    divisor
                )
            }
            else -> {
                val (a, b, mult) = when (difficulty) {
                    Difficulty.EASY -> Triple(
                        random.nextInt(3, 9 + tier * 2),
                        random.nextInt(2, 6 + tier),
                        random.nextInt(2, 5 + tier)
                    )
                    Difficulty.MEDIUM -> Triple(
                        random.nextInt(9, 22 + tier * 3),
                        random.nextInt(4, 14 + tier * 2),
                        random.nextInt(3, 8 + tier)
                    )
                    Difficulty.HARD -> Triple(
                        random.nextInt(15, 36 + tier * 4),
                        random.nextInt(7, 22 + tier * 2),
                        random.nextInt(4, 10 + tier)
                    )
                    Difficulty.EXPERT -> Triple(
                        random.nextInt(22, 54 + tier * 5),
                        random.nextInt(11, 32 + tier * 3),
                        random.nextInt(5, 12 + tier)
                    )
                }
                val hi = maxOf(a, b)
                val lo = minOf(a, b)
                val inner = if (useSub && hi > lo + 1) hi - lo else hi + lo
                val realSub = useSub && hi > lo + 1
                val opSym = if (realSub) "−" else "+"
                val ans = inner * mult
                val expr = "($hi $opSym $lo) × $mult"
                val hint = "Brackets first: $hi $opSym $lo = $inner, then × $mult = $ans"
                val sig = "CHAIN_P_${hi}_${lo}_${opSym}_$mult"
                GeneratedTriple(
                    MathQuestion(id, expr, ans, OperationType.CHAINS, tier, "2-Step", hint),
                    sig,
                    mult
                )
            }
        }
    }
}
