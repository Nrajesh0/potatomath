package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.PracticeDay
import com.example.ui.theme.LocalNumSparkPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

internal enum class PracticeMetric(val label: String, val suffix: String) {
    PACE("Speed", " QPM"), ACCURACY("Accuracy", "%"), VOLUME("Questions", "");

    fun value(rows: List<PracticeDay>): Double? {
        if (rows.isEmpty()) return null
        return when (this) {
            PACE -> rows.sumOf { it.paceSum } / rows.sumOf { it.runs }
            ACCURACY -> 100.0 * rows.sumOf { it.correct } / rows.sumOf { it.answered }
            VOLUME -> rows.sumOf { it.answered }.toDouble()
        }
    }

    fun format(number: Double) = String.format(Locale.US, if (this == VOLUME) "%.0f" else "%.1f", number)
}

internal data class PracticeWindow(
    val current: Double?, val previous: Double?, val bars: List<Double?>,
    val activeDays: Int, val runs: Long
)

internal fun practiceWindow(history: List<PracticeDay>, today: Long, days: Int, metric: PracticeMetric): PracticeWindow {
    val start = today - days + 1
    val current = history.filter { it.epochDay in start..today }
    val previous = history.filter { it.epochDay in (start - days) until start }
    val width = if (days == 7) 1 else days / 10
    val buckets = current.groupBy { ((it.epochDay - start) / width).toInt() }
    return PracticeWindow(metric.value(current), metric.value(previous),
        List(days / width) { metric.value(buckets[it].orEmpty()) },
        current.size, current.sumOf { it.runs })
}

@Composable
internal fun PracticeTrendsCard(history: List<PracticeDay>, today: Long) {
    var days by rememberSaveable { mutableStateOf(7) }
    var metric by rememberSaveable { mutableStateOf(PracticeMetric.PACE) }
    val window = remember(history, today, days, metric) { practiceWindow(history, today, days, metric) }
    val palette = LocalNumSparkPalette.current
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val accent = when (metric) {
        PracticeMetric.PACE -> palette.emerald
        PracticeMetric.ACCURACY -> palette.sky
        PracticeMetric.VOLUME -> colors.primary
    }
    CleanCard(contentPadding = PaddingValues(16.dp), modifier = Modifier.testTag("practice_trends")) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Practice trends", style = type.titleLarge, color = colors.onSurface)
            SegmentedControl(
                options = listOf(7, 30, 90), selected = days,
                labelFor = { "$it days" }, tagFor = { "period_$it" }, onSelect = { days = it }
            )
            SegmentedControl(
                options = PracticeMetric.entries, selected = metric,
                labelFor = { it.label }, tagFor = { "trend_$it" }, onSelect = { metric = it }
            )
            val now = window.current
            val prior = window.previous
            if (now == null) {
                Text("No practice in the last $days days. Finish a round or choose another period.",
                    style = type.bodyMedium, color = colors.onSurfaceVariant)
            } else {
                Text(metric.format(now) + metric.suffix, style = type.headlineLarge,
                    fontWeight = FontWeight.Bold, color = colors.onSurface)
                val change = if (prior == null) "No runs in the previous $days days" else {
                    val diff = now - prior
                    val amount = metric.format(abs(diff))
                    val unit = if (metric == PracticeMetric.ACCURACY) " pp" else metric.suffix
                    val delta = if (amount == metric.format(0.0)) "Unchanged" else
                        (if (diff > 0) "+" else "−") + amount + unit
                    "$delta vs previous $days days (" + metric.format(prior) + metric.suffix + ")"
                }
                Text(change, style = type.bodyMedium, color = colors.onSurfaceVariant)
                val step = days / window.bars.size
                val dates = remember(today, days) {
                    val formatter = SimpleDateFormat("MMM d", Locale.getDefault()).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                    }
                    List(days) { formatter.format(Date((today - days + 1 + it) * 86400000L)) }
                }
                val description = window.bars.mapIndexed { index, value ->
                    val first = index * step
                    val range = if (step == 1) dates[first] else dates[first] + " to " + dates[first + step - 1]
                    range + ": " + (value?.let { metric.format(it) + metric.suffix } ?: "no runs")
                }.joinToString(", ")
                Canvas(Modifier.fillMaxWidth().height(94.dp).semantics { contentDescription = description }) {
                    val peak = if (metric == PracticeMetric.ACCURACY) 100.0 else
                        (window.bars.filterNotNull().maxOrNull() ?: 0.0).coerceAtLeast(1.0)
                    val slot = size.width / window.bars.size
                    val w = slot * 0.64f
                    val radius = CornerRadius(5.dp.toPx())
                    window.bars.forEachIndexed { index, value ->
                        val x = index * slot + (slot - w) / 2
                        drawRoundRect(colors.onSurface.copy(alpha = 0.065f), Offset(x, 0f), Size(w, size.height), radius)
                        if (value != null) {
                            val h = (size.height * value / peak).toFloat().coerceIn(2.dp.toPx(), size.height)
                            drawRoundRect(accent, Offset(x, size.height - h), Size(w, h), radius)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(dates.first(), style = type.labelSmall, color = colors.onSurfaceVariant)
                    Text(if (step == 1) "Daily" else "$step-day groups", style = type.labelSmall, color = colors.onSurfaceVariant)
                    Text(dates.last(), style = type.labelSmall, color = colors.onSurfaceVariant)
                }
                Text("${window.activeDays} of $days days active  ·  ${window.runs} runs",
                    style = type.labelLarge, color = colors.onSurface)
                Text(when (metric) {
                    PracticeMetric.PACE -> "Average correct answers per minute across runs."
                    PracticeMetric.ACCURACY -> "Correct answers as a share of all attempts. Changes use percentage points (pp)."
                    PracticeMetric.VOLUME -> "All questions answered, including missed questions."
                }, style = type.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}
