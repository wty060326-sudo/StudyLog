package com.studylog.app.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studylog.app.domain.BarChartEntry
import com.studylog.app.domain.DurationFormatter
import com.studylog.app.domain.HeatmapDayCell
import com.studylog.app.domain.SubjectBreakdownItem
import com.studylog.app.ui.theme.LocalStudyThemeExtras
import java.time.format.DateTimeFormatter
import kotlin.math.max

@Composable
fun StudyBarChart(
    entries: List<BarChartEntry>,
    goalLineSeconds: Long?,
    modifier: Modifier = Modifier
) {
    var selectedIndex by remember(entries) { mutableStateOf<Int?>(null) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.tertiary
    val mutedColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val goalLineColor = MaterialTheme.colorScheme.secondary
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val labelStyle = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp)
    val textMeasurer = rememberTextMeasurer()

    val maxSeconds = remember(entries, goalLineSeconds) {
        val dataMax = entries.maxOfOrNull { it.seconds } ?: 0L
        max(max(dataMax, goalLineSeconds ?: 0L), 1800L)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Tooltip banner for tapped bar
        val selectedEntry = selectedIndex?.let { entries.getOrNull(it) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectedEntry != null) {
                Text(
                    text = "${selectedEntry.detailLabel} · ${DurationFormatter.formatHuman(selectedEntry.seconds)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = primaryColor
                )
            } else {
                Text(
                    text = "点击柱条查看精确时长",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (goalLineSeconds != null) {
                Text(
                    text = "虚线目标: ${DurationFormatter.formatShortHours(goalLineSeconds)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = goalLineColor
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(194.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(194.dp)
                    .pointerInput(entries) {
                        detectTapGestures { offset ->
                            if (entries.isEmpty()) return@detectTapGestures
                            val slotW = size.width.toFloat() / entries.size.toFloat()
                            val idx = (offset.x / slotW).toInt().coerceIn(0, entries.lastIndex)
                            selectedIndex = if (selectedIndex == idx) null else idx
                        }
                    }
            ) {
                if (entries.isEmpty()) return@Canvas
                val labelAreaPx = 26.dp.toPx()
                val chartHeight = size.height - labelAreaPx - 4.dp.toPx()
                val slotWidth = size.width / entries.size.toFloat()
                val barWidth = (slotWidth * if (entries.size <= 7) 0.46f else 0.62f)
                    .coerceIn(4.dp.toPx(), 28.dp.toPx())
                val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

                // Horizontal grid lines (25%, 50%, 75%, 100%)
                listOf(0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                    val y = chartHeight * (1f - frac) + 3.dp.toPx()
                    drawLine(
                        color = trackColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // Bars
                entries.forEachIndexed { index, entry ->
                    val centerX = index * slotWidth + slotWidth / 2f
                    val left = centerX - barWidth / 2f
                    val ratio = (entry.seconds.toFloat() / maxSeconds.toFloat()).coerceIn(0f, 1f)
                    val barHeight = if (entry.seconds > 0L) max(ratio * chartHeight, 4.dp.toPx()) else 2.dp.toPx()
                    val top = chartHeight - barHeight + 3.dp.toPx()

                    if (entry.seconds <= 0L) {
                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset(left, top),
                            size = Size(barWidth, barHeight),
                            cornerRadius = corner
                        )
                    } else {
                        val topColor = when {
                            selectedIndex == index -> secondaryColor
                            entry.isHighlighted -> primaryColor
                            else -> primaryColor.copy(alpha = 0.72f)
                        }
                        val bottomColor = when {
                            selectedIndex == index -> primaryColor
                            entry.isHighlighted -> goalLineColor
                            else -> mutedColor.copy(alpha = 0.45f)
                        }
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(topColor, bottomColor),
                                startY = top,
                                endY = top + barHeight
                            ),
                            topLeft = Offset(left, top),
                            size = Size(barWidth, barHeight),
                            cornerRadius = corner
                        )
                    }
                }

                // Dashed goal line
                if (goalLineSeconds != null && goalLineSeconds > 0L) {
                    val goalRatio = (goalLineSeconds.toFloat() / maxSeconds.toFloat()).coerceIn(0f, 1f)
                    val goalY = chartHeight * (1f - goalRatio) + 3.dp.toPx()
                    drawLine(
                        color = goalLineColor,
                        start = Offset(0f, goalY),
                        end = Offset(size.width, goalY),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                    )
                }

                // Precision X-axis labels drawn at exact bar centers (no clipping/overlap on 24h or 31d!)
                val labelTopY = chartHeight + 8.dp.toPx()
                val minGapPx = 6.dp.toPx()
                var lastRight = -1000f
                entries.forEachIndexed { index, entry ->
                    if (entry.label.isBlank()) return@forEachIndexed
                    val measured = textMeasurer.measure(text = entry.label, style = labelStyle)
                    val centerX = index * slotWidth + slotWidth / 2f
                    val clampedX = (centerX - measured.size.width / 2f)
                        .coerceIn(0f, (size.width - measured.size.width).coerceAtLeast(0f))
                    if (clampedX >= lastRight + minGapPx) {
                        val textColor = if (selectedIndex == index || entry.isHighlighted) primaryColor else labelColor
                        drawText(
                            textLayoutResult = measured,
                            color = textColor,
                            topLeft = Offset(clampedX, labelTopY)
                        )
                        lastRight = clampedX + measured.size.width
                    }
                }
            }
        }
    }
}

@Composable
fun SubjectDonutChart(
    breakdown: List<SubjectBreakdownItem>,
    totalSeconds: Long,
    modifier: Modifier = Modifier
) {
    val emptyRingColor = MaterialTheme.colorScheme.surfaceVariant
    Box(
        modifier = modifier.size(164.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(164.dp)) {
            val strokePx = 22.dp.toPx()
            val inset = strokePx / 2f + 4.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)

            if (breakdown.isEmpty() || totalSeconds <= 0L) {
                drawArc(
                    color = emptyRingColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx)
                )
                return@Canvas
            }

            val gapDegrees = if (breakdown.size > 1) 3f else 0f
            var startAngle = -90f
            breakdown.forEach { item ->
                val rawSweep = item.ratio * 360f
                val sweep = (rawSweep - gapDegrees).coerceAtLeast(1.5f)
                drawArc(
                    color = Color(item.colorArgb),
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                )
                startAngle += rawSweep
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "总计",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = DurationFormatter.formatShortHours(totalSeconds),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun AnnualStudyHeatmap(
    columns: List<List<HeatmapDayCell>>,
    modifier: Modifier = Modifier
) {
    val levels = LocalStudyThemeExtras.current.heatmapLevels
    val scrollState = rememberScrollState()
    var selectedCell by remember { mutableStateOf<HeatmapDayCell?>(null) }
    val dateFmt = remember { DateTimeFormatter.ofPattern("yyyy年M月d日") }

    // Scroll to most recent week (rightmost) on initial render
    LaunchedEffect(columns.size) {
        scrollState.scrollTo(scrollState.maxValue)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = selectedCell?.let {
                    "${it.date.format(dateFmt)} · ${DurationFormatter.formatHuman(it.totalSeconds)}"
                } ?: "点击格子查看当日学习时长",
                style = MaterialTheme.typography.labelMedium,
                color = if (selectedCell != null) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Legend
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text("少", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                levels.forEach { color ->
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(2.5.dp))
                            .background(color)
                    )
                }
                Text("多", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(verticalAlignment = Alignment.Top) {
            // Weekday labels column
            Column(
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.padding(end = 6.dp)
            ) {
                listOf("一", "", "三", "", "五", "", "日").forEach { lbl ->
                    Box(
                        modifier = Modifier.height(13.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = lbl,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Scrollable 52-week grid
            Row(
                modifier = Modifier.horizontalScroll(scrollState),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                columns.forEach { week ->
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        week.forEach { cell ->
                            val isSelected = selectedCell?.date == cell.date
                            val cellColor = levels.getOrElse(cell.intensityLevel) { levels.first() }
                            Surface(
                                shape = RoundedCornerShape(3.dp),
                                color = cellColor,
                                border = if (isSelected) {
                                    androidx.compose.foundation.BorderStroke(
                                        1.5.dp,
                                        MaterialTheme.colorScheme.onSurface
                                    )
                                } else null,
                                modifier = Modifier
                                    .size(13.dp)
                                    .clickable { selectedCell = cell }
                            ) {}
                        }
                    }
                }
            }
        }
    }
}
