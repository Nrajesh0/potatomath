package com.example.util

import android.content.Context
import android.content.Intent
import java.util.Locale

/** Builds share-sheet score summaries for game results. */
object ShareResultHelper {

    fun shareScoreCard(
        context: Context,
        modeLabel: String,
        score: Int,
        accuracyPercent: Int,
        solvedCount: Int,
        qpm: Double? = null,
        maxCombo: Int = 0,
        medalLabel: String? = null,
        extraLine: String? = null
    ) {
        val medalPart = if (!medalLabel.isNullOrBlank()) " · $medalLabel" else ""
        val qpmPart = if (qpm != null && qpm > 0.0) {
            " · ${String.format(Locale.US, "%.1f", qpm)} QPM"
        } else ""
        val comboPart = if (maxCombo >= 3) " · ${maxCombo}× max streak" else ""
        val extra = if (!extraLine.isNullOrBlank()) "\n$extraLine" else ""

        val text = buildString {
            append("⚡ Potato Math · $modeLabel$medalPart\n")
            append("🏆 Score: $score  |  🎯 $accuracyPercent% acc\n")
            append("🧠 $solvedCount solved$qpmPart$comboPart$extra\n")
            append("Train your mental speed with Potato Math!")
        }

        launchShareIntent(context, text, "Share Potato Math Result")
    }

    fun shareSplitDuelResult(
        context: Context,
        winnerLabel: String,
        p1Name: String,
        p1Score: Int,
        p2Name: String,
        p2Score: Int,
        difficultyLabel: String
    ) {
        val text = buildString {
            append("⚔️ Potato Math 1v1 Split Duel ($difficultyLabel)\n")
            append("🏆 $winnerLabel\n")
            append("🔵 $p1Name: $p1Score  vs  🔴 $p2Name: $p2Score\n")
            append("Who's faster in your group? Challenge them on Potato Math!")
        }
        launchShareIntent(context, text, "Share 1v1 Duel Result")
    }

    private fun launchShareIntent(context: Context, text: String, chooserTitle: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(chooser)
        } catch (_: Throwable) {
            // Gracefully ignore if no share target exists in headless/test environment
        }
    }
}
