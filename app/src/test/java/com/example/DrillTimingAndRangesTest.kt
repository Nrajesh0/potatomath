package com.example

import com.example.data.model.OperationType
import com.example.domain.ActiveGameClock
import com.example.domain.CustomDrillConfig
import com.example.domain.CustomDrillGenerator
import com.example.domain.formatGameTime
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class DrillTimingAndRangesTest {
    @Test
    fun pausesPreservePartialSecondsAndExcludeBackgroundTime() {
        var now = 100L
        val clock = ActiveGameClock { now }
        now += 850
        clock.setPaused(true)
        now += 30_000
        clock.setPaused(true)
        assertEquals(850L, clock.elapsedMs())
        clock.setPaused(false)
        now += 150
        assertEquals(1, clock.seconds())
        clock.reset()
        assertEquals(0L, clock.elapsedMs())
        assertEquals("1:00", formatGameTime(60))
        assertEquals("0:09", formatGameTime(9))
    }

    @Test
    fun percentagesStayInsideBothSelectedRanges() {
        val rng = Random(42)
        val config = CustomDrillConfig(operations = setOf(OperationType.PERCENT),
            minA = 13, maxA = 14, minB = 99, maxB = 101)
        repeat(50) {
            val q = CustomDrillGenerator.generateQuestion(config, rng)
            assertTrue(q.expression in setOf("13% of 100", "14% of 100"))
            assertEquals(q.expression.substringBefore('%').toInt(), q.correctAnswer)
        }
        val impossible = config.copy(minB = 91, maxB = 92)
        assertFalse(impossible.hasValidRanges)
        assertTrue(CustomDrillGenerator.generatePreview(impossible).isEmpty())
    }

    @Test
    fun squarePracticeCanUseTheFullSliderRange() {
        val config = CustomDrillConfig(operations = setOf(OperationType.SQUARES), minA = 97, maxA = 150)
        val rng = Random(888)
        val answers = List(150) { CustomDrillGenerator.generateQuestion(config, rng).correctAnswer }
        assertTrue(answers.any { it > 10000 })
        assertTrue(answers.all { it in 97 * 97..150 * 150 })
    }

    @Test fun divisionIncludesOneWhenSelected() {
        val config = CustomDrillConfig(operations = setOf(OperationType.DIV),
            minA = 1, maxA = 2, minB = 1, maxB = 2)
        val rng = Random(91)
        val expressions = List(80) { CustomDrillGenerator.generateQuestion(config, rng).expression }
        assertEquals(setOf("1 ÷ 1", "2 ÷ 1", "2 ÷ 2", "4 ÷ 2"), expressions.toSet())
    }
}
