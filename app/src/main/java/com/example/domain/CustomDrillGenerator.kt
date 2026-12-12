package com.example.domain

import com.example.data.model.MathQuestion
import com.example.data.model.OperationType
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.random.Random

data class CustomDrillConfig(
    val title: String = "Custom Drill",
    val operations: Set<OperationType> = setOf(
        OperationType.ADD,
        OperationType.SUB,
        OperationType.MUL,
        OperationType.DIV
    ),
    val minA: Int = 2,
    val maxA: Int = 50,
    val minB: Int = 2,
    val maxB: Int = 12,
    val allowNegatives: Boolean = false,
    val durationSeconds: Int = 120
) {
    internal val possiblePercentages by lazy { CustomDrillGenerator.percentageChoices(this) }
    val hasValidRanges: Boolean
        get() = OperationType.PERCENT !in operations || possiblePercentages.isNotEmpty()
}

data class CustomDrillPreset(
    val id: String,
    val name: String,
    val subtitle: String,
    val config: CustomDrillConfig
)

/**
 * Stateful anti-repetition session for Custom Drill Lab runs.
 * Guarantees canonical deduplication (e.g., 14 + 9 and 9 + 14 share one key),
 * avoids consecutive identical operations or A-B-A-B ping-pong, prevents back-to-back
 * answer echoes, randomizes operand order on commutative ops, and supports wider clean % pools.
 */
class CustomDrillSession(private val rng: Random = Random.Default) {
    private val sessionSignatures = LinkedHashSet<String>()
    private val recentSignatures = ArrayDeque<String>(40)
    private val recentOps = ArrayDeque<OperationType>(5)
    private val recentAnswers = ArrayDeque<Int>(3)

    fun reset() {
        sessionSignatures.clear()
        recentSignatures.clear()
        recentOps.clear()
        recentAnswers.clear()
    }

    fun nextQuestion(config: CustomDrillConfig): MathQuestion {
        val activeOps = config.operations
            .filter { it in CustomDrillGenerator.supportedOperations }
            .ifEmpty { listOf(OperationType.ADD) }

        var chosen: CustomDrillGenerator.GeneratedCandidate? = null
        var fallbackNotRecent: CustomDrillGenerator.GeneratedCandidate? = null
        var fallbackAny: CustomDrillGenerator.GeneratedCandidate? = null

        for (attempt in 0 until 45) {
            val op = pickBalancedOp(activeOps)
            val candidate = CustomDrillGenerator.generateCandidate(config, op, rng)
            fallbackAny = candidate

            val seenSession = sessionSignatures.contains(candidate.signature)
            val seenRecent = recentSignatures.contains(candidate.signature)
            val answerEcho = recentAnswers.contains(candidate.question.correctAnswer)

            if (!seenRecent && fallbackNotRecent == null) {
                fallbackNotRecent = candidate
            }

            if (!seenSession && (!answerEcho || attempt > 24)) {
                chosen = candidate
                break
            }
        }

        val finalCandidate = chosen ?: fallbackNotRecent ?: fallbackAny
            ?: CustomDrillGenerator.generateCandidate(config, activeOps.first(), rng)

        sessionSignatures.add(finalCandidate.signature)
        recentSignatures.addLast(finalCandidate.signature)
        if (recentSignatures.size > 36) recentSignatures.removeFirst()

        recentOps.addLast(finalCandidate.question.operation)
        if (recentOps.size > 4) recentOps.removeFirst()

        recentAnswers.addLast(finalCandidate.question.correctAnswer)
        if (recentAnswers.size > 3) recentAnswers.removeFirst()

        return finalCandidate.question
    }

    private fun pickBalancedOp(activeOps: List<OperationType>): OperationType {
        if (activeOps.size <= 1) return activeOps.first()
        val last = recentOps.lastOrNull()
        val secondLast = if (recentOps.size >= 2) recentOps[recentOps.size - 2] else null
        val thirdLast = if (recentOps.size >= 3) recentOps[recentOps.size - 3] else null

        val filtered = activeOps.filter { op ->
            if (op == last) return@filter false
            // Break A-B-A-B ping-pong when 3+ ops are active
            if (activeOps.size >= 3 && thirdLast != null && last == thirdLast && op == secondLast) {
                return@filter false
            }
            true
        }
        return (if (filtered.isNotEmpty()) filtered else activeOps.filter { it != last }.ifEmpty { activeOps })
            .random(rng)
    }
}

object CustomDrillGenerator {

    internal data class GeneratedCandidate(
        val question: MathQuestion,
        val signature: String
    )

    private val idCounter = AtomicInteger(1000)

