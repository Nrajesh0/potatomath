package com.example

import com.example.data.model.Difficulty
import com.example.data.model.ExamTrickTier
import com.example.data.model.ExamTricksCatalog
import com.example.data.model.GameCatalog
import com.example.data.model.OperationType
import com.example.data.model.QuestDrillFocus
import com.example.domain.CustomDrillConfig
import com.example.domain.CustomDrillGenerator
import com.example.domain.MathQuestionGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MathQuestionGeneratorTest {

    @Test
    fun `all generated percentages are exact integers with clean hints`() {
        val gen = MathQuestionGenerator(Random(42))
        val regex = Regex("""^(\d+)% of (\d+)$""")
        for (diff in Difficulty.entries) {
            for (tier in 1..4) {
                repeat(200) {
                    val q = gen.nextQuestion(diff, OperationType.PERCENT, tier)
                    val match = regex.matchEntire(q.expression)
                    assertTrue("Unexpected percent expression: ${q.expression}", match != null)
                    val pct = match!!.groupValues[1].toInt()
                    val base = match.groupValues[2].toInt()
                    assertEquals(
                        "Percentage must divide evenly for ${q.expression}",
                        0,
                        (pct * base) % 100
                    )
                    assertEquals((pct * base) / 100, q.correctAnswer)
                    assertTrue("Answer must be positive for ${q.expression}", q.correctAnswer > 0)
                    assertFalse("Hint should not contain .0: ${q.shortcutHint}", q.shortcutHint.contains(".0"))
                }
            }
        }
    }

    @Test
    fun `all operations across all difficulties and tiers produce valid positive answers and hints`() {
        val gen = MathQuestionGenerator(Random(1337))
        for (diff in Difficulty.entries) {
            for (op in OperationType.entries) {
                for (tier in 1..4) {
                    repeat(40) {
                        val q = gen.nextQuestion(diff, op, tier)
                        assertTrue("Expression blank for $diff/$op/$tier", q.expression.isNotBlank())
                        assertTrue("Hint blank for ${q.expression}", q.shortcutHint.isNotBlank())
                        assertTrue(
                            "Expected positive answer for ${q.expression}, got ${q.correctAnswer}",
                            q.correctAnswer > 0
                        )
                        assertFalse("Square hint must not show d=−0: ${q.shortcutHint}", q.shortcutHint.contains("d=−0"))
                    }
                }
            }
        }
    }

    @Test
    fun `squares stay within 1 to 50 squared and verify exact answer`() {
        val gen = MathQuestionGenerator(Random(99))
        val regex = Regex("""^(\d+)²$""")
        for (diff in Difficulty.entries) {
            for (tier in 1..4) {
                repeat(100) {
                    val q = gen.nextQuestion(diff, OperationType.SQUARES, tier)
                    val match = regex.matchEntire(q.expression)
                    assertTrue("Unexpected square expression: ${q.expression}", match != null)
                    val n = match!!.groupValues[1].toInt()
                    assertTrue("Base out of range: $n", n in 2..50)
                    assertEquals(n * n, q.correctAnswer)
                }
            }
        }
    }

    @Test
    fun `daily challenge seeding is deterministic for the same day`() {
        val g1 = MathQuestionGenerator()
        val g2 = MathQuestionGenerator()
        g1.resetHistory(seed = 20261204L)
        g2.resetHistory(seed = 20261204L)

        repeat(25) { idx ->
            val q1 = g1.nextQuestion(Difficulty.MEDIUM, OperationType.MIXED, (1 + idx / 6).coerceAtMost(4))
            val q2 = g2.nextQuestion(Difficulty.MEDIUM, OperationType.MIXED, (1 + idx / 6).coerceAtMost(4))
            assertEquals(q1.expression, q2.expression)
            assertEquals(q1.correctAnswer, q2.correctAnswer)
        }
    }

    @Test
    fun `spaced repetition re-serves missed question after cooldown`() {
        val gen = MathQuestionGenerator(Random(7))
        val missed = gen.nextQuestion(Difficulty.MEDIUM, OperationType.MUL, 1)
        gen.scheduleReview(missed)
        val served = (1..8).map { gen.nextQuestion(Difficulty.MEDIUM, OperationType.MUL, 1) }
        assertTrue(
            "Expected missed expression '${missed.expression}' to be re-served as a review",
            served.any { it.isReview && it.expression == missed.expression && it.correctAnswer == missed.correctAnswer }
        )
    }

    @Test
    fun `catalog level bond and daily medal calculations are consistent`() {
        val (lv1, p1) = GameCatalog.calculateLevelFromXp(0)
        assertEquals(1, lv1)
        assertEquals(0f, p1, 0.0001f)

        val (lv2, p2) = GameCatalog.calculateLevelFromXp(120)
        assertEquals(2, lv2)
        assertEquals(0f, p2, 0.0001f)

        val (bondMax, bondProg) = GameCatalog.calculateMascotBond(9999)
        assertEquals(10, bondMax)
        assertEquals(1f, bondProg, 0.0001f)

        assertEquals("", GameCatalog.dailyChallengeMedalForScore(200))
        assertEquals("BRONZE", GameCatalog.dailyChallengeMedalForScore(350))
        assertEquals("SILVER", GameCatalog.dailyChallengeMedalForScore(750))
        assertEquals("GOLD", GameCatalog.dailyChallengeMedalForScore(1300))
        assertEquals("DIAMOND", GameCatalog.dailyChallengeMedalForScore(2000))
        assertEquals(25, GameCatalog.dailyGoalSolvedTarget(5))
        assertEquals(45, GameCatalog.dailyGoalSolvedTarget(10))
        assertEquals(70, GameCatalog.dailyGoalSolvedTarget(15))
        assertEquals(110, GameCatalog.dailyGoalSolvedTarget(25))
    }

    @Test
    fun `all 16 exam dojo lessons generate valid practice questions and scale coins by tier`() {
        val rng = Random(2026)
        assertEquals(16, ExamTricksCatalog.lessons.size)
        ExamTricksCatalog.lessons.forEach { lesson ->
            assertTrue("Lesson ${lesson.id} must have 3 steps", lesson.steps.size == 3)
            when (lesson.tier) {
                ExamTrickTier.CORE -> assertTrue("Core reward out of range", lesson.rewardCoins in 60..75)
                ExamTrickTier.TACTICAL -> assertTrue("Tactical reward out of range", lesson.rewardCoins in 85..110)
                ExamTrickTier.MASTER -> assertTrue("Master reward out of range", lesson.rewardCoins in 130..160)
            }
            repeat(80) {
                val p = lesson.generatePractice(rng)
                assertTrue("Blank expression in ${lesson.id}", p.expression.isNotBlank())
                assertTrue("Blank hint in ${lesson.id}", p.stepHint.isNotBlank())
                assertTrue("Expected positive answer in ${lesson.id} for ${p.expression}", p.answer > 0)

                if (lesson.id == "trick_cuberoot") {
                    val cube = p.expression.removePrefix("³√").toInt()
                    assertEquals(cube, p.answer * p.answer * p.answer)
                }
                if (lesson.id == "trick_divisibility") {
                    val filled = p.expression.substringBefore(" ÷").replace("x", p.answer.toString()).toInt()
                    val divisor = if (p.expression.contains("÷ 9")) 9 else 11
                    assertEquals("Failed divisibility for ${p.expression}", 0, filled % divisor)
                }
            }
        }
    }

    @Test
    fun `custom drill generator handles presets exact division and negative answers`() {
        val rng = Random(77)
        CustomDrillGenerator.presets.forEach { preset ->
            repeat(30) {
                val q = CustomDrillGenerator.generateQuestion(preset.config, rng)
                assertTrue("Expression blank for ${preset.id}", q.expression.isNotBlank())
                assertTrue("Hint blank for ${preset.id}", q.shortcutHint.isNotBlank())
            }
        }

        // Verify exact integer division
        val divConfig = CustomDrillConfig(
            operations = setOf(OperationType.DIV),
            minA = 4, maxA = 20, minB = 3, maxB = 12
        )
        val divRegex = Regex("""^(\d+) ÷ (\d+)$""")
        repeat(50) {
            val q = CustomDrillGenerator.generateQuestion(divConfig, rng)
            val m = divRegex.matchEntire(q.expression)
            assertTrue("Unexpected division: ${q.expression}", m != null)
            val dividend = m!!.groupValues[1].toInt()
            val divisor = m.groupValues[2].toInt()
            assertEquals(0, dividend % divisor)
            assertEquals(dividend / divisor, q.correctAnswer)
        }

        // Verify negative answers are produced when allowNegatives = true
        val negConfig = CustomDrillConfig(
            operations = setOf(OperationType.SUB),
            minA = 2, maxA = 10, minB = 20, maxB = 40,
            allowNegatives = true
        )
        repeat(20) {
            val q = CustomDrillGenerator.generateQuestion(negConfig, rng)
            assertTrue("Expected negative answer for ${q.expression}, got ${q.correctAnswer}", q.correctAnswer < 0)
        }
    }

    @Test
    fun `quest campaign has 20 chapters 170 educational stages and preserves legacy ids`() {
        val nodes = GameCatalog.questNodes
        val chests = GameCatalog.chapterChests

        assertEquals(170, nodes.size)
        assertEquals(20, chests.size)
        assertEquals((1..20).toList(), nodes.map { it.chapter }.distinct().sorted())
        assertEquals((1..170).toList(), nodes.map { it.stageNumber })
        assertEquals(nodes.size, nodes.map { it.id }.toSet().size)
        assertEquals(chests.size, chests.map { it.chestId }.toSet().size)

        // Chapters 1 and 2 must remain completely intact (4 stages each)
        val ch1 = nodes.filter { it.chapter == 1 }
        val ch2 = nodes.filter { it.chapter == 2 }
        assertEquals(listOf("q_1_1", "q_1_2", "q_1_3", "q_1_4"), ch1.map { it.id })
        assertEquals(listOf("q_2_1", "q_2_2", "q_2_3", "q_2_4"), ch2.map { it.id })
        assertEquals("Valley Guardian", ch1.last().title)
        assertEquals("Foundry Overlord", ch2.last().title)

        // Chapters 3..20 each expand to 9 stages while preserving legacy Ch 3 & 4 IDs
        for (ch in 3..20) {
            val chNodes = nodes.filter { it.chapter == ch }
            assertEquals("Chapter $ch must have 9 stages", 9, chNodes.size)
            assertTrue("Chapter $ch must end with a boss", chNodes.last().isBoss)
        }
        val allIds = nodes.map { it.id }.toSet()
        for (legacyId in listOf("q_3_1", "q_3_2", "q_3_3", "q_3_4", "q_4_1", "q_4_2", "q_4_3", "q_4_4")) {
            assertTrue("Missing legacy quest ID $legacyId", legacyId in allIds)
        }

        // Verify focused recall sheets, genuinely useful shortcuts, and clean pure-speed drills
        val recallStages = nodes.filter { it.tipKind == com.example.data.model.QuestTipKind.RECALL }
        val shortcutStages = nodes.filter { it.tipKind == com.example.data.model.QuestTipKind.SHORTCUT }
        val pureDrillStages = nodes.filter { it.tipKind == com.example.data.model.QuestTipKind.NONE }

        assertTrue("Expected at least 10 recall sheets", recallStages.size >= 10)
        assertTrue("Keep shortcuts focused and practical (10..20)", shortcutStages.size in 10..20)
        assertTrue("Most stages should be pure speed/accuracy/streak drills", pureDrillStages.size >= 120)

        nodes.forEach { n ->
            assertTrue("Missing arcName on ${n.id}", n.arcName.isNotBlank())
            assertTrue("Missing drill/concept tag on ${n.id}", n.conceptTag.isNotBlank())
            if (n.tipKind != com.example.data.model.QuestTipKind.NONE) {
                assertTrue("Missing tip text on ${n.id}", n.learningTip.isNotBlank())
                assertTrue("Missing recall/example line on ${n.id}", n.exampleWalkthrough.isNotBlank())
            }
            assertTrue("Accuracy target out of sane range on ${n.id}", n.targetAccuracy in 78..91)
            assertTrue("Target solved must be positive on ${n.id}", n.targetCorrect > 0)
            assertTrue("Rewards must be positive on ${n.id}", n.rewardCoins > 0 && n.rewardXp > 0)
            assertTrue("3-star target must exceed 2-star target on ${n.id}", n.threeStarTarget > n.twoStarTarget)
            assertTrue("3-star accuracy must be <= 98% on ${n.id}", n.threeStarAccuracy <= 98)
        }

        // Verify true Beginner -> Pro difficulty curve across the 5 Learning Arcs (no Ch 3-4 cliff!)
        val arc1 = nodes.filter { it.chapter in 1..4 }
        val arc2 = nodes.filter { it.chapter in 5..8 }
        val arc3 = nodes.filter { it.chapter in 9..12 }
        val arc4 = nodes.filter { it.chapter in 13..16 }
        val arc5 = nodes.filter { it.chapter in 17..20 }

        assertTrue("Arc I (Ch 1-4) should stay Easy/Medium", arc1.all { it.difficulty == Difficulty.EASY || it.difficulty == Difficulty.MEDIUM })
        assertTrue("Arc II (Ch 5-8) should stay Easy/Medium", arc2.all { it.difficulty == Difficulty.EASY || it.difficulty == Difficulty.MEDIUM })
        assertTrue("Arc III (Ch 9-12) should not jump to Expert", arc3.none { it.difficulty == Difficulty.EXPERT })
        assertTrue("Arc III (Ch 9-12) should introduce Hard", arc3.any { it.difficulty == Difficulty.HARD })
        assertTrue("Arc IV (Ch 13-16) should stay Hard/Expert", arc4.all { it.difficulty == Difficulty.HARD || it.difficulty == Difficulty.EXPERT })
        assertTrue("Arc V (Ch 17-20) should be pure Expert", arc5.all { it.difficulty == Difficulty.EXPERT })

        // Verify Campaign Rank milestones, Next Stage helper, and Star evaluation
        val r0 = com.example.data.model.QuestCampaignCatalog.rankForStars(0)
        val rMid = com.example.data.model.QuestCampaignCatalog.rankForStars(180)
        val rMax = com.example.data.model.QuestCampaignCatalog.rankForStars(510)
        assertEquals("Spark Apprentice", r0.title)
        val nextStars = r0.nextRankStars
        assertTrue(nextStars != null && nextStars > 0)
        assertTrue(rMid.title != r0.title)
        assertEquals("Astral Legend", rMax.title)
        assertEquals(null, rMax.nextRankStars)

        assertEquals("q_1_2", com.example.data.model.QuestCampaignCatalog.nextNodeAfter("q_1_1")?.id)
        assertEquals(null, com.example.data.model.QuestCampaignCatalog.nextNodeAfter(nodes.last().id))

        val sampleNode = nodes.first()
        assertEquals(0, sampleNode.evaluateStars(sampleNode.targetCorrect - 1, 100, 10))
        assertEquals(0, sampleNode.evaluateStars(sampleNode.targetCorrect, sampleNode.targetAccuracy - 1, 10))
        assertEquals(1, sampleNode.evaluateStars(sampleNode.targetCorrect, sampleNode.targetAccuracy, 10))
        assertEquals(2, sampleNode.evaluateStars(sampleNode.twoStarTarget, sampleNode.twoStarAccuracy, 10))
        assertEquals(3, sampleNode.evaluateStars(sampleNode.threeStarTarget, sampleNode.threeStarAccuracy, 10))

        // Verify chapter chest IDs and star thresholds remain achievable
        chests.forEach { c ->
            val maxChapterStars = nodes.count { it.chapter == c.chapter } * 3
            assertTrue("Chest ${c.chestId} requires more stars than chapter max", c.requiredStars <= maxChapterStars)
            if (c.chapter <= 4) {
                assertEquals(8, c.requiredStars)
            }
        }
        assertTrue(com.example.data.local.NumSparkDatabase.ALL_MIGRATIONS.size >= 2)
    }

    @Test
    fun `targeted tableRange generates strictly tables 9 to 20 recall questions`() {
        val gen = MathQuestionGenerator(Random(2026))
        val mulRegex = Regex("""^(\d+) × (\d+)$""")
        val ranges = listOf(9..11, 12..13, 14..15, 16..17, 18..19, 16..20, 9..20)
        for (range in ranges) {
            repeat(80) {
                val q = gen.nextQuestion(Difficulty.MEDIUM, OperationType.MUL, 1, tableRange = range)
                val match = mulRegex.matchEntire(q.expression)
                assertTrue("Unexpected table expression: ${q.expression}", match != null)
                val a = match!!.groupValues[1].toInt()
                val b = match.groupValues[2].toInt()
                assertEquals(a * b, q.correctAnswer)
                val matchesForward = a in range && b in 2..9
                val matchesSwapped = b in range && a in 2..9
                assertTrue(
                    "Question '${q.expression}' must have one factor in $range and the other in 2..9",
                    matchesForward || matchesSwapped
                )
            }
        }

        // Verify single-table stages cover 9 and 12..19 cleanly across early chapters (Ch 2..5)
        // with zero back-to-back single-table stages (preventing burnout)
        val nodes = GameCatalog.questNodes
        val singleTableNodes = nodes.filter { it.tableRange != null && it.tableRange.first == it.tableRange.last }
        val singleTableBases = singleTableNodes.map { it.tableRange!!.first }.toSet()
        assertEquals(setOf(9, 12, 13, 14, 15, 16, 17, 18, 19), singleTableBases)
        assertTrue("Single-table stages should finish by Ch 5", singleTableNodes.all { it.chapter in 2..5 })
        for (i in 1 until singleTableNodes.size) {
            assertTrue(
                "Single-table stages ${singleTableNodes[i - 1].title} and ${singleTableNodes[i].title} must not be back-to-back",
                singleTableNodes[i].stageNumber - singleTableNodes[i - 1].stageNumber >= 2
            )
        }
        val allTableBases = nodes.mapNotNull { it.tableRange }.flatMap { it.toList() }.toSet()
        assertEquals((9..20).toSet(), allTableBases)
    }

    @Test
    fun `targeted squareRange generates strictly exact square ranges across 11² to 50²`() {
        val gen = MathQuestionGenerator(Random(2026))
        val sqRegex = Regex("""^(\d+)²$""")
        val ranges = listOf(11..15, 16..20, 21..25, 26..30, 31..40, 41..50)
        for (range in ranges) {
            repeat(50) {
                val q = gen.nextQuestion(Difficulty.EXPERT, OperationType.SQUARES, 1, squareRange = range)
                val match = sqRegex.matchEntire(q.expression)
                assertTrue("Expected square expression, got: ${q.expression}", match != null)
                val base = match!!.groupValues[1].toInt()
                assertTrue("Square base $base outside $range", base in range)
                assertEquals(base * base, q.correctAnswer)
            }
        }
        val sqNodes = GameCatalog.questNodes.filter { it.squareRange != null }
        val coveredSquares = sqNodes.flatMap { it.squareRange!!.toList() }.toSet()
        assertTrue("Expected full 11²..50² coverage via squareRange", (11..50).all { it in coveredSquares })
    }

    @Test
    fun `targeted cubeRange generates strictly pure n³ cubes covering 1³ to 20³`() {
        val gen = MathQuestionGenerator(Random(2026))
        val cubeRegex = Regex("""^(\d+)³$""")
        val ranges = listOf(1..6, 7..12, 1..12, 13..16, 17..20, 1..20)
        for (range in ranges) {
            repeat(60) {
                val q = gen.nextQuestion(Difficulty.EXPERT, OperationType.ROOTS_CUBES, 1, cubeRange = range)
                val match = cubeRegex.matchEntire(q.expression)
                assertTrue("Expected pure cube expression, got: ${q.expression}", match != null)
                val base = match!!.groupValues[1].toInt()
                assertTrue("Cube base $base outside $range", base in range)
                assertEquals(base * base * base, q.correctAnswer)
            }
        }

        // Verify Chapters 8 & 14 cover every single cube 1³..20³ via dedicated cubeRange stages
        val cubeNodes = GameCatalog.questNodes.filter { it.cubeRange != null }
        assertTrue("Expected dedicated cubeRange stages", cubeNodes.size >= 6)
        val coveredCubes = cubeNodes.flatMap { it.cubeRange!!.toList() }.toSet()
        assertEquals((1..20).toSet(), coveredCubes)
    }

    @Test
    fun `all 10 QuestDrillFocus generators match their exact advertised pattern and integer answer`() {
        val gen = MathQuestionGenerator(Random(2026))

        // 1. NEAR_TEN_SUB: subtrahend always ends in 8 or 9
        val subRegex = Regex("""^(\d+) − (\d+)$""")
        repeat(40) {
            val q = gen.nextQuestion(Difficulty.EASY, OperationType.SUB, 1, drillFocus = QuestDrillFocus.NEAR_TEN_SUB)
            val m = subRegex.matchEntire(q.expression)!!
            val a = m.groupValues[1].toInt()
            val b = m.groupValues[2].toInt()
            assertTrue("Expected b ending in 8 or 9, got ${q.expression}", b % 10 == 8 || b % 10 == 9)
            assertEquals(a - b, q.correctAnswer)
        }

        // 2. PERCENT_CORE / PERCENT_TEN_FIVE / PERCENT_QUARTERS
        val pctIntRegex = Regex("""^(\d+)% of (\d+)$""")
        val pctFocuses = listOf(
            QuestDrillFocus.PERCENT_CORE to setOf(10, 20, 25, 50),
            QuestDrillFocus.PERCENT_TEN_FIVE to setOf(5, 15, 30, 35, 45),
            QuestDrillFocus.PERCENT_QUARTERS to setOf(40, 60, 75, 80)
        )
        for ((focus, allowed) in pctFocuses) {
            repeat(40) {
                val q = gen.nextQuestion(Difficulty.EASY, OperationType.PERCENT, 1, drillFocus = focus)
                val m = pctIntRegex.matchEntire(q.expression)!!
                val pct = m.groupValues[1].toInt()
                val base = m.groupValues[2].toInt()
                assertTrue("Pct $pct not in $allowed for $focus", pct in allowed)
                assertEquals(0, (pct * base) % 100)
                assertEquals((pct * base) / 100, q.correctAnswer)
            }
        }

        // 3. PERCENT_EIGHTHS: strictly 12.5%, 37.5%, 62.5%, 87.5% with exact integer answers
        val pct8Regex = Regex("""^(12\.5|37\.5|62\.5|87\.5)% of (\d+)$""")
        val seenEighths = mutableSetOf<String>()
        repeat(50) {
            val q = gen.nextQuestion(Difficulty.HARD, OperationType.PERCENT, 2, drillFocus = QuestDrillFocus.PERCENT_EIGHTHS)
            val m = pct8Regex.matchEntire(q.expression)
            assertTrue("Expected eighth percent, got: ${q.expression}", m != null)
            val pctStr = m!!.groupValues[1]
            val base = m.groupValues[2].toInt()
            seenEighths.add(pctStr)
            assertEquals("Base must be divisible by 8 for ${q.expression}", 0, base % 8)
            val num = when (pctStr) {
                "12.5" -> 1
                "37.5" -> 3
                "62.5" -> 5
                else -> 7
            }
            assertEquals((base / 8) * num, q.correctAnswer)
        }
        assertEquals(setOf("12.5", "37.5", "62.5", "87.5"), seenEighths)

        // 4. SQUARES_ENDING_5: strictly numbers ending in 5
        val sqRegex = Regex("""^(\d+)²$""")
        repeat(40) {
            val q = gen.nextQuestion(Difficulty.MEDIUM, OperationType.SQUARES, 1, drillFocus = QuestDrillFocus.SQUARES_ENDING_5)
            val base = sqRegex.matchEntire(q.expression)!!.groupValues[1].toInt()
            assertEquals("Expected square ending in 5, got ${q.expression}", 5, base % 10)
            assertEquals(base * base, q.correctAnswer)
        }

        // 5. CUBE_ROOT_ONLY: strictly ³√
        val cbrtRegex = Regex("""^³√(\d+)$""")
        repeat(40) {
            val q = gen.nextQuestion(Difficulty.MEDIUM, OperationType.ROOTS_CUBES, 1, drillFocus = QuestDrillFocus.CUBE_ROOT_ONLY)
            val cube = cbrtRegex.matchEntire(q.expression)?.groupValues?.get(1)?.toInt()
            assertTrue("Expected pure ³√ expression, got ${q.expression}", cube != null)
            assertEquals(cube!!, q.correctAnswer * q.correctAnswer * q.correctAnswer)
        }

        // 6. MISSING_ADD_SUB vs MISSING_MUL_DIV
        repeat(40) {
            val q = gen.nextQuestion(Difficulty.EASY, OperationType.MISSING, 1, drillFocus = QuestDrillFocus.MISSING_ADD_SUB)
            assertTrue("Expected + or − in ${q.expression}", q.expression.contains("+") || q.expression.contains("−"))
            assertFalse("Unexpected ×/÷ in ${q.expression}", q.expression.contains("×") || q.expression.contains("÷"))
        }
        repeat(40) {
            val q = gen.nextQuestion(Difficulty.EASY, OperationType.MISSING, 1, drillFocus = QuestDrillFocus.MISSING_MUL_DIV)
            assertTrue("Expected × or ÷ in ${q.expression}", q.expression.contains("×") || q.expression.contains("÷"))
            assertFalse("Unexpected +/− in ${q.expression}", q.expression.contains("+") || q.expression.contains("−"))
        }

        // 7. CHAIN_BRACKETS: strictly (a ± b) × c
        repeat(40) {
            val q = gen.nextQuestion(Difficulty.EASY, OperationType.CHAINS, 1, drillFocus = QuestDrillFocus.CHAIN_BRACKETS)
            assertTrue("Expected bracketed chain, got ${q.expression}", q.expression.startsWith("(") && q.expression.contains(") × "))
        }

        // 8. ADD_SUB_ONLY (Stage 3 Sniper Trial): strictly + or − with small Easy numbers
        repeat(40) {
            val q = gen.nextQuestion(Difficulty.EASY, OperationType.MIXED, 1, drillFocus = QuestDrillFocus.ADD_SUB_ONLY)
            assertTrue("Expected ADD or SUB only, got ${q.operation} (${q.expression})", q.operation == OperationType.ADD || q.operation == OperationType.SUB)
        }

        // 9. Beginner EASY Tier 1 numbers stay approachable on a fresh Stage 1 run
        val beginnerAddGen = MathQuestionGenerator(Random(2026)).apply { resetHistory(seed = 101L) }
        val addRegex = Regex("""^(\d+) \+ (\d+)$""")
        repeat(25) {
            val q = beginnerAddGen.nextQuestion(Difficulty.EASY, OperationType.ADD, 1)
            val m = addRegex.matchEntire(q.expression)!!
            val a = m.groupValues[1].toInt()
            val b = m.groupValues[2].toInt()
            assertTrue("Expected approachable beginner addend <= 18 in '${q.expression}'", a <= 18 && b <= 18)
        }
        val beginnerMulGen = MathQuestionGenerator(Random(2026)).apply { resetHistory(seed = 202L) }
        val mulSmallRegex = Regex("""^(\d+) × (\d+)$""")
        repeat(20) {
            val q = beginnerMulGen.nextQuestion(Difficulty.EASY, OperationType.MUL, 1)
            val m = mulSmallRegex.matchEntire(q.expression)!!
            val a = m.groupValues[1].toInt()
            val b = m.groupValues[2].toInt()
            assertTrue("Expected approachable beginner factors <= 9 in '${q.expression}'", a <= 9 && b <= 9)
        }
    }

    @Test
    fun `all 170 quests stay within balanced pace accuracy and streak bounds and assist excludes only tables squares cubes`() {
        val nodes = GameCatalog.questNodes
        nodes.forEach { n ->
            val spq = n.durationSeconds.toDouble() / n.targetCorrect.toDouble()
            val minDoableSpq = when {
                n.difficulty == Difficulty.EXPERT && n.operation in setOf(
                    OperationType.MUL, OperationType.DIV, OperationType.PERCENT, OperationType.CHAINS
                ) -> 5.8
                n.difficulty == Difficulty.EXPERT && n.operation == OperationType.MISSING -> 5.5
                n.difficulty == Difficulty.EXPERT -> 4.8
                n.difficulty == Difficulty.HARD -> 4.5
                else -> 4.2
            }
            assertTrue(
                "Stage ${n.stageNumber} (${n.title}) pace too tight: ${"%.2f".format(spq)}s/q < ${minDoableSpq}s/q",
                spq >= minDoableSpq
            )
            assertTrue(
                "Stage ${n.stageNumber} (${n.title}) accuracy target ${n.targetAccuracy}% out of 78..91 range",
                n.targetAccuracy in 78..91
            )
            if (n.targetCombo > 0) {
                assertTrue(
                    "Stage ${n.stageNumber} (${n.title}) combo ${n.targetCombo} exceeds targetCorrect ${n.targetCorrect}",
                    n.targetCombo <= n.targetCorrect
                )
                assertTrue(
                    "Stage ${n.stageNumber} (${n.title}) combo ${n.targetCombo} exceeds doable ceiling 13",
                    n.targetCombo <= 13
                )
            }

            // Every quest EXCEPT tables, squares, and cubes/roots must enable 3-try adaptive hardness reduction
            val isRecallStage = n.tableRange != null ||
                n.squareRange != null ||
                n.cubeRange != null ||
                n.operation == OperationType.SQUARES ||
                n.operation == OperationType.ROOTS_CUBES ||
                n.ruleType == com.example.data.model.QuestRuleType.SQUARES
            assertEquals(
                "Stage ${n.stageNumber} (${n.title}) assistEligible mismatch (isRecallStage=$isRecallStage)",
                !isRecallStage,
                n.assistEligible
            )
        }

        // Verify beginning stages (Ch 1) are approachable yet engaging (9-15 solves, 78-86% acc)
        val stage1 = nodes.first()
        assertEquals(9, stage1.targetCorrect)
        assertEquals(78, stage1.targetAccuracy)

        // Verify withAdaptiveAssist steps down difficulty AND eases targets on eligible stages
        val hardEligible = nodes.first { it.assistEligible && it.difficulty == Difficulty.HARD }
        val hardAssisted = hardEligible.withAdaptiveAssist(true)
        assertTrue(hardAssisted.assistActive)
        assertEquals(Difficulty.MEDIUM, hardAssisted.difficulty)
        assertTrue(hardAssisted.targetCorrect < hardEligible.targetCorrect)
        assertTrue(hardAssisted.targetAccuracy < hardEligible.targetAccuracy)
        assertEquals(1, hardAssisted.evaluateStars(hardAssisted.targetCorrect, hardAssisted.targetAccuracy, hardAssisted.targetCombo))

        val expertEligible = nodes.first { it.assistEligible && it.difficulty == Difficulty.EXPERT }
        assertEquals(Difficulty.HARD, expertEligible.withAdaptiveAssist(true).difficulty)

        // Verify Tables, Squares, and Cubes stages remain untouched by adaptive assist
        val tableStage = nodes.first { it.tableRange != null }
        val squareStage = nodes.first { it.squareRange != null }
        val cubeStage = nodes.first { it.cubeRange != null }
        for (recall in listOf(tableStage, squareStage, cubeStage)) {
            val unchanged = recall.withAdaptiveAssist(true)
            assertFalse("${recall.title} must not activate adaptive assist", unchanged.assistActive)
            assertEquals(recall.difficulty, unchanged.difficulty)
            assertEquals(recall.targetCorrect, unchanged.targetCorrect)
            assertEquals(recall.targetAccuracy, unchanged.targetAccuracy)
        }

        // Verify non-destructive Room migrations through 12 -> 13 are registered
        assertTrue(com.example.data.local.NumSparkDatabase.ALL_MIGRATIONS.size >= 6)
    }

    @Test
    fun `two ahead quest unlocks and star gated chapter progression support skip one and legacy saves`() {
        val catalog = com.example.data.model.QuestCampaignCatalog
        val nodes = GameCatalog.questNodes
        val ch1Nodes = nodes.filter { it.chapter == 1 }
        val ch2Nodes = nodes.filter { it.chapter == 2 }
        val ch3Nodes = nodes.filter { it.chapter == 3 }
        val ch4Nodes = nodes.filter { it.chapter == 4 }

        // Star gate thresholds: 6★ for 4-stage Ch 1–2, 12★ for 9-stage Ch 3–19, 0 for Ch 20
        assertEquals(6, catalog.starsToUnlockNextChapter(1))
        assertEquals(6, catalog.starsToUnlockNextChapter(2))
        assertEquals(12, catalog.starsToUnlockNextChapter(3))
        assertEquals(12, catalog.starsToUnlockNextChapter(19))
        assertEquals(0, catalog.starsToUnlockNextChapter(20))

        // Fresh player: ONLY the first 2 stages of Ch 1 are open (NOT all 4!), Ch 2 is locked
        val freshStars = emptyMap<String, Int>()
        assertEquals(setOf(1), catalog.computeUnlockedChapters(freshStars))
        assertTrue(catalog.isNodeUnlocked(ch1Nodes[0], freshStars))
        assertTrue(catalog.isNodeUnlocked(ch1Nodes[1], freshStars))
        assertFalse(catalog.isNodeUnlocked(ch1Nodes[2], freshStars))
        assertFalse(catalog.isNodeUnlocked(ch1Nodes[3], freshStars))
        assertTrue(ch2Nodes.none { catalog.isNodeUnlocked(it, freshStars) })
        assertNotNull(catalog.lockedReasonForNode(ch1Nodes[2], freshStars))

        // Clearing Stage 1 opens Stage 3 (2 ahead of Stage 1), while Stage 4 stays locked
        val clearedStage1 = mapOf("q_1_1" to 2)
        assertTrue(catalog.isNodeUnlocked(ch1Nodes[2], clearedStage1))
        assertFalse(catalog.isNodeUnlocked(ch1Nodes[3], clearedStage1))

        // Clearing Stage 2 (even skipping Stage 1) opens Stages 3 & 4 (2 ahead of Stage 2)
        val skippedStage1 = mapOf("q_1_2" to 2)
        assertTrue(catalog.isNodeUnlocked(ch1Nodes[2], skippedStage1))
        assertTrue(catalog.isNodeUnlocked(ch1Nodes[3], skippedStage1))

        // 5★ in Ch 1 keeps Ch 2 locked
        val fiveStarsCh1 = mapOf("q_1_1" to 3, "q_1_2" to 2)
        assertEquals(setOf(1), catalog.computeUnlockedChapters(fiveStarsCh1))
        assertFalse(catalog.isChapterUnlocked(2, fiveStarsCh1))

        // Earning 6★ in Ch 1 unlocks Ch 2 — opening ONLY the first 2 stages of Ch 2 (not all 4!)
        val sixStarsCh1 = mapOf("q_1_1" to 3, "q_1_2" to 3)
        assertEquals(setOf(1, 2), catalog.computeUnlockedChapters(sixStarsCh1))
        assertTrue(catalog.isNodeUnlocked(ch2Nodes[0], sixStarsCh1))
        assertTrue(catalog.isNodeUnlocked(ch2Nodes[1], sixStarsCh1))
        assertFalse(catalog.isNodeUnlocked(ch2Nodes[2], sixStarsCh1))
        assertFalse(catalog.isNodeUnlocked(ch2Nodes[3], sixStarsCh1))
        assertTrue(ch3Nodes.none { catalog.isNodeUnlocked(it, sixStarsCh1) })

        // 9-stage chapter star gate: 11★ in Ch 3 keeps Ch 4 locked; 12★ unlocks ONLY first 2 stages of Ch 4
        val ch3Ids = ch3Nodes.map { it.id }
        val elevenStarsCh3 = sixStarsCh1 + mapOf(
            "q_2_1" to 3, "q_2_2" to 3,
            ch3Ids[0] to 3, ch3Ids[1] to 3, ch3Ids[2] to 3, ch3Ids[3] to 2
        )
        assertEquals(setOf(1, 2, 3), catalog.computeUnlockedChapters(elevenStarsCh3))
        assertFalse(catalog.isChapterUnlocked(4, elevenStarsCh3))
        // In Ch 3, furthest clear is index 3 -> indices 0..5 unlocked, indices 6..8 still locked!
        assertTrue(catalog.isNodeUnlocked(ch3Nodes[5], elevenStarsCh3))
        assertFalse(catalog.isNodeUnlocked(ch3Nodes[6], elevenStarsCh3))

        val twelveStarsCh3 = elevenStarsCh3 + (ch3Ids[3] to 3)
        assertEquals(setOf(1, 2, 3, 4), catalog.computeUnlockedChapters(twelveStarsCh3))
        assertTrue(catalog.isNodeUnlocked(ch4Nodes[0], twelveStarsCh3))
        assertTrue(catalog.isNodeUnlocked(ch4Nodes[1], twelveStarsCh3))
        assertFalse(catalog.isNodeUnlocked(ch4Nodes[2], twelveStarsCh3))
        assertFalse(catalog.isNodeUnlocked(ch4Nodes[8], twelveStarsCh3))

        // Update safety: existing player who cleared q_2_1 keeps q_2_1 unlocked + next 2 (q_2_2, q_2_3), q_2_4 locked
        val legacySave = mapOf(
            "q_1_1" to 1, "q_1_2" to 1, "q_1_3" to 1, "q_1_4" to 1,
            "q_2_1" to 1
        )
        assertEquals(setOf(1, 2), catalog.computeUnlockedChapters(legacySave))
        assertTrue(ch1Nodes.all { catalog.isNodeUnlocked(it, legacySave) })
        assertTrue(catalog.isNodeUnlocked(ch2Nodes[0], legacySave))
        assertTrue(catalog.isNodeUnlocked(ch2Nodes[1], legacySave))
        assertTrue(catalog.isNodeUnlocked(ch2Nodes[2], legacySave))
        assertFalse(catalog.isNodeUnlocked(ch2Nodes[3], legacySave))
    }

    @Test
    fun `limited time frost mascot lasts 30 days costs 6000c and stays permanently if owned`() {
        val freya = GameCatalog.mascots.first { it.id == GameCatalog.FROST_QUEEN_MASCOT_ID }
        assertEquals(6000, freya.costCoins)
        assertTrue(freya.isLimitedTime)
        assertEquals(30, freya.limitedDurationDays)
        assertEquals("GETFREYA", GameCatalog.FROST_PROMO_CODE)
        assertEquals(3, GameCatalog.FROST_PROMO_MAX_POPUPS)

        val tiara = GameCatalog.rewards.first { it.id == "hat_frost_tiara" }
        val blizzard = GameCatalog.rewards.first { it.id == "fx_frost_blizzard" }
        assertEquals(GameCatalog.FROST_QUEEN_MASCOT_ID, tiara.exclusiveMascotId)
        assertEquals(GameCatalog.FROST_QUEEN_MASCOT_ID, blizzard.exclusiveMascotId)

        val firstSeen = 20_000L
        assertEquals(30, GameCatalog.limitedEventDaysRemaining(firstSeen, firstSeen))
        assertEquals(15, GameCatalog.limitedEventDaysRemaining(firstSeen, firstSeen + 15))
        assertEquals(1, GameCatalog.limitedEventDaysRemaining(firstSeen, firstSeen + 29))
        assertEquals(0, GameCatalog.limitedEventDaysRemaining(firstSeen, firstSeen + 30))
        assertEquals(0, GameCatalog.limitedEventDaysRemaining(firstSeen, firstSeen + 45))

        // Unowned: visible during 30-day window, hidden once expired
        assertTrue(GameCatalog.isMascotVisibleInShop(freya, isOwned = false, firstSeen, firstSeen))
        assertTrue(GameCatalog.isMascotVisibleInShop(freya, isOwned = false, firstSeen, firstSeen + 29))
        assertFalse(GameCatalog.isMascotVisibleInShop(freya, isOwned = false, firstSeen, firstSeen + 30))
        assertFalse(GameCatalog.isRewardVisibleInShop(tiara, emptySet(), firstSeen, firstSeen + 30))
        assertFalse(GameCatalog.isRewardVisibleInShop(blizzard, emptySet(), firstSeen, firstSeen + 30))

        // Owned: Freya AND her exclusive gear stay permanently available forever even after 30 days / 1 year
        val ownedMascotOnly = setOf(GameCatalog.FROST_QUEEN_MASCOT_ID)
        val ownedWithGear = setOf(GameCatalog.FROST_QUEEN_MASCOT_ID, "hat_frost_tiara", "fx_frost_blizzard")
        assertTrue(GameCatalog.isMascotVisibleInShop(freya, isOwned = true, firstSeen, firstSeen + 30))
        assertTrue(GameCatalog.isMascotVisibleInShop(freya, isOwned = true, firstSeen, firstSeen + 365))
        assertTrue(GameCatalog.isRewardVisibleInShop(tiara, ownedMascotOnly, firstSeen, firstSeen + 365))
        assertTrue(GameCatalog.isRewardVisibleInShop(blizzard, ownedMascotOnly, firstSeen, firstSeen + 365))
        assertTrue(GameCatalog.isRewardVisibleInShop(tiara, ownedWithGear, firstSeen, firstSeen + 365))
        assertTrue(GameCatalog.isRewardVisibleInShop(blizzard, ownedWithGear, firstSeen, firstSeen + 365))

        // Launch popup banner: shown only on first 3 opens (counts 0, 1, 2), never at 3+, never once owned, never after 30d
        assertTrue(GameCatalog.shouldShowFrostPromoPopup(isOwned = false, shownCount = 0, firstSeen, firstSeen))
        assertTrue(GameCatalog.shouldShowFrostPromoPopup(isOwned = false, shownCount = 1, firstSeen, firstSeen + 5))
        assertTrue(GameCatalog.shouldShowFrostPromoPopup(isOwned = false, shownCount = 2, firstSeen, firstSeen + 29))
        assertFalse(GameCatalog.shouldShowFrostPromoPopup(isOwned = false, shownCount = 3, firstSeen, firstSeen))
        assertFalse(GameCatalog.shouldShowFrostPromoPopup(isOwned = true, shownCount = 0, firstSeen, firstSeen))
        assertFalse(GameCatalog.shouldShowFrostPromoPopup(isOwned = false, shownCount = 0, firstSeen, firstSeen + 30))

        // GETFREYA promo code: valid within 30 days, expired from day 30 onward
        assertTrue(GameCatalog.canRedeemFrostGiveaway(firstSeen, firstSeen))
        assertTrue(GameCatalog.canRedeemFrostGiveaway(firstSeen, firstSeen + 29))
        assertFalse(GameCatalog.canRedeemFrostGiveaway(firstSeen, firstSeen + 30))
        assertFalse(GameCatalog.canRedeemFrostGiveaway(firstSeen, firstSeen + 90))

        // Freya custom dialogue suite: 8 unique tap lines + bespoke exclusive gear reactions
        val tapReplies = (1..8).map {
            com.example.data.model.CompanionVoice.playfulReply(GameCatalog.FROST_QUEEN_MASCOT_ID, "Alex", it)
        }.toSet()
        assertEquals(8, tapReplies.size)
        val crownLine = com.example.data.model.CompanionVoice.outfitReaction(GameCatalog.FROST_QUEEN_MASCOT_ID, "Prism Crown", 0)
        val auroraLine = com.example.data.model.CompanionVoice.outfitReaction(GameCatalog.FROST_QUEEN_MASCOT_ID, "Aurora Night UI", 0)
        val prismLine = com.example.data.model.CompanionVoice.outfitReaction(GameCatalog.FROST_QUEEN_MASCOT_ID, "Prism Glass UI", 0)
        assertTrue(crownLine.contains("crown", ignoreCase = true))
        assertTrue(auroraLine.contains("aurora", ignoreCase = true))
        assertTrue(prismLine.contains("Prism Glass", ignoreCase = true))

        // Verify Freya's paid gear (hats, FX, 3 exclusive coats: 1 high-Coin + 2 Gem) and UI themes
        val freyaPaidGearIds = listOf(
            "hat_frost_tiara",
            "hat_frost_veil_crown",
            "fx_borealis_flurry",
            "fx_glacier_prisms",
            "color_aurora_emerald",
            "color_midnight_glacier",
            "color_frost_rose_crystal",
            "title_frost_sovereign"
        )
        freyaPaidGearIds.forEach { id ->
            val reward = GameCatalog.rewards.first { it.id == id }
            assertEquals(GameCatalog.FROST_QUEEN_MASCOT_ID, reward.exclusiveMascotId)
            assertTrue("Expected Freya item $id to cost > 0 coins or gems", reward.costCoins > 0 || reward.costGems > 0)
        }
        val freyaCoats = GameCatalog.rewards.filter {
            it.category == com.example.data.model.RewardCategory.COLOR && it.exclusiveMascotId == GameCatalog.FROST_QUEEN_MASCOT_ID
        }
        assertEquals(3, freyaCoats.size)
        assertEquals(1, freyaCoats.count { it.costCoins >= 3500 && it.costGems == 0 })
        assertEquals(listOf(80, 150), freyaCoats.filter { it.costGems > 0 }.map { it.costGems }.sorted())

        assertEquals(
            listOf(GameCatalog.FROST_THEME_BOREALIS_ID),
            GameCatalog.giftThemeIdsForMascot(GameCatalog.FROST_QUEEN_MASCOT_ID)
        )
        val auroraTheme = GameCatalog.rewards.first { it.id == GameCatalog.FROST_THEME_BOREALIS_ID }
        assertEquals(com.example.data.model.RewardCategory.THEME, auroraTheme.category)
        assertEquals(GameCatalog.FROST_QUEEN_MASCOT_ID, auroraTheme.exclusiveMascotId)
        assertEquals(0, auroraTheme.costCoins)
        assertEquals(0, auroraTheme.costGems)
        assertTrue("Expected Aurora Night UI to be marked isGift", auroraTheme.isGift)

        val prismTheme = GameCatalog.rewards.first { it.id == GameCatalog.FROST_THEME_GLACIER_ID }
        assertEquals(com.example.data.model.RewardCategory.THEME, prismTheme.category)
        assertEquals(GameCatalog.FROST_QUEEN_MASCOT_ID, prismTheme.exclusiveMascotId)
        assertEquals(0, prismTheme.costCoins)
        assertEquals(120, prismTheme.costGems)
        assertFalse("Expected Prism Glass UI not to be marked isGift", prismTheme.isGift)

        // No full-app UI theme remains under Effects (FX) category
        assertTrue(
            GameCatalog.rewards
                .filter { it.category == com.example.data.model.RewardCategory.FX }
                .none { it.id in GameCatalog.fullAppThemeRewardIds }
        )
        assertTrue(
            GameCatalog.rewards.any {
                it.id == GameCatalog.DEFAULT_THEME_ID &&
                    it.category == com.example.data.model.RewardCategory.THEME &&
                    it.costCoins == 0
            }
        )

        assertEquals(
            com.example.ui.theme.AppThemeAtmosphere.FREYA_BOREALIS_NIGHT,
            com.example.ui.theme.AppThemeAtmosphere.fromThemeId(GameCatalog.FROST_THEME_BOREALIS_ID)
        )
        assertEquals(
            "Aurora Night UI",
            com.example.ui.theme.AppThemeAtmosphere.FREYA_BOREALIS_NIGHT.label
        )
        assertEquals(
            com.example.ui.theme.AppThemeAtmosphere.FREYA_GLACIER_PALACE,
            com.example.ui.theme.AppThemeAtmosphere.fromThemeId(GameCatalog.FROST_THEME_GLACIER_ID)
        )
        assertEquals(
            "Prism Glass UI",
            com.example.ui.theme.AppThemeAtmosphere.FREYA_GLACIER_PALACE.label
        )
        assertEquals(
            com.example.ui.theme.AppThemeAtmosphere.NONE,
            com.example.ui.theme.AppThemeAtmosphere.fromThemeId(GameCatalog.DEFAULT_THEME_ID)
        )
    }

    @Test
    fun `memory vault individual tables cover 2 to 25 cleanly and support custom ordered or shuffled practice`() {
        val groupedBases = com.example.data.model.TableTierGroup.entries.flatMap { it.bases }
        assertEquals((2..25).toList(), groupedBases)
        assertEquals(groupedBases.size, groupedBases.toSet().size)

        // Single table full glance list (×1..×10) and core list (×2..×9)
        for (base in 2..25) {
            val full = com.example.data.model.MemoryCatalog.factsForTable(base, includeTrivial = true)
            assertEquals(10, full.size)
            full.forEachIndexed { idx, item ->
                val mult = idx + 1
                assertEquals("tbl_${base}_$mult", item.key)
                assertEquals(base * mult, item.numericAnswer)
                assertTrue("Expected cue for ${item.key}", item.memoryCue.isNotBlank())
            }
            val core = com.example.data.model.MemoryCatalog.factsForTable(base, includeTrivial = false)
            assertEquals(8, core.size)
            assertEquals("tbl_${base}_2", core.first().key)
            assertEquals("tbl_${base}_9", core.last().key)
        }

        // Ordered single-table practice preserves ascending 1..10 sequence
        val ordered17 = com.example.data.model.MemoryCatalog.buildCustomTablesDrillQueue(
            selectedBases = setOf(17),
            progressMap = emptyMap(),
            count = 10,
            ordered = true,
            includeTrivialEnds = true
        )
        assertEquals(10, ordered17.size)
        assertEquals((1..10).map { "tbl_17_$it" }, ordered17.map { it.key })

        // Custom multi-table practice restricts strictly to selected bases and respects count
        val customMix = com.example.data.model.MemoryCatalog.buildCustomTablesDrillQueue(
            selectedBases = setOf(7, 13, 19),
            progressMap = emptyMap(),
            count = 12,
            ordered = false,
            includeTrivialEnds = false
        )
        assertEquals(12, customMix.size)
        assertTrue(customMix.all { item ->
            val base = item.key.removePrefix("tbl_").substringBefore('_').toInt()
            val mult = item.key.substringAfterLast('_').toInt()
            base in setOf(7, 13, 19) && mult in 2..9
        })
    }

    @Test
    fun `aurelia stays hidden during the scheduled window until redeemed in a developer build`() {
        GameCatalog.resetHiddenEventOverridesForTesting()
        try {
            assertFalse(GameCatalog.SHOW_AURELIA_EVENT)
            GameCatalog.overrideCalendarForTesting = Triple(12, 19, 12)
            assertFalse(GameCatalog.isAureliaEventActive)
            assertFalse(GameCatalog.isAureliaBannerOpenNow())
            assertFalse(GameCatalog.shouldShowAureliaPromoPopup(false, 0, 12, 19, 12))
            val hidden = GameCatalog.mascots.first { it.id == GameCatalog.AURELIA_MASCOT_ID }
            assertFalse(GameCatalog.isMascotVisibleInShop(hidden, false, 0L, 1L))
            assertEquals(BuildConfig.DEVELOPER_FEATURES, GameCatalog.isMascotVisibleInShop(hidden, true, 0L, 1L))
            GameCatalog.aureliaUnhiddenByCode = true
            val developerPackage = BuildConfig.APPLICATION_ID == "com.byrj.potato.dev"
            assertEquals(developerPackage, GameCatalog.isMascotEnabled(hidden.id))
            assertEquals(developerPackage, GameCatalog.isAureliaEventActive)
            if (!developerPackage) {
                assertFalse(GameCatalog.isMascotVisibleInShop(hidden, true, 0L, 1L))
                assertFalse(GameCatalog.isAureliaBannerOpenNow())
                return
            }
            assertTrue(GameCatalog.AURELIA_ENFORCE_SCHEDULE_DATES)
            assertEquals(8, GameCatalog.AURELIA_EVENT_START_HOUR)
            assertEquals(3, GameCatalog.AURELIA_PROMO_MAX_POPUPS)
            assertEquals("GETLIMITED2", GameCatalog.LIMITED_2_PROMO_CODE)

            val aurelia = GameCatalog.mascots.first { it.id == GameCatalog.AURELIA_MASCOT_ID }
            assertEquals("Aurelia", aurelia.name)
            assertEquals(5500, aurelia.costCoins)
            assertEquals("+25% All Rewards", aurelia.perkLabel)
            assertTrue(aurelia.isLimitedTime)
            assertFalse(aurelia.isTrial)

            // Hidden before Dec 15 8:00 AM and after Jan 15; live during Dec 15 8:00 AM – Jan 15
            GameCatalog.overrideCalendarForTesting = Triple(12, 15, 7)
            assertFalse(GameCatalog.isAureliaBannerOpenNow())
            assertFalse(GameCatalog.isMascotVisibleInShop(aurelia, isOwned = false, firstSeenEpochDay = 100L, todayEpochDay = 20_000L))

            GameCatalog.overrideCalendarForTesting = Triple(12, 15, 8)
            assertTrue(GameCatalog.isAureliaBannerOpenNow())
            assertTrue(GameCatalog.isMascotVisibleInShop(aurelia, isOwned = false, firstSeenEpochDay = 100L, todayEpochDay = 20_000L))

            // All Aurelia equip (hats, FX, 3 exclusive coats, title) is for sale while banner is open
            val aureliaPaidGearIds = listOf(
                "hat_sun_diadem",
                "hat_floral_braid_crown",
                "hat_pascal_pal",
                "fx_lantern_flotilla",
                "fx_sundrop_petals",
                "color_sundrop_silk",
                "color_twilight_lagoon",
                "color_aurelia_celestial_gold",
                "title_sundrop_luminary"
            )
            aureliaPaidGearIds.forEach { id ->
                val reward = GameCatalog.rewards.first { it.id == id }
                assertEquals(GameCatalog.AURELIA_MASCOT_ID, reward.exclusiveMascotId)
                assertTrue("Expected Aurelia equip $id to be for sale (> 0c or > 0g)", reward.costCoins > 0 || reward.costGems > 0)
                assertTrue(
                    "Expected Aurelia equip $id to be visible while banner is open",
                    GameCatalog.isRewardVisibleInShop(reward, setOf(GameCatalog.AURELIA_MASCOT_ID), 20_000L, 20_000L)
                )
            }
            val aureliaCoats = GameCatalog.rewards.filter {
                it.category == com.example.data.model.RewardCategory.COLOR && it.exclusiveMascotId == GameCatalog.AURELIA_MASCOT_ID
            }
            assertEquals(3, aureliaCoats.size)
            assertEquals(1, aureliaCoats.count { it.costCoins >= 3500 && it.costGems == 0 })
            assertEquals(listOf(80, 150), aureliaCoats.filter { it.costGems > 0 }.map { it.costGems }.sorted())

            // Both Aurelia Full-App UI themes are Gem-exclusive (120g & 180g, not free gifts)
            assertTrue(GameCatalog.giftThemeIdsForMascot(GameCatalog.AURELIA_MASCOT_ID).isEmpty())
            val aureliaThemeGems = GameCatalog.aureliaThemeIds.map { id ->
                val reward = GameCatalog.rewards.first { it.id == id }
                assertEquals(com.example.data.model.RewardCategory.THEME, reward.category)
                assertEquals(GameCatalog.AURELIA_MASCOT_ID, reward.exclusiveMascotId)
                assertEquals(0, reward.costCoins)
                assertFalse("Expected Aurelia UI theme $id not to be marked isGift", reward.isGift)
                reward.costGems
            }.sorted()
            assertEquals(listOf(120, 180), aureliaThemeGems)

            assertEquals(
                com.example.ui.theme.AppThemeAtmosphere.AURELIA_LANTERN_NIGHT,
                com.example.ui.theme.AppThemeAtmosphere.fromThemeId(GameCatalog.AURELIA_THEME_LANTERN_NIGHT_ID)
            )
            assertEquals(
                com.example.ui.theme.AppThemeAtmosphere.AURELIA_SUNDROP_BLOOM,
                com.example.ui.theme.AppThemeAtmosphere.fromThemeId(GameCatalog.AURELIA_THEME_SUNDROP_BLOOM_ID)
            )

            // Verify Dec 15 8 AM – Jan 15 calendar boundaries and 3-open popup cap
            assertFalse(GameCatalog.isDateWithinAureliaWindow(12, 14, 23))
            assertFalse(GameCatalog.isDateWithinAureliaWindow(12, 15, 7))
            assertTrue(GameCatalog.isDateWithinAureliaWindow(12, 15, 8))
            assertTrue(GameCatalog.isDateWithinAureliaWindow(12, 31, 23))
            assertTrue(GameCatalog.isDateWithinAureliaWindow(1, 1, 0))
            assertTrue(GameCatalog.isDateWithinAureliaWindow(1, 15, 23))
            assertFalse(GameCatalog.isDateWithinAureliaWindow(1, 16, 0))
            assertFalse(GameCatalog.isDateWithinAureliaWindow(7, 4, 12))

            assertFalse(GameCatalog.shouldShowAureliaPromoPopup(isOwned = false, shownCount = 0, month = 12, dayOfMonth = 15, hourOfDay = 7))
            assertTrue(GameCatalog.shouldShowAureliaPromoPopup(isOwned = false, shownCount = 0, month = 12, dayOfMonth = 15, hourOfDay = 8))
            assertTrue(GameCatalog.shouldShowAureliaPromoPopup(isOwned = false, shownCount = 1, month = 12, dayOfMonth = 20, hourOfDay = 12))
            assertTrue(GameCatalog.shouldShowAureliaPromoPopup(isOwned = false, shownCount = 2, month = 1, dayOfMonth = 15, hourOfDay = 20))
            assertFalse(GameCatalog.shouldShowAureliaPromoPopup(isOwned = false, shownCount = 3, month = 12, dayOfMonth = 15, hourOfDay = 8))
            assertFalse(GameCatalog.shouldShowAureliaPromoPopup(isOwned = true, shownCount = 0, month = 12, dayOfMonth = 15, hourOfDay = 8))
            assertFalse(GameCatalog.shouldShowAureliaPromoPopup(isOwned = false, shownCount = 0, month = 1, dayOfMonth = 16, hourOfDay = 0))
        } finally {
            GameCatalog.resetHiddenEventOverridesForTesting()
        }
    }

    @Test
    fun `ella is hidden by default as 3rd limited character with paid gear, 3 coats, and 2 Gem UI themes when unhidden via getlimited3`() {
        GameCatalog.resetHiddenEventOverridesForTesting()
        try {
            assertFalse(GameCatalog.SHOW_CINDERELLA_EVENT)
            assertFalse(GameCatalog.isCinderellaEventActive)
            assertEquals("GETLIMITED3", GameCatalog.LIMITED_3_PROMO_CODE)

            val ella = GameCatalog.mascots.first { it.id == GameCatalog.CINDERELLA_MASCOT_ID }
            assertEquals("Ella", ella.name)
            assertEquals(5500, ella.costCoins)
            assertEquals("+25% All Rewards", ella.perkLabel)
            assertTrue(ella.isLimitedTime)
            assertFalse(ella.isTrial)

            val dayZero = 20_000L
            // Hidden by default before GETLIMITED3
            assertFalse(GameCatalog.isMascotVisibleInShop(ella, isOwned = false, firstSeenEpochDay = dayZero, todayEpochDay = dayZero))
            assertEquals(BuildConfig.DEVELOPER_FEATURES, GameCatalog.isMascotVisibleInShop(ella, isOwned = true, firstSeenEpochDay = dayZero, todayEpochDay = dayZero))

            val ellaPaidGearIds = listOf(
                "hat_glass_tiara",
                "hat_bibbidi_fascinator",
                "fx_fairy_godmother",
                "fx_midnight_chime",
                "color_midnight_waltz",
                "color_pink_blossom_gown",
                "color_ella_diamond_gala",
                "title_midnight_royalty"
            )
            val ellaThemeIds = GameCatalog.cinderellaThemeIds
            val ellaAllIds = ellaPaidGearIds + ellaThemeIds

            ellaPaidGearIds.forEach { id ->
                val reward = GameCatalog.rewards.first { it.id == id }
                assertEquals(GameCatalog.CINDERELLA_MASCOT_ID, reward.exclusiveMascotId)
                assertTrue("Expected Ella item $id description to start with Ella Exclusive", reward.description.startsWith("Ella Exclusive"))
                assertTrue("Expected Ella paid gear $id to cost > 0 coins or gems", reward.costCoins > 0 || reward.costGems > 0)
                assertFalse("Expected Ella item $id to be hidden by default", GameCatalog.isRewardVisibleInShop(reward, emptySet(), dayZero, dayZero))
                assertEquals(BuildConfig.DEVELOPER_FEATURES, GameCatalog.isRewardVisibleInShop(reward, setOf(GameCatalog.CINDERELLA_MASCOT_ID, id), dayZero, dayZero))
            }
            val ellaCoats = GameCatalog.rewards.filter {
                it.category == com.example.data.model.RewardCategory.COLOR && it.exclusiveMascotId == GameCatalog.CINDERELLA_MASCOT_ID
            }
            assertEquals(3, ellaCoats.size)
            assertEquals(1, ellaCoats.count { it.costCoins >= 3500 && it.costGems == 0 })
            assertEquals(listOf(80, 150), ellaCoats.filter { it.costGems > 0 }.map { it.costGems }.sorted())

            assertTrue(GameCatalog.giftThemeIdsForMascot(GameCatalog.CINDERELLA_MASCOT_ID).isEmpty())
            val ellaThemeGems = ellaThemeIds.map { id ->
                val reward = GameCatalog.rewards.first { it.id == id }
                assertEquals(GameCatalog.CINDERELLA_MASCOT_ID, reward.exclusiveMascotId)
                assertEquals(0, reward.costCoins)
                assertFalse("Expected Ella UI theme $id not to be marked isGift", reward.isGift)
                assertFalse("Expected Ella theme $id to be hidden by default", GameCatalog.isRewardVisibleInShop(reward, emptySet(), dayZero, dayZero))
                assertEquals(BuildConfig.DEVELOPER_FEATURES, GameCatalog.isRewardVisibleInShop(reward, setOf(GameCatalog.CINDERELLA_MASCOT_ID, id), dayZero, dayZero))
                reward.costGems
            }.sorted()
            assertEquals(listOf(120, 180), ellaThemeGems)

            assertEquals(
                if (BuildConfig.DEVELOPER_FEATURES) com.example.ui.theme.AppThemeAtmosphere.CINDERELLA_MIDNIGHT_BALL
                else com.example.ui.theme.AppThemeAtmosphere.NONE,
                com.example.ui.theme.AppThemeAtmosphere.fromThemeId(GameCatalog.CINDERELLA_THEME_MIDNIGHT_BALL_ID)
            )
            assertEquals(
                if (BuildConfig.DEVELOPER_FEATURES) com.example.ui.theme.AppThemeAtmosphere.CINDERELLA_GLASS_SLIPPER
                else com.example.ui.theme.AppThemeAtmosphere.NONE,
                com.example.ui.theme.AppThemeAtmosphere.fromThemeId(GameCatalog.CINDERELLA_THEME_GLASS_SLIPPER_ID)
            )

            // Unhiding Limited #3 via GETLIMITED3 flag makes Ella, her items, themes, and quips available
            GameCatalog.cinderellaUnhiddenByCode = true
            assertTrue(GameCatalog.isCinderellaEventActive)
            assertTrue(GameCatalog.isMascotVisibleInShop(ella, isOwned = false, firstSeenEpochDay = dayZero, todayEpochDay = dayZero))
            assertTrue(GameCatalog.isMascotVisibleInShop(ella, isOwned = true, firstSeenEpochDay = dayZero, todayEpochDay = dayZero + 120))

            ellaAllIds.forEach { id ->
                val reward = GameCatalog.rewards.first { it.id == id }
                assertTrue("Expected Ella item $id to be visible after GETLIMITED3", GameCatalog.isRewardVisibleInShop(reward, emptySet(), dayZero, dayZero))
            }

            assertEquals(
                com.example.ui.theme.AppThemeAtmosphere.CINDERELLA_MIDNIGHT_BALL,
                com.example.ui.theme.AppThemeAtmosphere.fromThemeId(GameCatalog.CINDERELLA_THEME_MIDNIGHT_BALL_ID)
            )
            assertEquals(
                com.example.ui.theme.AppThemeAtmosphere.CINDERELLA_GLASS_SLIPPER,
                com.example.ui.theme.AppThemeAtmosphere.fromThemeId(GameCatalog.CINDERELLA_THEME_GLASS_SLIPPER_ID)
            )

            val replies = (1..8).map {
                com.example.data.model.CompanionVoice.playfulReply(GameCatalog.CINDERELLA_MASCOT_ID, "Alex", it)
            }.toSet()
            assertEquals(8, replies.size)

            ellaAllIds.forEach { id ->
                val itemName = GameCatalog.rewards.first { it.id == id }.name
                val reaction = com.example.data.model.CompanionVoice.outfitReaction(GameCatalog.CINDERELLA_MASCOT_ID, itemName, 0)
                assertTrue("Expected bespoke Ella reaction for $itemName", reaction.isNotBlank())
            }
        } finally {
            GameCatalog.resetHiddenEventOverridesForTesting()
        }
    }

    @Test
    fun `wukong is hidden by default as 4th limited character with paid gear, 3 coats, and 2 Gem UI themes when unhidden via getlimited4`() {
        GameCatalog.resetHiddenEventOverridesForTesting()
        try {
            assertFalse(GameCatalog.SHOW_WUKONG_EVENT)
            assertFalse(GameCatalog.isWukongEventActive)
            assertEquals("GETLIMITED4", GameCatalog.LIMITED_4_PROMO_CODE)

            val wukong = GameCatalog.mascots.first { it.id == GameCatalog.WUKONG_MASCOT_ID }
            assertEquals("Wukong", wukong.name)
            assertEquals(5500, wukong.costCoins)
            assertEquals("+25% All Rewards", wukong.perkLabel)
            assertTrue(wukong.isLimitedTime)
            assertFalse(wukong.isTrial)

            val dayZero = 20_000L
            // Hidden by default before GETLIMITED4
            assertFalse(GameCatalog.isMascotVisibleInShop(wukong, isOwned = false, firstSeenEpochDay = dayZero, todayEpochDay = dayZero))
            assertEquals(BuildConfig.DEVELOPER_FEATURES, GameCatalog.isMascotVisibleInShop(wukong, isOwned = true, firstSeenEpochDay = dayZero, todayEpochDay = dayZero))

            val wukongPaidGearIds = listOf(
                "hat_phoenix_crown",
                "hat_sage_headband",
                "fx_jindouyun_cloud",
                "fx_ruyi_orbit",
                "color_sage_armor",
                "color_jade_pilgrim",
                "color_wukong_celestial_ember",
                "title_great_sage"
            )
            val wukongThemeIds = GameCatalog.wukongThemeIds
            val wukongAllIds = wukongPaidGearIds + wukongThemeIds

            wukongPaidGearIds.forEach { id ->
                val reward = GameCatalog.rewards.first { it.id == id }
                assertEquals(GameCatalog.WUKONG_MASCOT_ID, reward.exclusiveMascotId)
                assertTrue("Expected Wukong paid gear $id to cost > 0 coins or gems", reward.costCoins > 0 || reward.costGems > 0)
                assertFalse("Expected Wukong item $id to be hidden by default", GameCatalog.isRewardVisibleInShop(reward, emptySet(), dayZero, dayZero))
                assertEquals(BuildConfig.DEVELOPER_FEATURES, GameCatalog.isRewardVisibleInShop(reward, setOf(GameCatalog.WUKONG_MASCOT_ID, id), dayZero, dayZero))
            }
            val wukongCoats = GameCatalog.rewards.filter {
                it.category == com.example.data.model.RewardCategory.COLOR && it.exclusiveMascotId == GameCatalog.WUKONG_MASCOT_ID
            }
            assertEquals(3, wukongCoats.size)
            assertEquals(1, wukongCoats.count { it.costCoins >= 3500 && it.costGems == 0 })
            assertEquals(listOf(80, 150), wukongCoats.filter { it.costGems > 0 }.map { it.costGems }.sorted())

            assertTrue(GameCatalog.giftThemeIdsForMascot(GameCatalog.WUKONG_MASCOT_ID).isEmpty())
            val wukongThemeGems = wukongThemeIds.map { id ->
                val reward = GameCatalog.rewards.first { it.id == id }
                assertEquals(com.example.data.model.RewardCategory.THEME, reward.category)
                assertEquals(GameCatalog.WUKONG_MASCOT_ID, reward.exclusiveMascotId)
                assertEquals(0, reward.costCoins)
                assertFalse("Expected Wukong UI theme $id not to be marked isGift", reward.isGift)
                assertFalse("Expected Wukong theme $id to be hidden by default", GameCatalog.isRewardVisibleInShop(reward, emptySet(), dayZero, dayZero))
                assertEquals(BuildConfig.DEVELOPER_FEATURES, GameCatalog.isRewardVisibleInShop(reward, setOf(GameCatalog.WUKONG_MASCOT_ID, id), dayZero, dayZero))
                reward.costGems
            }.sorted()
            assertEquals(listOf(120, 180), wukongThemeGems)

            assertEquals(
                if (BuildConfig.DEVELOPER_FEATURES) com.example.ui.theme.AppThemeAtmosphere.WUKONG_HEAVEN_HAVOC
                else com.example.ui.theme.AppThemeAtmosphere.NONE,
                com.example.ui.theme.AppThemeAtmosphere.fromThemeId(GameCatalog.WUKONG_THEME_HEAVEN_HAVOC_ID)
            )
            assertEquals(
                if (BuildConfig.DEVELOPER_FEATURES) com.example.ui.theme.AppThemeAtmosphere.WUKONG_HUAGUOSHAN
                else com.example.ui.theme.AppThemeAtmosphere.NONE,
                com.example.ui.theme.AppThemeAtmosphere.fromThemeId(GameCatalog.WUKONG_THEME_HUAGUOSHAN_ID)
            )

            // Unhiding Limited #4 via GETLIMITED4 flag makes Sun Wukong, his gear, themes, and quips available
            GameCatalog.wukongUnhiddenByCode = true
            assertTrue(GameCatalog.isWukongEventActive)
            assertTrue(GameCatalog.isMascotVisibleInShop(wukong, isOwned = false, firstSeenEpochDay = dayZero, todayEpochDay = dayZero))
            assertTrue(GameCatalog.isMascotVisibleInShop(wukong, isOwned = true, firstSeenEpochDay = dayZero, todayEpochDay = dayZero + 120))

            wukongAllIds.forEach { id ->
                val reward = GameCatalog.rewards.first { it.id == id }
                assertTrue("Expected Wukong item $id to be visible after GETLIMITED4", GameCatalog.isRewardVisibleInShop(reward, emptySet(), dayZero, dayZero))
            }

            val havocTheme = com.example.ui.theme.AppThemeAtmosphere.fromThemeId(GameCatalog.WUKONG_THEME_HEAVEN_HAVOC_ID)
            val peakTheme = com.example.ui.theme.AppThemeAtmosphere.fromThemeId(GameCatalog.WUKONG_THEME_HUAGUOSHAN_ID)
            assertEquals(com.example.ui.theme.AppThemeAtmosphere.WUKONG_HEAVEN_HAVOC, havocTheme)
            assertEquals("Havoc in Heaven UI", havocTheme.label)
            assertEquals(com.example.ui.theme.AppThemeAtmosphere.WUKONG_HUAGUOSHAN, peakTheme)
            assertEquals("Flower-Fruit Peak UI", peakTheme.label)

            val replies = (1..8).map {
                com.example.data.model.CompanionVoice.playfulReply(GameCatalog.WUKONG_MASCOT_ID, "Alex", it)
            }.toSet()
            assertEquals(8, replies.size)

            wukongAllIds.forEach { id ->
                val itemName = GameCatalog.rewards.first { it.id == id }.name
                val reaction = com.example.data.model.CompanionVoice.outfitReaction(GameCatalog.WUKONG_MASCOT_ID, itemName, 0)
                assertTrue("Expected bespoke Wukong reaction for $itemName", reaction.isNotBlank())
            }
        } finally {
            GameCatalog.resetHiddenEventOverridesForTesting()
        }
    }
}

