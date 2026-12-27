package com.studylog.app.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import com.studylog.app.ui.common.PieChartStyle
import com.studylog.app.ui.common.SliceGradientColors
import com.studylog.app.ui.common.SubjectBanners
import com.studylog.app.ui.theme.LocalStudyThemeExtras
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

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
    val gradient: SliceGradientColors,
    val startAngle: Float,
    val sweepAngle: Float,
    val midAngleDeg: Float
)

private data class OuterSliceLabel(
    val slice: SliceGeometry,
    val cosA: Float,
    val sinA: Float,
    val desiredY: Float
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubjectDonutChart(
    breakdown: List<SubjectBreakdownItem>,
    totalSeconds: Long,
    modifier: Modifier = Modifier
) {
    val extras = LocalStudyThemeExtras.current
    val emptyPieColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val seamColor = MaterialTheme.colorScheme.surfaceContainerLow
    val shadowTint = if (extras.isDark) Color.Black.copy(alpha = 0.42f) else Color(0x222A1E5C)

    val textMeasurer = rememberTextMeasurer()
    val outerNameStyle = MaterialTheme.typography.labelMedium.copy(
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold
    )
    val outerDurStyle = MaterialTheme.typography.labelMedium.copy(
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold
    )

    val dynamicHeight = remember(breakdown.size) {
        val sideSlots = ((breakdown.size) / 2).coerceAtLeast(2)
        max(248, sideSlots * 42 + 128).dp
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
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
                val radius = minOf(size.width * 0.235f, size.height * 0.285f, 74.dp.toPx())
                val arcTopLeft = Offset(center.x - radius, center.y - radius)
                val arcSize = Size(radius * 2f, radius * 2f)

                if (breakdown.isEmpty() || totalSeconds <= 0L) {
                    drawCircle(
                        color = emptyPieColor,
                        radius = radius,
                        center = center
                    )
                    return@Canvas
                }

                // 1. Soft floating radial ambient shadow beneath the solid pie
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(shadowTint, Color.Transparent),
                        center = Offset(center.x, center.y + 6.dp.toPx()),
                        radius = radius * 1.15f
                    ),
                    radius = radius * 1.15f,
                    center = Offset(center.x, center.y + 6.dp.toPx())
                )

                // 2. Solid luminous 2-stop gradient wedges
                //    Center the largest slice symmetrically at 6 o'clock (90 deg) so smaller slices
                //    naturally fan across left & right of 12 o'clock without ever piling up or misaligning.
                val rawSweeps = breakdown.map { item ->
                    if (breakdown.size == 1) 360f else (item.ratio * 360f).coerceAtLeast(3.5f)
                }
                val sweepScale = if (breakdown.size > 1) 360f / rawSweeps.sum() else 1f
                val normalizedSweeps = rawSweeps.map { it * sweepScale }

                var cursorAngle = PieChartStyle.balancedStartAngle(normalizedSweeps.first(), breakdown.size)
                val slices = breakdown.mapIndexed { idx, item ->
                    val sweep = normalizedSweeps[idx]
                    val midAngle = cursorAngle + sweep / 2f
                    val rawAccent = SubjectBanners.accentForKey(item.iconKey, item.colorArgb, item.subjectId)
                    val grad = PieChartStyle.sliceGradient(rawAccent)

                    val rad = midAngle * PI / 180.0
                    val startOffset = Offset(
                        center.x - radius * 0.25f * cos(rad).toFloat(),
                        center.y - radius * 0.25f * sin(rad).toFloat()
                    )
                    val endOffset = Offset(
                        center.x + radius * cos(rad).toFloat(),
                        center.y + radius * sin(rad).toFloat()
                    )

                    drawArc(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(grad.startArgb), Color(grad.endArgb)),
                            start = startOffset,
                            end = endOffset
                        ),
                        startAngle = cursorAngle,
                        sweepAngle = sweep,
                        useCenter = true,
                        topLeft = arcTopLeft,
                        size = arcSize
                    )

                    val slice = SliceGeometry(
                        item = item,
                        gradient = grad,
                        startAngle = cursorAngle,
                        sweepAngle = sweep,
                        midAngleDeg = midAngle
                    )
                    cursorAngle += sweep
                    slice
                }

                // 3. Crisp radial seams + subtle outer satin highlight
                if (slices.size > 1) {
                    val seamPx = 2.2.dp.toPx()
                    slices.forEach { slice ->
                        val rad = slice.startAngle * PI / 180.0
                        drawLine(
                            color = seamColor,
                            start = center,
                            end = Offset(
                                center.x + (radius + 1.dp.toPx()) * cos(rad).toFloat(),
                                center.y + (radius + 1.dp.toPx()) * sin(rad).toFloat()
                            ),
                            strokeWidth = seamPx,
                            cap = StrokeCap.Round
                        )
                    }
                }
                drawCircle(
                    color = Color.White.copy(alpha = if (extras.isDark) 0.18f else 0.35f),
                    radius = radius - 0.75.dp.toPx(),
                    center = center,
                    style = Stroke(width = 1.2.dp.toPx())
                )

                // 4. Unified All-Outside Minimalist Typography aligned strictly with each slice's sector
                val padEdge = 4.dp.toPx()
                val textHalfH = 15.dp.toPx()

                fun drawCenteredSliceLabel(slice: SliceGeometry, cxPos: Float, centerYPos: Float) {
                    val maxW = (size.width - padEdge * 2).toInt().coerceAtLeast(60)
                    val nameOut = textMeasurer.measure(
                        text = slice.item.subjectName,
                        style = outerNameStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        constraints = Constraints(maxWidth = maxW)
                    )
                    val durOut = textMeasurer.measure(
                        text = DurationFormatter.formatHuman(slice.item.totalSeconds),
                        style = outerDurStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        constraints = Constraints(maxWidth = maxW)
                    )
                    val totalH = nameOut.size.height + 1.dp.toPx() + durOut.size.height
                    val topY = centerYPos - totalH / 2f
                    val nameX = (cxPos - nameOut.size.width / 2f).coerceIn(padEdge, (size.width - padEdge - nameOut.size.width).coerceAtLeast(padEdge))
                    val durX = (cxPos - durOut.size.width / 2f).coerceIn(padEdge, (size.width - padEdge - durOut.size.width).coerceAtLeast(padEdge))
                    drawText(nameOut, color = onSurface, topLeft = Offset(nameX, topY))
                    drawText(
                        durOut,
                        color = Color(if (extras.isDark) slice.gradient.endArgb else slice.gradient.accentArgb),
                        topLeft = Offset(durX, topY + nameOut.size.height + 1.dp.toPx())
                    )
                }

                // Slice 0 is ALWAYS centered squarely at bottom (6 o'clock) -> draw cleanly centered below the pie
                val bottomSlice = slices.first()
                drawCenteredSliceLabel(
                    slice = bottomSlice,
                    cxPos = center.x,
                    centerYPos = (center.y + radius + 12.dp.toPx() + textHalfH).coerceAtMost(size.height - textHalfH - 2.dp.toPx())
                )

                val remainingSlices = slices.drop(1)
                if (remainingSlices.isEmpty()) return@Canvas

                // If only 1 other slice (2-subject pie), it sits squarely at 12 o'clock -> centered directly above
                if (remainingSlices.size == 1) {
                    drawCenteredSliceLabel(
                        slice = remainingSlices.first(),
                        cxPos = center.x,
                        centerYPos = (center.y - radius - 12.dp.toPx() - textHalfH).coerceAtLeast(textHalfH + 2.dp.toPx())
                    )
                    return@Canvas
                }

                val leftOuter = mutableListOf<OuterSliceLabel>()
                val rightOuter = mutableListOf<OuterSliceLabel>()

                remainingSlices.forEach { slice ->
                    val rad = slice.midAngleDeg * PI / 180.0
                    val cosA = cos(rad).toFloat()
                    val sinA = sin(rad).toFloat()
                    val desiredY = center.y + (radius + 11.dp.toPx() + textHalfH) * sinA
                    val outer = OuterSliceLabel(slice, cosA, sinA, desiredY)
                    if (cosA >= 0f) rightOuter += outer else leftOuter += outer
                }

                val safeR = radius + 12.dp.toPx()
                val topBound = textHalfH + 3.dp.toPx()
                val bottomBound = (center.y + radius + 4.dp.toPx()).coerceAtMost(size.height - textHalfH - 38.dp.toPx())

                fun drawBorderlessOuterLabels(list: List<OuterSliceLabel>, isRight: Boolean) {
                    if (list.isEmpty()) return
                    val sorted = list.sortedBy { it.desiredY }
                    val resolvedYs = resolveCalloutYPositions(
                        desiredYs = sorted.map { it.desiredY },
                        minGap = 36.dp.toPx(),
                        minY = topBound,
                        maxY = bottomBound.coerceAtLeast(topBound + 1f)
                    )

                    sorted.forEachIndexed { idx, item ->
                        val py = resolvedYs[idx]
                        val boxTopY = py - textHalfH
                        val boxBotY = py + textHalfH
                        val closestDy = when {
                            center.y < boxTopY -> boxTopY - center.y
                            center.y > boxBotY -> center.y - boxBotY
                            else -> 0f
                        }

                        val anchorX = if (closestDy < safeR) {
                            val edgeDx = sqrt((safeR * safeR - closestDy * closestDy).coerceAtLeast(0f))
                            if (isRight) center.x + edgeDx else center.x - edgeDx
                        } else {
                            // Strictly above top rim: stay tightly aligned to the slice's own top sector!
                            val rimX = center.x + radius * item.cosA
                            if (isRight) max(rimX, center.x + 10.dp.toPx()) else minOf(rimX, center.x - 10.dp.toPx())
                        }

                        val availW = if (isRight) {
                            (size.width - padEdge - anchorX).toInt().coerceAtLeast(48)
                        } else {
                            (anchorX - padEdge).toInt().coerceAtLeast(48)
                        }

                        val nameOut = textMeasurer.measure(
                            text = item.slice.item.subjectName,
                            style = outerNameStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            constraints = Constraints(maxWidth = availW)
                        )
                        val durOut = textMeasurer.measure(
                            text = DurationFormatter.formatHuman(item.slice.item.totalSeconds),
                            style = outerDurStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            constraints = Constraints(maxWidth = availW)
                        )

                        val totalH = nameOut.size.height + 1.dp.toPx() + durOut.size.height
                        val topY = py - totalH / 2f
                        val nameX = if (isRight) anchorX else (anchorX - nameOut.size.width).coerceAtLeast(padEdge)
                        val durX = if (isRight) anchorX else (anchorX - durOut.size.width).coerceAtLeast(padEdge)

                        drawText(
                            textLayoutResult = nameOut,
                            color = onSurface,
                            topLeft = Offset(nameX, topY)
                        )
                        drawText(
                            textLayoutResult = durOut,
                            color = Color(if (extras.isDark) item.slice.gradient.endArgb else item.slice.gradient.accentArgb),
                            topLeft = Offset(durX, topY + nameOut.size.height + 1.dp.toPx())
                        )
                    }
                }

                drawBorderlessOuterLabels(rightOuter, isRight = true)
                drawBorderlessOuterLabels(leftOuter, isRight = false)
            }
        }

        // Clean compact percentage strip directly underneath the pie chart
        if (breakdown.isNotEmpty() && totalSeconds > 0L) {
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                breakdown.forEach { item ->
                    val rawAccent = SubjectBanners.accentForKey(item.iconKey, item.colorArgb, item.subjectId)
                    val grad = PieChartStyle.sliceGradient(rawAccent)
                    val dotColor = Color(if (extras.isDark) grad.endArgb else grad.accentArgb)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = item.subjectName,
                            style = MaterialTheme.typography.labelMedium,
                            color = onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = PieChartStyle.formatPercent(item.ratio),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = dotColor
                        )
                    }
                }
            }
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
