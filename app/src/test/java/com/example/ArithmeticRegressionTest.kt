package com.example

import com.example.data.model.MathQuestion
import com.example.ui.screens.DROP_START_LIVES
import com.example.ui.screens.DROP_MAX_LIVES
import com.example.ui.screens.dropLivesAfter
import com.example.ui.screens.dropMultiplier
import com.example.ui.screens.nextDropQuestion
import com.example.ui.screens.spokenArithmetic
import com.example.domain.MathExpressionEvaluator
import com.example.domain.MathQuestionGenerator
import com.example.data.model.Difficulty
import com.example.data.model.OperationType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArithmeticRegressionTest {
    @Test fun invalidInputsDoNotCrashOrTruncate() {
        for (prompt in listOf("√-4", "√NaN", "³√Infinity", "3 × ? = 10", "7 ÷ ? = 2", "? ÷ 0 = 2", "? × 2 = 7")) {
            assertNull(prompt, MathExpressionEvaluator.evaluate(prompt))
        }
        assertEquals(3, MathExpressionEvaluator.evaluate("9 ÷ ? = 3"))
        assertEquals(4, MathExpressionEvaluator.evaluate("? × 2 = 8"))
        assertEquals(25, MathExpressionEvaluator.evaluate("√625"))
    }

    @Test fun nonIntegerPromptsCannotBecomeRoundedOrTruncatedAnswers() {
        for (prompt in listOf("7 ÷ 2", "7 ÷ 2 + 1", "√8", "³√28", "12.5% of 7", "√1e2")) {
            assertNull(prompt, MathExpressionEvaluator.evaluate(prompt))
        }
    }

    @Test fun overflowCannotBecomeAValidAnswer() {
        for (prompt in listOf("46341²", "2000³", "2147483647 + 1", "-2147483648 ÷ -1",
            "(2147483647 + 1) × 2", "50000 × 50000 + 3", "? − 1 = 2147483647")) {
            assertNull(prompt, MathExpressionEvaluator.evaluate(prompt))
        }
        assertEquals(Int.MIN_VALUE, MathExpressionEvaluator.evaluate("-2147483647 − 1"))
        assertEquals(-3, MathExpressionEvaluator.evaluate("³√-27"))
    }

    @Test fun seededPromptsAgreeWithIndependentEvaluator() {
        val generator = MathQuestionGenerator()
        for (difficulty in Difficulty.entries) for (op in OperationType.entries) for (tier in 1..4) {
            generator.resetHistory(7919L * difficulty.ordinal + 100L * op.ordinal + tier)
            repeat(16) {
                val q = generator.nextQuestion(difficulty, op, tier)
                assertEquals(q.expression, q.correctAnswer, MathExpressionEvaluator.evaluate(q.expression))
            }
        }
    }

    @Test fun mathDropCanBankTwoExtraLivesAndRecoverAfterAMiss() {
        var lives = DROP_START_LIVES
        assertEquals(3, lives)
        for (expected in listOf(4, 5, 5)) {
            lives = dropLivesAfter(lives, heart = true, solved = true)
            assertEquals(expected, lives)
        }
        assertEquals(DROP_MAX_LIVES, lives)
        assertEquals(5, dropLivesAfter(lives, heart = true, solved = false))
        assertEquals(5, dropLivesAfter(lives, heart = false, solved = true))
        lives = dropLivesAfter(lives, heart = false, solved = false)
        assertEquals(4, lives)
        assertEquals(5, dropLivesAfter(lives, heart = true, solved = true))
        repeat(5) { lives = dropLivesAfter(lives, heart = false, solved = false) }
        assertEquals(0, lives)
    }

    @Test fun mathDropStreakThresholdsMatchTheDisplayedMultiplier() {
        assertEquals(listOf(1, 1, 2, 2, 3, 3), listOf(0, 4, 5, 11, 12, 20).map(::dropMultiplier))
    }

    @Test fun mathDropSkipsConflictingAnswersInBothDirections() {
        val values = listOf(4, 42, 426, 24, 36).iterator()
        val next = nextDropQuestion(setOf(42, 2)) {
            MathQuestion(1, "test", values.next(), OperationType.ADD, 1)
        }
        assertEquals(36, next?.correctAnswer)
        var calls = 0
        assertNull(nextDropQuestion(setOf(4)) {
            MathQuestion(++calls, "test", 42, OperationType.ADD, 1)
        })
        assertEquals(8, calls)
    }

    @Test fun audioDrillPreservesRootOrderAndMissingOperands() {
        assertEquals("cube root of 125", spokenArithmetic("³√125"))
        assertEquals("square root of 25", spokenArithmetic("√25"))
        assertEquals("5 cubed", spokenArithmetic("5³"))
        assertEquals("what divided by 3 equals 4", spokenArithmetic("? ÷ 3 = 4"))
        assertEquals("open bracket 2 plus 3 close bracket times 4", spokenArithmetic("(2 + 3) × 4"))
    }
}
