package com.example

import com.example.data.model.Difficulty
import com.example.domain.Rational
import com.example.domain.Target24Engine
import com.example.domain.Target24Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class Target24EngineTest {
    @Test
    fun rational_reducesProperlyAndHandlesDivisionByZero() {
        val sixEighths = Rational.fromLong(6, 8)
        assertEquals(Rational(3, 4), sixEighths)

        val negDen = Rational.fromLong(6, -8)
        assertEquals(Rational(-3, 4), negDen)

        assertNull(Rational.of(5) / Rational.of(0))

        // Classic 8 / (3 - 8/3) = 24 exact without floating-point error
        val eightOverThree = Rational.of(8) / Rational.of(3)
        assertNotNull(eightOverThree)
        val diff = Rational.of(3) - eightOverThree!!
        assertEquals(Rational(1, 3), diff)
        val result = Rational.of(8) / diff!!
        assertNotNull(result)
        assertTrue(result!!.matchesInt(24))
    }

    @Test
    fun target24Solver_solvesClassicFractionHandsAndReplaysTo24() {
        val classicHands = listOf(
            listOf(3, 3, 8, 8),
            listOf(1, 3, 4, 6),
            listOf(1, 5, 5, 5),
            listOf(3, 3, 7, 7)
        )
        for (hand in classicHands) {
            val steps = Target24Engine.findSolutionForInts(
                numbers = hand,
                target = 24,
                allowFractions = true
            )
            assertNotNull("Expected fraction solution for $hand", steps)
            assertValidSolutionChain(hand, 24, steps!!, allowFractions = true)
        }
    }

    @Test
    fun target24Solver_returnsNullForUnsolvableHands() {
        assertNull(Target24Engine.findSolutionForInts(listOf(1, 1, 1, 1), 24, allowFractions = true))
        assertNull(Target24Engine.findSolutionForInts(listOf(1, 1, 1, 2), 24, allowFractions = true))
    }

    @Test
    fun target24Generator_producesGuaranteedSolvablePuzzlesAcrossDifficulties() {
        val rng = Random(42_024)
        for (difficulty in listOf(Difficulty.EASY, Difficulty.MEDIUM, Difficulty.HARD)) {
            repeat(20) {
                val puzzle = Target24Engine.generatePuzzle(difficulty = difficulty, rng = rng)
                assertEquals(4, puzzle.numbers.size)
                assertEquals(difficulty == Difficulty.HARD, puzzle.allowFractions)
                assertTrue(
                    "Generated puzzle must include a non-empty verified solution",
                    puzzle.sampleSolution.isNotEmpty()
                )
                assertValidSolutionChain(
                    startNumbers = puzzle.numbers,
                    target = puzzle.target,
                    steps = puzzle.sampleSolution,
                    allowFractions = puzzle.allowFractions
                )
            }
        }
    }

    private fun assertValidSolutionChain(
        startNumbers: List<Int>,
        target: Int,
        steps: List<Target24Step>,
        allowFractions: Boolean
    ) {
        val pool = startNumbers.map { Rational.of(it) }.toMutableList()
        assertEquals(startNumbers.size - 1, steps.size)
        for (step in steps) {
            assertTrue("Left operand ${step.left} missing from pool $pool", pool.remove(step.left))
            assertTrue("Right operand ${step.right} missing from pool $pool", pool.remove(step.right))
            val computed = step.op.apply(step.left, step.right, allowFractions)
            assertEquals("Step result mismatch for ${step.format()}", step.result, computed)
            pool.add(step.result)
        }
        assertEquals(1, pool.size)
        assertTrue(
            "Final value ${pool[0].format()} did not reach target $target",
            pool[0].matchesInt(target)
        )
    }
}
