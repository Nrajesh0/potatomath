package com.example.domain

import com.example.data.model.Difficulty
import kotlin.math.abs
import kotlin.random.Random

/**
 * Exact reduced fraction for Target 24 / Equation Builder arithmetic.
 * Avoids floating-point drift on classics like 8 / (3 - 8/3) = 24.
 */
data class Rational(val num: Int, val den: Int = 1) {
    init {
        require(den != 0) { "Denominator cannot be zero" }
    }

    val isWholeNumber: Boolean get() = den == 1

    fun matchesInt(target: Int): Boolean = den == 1 && num == target

    fun format(): String = if (den == 1) num.toString() else "$num/$den"

    operator fun plus(other: Rational): Rational? {
        val n = num.toLong() * other.den.toLong() + other.num.toLong() * den.toLong()
        val d = den.toLong() * other.den.toLong()
        return fromLong(n, d)
    }

    operator fun minus(other: Rational): Rational? {
        val n = num.toLong() * other.den.toLong() - other.num.toLong() * den.toLong()
        val d = den.toLong() * other.den.toLong()
        return fromLong(n, d)
    }

    operator fun times(other: Rational): Rational? {
        val n = num.toLong() * other.num.toLong()
        val d = den.toLong() * other.den.toLong()
        return fromLong(n, d)
    }

    operator fun div(other: Rational): Rational? {
        if (other.num == 0) return null
        val n = num.toLong() * other.den.toLong()
        val d = den.toLong() * other.num.toLong()
        return fromLong(n, d)
    }

    companion object {
        fun of(value: Int): Rational = Rational(value, 1)

        fun fromLong(rawNum: Long, rawDen: Long): Rational? {
            if (rawDen == 0L) return null
            val sign = if (rawDen < 0L) -1L else 1L
            var n = rawNum * sign
            var d = abs(rawDen)
            val g = gcd(abs(n), d)
            if (g > 1L) {
                n /= g
                d /= g
            }
            if (abs(n) > 100_000L || d > 100_000L) return null
            return Rational(n.toInt(), d.toInt())
        }

        private fun gcd(a: Long, b: Long): Long {
            var x = a
            var y = b
            while (y != 0L) {
                val t = x % y
                x = y
                y = t
            }
            return if (x == 0L) 1L else x
        }
    }
}

enum class Target24Op(val symbol: String, val spokenLabel: String) {
    ADD("+", "plus"),
    SUB("−", "minus"),
    MUL("×", "times"),
    DIV("÷", "divided by");

    fun apply(left: Rational, right: Rational, allowFractions: Boolean): Rational? {
        val res = when (this) {
            ADD -> left + right
            SUB -> left - right
            MUL -> left * right
            DIV -> left / right
        } ?: return null
        if (!allowFractions && !res.isWholeNumber) return null
        return res
    }
}

data class Target24Step(
    val left: Rational,
    val op: Target24Op,
    val right: Rational,
    val result: Rational
) {
    fun format(): String = "${left.format()} ${op.symbol} ${right.format()} = ${result.format()}"
}

data class Target24Puzzle(
    val numbers: List<Int>,
    val target: Int,
    val allowFractions: Boolean,
    val difficulty: Difficulty,
    val sampleSolution: List<Target24Step>
)

/**
 * Puzzle generator and DFS solver for Target 24.
 */
object Target24Engine {

    private val easyTargets = listOf(12, 15, 16, 18, 20, 24)

    // Curated classic & tricky 24 hands (including famous fraction-based puzzles)
    private val hardCuratedHands: List<List<Int>> = listOf(
        listOf(3, 3, 8, 8),   // 8 / (3 - 8/3) = 24
        listOf(1, 3, 4, 6),   // 6 / (1 - 3/4) = 24
        listOf(1, 5, 5, 5),   // 5 * (5 - 1/5) = 24
        listOf(3, 3, 7, 7),   // 7 * (3 + 3/7) = 24
        listOf(4, 4, 7, 7),   // 7 * (4 - 4/7) = 24
        listOf(1, 4, 5, 6),   // 4 / (1 - 5/6) = 24
        listOf(2, 5, 5, 10),  // (5 - 2/10) * 5 = 24
        listOf(2, 7, 7, 10),  // (2 + 10/7) * 7 = 24
        listOf(1, 6, 6, 8),   // 6 / (1 - 6/8) = 24
        listOf(2, 4, 10, 10), // (2 + 4/10) * 10 = 24
        listOf(3, 8, 8, 10),  // (8 * 10 - 8) / 3 = 24
        listOf(4, 6, 6, 9),   // (9 - 6) * 6 + 6? -> 4*6*(9-8) etc., verified by solver
        listOf(2, 3, 7, 11),
        listOf(5, 5, 7, 11),
        listOf(3, 4, 7, 9),
        listOf(2, 6, 9, 11),
        listOf(4, 7, 8, 11),
        listOf(3, 5, 9, 13)
    )

    private val fallbackEasy = listOf(2, 3, 4, 6)
    private val fallbackMedium = listOf(3, 4, 6, 8)
    private val fallbackHard = listOf(3, 3, 8, 8)