    val presets: List<CustomDrillPreset> = listOf(
        CustomDrillPreset(
            id = "zetamac",
            name = "Zetamac Classic",
            subtitle = "2m · (+/−/×/÷) Quant standard",
            config = CustomDrillConfig(
                title = "Zetamac Classic",
                operations = setOf(OperationType.ADD, OperationType.SUB, OperationType.MUL, OperationType.DIV),
                minA = 2, maxA = 100, minB = 2, maxB = 12,
                allowNegatives = false, durationSeconds = 120
            )
        ),
        CustomDrillPreset(
            id = "mul_2x1",
            name = "2-Digit × 1-Digit",
            subtitle = "60s · Fast mental products",
            config = CustomDrillConfig(
                title = "2-Digit × 1-Digit",
                operations = setOf(OperationType.MUL),
                minA = 12, maxA = 99, minB = 3, maxB = 9,
                allowNegatives = false, durationSeconds = 60
            )
        ),
        CustomDrillPreset(
            id = "squares_50",
            name = "Squares 11–50",
            subtitle = "60s · Exam recall sprint",
            config = CustomDrillConfig(
                title = "Squares 11–50",
                operations = setOf(OperationType.SQUARES),
                minA = 11, maxA = 50, minB = 2, maxB = 12,
                allowNegatives = false, durationSeconds = 60
            )
        ),
        CustomDrillPreset(
            id = "cat_pct",
            name = "CAT Percentages",
            subtitle = "2m · Mental % fluency",
            config = CustomDrillConfig(
                title = "CAT Percentages",
                operations = setOf(OperationType.PERCENT),
                minA = 10, maxA = 90, minB = 20, maxB = 400,
                allowNegatives = false, durationSeconds = 120
            )
        ),
        CustomDrillPreset(
            id = "neg_blitz",
            name = "Negative Blitz",
            subtitle = "60s · Signed arithmetic",
            config = CustomDrillConfig(
                title = "Negative Blitz",
                operations = setOf(OperationType.ADD, OperationType.SUB),
                minA = 5, maxA = 60, minB = 5, maxB = 60,
                allowNegatives = true, durationSeconds = 60
            )
        )
    )

    val supportedOperations: List<OperationType> = listOf(
        OperationType.ADD,
        OperationType.SUB,
        OperationType.MUL,
        OperationType.DIV,
        OperationType.SQUARES,
        OperationType.PERCENT
    )

    fun generateQuestion(
        config: CustomDrillConfig,
        rng: Random = Random.Default
    ): MathQuestion {
        val activeOps = config.operations.filter { it in supportedOperations }.ifEmpty { listOf(OperationType.ADD) }
        return generateCandidate(config, activeOps.random(rng), rng).question
    }

