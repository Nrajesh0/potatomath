package com.example.util

import java.text.NumberFormat
import java.util.Locale

/**
 * Compact currency formatting for top-bar badges so large balances stay crisp
 * without overflowing narrow headers:
 * - 0..999        -> "0", "850", "999"
 * - 1,000..99,999 -> "1K", "1.8K", "12.5K", "99.9K"
 * - 100,000..999,999 -> "100K", "250K", "999K"
 * - 1,000,000+    -> "1M", "1.5M", "12.4M"
 */
fun formatCompactCurrency(amount: Int): String {
    val safe = amount.coerceAtLeast(0)
    return when {
        safe < 1_000 -> safe.toString()
        safe < 100_000 -> {
            val tenths = safe / 100 // e.g., 1850 -> 18 -> "1.8K"
            val whole = tenths / 10
            val frac = tenths % 10
            if (frac == 0) "${whole}K" else "${whole}.${frac}K"
        }
        safe < 1_000_000 -> "${safe / 1_000}K"
        else -> {
            val tenths = safe / 100_000 // e.g., 1,250,000 -> 12 -> "1.2M"
            val whole = tenths / 10
            val frac = tenths % 10
            if (frac == 0) "${whole}M" else "${whole}.${frac}M"
        }
    }
}

/**
 * Exact comma-formatted balance for Store headers and detailed wallet summaries.
 */
fun formatExactCurrency(amount: Int): String =
    NumberFormat.getIntegerInstance(Locale.US).format(amount.coerceAtLeast(0))
