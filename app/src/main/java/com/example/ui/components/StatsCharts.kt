package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import com.example.ui.theme.NunitoFontFamily
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class RadarAxisPoint(
    val symbol: String,
    val label: String,
    val valueFraction: Float, // 0f..1f
    val accent: Color,
    val textAccent: Color = accent,
    val isTested: Boolean = true
)

/**
 * Animated 240-degree Potato Speed Index Gauge (0..999).
 */
@Composable
fun SpeedIndexGauge(
    score: Int,
    rankLabel: String,
    size: Dp = 132.dp,
    onDark: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    var played by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { played = true }

    val targetFrac = (score / 999f).coerceIn(0f, 1f)
    val animatedFrac by animateFloatAsState(
        targetValue = if (played) targetFrac else 0f,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "speed_gauge"
    )
    val trackColor = when {
        onDark -> Color.White.copy(alpha = 0.14f)
        palette.isDark -> palette.subtleSurface
        else -> palette.border.copy(alpha = 0.85f)
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
            val strokePx = 10.dp.toPx()
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(strokePx / 2f, strokePx / 2f)
            val startAngle = 150f
            val maxSweep = 240f

            // Crisp full 240-degree track arc
            drawArc(
                color = trackColor,
                startAngle = startAngle,
                sweepAngle = maxSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Active gradient arc
            val activeSweep = (maxSweep * animatedFrac).coerceAtLeast(if (score > 0) 8f else 0f)
            if (activeSweep > 0f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = if (onDark) {
                            listOf(palette.heroAccent, palette.sky, palette.emerald, palette.heroAccent)
                        } else {
                            listOf(palette.indigo, palette.sky, palette.emerald, palette.sky)
                        }
                    ),
                    startAngle = startAngle,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )

                // Crisp indicator bead at active arc tip
                val endRad = Math.toRadians((startAngle + activeSweep).toDouble())
                val cx = this.size.width / 2f
                val cy = this.size.height / 2f
                val radius = arcSize.width / 2f
                val tipX = cx + (radius * cos(endRad)).toFloat()
                val tipY = cy + (radius * sin(endRad)).toFloat()
                drawCircle(
                    color = Color.White,
                    radius = strokePx * 0.34f,
                    center = Offset(tipX, tipY)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 6.dp)
        ) {
            Text(
                text = "$score",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 28.sp
                ),
                color = if (onDark) palette.heroInk else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = rankLabel.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = NunitoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.7.sp,
                    fontSize = 10.sp
                ),
                color = when {
                    onDark && score > 0 -> palette.heroAccent
                    onDark -> palette.heroMutedInk
                    score > 0 -> palette.skyDeep
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 5-Axis Pentagon Cognitive Skill Radar Chart (Add, Sub, Mul, Div, Squares).
 */
@Composable
fun SkillRadarChart(
    axes: List<RadarAxisPoint>,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    var played by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { played = true }

    val animProgress by animateFloatAsState(
        targetValue = if (played) 1f else 0f,
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "radar_anim"
    )

    val count = axes.size.coerceAtLeast(3)
    val hasAnyData = axes.any { it.isTested }
    val webColor = if (palette.isDark) palette.border else Color(0xFFB3C3DC)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(252.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(166.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val maxR = size.minDimension * 0.44f
            val stepAngle = (2.0 * PI) / count

            fun pointFor(index: Int, radiusFrac: Float): Offset {
                val angle = -PI / 2.0 + index * stepAngle
                return Offset(
                    x = cx + (maxR * radiusFrac * cos(angle)).toFloat(),
                    y = cy + (maxR * radiusFrac * sin(angle)).toFloat()
                )
            }

            // Subtle inner pentagon fill so the radar always anchors cleanly on light & dark cards
            val outerBgPath = Path().apply {
                for (i in 0 until count) {
                    val p = pointFor(i, 1f)
                    if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                }
                close()
            }
            drawPath(
                path = outerBgPath,
                color = palette.subtleSurface.copy(alpha = if (palette.isDark) 0.35f else 0.50f)
            )

            // 4 concentric pentagon web rings
            listOf(0.25f, 0.5f, 0.75f, 1f).forEach { ring ->
                val ringPath = Path()
                for (i in 0 until count) {
                    val p = pointFor(i, ring)
                    if (i == 0) ringPath.moveTo(p.x, p.y) else ringPath.lineTo(p.x, p.y)
                }
                ringPath.close()
                drawPath(
                    path = ringPath,
                    color = webColor.copy(alpha = if (ring == 1f) 0.95f else 0.55f),
                    style = Stroke(width = if (ring == 1f) 1.5.dp.toPx() else 1.dp.toPx())
                )
            }

            // Spokes from center to each vertex
            for (i in 0 until count) {
                val outer = pointFor(i, 1f)
                drawLine(
                    color = webColor.copy(alpha = 0.6f),
                    start = Offset(cx, cy),
                    end = outer,
                    strokeWidth = 1.dp.toPx()
                )
            }

            if (hasAnyData) {
                // Filled Skill Polygon
                val polyPath = Path()
                val vertices = mutableListOf<Offset>()
                axes.forEachIndexed { idx, axis ->
                    val frac = if (axis.isTested) axis.valueFraction.coerceIn(0.14f, 1f) else 0.09f
                    val pt = pointFor(idx, frac * animProgress)
                    vertices.add(pt)
                    if (idx == 0) polyPath.moveTo(pt.x, pt.y) else polyPath.lineTo(pt.x, pt.y)
                }
                polyPath.close()

                drawPath(
                    path = polyPath,
                    brush = Brush.radialGradient(
                        colors = listOf(
                            palette.sky.copy(alpha = 0.34f),
                            palette.emerald.copy(alpha = 0.16f)
                        ),
                        center = Offset(cx, cy),
                        radius = maxR
                    )
                )
                drawPath(
                    path = polyPath,
                    color = palette.sky,
                    style = Stroke(
                        width = 2.4.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                // Colored vertex nodes for tested axes, muted small anchors for untested
                vertices.forEachIndexed { idx, pt ->
                    if (axes[idx].isTested) {
                        drawCircle(
                            color = axes[idx].accent,
                            radius = 4.6.dp.toPx(),
                            center = pt
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 2.dp.toPx(),
                            center = pt
                        )
                    } else {
                        drawCircle(
                            color = webColor.copy(alpha = 0.75f),
                            radius = 2.6.dp.toPx(),
                            center = pt
                        )
                    }
                }
            } else {
                // Clean uncalibrated baseline ring (prevents 5 dots clumping into a center smudge)
                val basePath = Path()
                for (i in 0 until count) {
                    val p = pointFor(i, 0.24f * animProgress)
                    if (i == 0) basePath.moveTo(p.x, p.y) else basePath.lineTo(p.x, p.y)
                }
                basePath.close()
                drawPath(
                    path = basePath,
                    color = palette.sky.copy(alpha = 0.45f),
                    style = Stroke(
                        width = 1.6.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                    )
                )
                for (i in 0 until count) {
                    val pt = pointFor(i, 0.24f * animProgress)
                    drawCircle(color = axes[i].accent.copy(alpha = 0.75f), radius = 3.2.dp.toPx(), center = pt)
                }
            }
        }

        // Clean perimeter axis badges positioned around the pentagon
        if (axes.size == 5) {
            RadarLabelBadge(axes[0], Modifier.align(Alignment.TopCenter).padding(top = 2.dp))
            RadarLabelBadge(axes[1], Modifier.align(Alignment.CenterEnd).padding(bottom = 34.dp, end = 2.dp))
            RadarLabelBadge(axes[2], Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 2.dp))
            RadarLabelBadge(axes[3], Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = 2.dp))
            RadarLabelBadge(axes[4], Modifier.align(Alignment.CenterStart).padding(bottom = 34.dp, start = 2.dp))
        }
    }
}

@Composable
private fun RadarLabelBadge(
    axis: RadarAxisPoint,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    Column(
        modifier = modifier.widthIn(max = 104.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "${axis.symbol} ${axis.label}",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 11.sp
            ),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = if (axis.isTested) "${(axis.valueFraction.coerceIn(0f, 1f) * 100).roundToInt()}%" else "—",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            ),
            color = if (axis.isTested) axis.textAccent else palette.border
        )
    }
}