    internal fun generateCandidate(
        config: CustomDrillConfig,
        op: OperationType,
        rng: Random
    ): GeneratedCandidate {
        val loA = minOf(config.minA, config.maxA).coerceAtLeast(1)
        val hiA = maxOf(config.minA, config.maxA).coerceAtLeast(loA)
        val loB = minOf(config.minB, config.maxB).coerceAtLeast(1)
        val hiB = maxOf(config.minB, config.maxB).coerceAtLeast(loB)
        val qId = idCounter.incrementAndGet()

        return when (op) {
            OperationType.ADD -> {
                val aRaw = rng.nextInt(loA, hiA + 1)
                val bRaw = rng.nextInt(loB, hiB + 1)
                val a = if (config.allowNegatives && rng.nextInt(3) == 0) -aRaw else aRaw
                val b = if (config.allowNegatives && a > 0 && rng.nextInt(4) == 0) -bRaw else bRaw
                val ans = a + b
                val flip = rng.nextBoolean()
                val left = if (flip) b else a
                val right = if (flip) a else b
                val expr = if (right < 0) "$left + ($right)" else "$left + $right"
                val sig = "ADD:${minOf(a, b)}:${maxOf(a, b)}"
                GeneratedCandidate(
                    question = MathQuestion(
                        id = qId,
                        expression = expr,
                        correctAnswer = ans,
                        operation = OperationType.ADD,
                        tier = 2,
                        shortcutHint = "Split tens and ones: $expr = $ans"
                    ),
                    signature = sig
                )
            }

            OperationType.SUB -> {
                var a = rng.nextInt(loA, hiA + 1)
                var b = rng.nextInt(loB, hiB + 1)
                if (config.allowNegatives) {
                    if (rng.nextInt(4) == 0) a = -a
                } else if (a < b) {
                    val tmp = a
                    a = b
                    b = tmp
                }
                val ans = a - b
                val hint = if (ans < 0) {
                    "Flip and negate: −(${abs(b - a)}) = $ans"
                } else {
                    "Count up from $b to $a -> $ans"
                }
                GeneratedCandidate(
                    question = MathQuestion(
                        id = qId,
                        expression = "$a − $b",
                        correctAnswer = ans,
                        operation = OperationType.SUB,
                        tier = 2,
                        shortcutHint = hint
                    ),
                    signature = "SUB:$a:$b"
                )
            }

            OperationType.MUL -> {
                val a = rng.nextInt(loA, hiA + 1)
                val b = rng.nextInt(loB, hiB + 1)
                val ans = a * b
                val flip = rng.nextBoolean()
                val left = if (flip) b else a
                val right = if (flip) a else b
                val big = maxOf(a, b)
                val small = minOf(a, b)
                val tens = (big / 10) * 10
                val ones = big % 10
                val hint = if (tens > 0 && ones > 0) {
                    "Split: ($tens × $small) + ($ones × $small) = ${tens * small} + ${ones * small} = $ans"
                } else {
                    "$left × $right = $ans"
                }
                GeneratedCandidate(
                    question = MathQuestion(
                        id = qId,
                        expression = "$left × $right",
                        correctAnswer = ans,
                        operation = OperationType.MUL,
                        tier = 2,
                        shortcutHint = hint
                    ),
                    signature = "MUL:${minOf(a, b)}:${maxOf(a, b)}"
                )
            }

            OperationType.DIV -> {
                val divisor = rng.nextInt(loB.coerceAtLeast(2), hiB.coerceAtLeast(2) + 1)
                val quotient = rng.nextInt(loA.coerceAtLeast(2), hiA.coerceAtLeast(2) + 1)
                val dividend = divisor * quotient
                GeneratedCandidate(
                    question = MathQuestion(
                        id = qId,
                        expression = "$dividend ÷ $divisor",
                        correctAnswer = quotient,
                        operation = OperationType.DIV,
                        tier = 2,
                        shortcutHint = "$divisor × $quotient = $dividend"
                    ),
                    signature = "DIV:$dividend:$divisor"
                )
            }

            OperationType.SQUARES -> {
                val n = rng.nextInt(loA, hiA + 1)
                val ans = n * n
                GeneratedCandidate(
                    question = MathQuestion(
                        id = qId,
                        expression = "${n}²",
                        correctAnswer = ans,
                        operation = OperationType.SQUARES,
                        tier = 3,
                        shortcutHint = "${n}² = $n × $n = $ans"
                    ),
                    signature = "SQ:$n"
                )
            }

            OperationType.PERCENT -> {
                require(config.hasValidRanges) { "Choose ranges with a whole-number percentage result." }
                val pct = config.possiblePercentages.random(rng)
                val step = 100 / gcd(pct, 100)
                val minMult = ((loB + step - 1) / step).coerceAtLeast(1)
                val maxMult = hiB / step
                val base = rng.nextInt(minMult, maxMult + 1) * step
                val ans = (pct * base) / 100
                val tenPctLabel = if (base % 10 == 0) "${base / 10}" else "${base / 10.0}"
                GeneratedCandidate(
                    question = MathQuestion(
                        id = qId,
                        expression = "$pct% of $base",
                        correctAnswer = ans,
                        operation = OperationType.PERCENT,
                        tier = 3,
                        shortcutHint = "10% of $base = $tenPctLabel -> $pct% = $ans"
                    ),
                    signature = "PCT:$pct:$base"
                )
            }

            else -> {
                val a = rng.nextInt(loA, hiA + 1)
                val b = rng.nextInt(loB, hiB + 1)
                GeneratedCandidate(
                    question = MathQuestion(qId, "$a + $b", a + b, OperationType.ADD, 1, shortcutHint = "$a + $b = ${a + b}"),
                    signature = "ADD:${minOf(a, b)}:${maxOf(a, b)}"
                )
            }
        }
    }

    internal fun percentageChoices(config: CustomDrillConfig): List<Int> {
        val lo = minOf(config.minB, config.maxB).coerceAtLeast(1)
        val hi = maxOf(config.minB, config.maxB).coerceAtLeast(lo)
        val rates = minOf(config.minA, config.maxA).coerceAtLeast(1)..maxOf(config.minA, config.maxA)
        val exact = rates.filter { pct ->
            val step = 100 / gcd(pct, 100)
            (lo + step - 1) / step <= hi / step
        }
        return exact.filter { it % 5 == 0 || it % 4 == 0 }.ifEmpty { exact }
    }

    private fun gcd(a: Int, b: Int): Int {
        var x = abs(a)
        var y = abs(b)
        while (y != 0) {
            val t = x % y
            x = y
            y = t
        }
        return if (x == 0) 1 else x
    }

    fun generatePreview(config: CustomDrillConfig, count: Int = 3): List<String> {
        if (!config.hasValidRanges) return emptyList()
        val previewSession = CustomDrillSession(Random(config.hashCode() * 31 + 7))
        return List(count) { previewSession.nextQuestion(config).expression }
    }
}
