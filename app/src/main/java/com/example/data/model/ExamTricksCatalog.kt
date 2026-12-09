package com.example.data.model

import kotlin.math.abs
import kotlin.random.Random

enum class ExamTrickTier(
    val label: String,
    val accentHex: Long
) {
    CORE("Core", 0xFF22C55E),
    TACTICAL("Tactical", 0xFF38BDF8),
    MASTER("Master", 0xFFF59E0B)
}

data class ExamLessonStep(
    val stepTitle: String,
    val mathDisplay: String,
    val takeaway: String
)

data class ExamPracticeProblem(
    val expression: String,
    val answer: Int,
    val stepHint: String
)

data class ExamTrickLesson(
    val id: String,
    val title: String,
    val subtitle: String,
    val examTag: String,
    val tier: ExamTrickTier,
    val speedGainLabel: String,
    val formula: String,
    val exampleProblem: String,
    val steps: List<ExamLessonStep>,
    val rewardCoins: Int,
    val rewardXp: Int,
    val accentHex: Long,
    val generatePractice: (Random) -> ExamPracticeProblem
)

object ExamTricksCatalog {

    val lessons: List<ExamTrickLesson> = listOf(
        // Core tier (60–70 coins)
        ExamTrickLesson(
            id = "trick_scale25",
            title = "Instant ×25, ×125 & ÷5",
            subtitle = "Replace multiplication with halving & doubling",
            examTag = "SSC / QUANT",
            tier = ExamTrickTier.CORE,
            speedGainLabel = "4× Faster",
            formula = "×25 = ÷4 × 100   ·   ×125 = ÷8 × 1000   ·   ÷5 = ×2 ÷ 10",
            exampleProblem = "64 × 25 = 1600  ·  48 × 125 = 6000",
            rewardCoins = 60,
            rewardXp = 65,
            accentHex = 0xFF0EA5E9,
            steps = listOf(
                ExamLessonStep(
                    stepTitle = "Swap ×25 for ÷4 then add 00",
                    mathDisplay = "64 × 25  ->  64 ÷ 4 = 16  ->  1600",
                    takeaway = "Since 25 = 100/4, halving twice beats multiplying by 25."
                ),
                ExamLessonStep(
                    stepTitle = "Swap ×125 for ÷8 then add 000",
                    mathDisplay = "48 × 125  ->  48 ÷ 8 = 6  ->  6000",
                    takeaway = "Since 125 = 1000/8, three halves finish it immediately."
                ),
                ExamLessonStep(
                    stepTitle = "Swap ÷5 for ×2 then drop a 0",
                    mathDisplay = "340 ÷ 5  ->  340 × 2 = 680  ->  68",
                    takeaway = "Doubling mentally is twice as fast as dividing by 5."
                )
            ),
            generatePractice = { rng ->
                when (rng.nextInt(3)) {
                    0 -> {
                        val q = rng.nextInt(4, 24)
                        val a = q * 4
                        ExamPracticeProblem(
                            expression = "$a × 25",
                            answer = a * 25,
                            stepHint = "$a ÷ 4 = $q, append 00 -> ${q * 100}"
                        )
                    }
                    1 -> {
                        val q = rng.nextInt(2, 12)
                        val a = q * 8
                        ExamPracticeProblem(
                            expression = "$a × 125",
                            answer = a * 125,
                            stepHint = "$a ÷ 8 = $q, append 000 -> ${q * 1000}"
                        )
                    }
                    else -> {
                        val base = rng.nextInt(12, 95)
                        val a = base * 5
                        ExamPracticeProblem(
                            expression = "$a ÷ 5",
                            answer = base,
                            stepHint = "Double $a = ${a * 2}, divide by 10 -> $base"
                        )
                    }
                }
            }
        ),

        ExamTrickLesson(
            id = "trick_pct_split",
            title = "10% · 5% · 1% Decomposition",
            subtitle = "Compute awkward percentages like 17% or 23% cleanly",
            examTag = "CAT / GMAT",
            tier = ExamTrickTier.CORE,
            speedGainLabel = "3× Faster",
            formula = "17% = 10% + 5% + 2×(1%)   ·   19% = 20% − 1%",
            exampleProblem = "17% of 300 = 30 + 15 + 6 = 51",
            rewardCoins = 60,
            rewardXp = 65,
            accentHex = 0xFFFB7185,
            steps = listOf(
                ExamLessonStep(
                    stepTitle = "Grab 10% and 1% immediately",
                    mathDisplay = "Base 300  ->  10% = 30,  5% = 15,  1% = 3",
                    takeaway = "Decimal shifts give instant building blocks."
                ),
                ExamLessonStep(
                    stepTitle = "Assemble the target percent",
                    mathDisplay = "17% = 10% + 5% + 2% = 30 + 15 + 6",
                    takeaway = "Or subtract near a round ten: 19% = 20% − 1%."
                ),
                ExamLessonStep(
                    stepTitle = "Sum left-to-right",
                    mathDisplay = "30 + 15 + 6 = 51",
                    takeaway = "Also use symmetry: x% of y = y% of x (e.g. 16% of 50 = 50% of 16)."
                )
            ),
            generatePractice = { rng ->
                val pct = listOf(11, 12, 14, 16, 17, 18, 19, 21, 22, 23, 24).random(rng)
                val base = listOf(100, 200, 300, 400, 500, 600).random(rng)
                val ans = (pct * base) / 100
                val ten = base / 10
                val one = base / 100
                ExamPracticeProblem(
                    expression = "$pct% of $base",
                    answer = ans,
                    stepHint = "10% = $ten, 1% = $one -> $pct × $one = $ans"
                )
            }
        ),

        ExamTrickLesson(
            id = "trick_complement",
            title = "All from 9, Last from 10",
            subtitle = "Subtract from 1000s in one scan without borrowing",
            examTag = "SSC / QUANT",
            tier = ExamTrickTier.CORE,
            speedGainLabel = "5× Faster",
            formula = "10ⁿ − xyz = (9−x)(9−y)(10−z)",
            exampleProblem = "1000 − 364 = 636  ·  4000 − 1368 = 2632",
            rewardCoins = 60,
            rewardXp = 65,
            accentHex = 0xFF22C55E,
            steps = listOf(
                ExamLessonStep(
                    stepTitle = "Drop the leading thousand by 1",
                    mathDisplay = "4000 − 1368  ->  (3 − 1) = 2___",
                    takeaway = "Handle the thousands digit first: subtract 1 extra for the borrow."
                ),
                ExamLessonStep(
                    stepTitle = "Subtract middle digits from 9",
                    mathDisplay = "9 − 3 = 6,   9 − 6 = 3  ->  263_",
                    takeaway = "Every digit before the last is paired to 9."
                ),
                ExamLessonStep(
                    stepTitle = "Subtract the final digit from 10",
                    mathDisplay = "10 − 8 = 2  =>  2632",
                    takeaway = "Eliminates cascading borrows across multiple zeros in DI tables."
                )
            ),
            generatePractice = { rng ->
                val thousands = rng.nextInt(1, 6)
                val subThousands = if (thousands == 1) 0 else rng.nextInt(0, thousands)
                val d1 = rng.nextInt(1, 10)
                val d2 = rng.nextInt(0, 10)
                val d3 = rng.nextInt(1, 10) // non-zero units digit for clean "last from 10"
                val sub = subThousands * 1000 + d1 * 100 + d2 * 10 + d3
                val top = thousands * 1000
                val ans = top - sub
                val lead = thousands - 1 - subThousands
                val leadHint = if (lead > 0) "Lead: ${thousands - 1}−$subThousands=$lead, " else ""
                ExamPracticeProblem(
                    expression = "$top − $sub",
                    answer = ans,
                    stepHint = "${leadHint}9−$d1=${9 - d1}, 9−$d2=${9 - d2}, 10−$d3=${10 - d3} -> $ans"
                )
            }
        ),

        ExamTrickLesson(
            id = "trick_squares50",
            title = "Squares Near 50 & Ending in 5",
            subtitle = "Read off 4-digit squares without carrying",
            examTag = "SSC / QUANT",
            tier = ExamTrickTier.CORE,
            speedGainLabel = "4× Faster",
            formula = "(50 ± d)² = (25 ± d) | d²    ·    (n5)² = n(n+1) | 25",
            exampleProblem = "46² = 2116  ·  75² = 5625",
            rewardCoins = 65,
            rewardXp = 70,
            accentHex = 0xFF818CF8,
            steps = listOf(
                ExamLessonStep(
                    stepTitle = "Anchor at 25 for numbers near 50",
                    mathDisplay = "46 is 4 below 50  =>  25 − 4 = 21",
                    takeaway = "Because 50² = 2500, always add or subtract d from 25."
                ),
                ExamLessonStep(
                    stepTitle = "Append d² as the final 2 digits",
                    mathDisplay = "4² = 16  =>  21 | 16 = 2116",
                    takeaway = "For 57²: 25 + 7 = 32, and 7² = 49 => 3249."
                ),
                ExamLessonStep(
                    stepTitle = "Bonus: Any number ending in 5",
                    mathDisplay = "75² => 7 × 8 = 56, then 25 => 5625",
                    takeaway = "Multiply the tens digit by the next integer and tack on 25."
                )
            ),
            generatePractice = { rng ->
                if (rng.nextInt(3) == 0) {
                    val tens = rng.nextInt(2, 12)
                    val n = tens * 10 + 5
                    ExamPracticeProblem(
                        expression = "${n}²",
                        answer = n * n,
                        stepHint = "Ends in 5: $tens × ${tens + 1} = ${tens * (tens + 1)}, append 25 -> ${n * n}"
                    )
                } else {
                    val d = listOf(
                        -14, -13, -12, -11, -9, -8, -7, -6, -4, -3, -2,
                        2, 3, 4, 6, 7, 8, 9, 11, 12, 13, 14
                    ).random(rng)
                    val n = 50 + d
                    val dSq = d * d
                    val carry = dSq / 100
                    val left = 25 + d + carry
                    val right = (dSq % 100).toString().padStart(2, '0')
                    ExamPracticeProblem(
                        expression = "${n}²",
                        answer = n * n,
                        stepHint = "Offset $d from 50: 25+($d)=${25 + d}, ${abs(d)}²=$dSq -> $left|$right = ${n * n}"
                    )
                }
            }
        ),

        ExamTrickLesson(
            id = "trick_cuberoot",
            title = "Instant 2-Second Cube Root",
            subtitle = "Decode any 6-digit perfect cube mentally",
            examTag = "SSC / QUANT",
            tier = ExamTrickTier.CORE,
            speedGainLabel = "10× Faster",
            formula = "Units map: 2↔8, 3↔7, others stay · Tens: max k³ ≤ left block",
            exampleProblem = "³√175616 -> 5|6 = 56  ·  ³√314432 -> 6|8 = 68",
            rewardCoins = 70,
            rewardXp = 75,
            accentHex = 0xFF06B6D4,
            steps = listOf(
                ExamLessonStep(
                    stepTitle = "Split off the last 3 digits",
                    mathDisplay = "³√175 | 616  ->  units digit is 6",
                    takeaway = "Only 2↔8 and 3↔7 swap units digits; 0,1,4,5,6,9 stay identical."
                ),
                ExamLessonStep(
                    stepTitle = "Bound the left block by cubes",
                    mathDisplay = "5³ = 125 ≤ 175 < 216 = 6³  =>  tens = 5",
                    takeaway = "Memorize 1³..9³ (1, 8, 27, 64, 125, 216, 343, 512, 729)."
                ),
                ExamLessonStep(
                    stepTitle = "Combine tens & units digits",
                    mathDisplay = "5 and 6  =>  ³√175616 = 56",
                    takeaway = "Zero prime factorization needed — works for all 2-digit cubes."
                )
            ),
            generatePractice = { rng ->
                var n = rng.nextInt(12, 95)
                if (n % 10 == 0) n += 3
                val cube = n * n * n
                val left = cube / 1000
                val last = cube % 10
                val tens = n / 10
                val units = n % 10
                val tCube = tens * tens * tens
                val nextCube = (tens + 1) * (tens + 1) * (tens + 1)
                ExamPracticeProblem(
                    expression = "³√$cube",
                    answer = n,
                    stepHint = "Ends in $last -> units $units; $tCube ≤ $left < $nextCube -> tens $tens => $n"
                )
            }
        ),

        // Tactical tier (90–100 coins)
        ExamTrickLesson(
            id = "trick_diff_sq",
            title = "Difference of Squares",
            subtitle = "Multiply symmetric pairs around a round ten",
            examTag = "OLYMPIAD",
            tier = ExamTrickTier.TACTICAL,
            speedGainLabel = "5× Faster",
            formula = "(m − d)(m + d) = m² − d²",
            exampleProblem = "28 × 32 = 30² − 2² = 896",
            rewardCoins = 90,
            rewardXp = 100,
            accentHex = 0xFFF59E0B,
            steps = listOf(
                ExamLessonStep(
                    stepTitle = "Spot the clean midpoint",
                    mathDisplay = "28 and 32 sit ±2 around 30",
                    takeaway = "Any two numbers with the same parity share an integer midpoint."
                ),
                ExamLessonStep(
                    stepTitle = "Square the round midpoint",
                    mathDisplay = "30² = 900",
                    takeaway = "Multiples of 10 square cleanly in one glance."
                ),
                ExamLessonStep(
                    stepTitle = "Subtract the gap squared",
                    mathDisplay = "900 − 2² = 900 − 4 = 896",
                    takeaway = "Also kills products like 47 × 53 = 2500 − 9 = 2491."
                )
            ),
            generatePractice = { rng ->
                val mid = listOf(20, 30, 40, 50, 60, 70, 80).random(rng)
                val gap = rng.nextInt(1, 6)
                val a = mid - gap
                val b = mid + gap
                ExamPracticeProblem(
                    expression = "$a × $b",
                    answer = a * b,
                    stepHint = "Midpoint $mid (±$gap): ${mid}² − ${gap}² = ${mid * mid} − ${gap * gap} = ${a * b}"
                )
            }
        ),

        ExamTrickLesson(
            id = "trick_divisibility",
            title = "Mod 9 & Mod 11 Missing Digit",
            subtitle = "Find unknown digits in 5-digit multiples without dividing",
            examTag = "SSC / QUANT",
            tier = ExamTrickTier.TACTICAL,
            speedGainLabel = "6× Faster",
            formula = "÷9: Σ digits ≡ 0 (mod 9)   ·   ÷11: (Odd pos) − (Even pos) ≡ 0 (mod 11)",
            exampleProblem = "47x85 ÷ 9 => x = 3   ·   9x52 ÷ 11 => x = 1",
            rewardCoins = 90,
            rewardXp = 100,
            accentHex = 0xFF10B981,
            steps = listOf(
                ExamLessonStep(
                    stepTitle = "Cast out 9s for ÷9",
                    mathDisplay = "47x85: (4+5=9 drop!), 7+8=15 -> 6 + x = 9  =>  x = 3",
                    takeaway = "Drop pairs summing to 9 first so you only add small leftovers."
                ),
                ExamLessonStep(
                    stepTitle = "Alternate + / − for ÷11",
                    mathDisplay = "9x52: (9 + 5) − (x + 2) = 12 − x ≡ 0 or 11",
                    takeaway = "Subtract even-position sum from odd-position sum; match 0, 11, or −11."
                ),
                ExamLessonStep(
                    stepTitle = "Lock the single valid digit",
                    mathDisplay = "12 − x = 11  =>  x = 1",
                    takeaway = "In 0..9, an alternating-sum shift of ≤9 yields a single unique digit."
                )
            ),
            generatePractice = { rng ->
                if (rng.nextBoolean()) {
                    val x = rng.nextInt(1, 9) // 1..8 ensures unique single digit across 0..9
                    val d1 = rng.nextInt(1, 10)
                    val d2 = rng.nextInt(0, 10)
                    val d3 = rng.nextInt(0, 10)
                    val d4 = (9 - (d1 + d2 + d3 + x) % 9) % 9 // 0..8
                    val sumOthers = d1 + d2 + d3 + d4
                    ExamPracticeProblem(
                        expression = "$d1${d2}x$d3$d4 ÷ 9 -> x?",
                        answer = x,
                        stepHint = "Known digit sum = $sumOthers (mod 9 = ${sumOthers % 9}); ${sumOthers % 9} + x = 9 -> x = $x"
                    )
                } else {
                    val x = rng.nextInt(1, 10)
                    val d1 = rng.nextInt(1, 10)
                    var d3 = rng.nextInt(0, 10)
                    var d4 = ((d1 + d3 - x) % 11 + 11) % 11
                    if (d4 == 10) {
                        d3 = if (d3 < 9) d3 + 1 else 8
                        d4 = ((d1 + d3 - x) % 11 + 11) % 11
                    }
                    ExamPracticeProblem(
                        expression = "${d1}x$d3$d4 ÷ 11 -> x?",
                        answer = x,
                        stepHint = "($d1+$d3) − (x+$d4) = ${d1 + d3} − (x+$d4) ≡ 0 (mod 11) -> x = $x"
                    )
                }
            }
        ),

        ExamTrickLesson(
            id = "trick_base100",
            title = "Base-100 Nikhilam",
            subtitle = "Multiply numbers near 100 in 2 seconds",
            examTag = "CAT / GMAT",
            tier = ExamTrickTier.TACTICAL,
            speedGainLabel = "5× Faster",
            formula = "(100 ± a)(100 ± b) = (100 ± a ± b) | (a × b)",
            exampleProblem = "96 × 93 = 8928",
            rewardCoins = 95,
            rewardXp = 105,
            accentHex = 0xFF38BDF8,
            steps = listOf(
                ExamLessonStep(
                    stepTitle = "Find distance from 100",
                    mathDisplay = "96 -> −4   ·   93 -> −7",
                    takeaway = "Measure how far each number sits below or above 100."
                ),
                ExamLessonStep(
                    stepTitle = "Cross-add for the left digits",
                    mathDisplay = "96 − 7 = 89   (same as 93 − 4)",
                    takeaway = "Either cross-pair gives the first two digits: 89."
                ),
                ExamLessonStep(
                    stepTitle = "Multiply offsets for the last 2 digits",
                    mathDisplay = "(−4) × (−7) = 28  =>  8928",
                    takeaway = "Pad with a leading 0 if the product is single-digit (e.g. 06)."
                )
            ),
            generatePractice = { rng ->
                val above = rng.nextBoolean()
                if (above) {
                    val d1 = rng.nextInt(2, 10)
                    val d2 = rng.nextInt(2, 10)
                    val a = 100 + d1
                    val b = 100 + d2
                    val left = a + d2
                    val right = (d1 * d2).toString().padStart(2, '0')
                    ExamPracticeProblem(
                        expression = "$a × $b",
                        answer = a * b,
                        stepHint = "Offsets +$d1, +$d2 -> Left: $a+$d2=$left, Right: $d1×$d2=$right -> ${a * b}"
                    )
                } else {
                    val d1 = rng.nextInt(2, 10)
                    val d2 = rng.nextInt(2, 10)
                    val a = 100 - d1
                    val b = 100 - d2
                    val left = a - d2
                    val right = (d1 * d2).toString().padStart(2, '0')
                    ExamPracticeProblem(
                        expression = "$a × $b",
                        answer = a * b,
                        stepHint = "Offsets −$d1, −$d2 -> Left: $a−$d2=$left, Right: $d1×$d2=$right -> ${a * b}"
                    )
                }
            }
        ),

        ExamTrickLesson(
            id = "trick_frac_pct",
            title = "Golden Fraction ↔ % Ratios",
            subtitle = "Turn ugly DI percentages into 1-step divisions",
            examTag = "CAT / GMAT",
            tier = ExamTrickTier.TACTICAL,
            speedGainLabel = "6× Faster",
            formula = "12.5%=1/8 · 16.67%=1/6 · 37.5%=3/8 · 62.5%=5/8 · 87.5%=7/8",
            exampleProblem = "37.5% of 64 = (3/8) × 64 = 24",
            rewardCoins = 95,
            rewardXp = 105,
            accentHex = 0xFF34D399,
            steps = listOf(
                ExamLessonStep(
                    stepTitle = "Memorize the eighths family",
                    mathDisplay = "1/8 = 12.5% · 3/8 = 37.5% · 5/8 = 62.5% · 7/8 = 87.5%",
                    takeaway = "Never multiply 37.5% — divide by 8, then multiply by 3."
                ),
                ExamLessonStep(
                    stepTitle = "Divide first to shrink numbers",
                    mathDisplay = "37.5% of 64  ->  64 ÷ 8 = 8",
                    takeaway = "Exam DI tables deliberately pick multiples of 6, 8, and 9."
                ),
                ExamLessonStep(
                    stepTitle = "Scale by the numerator",
                    mathDisplay = "8 × 3 = 24",
                    takeaway = "Keep 1/6 = 16.67%, 1/7 = 14.28%, and 1/9 = 11.11% handy too."
                )
            ),
            generatePractice = { rng ->
                val ratios = listOf(
                    Triple("12.5%", 1, 8),
                    Triple("37.5%", 3, 8),
                    Triple("62.5%", 5, 8),
                    Triple("87.5%", 7, 8),
                    Triple("25%", 1, 4),
                    Triple("75%", 3, 4),
                    Triple("20%", 1, 5),
                    Triple("40%", 2, 5)
                )
                val (label, num, den) = ratios.random(rng)
                val k = rng.nextInt(3, 15)
                val base = den * k
                val ans = num * k
                ExamPracticeProblem(
                    expression = "$label of $base",
                    answer = ans,
                    stepHint = "$label = $num/$den -> $base ÷ $den = $k, then × $num = $ans"
                )
            }
        ),

        ExamTrickLesson(
            id = "trick_cyclicity",
            title = "Power Last-Digit Cyclicity",
            subtitle = "Find the units digit of huge exponents mod 10",
            examTag = "OLYMPIAD",
            tier = ExamTrickTier.TACTICAL,
            speedGainLabel = "10× Faster",
            formula = "dⁿ ≡ dʳ (mod 10), where r = n mod 4 (use 4 if r = 0)",
            exampleProblem = "27³⁵ -> 7³ = 343 -> units digit 3",
            rewardCoins = 95,
            rewardXp = 105,
            accentHex = 0xFFF97316,
            steps = listOf(
                ExamLessonStep(
                    stepTitle = "Keep only the base's last digit",
                    mathDisplay = "27³⁵  ->  same units digit as 7³⁵",
                    takeaway = "Tens & hundreds digits never affect the units digit."
                ),
                ExamLessonStep(
                    stepTitle = "Reduce exponent mod 4",
                    mathDisplay = "35 ÷ 4 leaves remainder 3  (if 0, use 4)",
                    takeaway = "Every digit's power pattern repeats every 1, 2, or 4 steps."
                ),
                ExamLessonStep(
                    stepTitle = "Evaluate the tiny power",
                    mathDisplay = "7³ = 343  =>  units digit is 3",
                    takeaway = "Only 2, 3, 7, 8 cycle by 4; 0, 1, 5, 6 never change; 4, 9 alternate."
                )
            ),
            generatePractice = { rng ->
                val last = listOf(2, 3, 4, 7, 8, 9).random(rng)
                val base = rng.nextInt(1, 10) * 10 + last
                val exp = rng.nextInt(17, 98)
                val rem = exp % 4
                val eff = if (rem == 0) 4 else rem
                var ans = 1
                repeat(eff) { ans = (ans * last) % 10 }
                ExamPracticeProblem(
                    expression = "Units digit of $base^$exp",
                    answer = ans,
                    stepHint = "Base ends in $last; $exp mod 4 -> use $eff: $last^$eff ends in $ans"
                )
            }
        ),

        ExamTrickLesson(
            id = "trick_successive",
            title = "Successive % Change",
            subtitle = "Instant net % for double discounts & growth",
            examTag = "CAT / GMAT",
            tier = ExamTrickTier.TACTICAL,
            speedGainLabel = "5× Faster",
            formula = "Net % = a + b + (a × b) / 100",
            exampleProblem = "+20% then +10% => +32%",
            rewardCoins = 100,
            rewardXp = 110,
            accentHex = 0xFF14B8A6,
            steps = listOf(
                ExamLessonStep(
                    stepTitle = "Add the two headline percentages",
                    mathDisplay = "+20 + 10 = 30",
                    takeaway = "Keep signs intact: discounts use minus (e.g. −20)."
                ),
                ExamLessonStep(
                    stepTitle = "Add cross-product ÷ 100",
                    mathDisplay = "(20 × 10) ÷ 100 = +2",
                    takeaway = "Watch out: +20% then −20% equals 0 − 4 = −4%, never 0."
                ),
                ExamLessonStep(
                    stepTitle = "Combine for net %",
                    mathDisplay = "30 + 2 = 32%",
                    takeaway = "High-frequency staple in CAT, GMAT & SSC Profit/Loss."
                )
            ),
            generatePractice = { rng ->
                if (rng.nextInt(3) != 0) {
                    val pairs = listOf(
                        10 to 10, 10 to 20, 10 to 30, 10 to 40, 10 to 50, 10 to 60,
                        20 to 10, 20 to 20, 20 to 30, 20 to 40, 20 to 50, 20 to 60,
                        25 to 20, 25 to 40, 25 to 60, 30 to 20, 30 to 30, 30 to 40,
                        30 to 50, 40 to 25, 40 to 40, 40 to 50, 50 to 20, 50 to 40,
                        15 to 20, 20 to 15, 35 to 20, 45 to 20
                    )
                    val (a, b) = pairs.random(rng)
                    val net = a + b + (a * b) / 100
                    ExamPracticeProblem(
                        expression = "+$a% then +$b% = ?%",
                        answer = net,
                        stepHint = "$a + $b + ($a×$b)/100 = ${a + b} + ${(a * b) / 100} = $net%"
                    )
                } else {
                    // Mixed rise then discount (always positive net %)
                    val mixed = listOf(
                        30 to 10, 40 to 10, 40 to 20, 50 to 10, 50 to 20,
                        50 to 30, 60 to 20, 60 to 25, 75 to 20, 80 to 25, 80 to 30
                    )
                    val (up, down) = mixed.random(rng)
                    val net = up - down - (up * down) / 100
                    ExamPracticeProblem(
                        expression = "+$up% then −$down% = ?%",
                        answer = net,
                        stepHint = "$up − $down − ($up×$down)/100 = ${up - down} − ${(up * down) / 100} = $net%"
                    )
                }
            }
        ),

        ExamTrickLesson(
            id = "trick_alligation",
            title = "Alligation Teeter-Totter",
            subtitle = "Solve mixtures & weighted averages without algebra",
            examTag = "CAT / GMAT",
            tier = ExamTrickTier.TACTICAL,
            speedGainLabel = "4× Faster",
            formula = "Ratio A:B = (B − Mean) : (Mean − A)",
            exampleProblem = "Mix 20% & 50% -> avg 32%  =>  Ratio = 18:12 = 3:2",
            rewardCoins = 100,
            rewardXp = 110,
            accentHex = 0xFFEC4899,
            steps = listOf(
                ExamLessonStep(
                    stepTitle = "Place A and B on a line",
                    mathDisplay = "20% ─────────●──────── 50%   (gap = 30%)",
                    takeaway = "The combined average always sits between A and B."
                ),
                ExamLessonStep(
                    stepTitle = "Split the gap by weight ratio",
                    mathDisplay = "3:2 -> 5 parts -> 30 ÷ 5 = 6% per part",
                    takeaway = "The mean pulls closer to whichever group has larger weight."
                ),
                ExamLessonStep(
                    stepTitle = "Read off mean or opposite quantity",
                    mathDisplay = "Mean = 20 + (2 × 6) = 32%   (inverse gap ratio!)",
                    takeaway = "Heavier weight sits at smaller distance: qty A ∝ (B − Mean)."
                )
            ),
            generatePractice = { rng ->
                val w1 = rng.nextInt(1, 5)
                val w2 = rng.nextInt(1, 5)
                val totalParts = w1 + w2
                val step = rng.nextInt(2, 7)
                val gap = step * totalParts
                val a = listOf(10, 15, 20, 25, 30, 40).random(rng)
                val b = a + gap
                val mean = a + step * w2
                if (rng.nextBoolean()) {
                    ExamPracticeProblem(
                        expression = "Mix $a% & $b% in $w1:$w2 -> ?%",
                        answer = mean,
                        stepHint = "Gap $gap ÷ ${w1}+${w2}=$step/part; move $w2 parts from $a -> $a + ${w2 * step} = $mean"
                    )
                } else {
                    val scale = rng.nextInt(2, 7)
                    val totalQty = totalParts * scale
                    val qtyA = w1 * scale
                    ExamPracticeProblem(
                        expression = "Mix $a & $b -> avg $mean (${totalQty}kg) · $a qty?",
                        answer = qtyA,
                        stepHint = "Inverse gaps (${b - mean}):(${mean - a}) = $w1:$w2 -> $w1/$totalParts × $totalQty = $qtyA"
                    )
                }
            }
        ),

        // Master tier (135–145 coins)
        ExamTrickLesson(
            id = "trick_crisscross",
            title = "Crisscross 2×2 Multiply",
            subtitle = "Multiply any two 2-digit numbers left-to-right",
            examTag = "OLYMPIAD",
            tier = ExamTrickTier.MASTER,
            speedGainLabel = "3× Faster",
            formula = "(10a+b)(10c+d) = 100(ac) + 10(ad+bc) + bd",
            exampleProblem = "34 × 21 = 714",
            rewardCoins = 135,
            rewardXp = 150,
            accentHex = 0xFFA78BFA,
            steps = listOf(
                ExamLessonStep(
                    stepTitle = "Vertical left (hundreds)",
                    mathDisplay = "3 × 2 = 6  (600)",
                    takeaway = "Start from the left to lock in magnitude first."
                ),
                ExamLessonStep(
                    stepTitle = "Cross-sum (tens)",
                    mathDisplay = "(3 × 1) + (4 × 2) = 3 + 8 = 11  (110)",
                    takeaway = "Add immediately to the hundreds block: 600 + 110 = 710."
                ),
                ExamLessonStep(
                    stepTitle = "Vertical right (ones)",
                    mathDisplay = "4 × 1 = 4  =>  710 + 4 = 714",
                    takeaway = "Left-to-right keeps carries from slipping under clock pressure."
                )
            ),
            generatePractice = { rng ->
                val a = rng.nextInt(12, 46)
                val b = rng.nextInt(12, 35)
                val aT = a / 10
                val aU = a % 10
                val bT = b / 10
                val bU = b % 10
                val left = aT * bT * 100
                val mid = (aT * bU + aU * bT) * 10
                val right = aU * bU
                ExamPracticeProblem(
                    expression = "$a × $b",
                    answer = a * b,
                    stepHint = "$left + $mid + $right = ${a * b}"
                )
            }
        ),

        ExamTrickLesson(
            id = "trick_markup_ratio",
            title = "CP↔SP Trap & Reverse %",
            subtitle = "Beat quantity swaps, markup-discounts & base shifts",
            examTag = "CAT / GMAT",
            tier = ExamTrickTier.MASTER,
            speedGainLabel = "5× Faster",
            formula = "CP(A)=SP(B) -> P%=(A−B)/B  ·  +1/n up ↔ −1/(n+1) down",
            exampleProblem = "CP of 25 = SP of 20 => +25%  ·  +40% up, −20% off => +12%",
            rewardCoins = 135,
            rewardXp = 150,
            accentHex = 0xFFEF4444,
            steps = listOf(
                ExamLessonStep(
                    stepTitle = "Flip CP/SP quantity ratios",
                    mathDisplay = "CP of 25 = SP of 20  ->  Profit = (25 − 20) / 20 = 25%",
                    takeaway = "Divide the item surplus by SP quantity, never by CP quantity."
                ),
                ExamLessonStep(
                    stepTitle = "Chain markup & discount directly",
                    mathDisplay = "+40% up, −20% off  ->  40 − 20 − (40×20)/100 = +12%",
                    takeaway = "Discount applies on Marked Price, shrinking the net gain."
                ),
                ExamLessonStep(
                    stepTitle = "Use unit-fraction reciprocals for base flips",
                    mathDisplay = "Price +25% (+1/4)  ->  cut usage by 1/(4+1) = 1/5 = 20%",
                    takeaway = "Going up by 1/n always reverses cleanly by dropping 1/(n+1)."
                )
            ),
            generatePractice = { rng ->
                when (rng.nextInt(3)) {
                    0 -> {
                        val cpSpPairs = listOf(
                            Triple(25, 20, 25), Triple(15, 12, 25), Triple(24, 20, 20),
                            Triple(18, 15, 20), Triple(30, 25, 20), Triple(15, 10, 50),
                            Triple(28, 20, 40), Triple(33, 30, 10), Triple(26, 20, 30),
                            Triple(35, 25, 40), Triple(36, 30, 20), Triple(45, 36, 25),
                            Triple(22, 20, 10), Triple(32, 25, 28), Triple(48, 40, 20)
                        )
                        val (cpN, spN, pct) = cpSpPairs.random(rng)
                        ExamPracticeProblem(
                            expression = "CP of $cpN = SP of $spN -> Profit %?",
                            answer = pct,
                            stepHint = "Gain ${cpN - spN} items on $spN sold -> (${cpN - spN}/$spN)×100 = $pct%"
                        )
                    }
                    1 -> {
                        val markups = listOf(
                            Triple(20, 10, 8), Triple(25, 12, 10), Triple(30, 10, 17),
                            Triple(40, 10, 26), Triple(40, 20, 12), Triple(50, 20, 20),
                            Triple(50, 10, 35), Triple(60, 25, 20), Triple(80, 25, 35),
                            Triple(25, 16, 5), Triple(35, 20, 8), Triple(45, 20, 16),
                            Triple(60, 15, 36), Triple(75, 20, 40), Triple(50, 30, 5)
                        )
                        val (m, d, net) = markups.random(rng)
                        ExamPracticeProblem(
                            expression = "+$m% markup, −$d% off -> Profit %?",
                            answer = net,
                            stepHint = "$m − $d − ($m×$d)/100 = ${m - d} − ${(m * d) / 100} = $net%"
                        )
                    }
                    else -> {
                        val flips = listOf(
                            Triple("+25% rise -> cut ?% to reset", 20, "+1/4 up reverses by −1/5 = 20%"),
                            Triple("−20% drop -> raise ?% to reset", 25, "−1/5 down reverses by +1/4 = 25%"),
                            Triple("+100% rise -> cut ?% to reset", 50, "+1/1 up reverses by −1/2 = 50%"),
                            Triple("−50% drop -> raise ?% to reset", 100, "−1/2 down reverses by +1/1 = 100%"),
                            Triple("−60% drop -> raise ?% to reset", 150, "−3/5 down reverses by +3/2 = 150%"),
                            Triple("+150% rise -> cut ?% to reset", 60, "+3/2 up reverses by −3/5 = 60%"),
                            Triple("−75% drop -> raise ?% to reset", 300, "−3/4 down reverses by +3/1 = 300%"),
                            Triple("+300% rise -> cut ?% to reset", 75, "+3/1 up reverses by −3/4 = 75%"),
                            Triple("−80% drop -> raise ?% to reset", 400, "−4/5 down reverses by +4/1 = 400%"),
                            Triple("+400% rise -> cut ?% to reset", 80, "+4/1 up reverses by −4/5 = 80%")
                        )
                        val (q, ans, hint) = flips.random(rng)
                        ExamPracticeProblem(expression = q, answer = ans, stepHint = hint)
                    }
                }
            }
        ),

        ExamTrickLesson(
            id = "trick_mod_power",
            title = "Negative Remainder & Fermat",
            subtitle = "Reduce huge powers mod d using ±1 anchors",
            examTag = "CAT / GMAT",
            tier = ExamTrickTier.MASTER,
            speedGainLabel = "8× Faster",
            formula = "Group into aᵏ ≡ ±1 (mod d)  ·  (−1)ᵒᵈᵈ ≡ d − 1 (mod d)",
            exampleProblem = "17²⁵ mod 9 ≡ (−1)²⁵ = −1 ≡ 8   ·   2³⁰ mod 7 = (2³)¹⁰ ≡ 1",
            rewardCoins = 140,
            rewardXp = 155,
            accentHex = 0xFF6366F1,
            steps = listOf(
                ExamLessonStep(
                    stepTitle = "Replace base with closest ± remainder",
                    mathDisplay = "17 ÷ 9 leaves 8, which is −1 (mod 9)",
                    takeaway = "A negative remainder of −1 or −2 beats multiplying +8."
                ),
                ExamLessonStep(
                    stepTitle = "Group into a power hitting ±1",
                    mathDisplay = "2³ = 8 ≡ +1 (mod 7)   ·   2³ = 8 ≡ −1 (mod 9)",
                    takeaway = "Divide exponent by group size k and carry only the leftover."
                ),
                ExamLessonStep(
                    stepTitle = "Convert final negative back to positive",
                    mathDisplay = "(−1)²⁵ = −1  =>  9 − 1 = 8 (mod 9)",
                    takeaway = "Classic CAT / Olympiad remainder weapon solved in 4 seconds."
                )
            ),
            generatePractice = { rng ->
                when (rng.nextInt(4)) {
                    0 -> {
                        val mod = listOf(7, 8, 9, 11, 13, 17).random(rng)
                        val k = rng.nextInt(2, 5)
                        val base = k * mod - 1
                        val exp = rng.nextInt(15, 65)
                        val ans = if (exp % 2 == 0) 1 else mod - 1
                        ExamPracticeProblem(
                            expression = "$base^$exp mod $mod",
                            answer = ans,
                            stepHint = "$base ≡ −1 (mod $mod); (−1)^$exp = ${if (ans == 1) "+1" else "−1 ≡ $ans"}"
                        )
                    }
                    1 -> {
                        val k = rng.nextInt(7, 19)
                        val r = rng.nextInt(0, 3)
                        val exp = 3 * k + r
                        val sign = if (k % 2 == 0) 1 else -1
                        val ans = ((sign * (1 shl r)) % 9 + 9) % 9
                        ExamPracticeProblem(
                            expression = "2^$exp mod 9",
                            answer = ans,
                            stepHint = "2³=8≡−1 (mod 9): (2³)^$k × 2^$r ≡ ${if (sign > 0) "+1" else "−1"}×${1 shl r} ≡ $ans (mod 9)"
                        )
                    }
                    2 -> {
                        val k = rng.nextInt(8, 22)
                        val r = rng.nextInt(0, 2)
                        val exp = 2 * k + r
                        val sign = if (k % 2 == 0) 1 else -1
                        val extra = if (r == 1) 5 else 1
                        val ans = ((sign * extra) % 13 + 13) % 13
                        ExamPracticeProblem(
                            expression = "5^$exp mod 13",
                            answer = ans,
                            stepHint = "5²=25≡−1 (mod 13): (5²)^$k × 5^$r ≡ ${if (sign > 0) "+1" else "−1"}×$extra ≡ $ans (mod 13)"
                        )
                    }
                    else -> {
                        val k = rng.nextInt(8, 22)
                        val r = rng.nextInt(0, 3)
                        val exp = 3 * k + r
                        val ans = (1 shl r) % 7
                        ExamPracticeProblem(
                            expression = "2^$exp mod 7",
                            answer = ans,
                            stepHint = "2³=8≡+1 (mod 7): (2³)^$k × 2^$r ≡ 1×${1 shl r} = $ans (mod 7)"
                        )
                    }
                }
            }
        ),

        ExamTrickLesson(
            id = "trick_lcm_work",
            title = "LCM Pipes & Harmonic Speed",
            subtitle = "Turn 1/A + 1/B work & 2ab/(a+b) speed into unit rates",
            examTag = "OLYMPIAD",
            tier = ExamTrickTier.MASTER,
            speedGainLabel = "6× Faster",
            formula = "Total Work = LCM(rates)  ·  Round-Trip Avg = 2ab / (a + b)",
            exampleProblem = "A=12h, B=15h, leak=20h => 60/(5+4−3) = 10h  ·  30&60 => 40",
            rewardCoins = 145,
            rewardXp = 160,
            accentHex = 0xFF0EA5E9,
            steps = listOf(
                ExamLessonStep(
                    stepTitle = "Pick Tank/Work size as LCM",
                    mathDisplay = "A=12h, B=15h, Leak=20h  =>  Tank = 60 units",
                    takeaway = "Avoid fractions like 1/12 + 1/15 − 1/20 completely."
                ),
                ExamLessonStep(
                    stepTitle = "Add positive & negative unit rates",
                    mathDisplay = "A=+5/h, B=+4/h, Leak=−3/h  =>  Net = +6/h  ->  10h",
                    takeaway = "Divide total LCM units by net combined rate."
                ),
                ExamLessonStep(
                    stepTitle = "Never average equal-distance speeds linearly",
                    mathDisplay = "30 & 60 km/h  ->  2×30×60 / (30+60) = 40 km/h",
                    takeaway = "Equal distance spent longer at the slower speed, pulling mean down."
                )
            ),
            generatePractice = { rng ->
                when (rng.nextInt(3)) {
                    0 -> {
                        val cases = listOf(
                            intArrayOf(10, 15, 30, 6),
                            intArrayOf(12, 24, 24, 8),
                            intArrayOf(20, 30, 60, 12),
                            intArrayOf(15, 30, 30, 10),
                            intArrayOf(12, 36, 36, 9),
                            intArrayOf(18, 36, 36, 12),
                            intArrayOf(21, 28, 84, 12),
                            intArrayOf(24, 40, 120, 15),
                            intArrayOf(6, 12, 12, 4),
                            intArrayOf(15, 60, 60, 12),
                            intArrayOf(20, 60, 60, 15),
                            intArrayOf(30, 60, 60, 20),
                            intArrayOf(12, 60, 60, 10),
                            intArrayOf(24, 72, 72, 18)
                        )
                        val c = cases.random(rng)
                        val a = c[0]; val b = c[1]; val lcm = c[2]; val ans = c[3]
                        ExamPracticeProblem(
                            expression = "Work: A=${a}d, B=${b}d -> Together?",
                            answer = ans,
                            stepHint = "LCM=$lcm: rates ${lcm / a}+${lcm / b}=${lcm / a + lcm / b}/d -> $lcm÷${lcm / a + lcm / b} = $ans"
                        )
                    }
                    1 -> {
                        val pipes = listOf(
                            intArrayOf(12, 15, 20, 60, 10),
                            intArrayOf(10, 12, 60, 60, 6),
                            intArrayOf(12, 20, 30, 60, 10),
                            intArrayOf(15, 20, 60, 60, 10),
                            intArrayOf(20, 30, 60, 60, 15),
                            intArrayOf(10, 20, 40, 40, 8),
                            intArrayOf(8, 12, 24, 24, 6),
                            intArrayOf(10, 15, 30, 30, 6),
                            intArrayOf(15, 30, 60, 60, 12),
                            intArrayOf(16, 24, 48, 48, 12),
                            intArrayOf(12, 18, 36, 36, 9),
                            intArrayOf(20, 24, 120, 120, 12)
                        )
                        val p = pipes.random(rng)
                        val a = p[0]; val b = p[1]; val leak = p[2]; val lcm = p[3]; val ans = p[4]
                        val net = lcm / a + lcm / b - lcm / leak
                        ExamPracticeProblem(
                            expression = "+${a}h, +${b}h, leak −${leak}h -> Fill?",
                            answer = ans,
                            stepHint = "LCM=$lcm: +${lcm / a}+${lcm / b}−${lcm / leak}=$net/h -> $lcm÷$net = $ans"
                        )
                    }
                    else -> {
                        val speeds = listOf(
                            Triple(20, 30, 24), Triple(30, 60, 40), Triple(40, 60, 48),
                            Triple(20, 60, 30), Triple(15, 30, 20), Triple(30, 70, 42),
                            Triple(30, 45, 36), Triple(12, 24, 16), Triple(24, 48, 32),
                            Triple(40, 120, 60), Triple(50, 75, 60), Triple(60, 90, 72)
                        )
                        val (v1, v2, ans) = speeds.random(rng)
                        ExamPracticeProblem(
                            expression = "Round trip $v1 & $v2 km/h -> Avg?",
                            answer = ans,
                            stepHint = "2×$v1×$v2 / ($v1+$v2) = ${2 * v1 * v2}/${v1 + v2} = $ans"
                        )
                    }
                }
            }
        )
    )

    fun parseCompletedIds(raw: String): Set<String> {
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }
}
