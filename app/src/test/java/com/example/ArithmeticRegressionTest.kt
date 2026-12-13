package com.example

import com.example.domain.MathExpressionEvaluator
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
}
