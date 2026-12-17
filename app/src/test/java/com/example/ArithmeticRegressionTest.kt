package com.example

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
}
