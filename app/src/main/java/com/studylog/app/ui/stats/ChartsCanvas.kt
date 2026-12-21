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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studylog.app.domain.BarChartEntry
import com.studylog.app.domain.DurationFormatter
import com.studylog.app.domain.HeatmapDayCell
import com.studylog.app.domain.SubjectBreakdownItem
import com.studylog.app.ui.common.SubjectBanners
import com.studylog.app.ui.theme.LocalStudyThemeExtras
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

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

/**
 * Resolves vertical positions for callout labels on one side of a pie/donut chart
 * so labels stay cleanly separated and never overlap or clip out of bounds.
 */
internal fun resolveCalloutYPositions(
    desiredYs: List<Float>,
    minGap: Float,
    minY: Float,
    maxY: Float
): List<Float> {
    if (desiredYs.isEmpty()) return emptyList()
    val ys = desiredYs.map { it.coerceIn(minY, maxY) }.toMutableList()
    // Forward pass: push overlapping labels downward
    for (i in 1 until ys.size) {
        if (ys[i] < ys[i - 1] + minGap) {
            ys[i] = ys[i - 1] + minGap
        }
    }
    // Clamp bottom and pull upward if last label exceeded maxY
    if (ys.last() > maxY) {
        val overflow = ys.last() - maxY
        ys[ys.lastIndex] = maxY
        for (i in ys.lastIndex - 1 downTo 0) {
            ys[i] = minOf(ys[i], ys[i + 1] - minGap)
        }
        if (ys.first() < minY && overflow > 0f) {
            // Evenly distribute within [minY, maxY] as a guaranteed non-clipping fallback
            val step = if (ys.size > 1) (maxY - minY) / (ys.size - 1) else 0f
            for (i in ys.indices) {
                ys[i] = minY + i * step
            }
        }
    }
    return ys
}

private data class SliceGeometry(
    val item: SubjectBreakdownItem,
    val color: Color,
    val startAngle: Float,
    val sweepAngle: Float,
    val midAngleDeg: Float
)

private data class PendingCallout(
    val slice: SliceGeometry,
    val anchorX: Float,
    val anchorY: Float,
    val elbowX: Float,
    val rawY: Float,
    val isRight: Boolean
)

