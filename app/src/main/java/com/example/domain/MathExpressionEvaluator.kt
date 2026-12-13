package com.example.domain

import kotlin.math.cbrt
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Deterministic evaluator for all mental-arithmetic prompt formats produced by
 * both [MathQuestionGenerator] and the server-issued leaderboard challenge generator.
 */
object MathExpressionEvaluator {

    fun evaluate(rawExpression: String): Int? {
        val expr = rawExpression.trim()
            .replace('−', '-')
            .replace('×', '*')
            .replace('÷', '/')
        if (expr.isEmpty()) return null

        // Missing-operand equations containing '?' and '='
        if (expr.contains('?')) {
            return evaluateMissingOperand(expr)
        }

        // Percentage: "12.5% of 80" or "25% of 160"
        Regex("""^(\d+(?:\.\d+)?)%\s+of\s+(-?\d+)$""").matchEntire(expr)?.let { m ->
            val pct = m.groupValues[1].toDoubleOrNull() ?: return null
            val base = m.groupValues[2].toDoubleOrNull() ?: return null
            return ((pct * base) / 100.0).takeIf { it.isFinite() && it >= Int.MIN_VALUE && it <= Int.MAX_VALUE }?.roundToInt()
        }

        // Cube root: "³√1728"
        if (expr.startsWith("³√")) {
            val v = expr.removePrefix("³√").trim().toDoubleOrNull() ?: return null
            return cbrt(v).takeIf { it.isFinite() && it >= Int.MIN_VALUE && it <= Int.MAX_VALUE }?.roundToInt()
        }

        // Square root: "√625"
        if (expr.startsWith("√")) {
            val v = expr.removePrefix("√").trim().toDoubleOrNull() ?: return null
            return sqrt(v).takeIf { it.isFinite() && it <= Int.MAX_VALUE }?.roundToInt()
        }

        // Square: "24²"
        if (expr.endsWith("²")) {
            val base = expr.removeSuffix("²").trim().toIntOrNull() ?: return null
            return base * base
        }

        // Cube: "12³"
        if (expr.endsWith("³")) {
            val base = expr.removeSuffix("³").trim().toIntOrNull() ?: return null
            return base * base * base
        }

        // Bracketed 2-step chain: "(a + b) * c" or "(a - b) * c"
        Regex("""^\((-?\d+)\s*([+-])\s*(-?\d+)\)\s*\*\s*(-?\d+)$""").matchEntire(expr)?.let { m ->
            val a = m.groupValues[1].toIntOrNull() ?: return null
            val op = m.groupValues[2]
            val b = m.groupValues[3].toIntOrNull() ?: return null
            val c = m.groupValues[4].toIntOrNull() ?: return null
            val inner = if (op == "+") a + b else a - b
            return inner * c
        }

        // Standard 2-step chain: "a * b ± c" or "a / b ± c"
        Regex("""^(-?\d+)\s*([*/])\s*(-?\d+)\s*([+-])\s*(-?\d+)$""").matchEntire(expr)?.let { m ->
            val a = m.groupValues[1].toIntOrNull() ?: return null
            val firstOp = m.groupValues[2]
            val b = m.groupValues[3].toIntOrNull() ?: return null
            val secondOp = m.groupValues[4]
            val c = m.groupValues[5].toIntOrNull() ?: return null
            if (firstOp == "/" && b == 0) return null
            val firstVal = if (firstOp == "*") a * b else a / b
            return if (secondOp == "+") firstVal + c else firstVal - c
        }

        // Single binary operation: "a op b"
        Regex("""^(-?\d+)\s*([+\-*/])\s*(-?\d+)$""").matchEntire(expr)?.let { m ->
            val a = m.groupValues[1].toIntOrNull() ?: return null
            val op = m.groupValues[2]
            val b = m.groupValues[3].toIntOrNull() ?: return null
            return when (op) {
                "+" -> a + b
                "-" -> a - b
                "*" -> a * b
                "/" -> if (b != 0) a / b else null
                else -> null
            }
        }

        return expr.toIntOrNull()
    }

    private fun evaluateMissingOperand(expr: String): Int? {
        val parts = expr.split('=')
        if (parts.size != 2) return null
        val lhs = parts[0].trim()
        val rhs = parts[1].trim().toIntOrNull() ?: return null

        // "a op ? = rhs"
        Regex("""^(-?\d+)\s*([+\-*/])\s*\?$""").matchEntire(lhs)?.let { m ->
            val a = m.groupValues[1].toIntOrNull() ?: return null
            return when (m.groupValues[2]) {
                "+" -> rhs - a
                "-" -> a - rhs
                "*" -> if (a != 0 && rhs % a == 0 && !(rhs == Int.MIN_VALUE && a == -1)) rhs / a else null
                "/" -> if (rhs != 0 && a != 0 && a % rhs == 0 && !(a == Int.MIN_VALUE && rhs == -1)) a / rhs else null
                else -> null
            }
        }

        // "? op b = rhs"
        Regex("""^\?\s*([+\-*/])\s*(-?\d+)$""").matchEntire(lhs)?.let { m ->
            val b = m.groupValues[2].toIntOrNull() ?: return null
            return when (m.groupValues[1]) {
                "+" -> rhs - b
                "-" -> rhs + b
                "*" -> if (b != 0 && rhs % b == 0 && !(rhs == Int.MIN_VALUE && b == -1)) rhs / b else null
                "/" -> (rhs.toLong() * b).takeIf { b != 0 && it in Int.MIN_VALUE..Int.MAX_VALUE }?.toInt()
                else -> null
            }
        }

        return null
    }
}
