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
import androidx.compose.ui.graphics.Shadow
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
import kotlin.math.abs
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
    val gradient: SliceGradientColors,
    val startAngle: Float,
    val sweepAngle: Float,
    val midAngleDeg: Float
)

private data class FloatingSlicePill(
    val slice: SliceGeometry,
    val rimX: Float,
    val desiredY: Float,
    val nameLayout: androidx.compose.ui.text.TextLayoutResult,
    val durLayout: androidx.compose.ui.text.TextLayoutResult,
    val pillWidth: Float,
    val isRight: Boolean
)

@Composable
fun SubjectDonutChart(
    breakdown: List<SubjectBreakdownItem>,
    totalSeconds: Long,
    modifier: Modifier = Modifier
) {
    val extras = LocalStudyThemeExtras.current
    val emptyPieColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val onSurface = MaterialTheme.colorScheme.onSurface
    val seamColor = MaterialTheme.colorScheme.surfaceContainerLow
    val pillBgColor = if (extras.isDark) {
        Color(0xF01C233A)
    } else {
        Color(0xFAFFFFFF)
    }
    val pillBorderColor = if (extras.isDark) {
        Color.White.copy(alpha = 0.16f)
    } else {
        Color(0x182A1E5C)
    }
    val shadowTint = if (extras.isDark) Color.Black.copy(alpha = 0.42f) else Color(0x222A1E5C)

    val textMeasurer = rememberTextMeasurer()
    val insideNameStyle = MaterialTheme.typography.labelMedium.copy(
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        shadow = Shadow(color = Color(0x40000000), offset = Offset(0f, 1.5f), blurRadius = 4f)
    )
    val insideDurStyle = MaterialTheme.typography.labelMedium.copy(
        fontSize = 10.5.sp,
        fontWeight = FontWeight.SemiBold,
        shadow = Shadow(color = Color(0x38000000), offset = Offset(0f, 1f), blurRadius = 3f)
    )
    val pillNameStyle = MaterialTheme.typography.labelMedium.copy(
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold
    )
    val pillDurStyle = MaterialTheme.typography.labelMedium.copy(
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold
    )

    val dynamicHeight = remember(breakdown.size) {
        val maxPerSide = ((breakdown.size + 1) / 2).coerceAtLeast(3)
        max(236, maxPerSide * 34 + 124).dp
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
            val baseCenter = Offset(size.width / 2f, size.height / 2f)
            val radius = minOf(size.width * 0.275f, size.height * 0.37f, 86.dp.toPx())

            if (breakdown.isEmpty() || totalSeconds <= 0L) {
                drawCircle(
                    color = emptyPieColor,
                    radius = radius,
                    center = baseCenter
                )
                return@Canvas
            }

            // Pre-classify slices to gently balance pie centerX if floating pills cluster on one side
            val pillHeight = 24.dp.toPx()
            val pillPadX = 7.5.dp.toPx()
            val dotR = 2.8.dp.toPx()
            val innerGap = 4.dp.toPx()
            val maxPillW = (size.width * 0.44f).coerceAtLeast(98.dp.toPx())
            val padEdge = 2.dp.toPx()

            var previewAngle = -90f
            var preLeftPills = 0
            var preRightPills = 0
            val preSlices = breakdown.map { item ->
                val sweep = if (breakdown.size == 1) 360f else (item.ratio * 360f).coerceAtLeast(3.5f)
                val midAngle = previewAngle + sweep / 2f
                val rawAccent = SubjectBanners.accentForKey(item.iconKey, item.colorArgb, item.subjectId)
                val grad = PieChartStyle.sliceGradient(rawAccent)
                val durStr = DurationFormatter.formatHuman(item.totalSeconds)
                val nameIn = textMeasurer.measure(
                    text = item.subjectName,
                    style = insideNameStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    constraints = Constraints(maxWidth = (radius * 1.15f).toInt().coerceAtLeast(40))
                )
                val durIn = textMeasurer.measure(
                    text = durStr,
                    style = insideDurStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    constraints = Constraints(maxWidth = (radius * 1.15f).toInt().coerceAtLeast(40))
                )
                val boxW = max(nameIn.size.width, durIn.size.width).toFloat()
                val boxH = (nameIn.size.height + 1.dp.toPx() + durIn.size.height)
                val insideOffset = PieChartStyle.findInsideLabelOffset(
                    startAngleDeg = previewAngle,
                    sweepAngleDeg = sweep,
                    radius = radius,
                    boxWidth = boxW,
                    boxHeight = boxH
                )
                if (insideOffset == null) {
                    val cosA = cos(midAngle * PI / 180.0).toFloat()
                    if (cosA >= 0f) preRightPills++ else preLeftPills++
                }
                val slice = SliceGeometry(
                    item = item,
                    gradient = grad,
                    startAngle = previewAngle,
                    sweepAngle = sweep,
                    midAngleDeg = midAngle
                )
                previewAngle += sweep
                Triple(slice, insideOffset, Pair(nameIn, durIn))
            }

            // Nudge center away from the pill-heavy side so pills gently kiss the rim without crowding
            val shiftX = when {
                preLeftPills > preRightPills -> minOf(size.width * 0.085f, 24.dp.toPx())
                preRightPills > preLeftPills -> -minOf(size.width * 0.085f, 24.dp.toPx())
                else -> 0f
            }
            val center = Offset(baseCenter.x + shiftX, baseCenter.y)
            val arcTopLeft = Offset(center.x - radius, center.y - radius)
            val arcSize = Size(radius * 2f, radius * 2f)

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
            preSlices.forEach { (slice, _, _) ->
                val rad = slice.midAngleDeg * PI / 180.0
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
                        colors = listOf(Color(slice.gradient.startArgb), Color(slice.gradient.endArgb)),
                        start = startOffset,
                        end = endOffset
                    ),
                    startAngle = slice.startAngle,
                    sweepAngle = slice.sweepAngle,
                    useCenter = true,
                    topLeft = arcTopLeft,
                    size = arcSize
                )
            }

            // 3. Crisp radial seams + subtle outer satin highlight
            if (preSlices.size > 1) {
                val seamPx = 2.2.dp.toPx()
                preSlices.forEach { (slice, _, _) ->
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

            // 4. Smart Direct Labeling: inside labels + rim-hugging frosted floating pills
            val leftPills = mutableListOf<FloatingSlicePill>()
            val rightPills = mutableListOf<FloatingSlicePill>()

            preSlices.forEach { (slice, insideOffset, measuredPair) ->
                val (nameIn, durIn) = measuredPair
                val boxH = (nameIn.size.height + 1.dp.toPx() + durIn.size.height)

                if (insideOffset != null) {
                    val tx = center.x + insideOffset.first
                    val ty = center.y + insideOffset.second
                    val topY = ty - boxH / 2f
                    drawText(
                        textLayoutResult = nameIn,
                        color = Color.White,
                        topLeft = Offset(tx - nameIn.size.width / 2f, topY)
                    )
                    drawText(
                        textLayoutResult = durIn,
                        color = Color.White.copy(alpha = 0.92f),
                        topLeft = Offset(tx - durIn.size.width / 2f, topY + nameIn.size.height + 1.dp.toPx())
                    )
                } else {
                    val durStr = DurationFormatter.formatHuman(slice.item.totalSeconds)
                    val rad = slice.midAngleDeg * PI / 180.0
                    val cosA = cos(rad).toFloat()
                    val sinA = sin(rad).toFloat()
                    val isRight = cosA >= 0f
                    val rimX = center.x + radius * cosA
                    val desiredY = center.y + (radius + pillHeight * 0.25f) * sinA

                    val nameOut = textMeasurer.measure(
                        text = slice.item.subjectName,
                        style = pillNameStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        constraints = Constraints(maxWidth = (maxPillW * 0.50f).toInt().coerceAtLeast(36))
                    )
                    val durOut = textMeasurer.measure(
                        text = durStr,
                        style = pillDurStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        constraints = Constraints(maxWidth = (maxPillW * 0.50f).toInt().coerceAtLeast(36))
                    )
                    val pillW = (pillPadX + dotR * 2f + innerGap + nameOut.size.width + innerGap + durOut.size.width + pillPadX)
                        .coerceAtMost(maxPillW)

                    val pill = FloatingSlicePill(
                        slice = slice,
                        rimX = rimX,
                        desiredY = desiredY,
                        nameLayout = nameOut,
                        durLayout = durOut,
                        pillWidth = pillW,
                        isRight = isRight
                    )
                    if (isRight) rightPills += pill else leftPills += pill
                }
            }

            fun drawFloatingPills(pills: List<FloatingSlicePill>, isRight: Boolean) {
                if (pills.isEmpty()) return
                val sorted = pills.sortedBy { it.desiredY }
                val resolvedYs = resolveCalloutYPositions(
                    desiredYs = sorted.map { it.desiredY },
                    minGap = pillHeight + 7.dp.toPx(),
                    minY = pillHeight / 2f + 4.dp.toPx(),
                    maxY = (size.height - pillHeight / 2f - 4.dp.toPx()).coerceAtLeast(pillHeight)
                )

                sorted.forEachIndexed { idx, pill ->
                    val py = resolvedYs[idx]
                    val rawLeft = if (isRight) {
                        val hugLeft = pill.rimX - pillHeight * 0.22f
                        if (abs(py - center.y) < radius * 0.78f) max(hugLeft, center.x + radius * 0.84f) else hugLeft
                    } else {
                        val hugRight = pill.rimX + pillHeight * 0.22f
                        val safeRight = if (abs(py - center.y) < radius * 0.78f) minOf(hugRight, center.x - radius * 0.84f) else hugRight
                        safeRight - pill.pillWidth
                    }
                    val pLeft = rawLeft.coerceIn(padEdge, (size.width - padEdge - pill.pillWidth).coerceAtLeast(padEdge))
                    val pTop = py - pillHeight / 2f
                    val cornerR = CornerRadius(pillHeight / 2f, pillHeight / 2f)

                    // Subtle pill shadow
                    drawRoundRect(
                        color = shadowTint.copy(alpha = if (extras.isDark) 0.45f else 0.16f),
                        topLeft = Offset(pLeft, pTop + 2.dp.toPx()),
                        size = Size(pill.pillWidth, pillHeight),
                        cornerRadius = cornerR
                    )
                    // Frosted pill body + hairline border
                    drawRoundRect(
                        color = pillBgColor,
                        topLeft = Offset(pLeft, pTop),
                        size = Size(pill.pillWidth, pillHeight),
                        cornerRadius = cornerR
                    )
                    drawRoundRect(
                        color = pillBorderColor,
                        topLeft = Offset(pLeft, pTop),
                        size = Size(pill.pillWidth, pillHeight),
                        cornerRadius = cornerR,
                        style = Stroke(width = 0.9.dp.toPx())
                    )

                    val accentColor = Color(pill.slice.gradient.accentArgb)
                    val dotCx = pLeft + pillPadX + dotR
                    drawCircle(
                        color = accentColor,
                        radius = dotR,
                        center = Offset(dotCx, py)
                    )

                    val nameX = dotCx + dotR + innerGap
                    drawText(
                        textLayoutResult = pill.nameLayout,
                        color = onSurface,
                        topLeft = Offset(nameX, py - pill.nameLayout.size.height / 2f)
                    )
                    val durX = nameX + pill.nameLayout.size.width + innerGap
                    drawText(
                        textLayoutResult = pill.durLayout,
                        color = accentColor,
                        topLeft = Offset(durX, py - pill.durLayout.size.height / 2f)
                    )
                }
            }

            drawFloatingPills(rightPills, isRight = true)
            drawFloatingPills(leftPills, isRight = false)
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