@Composable
fun SubjectDonutChart(
    breakdown: List<SubjectBreakdownItem>,
    totalSeconds: Long,
    modifier: Modifier = Modifier
) {
    val extras = LocalStudyThemeExtras.current
    val emptyRingColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val innerRimColor = if (extras.isDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.90f)
    val centerFaceColor = if (extras.isDark) {
        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.72f)
    }

    val textMeasurer = rememberTextMeasurer()
    val nameStyle = MaterialTheme.typography.labelMedium.copy(
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold
    )
    val durationStyle = MaterialTheme.typography.labelMedium.copy(
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold
    )
    val centerLabelStyle = MaterialTheme.typography.labelMedium.copy(
        fontSize = 10.5.sp
    )
    val totalHuman = remember(totalSeconds) {
        if (totalSeconds >= 360000L) {
            DurationFormatter.formatShortHours(totalSeconds)
        } else {
            DurationFormatter.formatHuman(totalSeconds)
        }
    }
    val centerValueStyle = MaterialTheme.typography.titleMedium.copy(
        fontSize = if (totalHuman.length >= 6) 13.sp else 14.5.sp,
        fontWeight = FontWeight.ExtraBold
    )

    val dynamicHeight = remember(breakdown.size) {
        val maxPerSide = ((breakdown.size + 1) / 2).coerceAtLeast(3)
        max(232, maxPerSide * 44 + 44).dp
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(dynamicHeight),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(dynamicHeight)
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val strokePx = 16.5.dp.toPx()
            val outerRadius = minOf(size.width * 0.185f, size.height * 0.31f, 58.dp.toPx())
            val ringRadius = outerRadius - strokePx / 2f
            val arcTopLeft = Offset(center.x - ringRadius, center.y - ringRadius)
            val arcSize = Size(ringRadius * 2f, ringRadius * 2f)

            // Soft outer halo & frosted center disk
            drawCircle(
                color = emptyRingColor.copy(alpha = 0.25f),
                radius = outerRadius + 4.5.dp.toPx(),
                center = center
            )
            drawCircle(
                color = centerFaceColor,
                radius = (outerRadius - strokePx - 2.dp.toPx()).coerceAtLeast(10f),
                center = center
            )
            drawCircle(
                color = innerRimColor,
                radius = (outerRadius - strokePx - 2.dp.toPx()).coerceAtLeast(10f),
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            if (breakdown.isEmpty() || totalSeconds <= 0L) {
                drawArc(
                    color = emptyRingColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx)
                )
                return@Canvas
            }

            // 1. Build slice geometries and draw donut arcs
            val gapDegrees = if (breakdown.size > 1) 2.8f else 0f
            var cursorAngle = -90f
            val slices = mutableListOf<SliceGeometry>()

            breakdown.forEach { item ->
                val rawSweep = (item.ratio * 360f).coerceAtLeast(0f)
                val drawSweep = if (breakdown.size == 1) 360f else (rawSweep - gapDegrees).coerceAtLeast(2.2f)
                val sliceColor = Color(SubjectBanners.accentForKey(item.iconKey, item.colorArgb, item.subjectId))
                val midAngle = cursorAngle + rawSweep / 2f

                drawArc(
                    color = sliceColor,
                    startAngle = cursorAngle + gapDegrees / 2f,
                    sweepAngle = drawSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                )

                slices += SliceGeometry(
                    item = item,
                    color = sliceColor,
                    startAngle = cursorAngle,
                    sweepAngle = rawSweep,
                    midAngleDeg = midAngle
                )
                cursorAngle += rawSweep
            }

            // 2. Draw crisp Center Total
            val totalLabelMeasured = textMeasurer.measure("总计", centerLabelStyle)
            val innerMaxWidth = ((outerRadius - strokePx - 5.dp.toPx()) * 1.92f).toInt().coerceAtLeast(40)
            val totalValMeasured = textMeasurer.measure(
                text = totalHuman,
                style = centerValueStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                constraints = Constraints(maxWidth = innerMaxWidth)
            )
            val blockHeight = totalLabelMeasured.size.height + 1.5.dp.toPx() + totalValMeasured.size.height
            val labelY = center.y - blockHeight / 2f
            drawText(
                textLayoutResult = totalLabelMeasured,
                color = onSurfaceVariant,
                topLeft = Offset(center.x - totalLabelMeasured.size.width / 2f, labelY)
            )
            drawText(
                textLayoutResult = totalValMeasured,
                color = onSurface,
                topLeft = Offset(
                    center.x - totalValMeasured.size.width / 2f,
                    labelY + totalLabelMeasured.size.height + 1.5.dp.toPx()
                )
            )

            // 3. Prepare left & right callouts with anti-collision vertical relaxation
            val anchorRadius = outerRadius + 4.dp.toPx()
            val elbowRadius = outerRadius + 12.dp.toPx()
            val pendingLeft = mutableListOf<PendingCallout>()
            val pendingRight = mutableListOf<PendingCallout>()

            slices.forEach { slice ->
                val rad = slice.midAngleDeg * PI / 180.0
                val cosA = cos(rad).toFloat()
                val sinA = sin(rad).toFloat()
                val isRight = cosA >= 0f
                val callout = PendingCallout(
                    slice = slice,
                    anchorX = center.x + anchorRadius * cosA,
                    anchorY = center.y + anchorRadius * sinA,
                    elbowX = center.x + elbowRadius * cosA,
                    rawY = center.y + elbowRadius * sinA,
                    isRight = isRight
                )
                if (isRight) pendingRight += callout else pendingLeft += callout
            }

            val labelGapPx = 36.dp.toPx()
            val padY = 20.dp.toPx()
            val labelZonePadding = 2.dp.toPx()
            val rightTextStartX = center.x + outerRadius + 20.dp.toPx()
            val leftTextEndX = center.x - outerRadius - 20.dp.toPx()
            val maxRightWidth = (size.width - rightTextStartX - labelZonePadding).toInt().coerceAtLeast(56)
            val maxLeftWidth = (leftTextEndX - labelZonePadding).toInt().coerceAtLeast(56)

            fun drawSideCallouts(list: List<PendingCallout>, isRight: Boolean) {
                if (list.isEmpty()) return
                val sorted = list.sortedBy { it.rawY }
                val resolvedYs = resolveCalloutYPositions(
                    desiredYs = sorted.map { it.rawY },
                    minGap = labelGapPx,
                    minY = padY,
                    maxY = (size.height - padY).coerceAtLeast(padY + 1f)
                )

                sorted.forEachIndexed { idx, c ->
                    val targetY = resolvedYs[idx]
                    val lineEndX = if (isRight) rightTextStartX - 5.dp.toPx() else leftTextEndX + 5.dp.toPx()
                    val elbowXClamped = if (isRight) {
                        max(c.elbowX, c.anchorX + 3.dp.toPx()).coerceAtMost(lineEndX - 5.dp.toPx())
                    } else {
                        minOf(c.elbowX, c.anchorX - 3.dp.toPx()).coerceAtLeast(lineEndX + 5.dp.toPx())
                    }

                    // Glowing dot on donut rim + crisp 2-segment leader polyline
                    drawCircle(
                        color = c.slice.color.copy(alpha = 0.26f),
                        radius = 4.2.dp.toPx(),
                        center = Offset(c.anchorX, c.anchorY)
                    )
                    drawCircle(
                        color = c.slice.color,
                        radius = 2.2.dp.toPx(),
                        center = Offset(c.anchorX, c.anchorY)
                    )

                    val leaderPath = Path().apply {
                        moveTo(c.anchorX, c.anchorY)
                        lineTo(elbowXClamped, targetY)
                        lineTo(lineEndX, targetY)
                    }
                    drawPath(
                        path = leaderPath,
                        color = c.slice.color.copy(alpha = 0.72f),
                        style = Stroke(
                            width = 1.3.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                    drawCircle(
                        color = c.slice.color.copy(alpha = 0.85f),
                        radius = 1.6.dp.toPx(),
                        center = Offset(lineEndX, targetY)
                    )

                    val maxW = if (isRight) maxRightWidth else maxLeftWidth
                    val nameMeasured = textMeasurer.measure(
                        text = c.slice.item.subjectName,
                        style = nameStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        constraints = Constraints(maxWidth = maxW)
                    )
                    val durText = DurationFormatter.formatHuman(c.slice.item.totalSeconds)
                    val durMeasured = textMeasurer.measure(
                        text = durText,
                        style = durationStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        constraints = Constraints(maxWidth = maxW)
                    )

                    val totalH = nameMeasured.size.height + 1.dp.toPx() + durMeasured.size.height
                    val topY = targetY - totalH / 2f

                    val nameX = if (isRight) rightTextStartX else (leftTextEndX - nameMeasured.size.width).coerceAtLeast(0f)
                    val durX = if (isRight) rightTextStartX else (leftTextEndX - durMeasured.size.width).coerceAtLeast(0f)

                    drawText(
                        textLayoutResult = nameMeasured,
                        color = onSurface,
                        topLeft = Offset(nameX, topY)
                    )
                    drawText(
                        textLayoutResult = durMeasured,
                        color = c.slice.color,
                        topLeft = Offset(durX, topY + nameMeasured.size.height + 1.dp.toPx())
                    )
                }
            }

            drawSideCallouts(pendingRight, isRight = true)
            drawSideCallouts(pendingLeft, isRight = false)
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