/**
 * Smooth Interactive Area & Line Trend Chart for recent sessions (Speed QPM / Accuracy % / Score).
 */
@Composable
fun PerformanceTrendChart(
    values: List<Float>,
    lineColor: Color,
    unitSuffix: String,
    labels: List<String> = emptyList(),
    isDecimalMetric: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val animProgress = remember { Animatable(0f) }
    LaunchedEffect(values, lineColor) {
        animProgress.snapTo(0.15f)
        animProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
        )
    }

    var selectedIdx by remember(values) { mutableStateOf<Int?>(null) }
    var canvasWidthPx by remember { mutableFloatStateOf(0f) }

    fun formatMetric(v: Float): String {
        return if (isDecimalMetric) {
            String.format(Locale.US, "%.1f", v)
        } else {
            "${v.roundToInt()}"
        }
    }

    if (values.size < 2) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(118.dp),
            contentAlignment = Alignment.Center
        ) {
            // Subtle dashed preview grid so the empty state feels structured and purposeful
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 10.dp)
            ) {
                val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                listOf(0.12f, 0.5f, 0.88f).forEach { frac ->
                    val y = size.height * frac
                    drawLine(
                        color = palette.border.copy(alpha = 0.65f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dash
                    )
                }
                val ghostPath = Path().apply {
                    moveTo(0f, size.height * 0.75f)
                    cubicTo(
                        size.width * 0.30f, size.height * 0.68f,
                        size.width * 0.55f, size.height * 0.42f,
                        size.width, size.height * 0.25f
                    )
                }
                drawPath(
                    path = ghostPath,
                    color = lineColor.copy(alpha = 0.22f),
                    style = Stroke(width = 2.dp.toPx(), pathEffect = dash, cap = StrokeCap.Round)
                )
            }
            Text(
                text = "Complete 2+ runs to plot your live curve",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
        return
    }

    val minVal = values.minOrNull() ?: 0f
    val maxVal = values.maxOrNull() ?: 1f
    val avgVal = values.average().toFloat()
    val span = (maxVal - minVal).coerceAtLeast(1f)
    val paddedMin = (minVal - span * 0.15f).coerceAtLeast(0f)
    val paddedMax = (maxVal + span * 0.15f).let { if (unitSuffix.trim() == "%") it.coerceAtMost(100f) else it }
    val effectiveSpan = (paddedMax - paddedMin).coerceAtLeast(0.001f)
    val progressVal = animProgress.value

    Column(modifier = modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(142.dp)
                    .padding(start = 48.dp, end = 12.dp, top = 12.dp, bottom = 12.dp)
                    .onSizeChanged { canvasWidthPx = it.width.toFloat() }
                    .pointerInput(values) {
                        detectTapGestures { offset ->
                            if (values.size >= 2 && canvasWidthPx > 0f) {
                                val step = canvasWidthPx / (values.lastIndex.coerceAtLeast(1))
                                val nearest = (offset.x / step).roundToInt().coerceIn(0, values.lastIndex)
                                selectedIdx = if (selectedIdx == nearest) null else nearest
                            }
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)

                // 3 clean dashed guide lines
                listOf(0f, 0.5f, 1f).forEach { frac ->
                    val y = h * frac
                    drawLine(
                        color = palette.border.copy(alpha = 0.55f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect
                    )
                }

                val pts = values.mapIndexed { i, v ->
                    val x = (i.toFloat() / (values.lastIndex).coerceAtLeast(1)) * w
                    val normY = ((v - paddedMin) / effectiveSpan).coerceIn(0f, 1f)
                    val y = h - (normY * h * progressVal)
                    Offset(x, y)
                }

                // Vertical hairline indicator for tapped run
                val activeIdx = selectedIdx?.coerceIn(0, pts.lastIndex)
                if (activeIdx != null) {
                    val selPt = pts[activeIdx]
                    drawLine(
                        color = lineColor.copy(alpha = 0.45f),
                        start = Offset(selPt.x, 0f),
                        end = Offset(selPt.x, h),
                        strokeWidth = 1.3.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    )
                }

                // Smooth cubic bezier line & area fill
                val linePath = Path().apply {
                    moveTo(pts.first().x, pts.first().y)
                    for (i in 0 until pts.lastIndex) {
                        val p0 = pts[i]
                        val p1 = pts[i + 1]
                        val midX = (p0.x + p1.x) / 2f
                        cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                    }
                }

                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(pts.last().x, h)
                    lineTo(pts.first().x, h)
                    close()
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            lineColor.copy(alpha = 0.28f),
                            lineColor.copy(alpha = 0.02f)
                        ),
                        startY = 0f,
                        endY = h
                    )
                )

                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(
                        width = 2.8.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                // Highlight points (with glow on selected or latest point)
                pts.forEachIndexed { idx, pt ->
                    val isHighlighted = if (activeIdx != null) idx == activeIdx else idx == pts.lastIndex
                    if (isHighlighted) {
                        drawCircle(
                            color = lineColor.copy(alpha = 0.25f),
                            radius = 9.5.dp.toPx(),
                            center = pt
                        )
                    }
                    drawCircle(
                        color = lineColor,
                        radius = if (isHighlighted) 5.dp.toPx() else 3.1.dp.toPx(),
                        center = pt
                    )
                    drawCircle(
                        color = Color.White,
                        radius = if (isHighlighted) 2.2.dp.toPx() else 1.4.dp.toPx(),
                        center = pt
                    )
                }
            }

            // Subtle scale upper/lower bounds
            Text(
                text = formatMetric(paddedMax),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                modifier = Modifier.align(Alignment.TopStart).padding(start = 6.dp)
            )
            Text(
                text = formatMetric(paddedMin),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 6.dp)
            )
        }

        Spacer(Modifier.height(4.dp))

        val activeIdx = selectedIdx?.coerceIn(0, values.lastIndex)
        if (activeIdx != null) {
            val runTag = labels.getOrNull(activeIdx)?.takeIf { it.isNotBlank() }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = lineColor.copy(alpha = 0.13f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (runTag != null) "Run #${activeIdx + 1} · $runTag" else "Run #${activeIdx + 1} of ${values.size}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${formatMetric(values[activeIdx])}$unitSuffix",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = lineColor
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Avg ${formatMetric(avgVal)}$unitSuffix",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Peak ${formatMetric(maxVal)}$unitSuffix",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = lineColor
                )
                Text(
                    text = "Latest ${formatMetric(values.last())}$unitSuffix",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