    fun findSolutionSteps(
        values: List<Rational>,
        target: Int,
        allowFractions: Boolean,
        allowNegativeIntermediates: Boolean = allowFractions
    ): List<Target24Step>? {
        if (values.isEmpty()) return null
        if (values.size == 1) {
            return if (values[0].matchesInt(target)) emptyList() else null
        }

        val n = values.size
        for (i in 0 until n) {
            for (j in i + 1 until n) {
                val a = values[i]
                val b = values[j]
                val remaining = ArrayList<Rational>(n - 1)
                for (k in 0 until n) {
                    if (k != i && k != j) remaining.add(values[k])
                }

                // Candidate operations for pair (a, b)
                val candidates = buildPairOperations(a, b, allowFractions, allowNegativeIntermediates)
                for (step in candidates) {
                    remaining.add(step.result)
                    val tail = findSolutionSteps(remaining, target, allowFractions, allowNegativeIntermediates)
                    if (tail != null) {
                        val full = ArrayList<Target24Step>(tail.size + 1)
                        full.add(step)
                        full.addAll(tail)
                        return full
                    }
                    remaining.removeAt(remaining.lastIndex)
                }
            }
        }
        return null
    }

    fun findSolutionForInts(
        numbers: List<Int>,
        target: Int,
        allowFractions: Boolean
    ): List<Target24Step>? = findSolutionSteps(
        values = numbers.map { Rational.of(it) },
        target = target,
        allowFractions = allowFractions
    )

    private fun buildPairOperations(
        a: Rational,
        b: Rational,
        allowFractions: Boolean,
        allowNegativeIntermediates: Boolean
    ): List<Target24Step> {
        val out = ArrayList<Target24Step>(6)

        fun tryAdd(left: Rational, op: Target24Op, right: Rational) {
            val res = op.apply(left, right, allowFractions) ?: return
            if (!allowNegativeIntermediates && res.num < 0) return
            out.add(Target24Step(left, op, right, res))
        }

        // Commutative ops once
        tryAdd(a, Target24Op.ADD, b)
        tryAdd(a, Target24Op.MUL, b)

        // Non-commutative subtraction
        tryAdd(a, Target24Op.SUB, b)
        if (a != b) tryAdd(b, Target24Op.SUB, a)

        // Non-commutative division
        if (b.num != 0) tryAdd(a, Target24Op.DIV, b)
        if (a != b && a.num != 0) tryAdd(b, Target24Op.DIV, a)

        return out
    }

    fun generatePuzzle(
        difficulty: Difficulty,
        rng: Random = Random.Default,
        avoidSignature: String? = null
    ): Target24Puzzle {
        val allowFractions = difficulty == Difficulty.HARD || difficulty == Difficulty.EXPERT
        val target = when (difficulty) {
            Difficulty.EASY -> easyTargets[rng.nextInt(easyTargets.size)]
            Difficulty.MEDIUM, Difficulty.HARD, Difficulty.EXPERT -> 24
        }

        // For HARD / EXPERT, mix curated classics (~45% chance) with fresh high-card draws (1..13)
        if ((difficulty == Difficulty.HARD || difficulty == Difficulty.EXPERT) && rng.nextFloat() < 0.45f) {
            val shuffledPool = hardCuratedHands.shuffled(rng)
            for (hand in shuffledPool) {
                val sortedSig = hand.sorted().joinToString(",")
                if (sortedSig == avoidSignature) continue
                val sol = findSolutionForInts(hand, 24, allowFractions = true)
                if (sol != null) {
                    return Target24Puzzle(
                        numbers = hand.shuffled(rng),
                        target = 24,
                        allowFractions = true,
                        difficulty = difficulty,
                        sampleSolution = sol
                    )
                }
            }
        }

        val maxCard = when (difficulty) {
            Difficulty.EASY -> 8
            Difficulty.MEDIUM -> 10
            Difficulty.HARD, Difficulty.EXPERT -> 13
        }

        repeat(160) {
            val nums = List(4) { rng.nextInt(1, maxCard + 1) }
            val sig = nums.sorted().joinToString(",")
            if (sig == avoidSignature) return@repeat
            // Avoid trivially degenerate all-same-number hands on Easy/Medium
            if (nums.distinct().size < 2) return@repeat

            val sol = findSolutionForInts(nums, target, allowFractions = allowFractions)
            if (sol != null) {
                return Target24Puzzle(
                    numbers = nums,
                    target = target,
                    allowFractions = allowFractions,
                    difficulty = difficulty,
                    sampleSolution = sol
                )
            }
        }

        // Deterministic fallback if random draws do not yield a solution in 160 attempts
        val fbNums = when (difficulty) {
            Difficulty.EASY -> fallbackEasy
            Difficulty.MEDIUM -> fallbackMedium
            Difficulty.HARD, Difficulty.EXPERT -> fallbackHard
        }
        val fbTarget = 24
        val fbSol = findSolutionForInts(fbNums, fbTarget, allowFractions = allowFractions)
            ?: emptyList()
        return Target24Puzzle(
            numbers = fbNums.shuffled(rng),
            target = fbTarget,
            allowFractions = allowFractions,
            difficulty = difficulty,
            sampleSolution = fbSol
        )
    }
}
