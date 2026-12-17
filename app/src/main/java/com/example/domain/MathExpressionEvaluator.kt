package com.example.domain

import kotlin.math.cbrt
import kotlin.math.roundToLong
import kotlin.math.sqrt

/**
 * Deterministic evaluator for all mental-arithmetic prompt formats produced by
 * both [MathQuestionGenerator] and the server-issued leaderboard challenge generator.
 */
object MathExpressionEvaluator {

    private fun Long.asAnswer() = takeIf { it in Int.MIN_VALUE..Int.MAX_VALUE }?.toInt()

    private fun exactDivide(a: Int, b: Int): Int? =
        if (b == 0 || a % b != 0) null else (a.toLong() / b).asAnswer()

    fun evaluate(rawExpression: String): Int? {
        if (rawExpression.length > 128) return null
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
            val pct = m.groupValues[1].toBigDecimalOrNull() ?: return null
            val base = m.groupValues[2].toBigDecimalOrNull() ?: return null
            return try {
                pct.multiply(base).movePointLeft(2).intValueExact()
            } catch (_: ArithmeticException) {
                null
            }
        }

        // Floating point estimates only select a candidate. Verify the exact power.
        if (expr.startsWith("³√")) {
            val v = expr.removePrefix("³√").trim().toLongOrNull() ?: return null
            val root = cbrt(v.toDouble()).roundToLong()
            if (root !in -2097152L..2097151L) return null
            return root.toInt().takeIf { root * root * root == v }
        }
        if (expr.startsWith("√")) {
            val v = expr.removePrefix("√").trim().toLongOrNull() ?: return null
            if (v < 0) return null
            val root = sqrt(v.toDouble()).roundToLong()
            return root.asAnswer()?.takeIf { root * root == v }
        }

        // Square: "24²"
        if (expr.endsWith("²")) {
            val base = expr.removeSuffix("²").trim().toIntOrNull() ?: return null
            return (base.toLong() * base).asAnswer()
        }

        // Cube: "12³"
        if (expr.endsWith("³")) {
            val base = expr.removeSuffix("³").trim().toIntOrNull() ?: return null
            return (base.toLong() * base).asAnswer()?.let { (it.toLong() * base).asAnswer() }
        }

        // Bracketed 2-step chain: "(a + b) * c" or "(a - b) * c"
        Regex("""^\((-?\d+)\s*([+-])\s*(-?\d+)\)\s*\*\s*(-?\d+)$""").matchEntire(expr)?.let { m ->
            val a = m.groupValues[1].toIntOrNull() ?: return null
            val op = m.groupValues[2]
            val b = m.groupValues[3].toIntOrNull() ?: return null
            val c = m.groupValues[4].toIntOrNull() ?: return null
            val inner = if (op == "+") a.toLong() + b else a.toLong() - b
            return (inner * c).asAnswer()
        }

        // Standard 2-step chain: "a * b ± c" or "a / b ± c"
        Regex("""^(-?\d+)\s*([*/])\s*(-?\d+)\s*([+-])\s*(-?\d+)$""").matchEntire(expr)?.let { m ->
            val a = m.groupValues[1].toIntOrNull() ?: return null
            val firstOp = m.groupValues[2]
            val b = m.groupValues[3].toIntOrNull() ?: return null
            val secondOp = m.groupValues[4]
            val c = m.groupValues[5].toIntOrNull() ?: return null
            val firstVal = if (firstOp == "*") a.toLong() * b else {
                if (b == 0 || a % b != 0) return null
                a.toLong() / b
            }
            return (if (secondOp == "+") firstVal + c else firstVal - c).asAnswer()
        }

        // Single binary operation: "a op b"
        Regex("""^(-?\d+)\s*([+\-*/])\s*(-?\d+)$""").matchEntire(expr)?.let { m ->
            val a = m.groupValues[1].toIntOrNull() ?: return null
            val op = m.groupValues[2]
            val b = m.groupValues[3].toIntOrNull() ?: return null
            return when (op) {
                "+" -> (a.toLong() + b).asAnswer()
                "-" -> (a.toLong() - b).asAnswer()
                "*" -> (a.toLong() * b).asAnswer()
                "/" -> exactDivide(a, b)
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
                "+" -> (rhs.toLong() - a).asAnswer()
                "-" -> (a.toLong() - rhs).asAnswer()
                "*" -> exactDivide(rhs, a)
                "/" -> exactDivide(a, rhs)?.takeIf { it != 0 }
                else -> null
            }
        }

        // "? op b = rhs"
        Regex("""^\?\s*([+\-*/])\s*(-?\d+)$""").matchEntire(lhs)?.let { m ->
            val b = m.groupValues[2].toIntOrNull() ?: return null
            return when (m.groupValues[1]) {
                "+" -> (rhs.toLong() - b).asAnswer()
                "-" -> (rhs.toLong() + b).asAnswer()
                "*" -> exactDivide(rhs, b)
                "/" -> (rhs.toLong() * b).takeIf { b != 0 && it in Int.MIN_VALUE..Int.MAX_VALUE }?.toInt()
                else -> null
            }
        }

        return null
    }
}
