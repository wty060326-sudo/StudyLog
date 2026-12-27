package com.studylog.app.ui.stats

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.studylog.app.domain.BarChartEntry
import com.studylog.app.domain.DurationFormatter
import com.studylog.app.domain.PeriodStatsResult
import com.studylog.app.domain.StatsPeriod
import com.studylog.app.domain.StreakInfo
import com.studylog.app.domain.StudyAnalyticsCalculator
import com.studylog.app.domain.SubjectBreakdownItem
import com.studylog.app.ui.common.GlassCard
import com.studylog.app.ui.common.PillTabBar
import com.studylog.app.ui.common.WallpaperBackdrop
import com.studylog.app.ui.theme.LocalStudyThemeExtras
import com.studylog.app.ui.theme.StudyLogTheme
import com.studylog.app.ui.theme.ThemeConfig
import com.studylog.app.ui.theme.ThemePreset
import com.studylog.app.ui.theme.WallpaperType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    state: StatsUiState,
    onSelectPeriod: (StatsPeriod) -> Unit,
    onShiftPeriod: (Long) -> Unit,
    onResetCurrent: () -> Unit,
    onSetCustomStart: (LocalDate) -> Unit = {},
    onSetCustomEnd: (LocalDate) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val corner = LocalStudyThemeExtras.current.cardCornerRadius
    val stats = state.stats
    val pickerFmt = remember { DateTimeFormatter.ofPattern("yyyy/MM/dd") }

    var showStartDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Period switcher + date navigator / custom date range selector
        item {
            Column {
                PillTabBar(
                    items = StatsPeriod.entries,
                    selected = state.period,
                    labelProvider = { it.label },
                    onSelect = onSelectPeriod,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                if (state.period == StatsPeriod.CUSTOM) {
                    CustomDateRangeCard(
                        startDate = state.customStartDate,
                        endDate = state.customEndDate,
                        totalDays = stats.totalDaysInPeriod,
                        formatter = pickerFmt,
                        corner = corner,
                        onPickStart = { showStartDatePicker = true },
                        onPickEnd = { showEndDatePicker = true }
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onShiftPeriod(-1) }) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "上一周期")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stats.rangeTitle,
                                style = MaterialTheme.typography.titleMedium
                            )
                            if (state.anchorDate != LocalDate.now()) {
                                TextButton(onClick = onResetCurrent) {
                                    Text("回到当前")
                                }
                            }
                        }
                        IconButton(onClick = { onShiftPeriod(1) }) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "下一周期")
                        }
                    }
                }
            }
        }

        // KPI 2x2 Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        title = "总学习时长",
                        value = DurationFormatter.formatHuman(stats.totalSeconds),
                        subtitle = "共 ${stats.sessionCount} 次专注",
                        corner = corner,
                        modifier = Modifier.weight(1f)
                    )
                    val isSingleDay = state.period == StatsPeriod.DAY ||
                        (state.period == StatsPeriod.CUSTOM && stats.totalDaysInPeriod == 1)
                    KpiCard(
                        title = if (isSingleDay) "当日目标达成" else "日均学习时长",
                        value = if (isSingleDay) {
                            val pct = ((stats.totalSeconds.toFloat() / (state.dailyGoalMinutes * 60f)) * 100f)
                                .coerceAtLeast(0f).roundToInt()
                            "$pct%"
                        } else {
                            DurationFormatter.formatHuman(stats.dailyAverageSeconds)
                        },
                        subtitle = if (isSingleDay) {
                            "目标 ${DurationFormatter.formatHuman(state.dailyGoalMinutes * 60L)}"
                        } else {
                            "达标 ${stats.goalMetDays}/${stats.totalDaysInPeriod} 天"
                        },
                        corner = corner,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        title = "当前连续打卡",
                        value = "${state.streak.currentStreakDays} 天",
                        subtitle = "历史最长 ${state.streak.longestStreakDays} 天",
                        corner = corner,
                        highlight = true,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "累计活跃天数",
                        value = "${state.streak.totalActiveDays} 天",
                        subtitle = "本区间活跃 ${stats.activeDays} 天",
                        corner = corner,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Bar Chart Card
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = corner
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    val chartHeader = stats.chartTitle.ifBlank {
                        when (state.period) {
                            StatsPeriod.DAY -> "今日时段分布"
                            StatsPeriod.WEEK -> "本周每日时长"
                            StatsPeriod.MONTH -> "本月学习趋势"
                            StatsPeriod.CUSTOM -> "自定义区间趋势"
                        }
                    }
                    Text(
                        text = chartHeader,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    StudyBarChart(
                        entries = stats.bars,
                        goalLineSeconds = stats.goalLineSeconds
                    )
                }
            }
        }

        // Subject Breakdown Direct-Labeled Donut Card (no bottom legend)
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = corner
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 18.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "科目时间占比",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (stats.totalSeconds > 0L) {
                            Text(
                                text = "总计 ${DurationFormatter.formatHuman(stats.totalSeconds)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))

                    if (stats.subjectBreakdown.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "当前区间暂无科目记录",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        SubjectDonutChart(
                            breakdown = stats.subjectBreakdown,
                            totalSeconds = stats.totalSeconds
                        )
                    }
                }
            }
        }

        // Annual Heatmap Card
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = corner
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "年度学习热力图",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "近 52 周",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    AnnualStudyHeatmap(columns = state.heatmapColumns)
                }
            }
        }
    }

    if (showStartDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.customStartDate.atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showStartDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        val picked = Instant.ofEpochMilli(millis).atZone(ZoneId.of("UTC")).toLocalDate()
                        onSetCustomStart(picked)
                    }
                    showStartDatePicker = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showStartDatePicker = false }) { Text("取消") }
            }
        ) {
            DatePicker(
                state = pickerState,
                title = {
                    Text(
                        text = "选择起始日期",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp)
                    )
                }
            )
        }
    }

    if (showEndDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.customEndDate.atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showEndDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        val picked = Instant.ofEpochMilli(millis).atZone(ZoneId.of("UTC")).toLocalDate()
                        onSetCustomEnd(picked)
                    }
                    showEndDatePicker = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showEndDatePicker = false }) { Text("取消") }
            }
        ) {
            DatePicker(
                state = pickerState,
                title = {
                    Text(
                        text = "选择结束日期",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp)
                    )
                }
            )
        }
    }
}

@Composable
private fun CustomDateRangeCard(
    startDate: LocalDate,
    endDate: LocalDate,
    totalDays: Int,
    formatter: DateTimeFormatter,
    corner: androidx.compose.ui.unit.Dp,
    onPickStart: () -> Unit,
    onPickEnd: () -> Unit
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = corner
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "统计起止日期",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "共 $totalDays 天",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DateEndpointPill(
                    prefix = "起始",
                    dateText = startDate.format(formatter),
                    onClick = onPickStart,
                    modifier = Modifier.weight(1f)
                )

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "至",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )

                DateEndpointPill(
                    prefix = "结束",
                    dateText = endDate.format(formatter),
                    onClick = onPickEnd,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun DateEndpointPill(
    prefix: String,
    dateText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.CalendarToday,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = prefix,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: String,
    subtitle: String,
    corner: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    GlassCard(
        modifier = modifier,
        cornerRadius = corner,
        accentBorderColor = if (highlight) MaterialTheme.colorScheme.primary else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (highlight) {
                        Modifier.background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f)
                                )
                            )
                        )
                    } else Modifier
                )
                .padding(15.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Preview(showBackground = true, name = "Stats - Direct Labeled Donut")
@Composable
fun StatsDonutOnlyPreview() {
    StudyLogTheme(config = ThemeConfig(preset = ThemePreset.DEEP_FOCUS, wallpaperType = WallpaperType.AURORA)) {
        Box(modifier = Modifier.fillMaxSize()) {
            WallpaperBackdrop()
            Column(modifier = Modifier.padding(18.dp)) {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 18.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "科目时间占比",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "总计 13小时53分",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        SubjectDonutChart(
                            breakdown = listOf(
                                SubjectBreakdownItem(1, "专业核心", 0xFF7C4DFF, "banner_anime_night", 18000L, 6, 0.36f),
                                SubjectBreakdownItem(2, "高等数学", 0xFF3B82F6, "banner_art_starry", 12600L, 4, 0.25f),
                                SubjectBreakdownItem(3, "英语阅读", 0xFF10B981, "banner_art_monet", 9000L, 3, 0.18f),
                                SubjectBreakdownItem(4, "编程开发", 0xFF06B6D4, "banner_nature_lake", 6300L, 2, 0.13f),
                                SubjectBreakdownItem(5, "阅读思考", 0xFFF59E0B, "banner_art_sunrise", 4100L, 2, 0.08f)
                            ),
                            totalSeconds = 50000L
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Stats - Skewed 91-8-1 Pie")
@Composable
fun StatsSkewedThreeSlicePreview() {
    StudyLogTheme(config = ThemeConfig(preset = ThemePreset.LAVENDER_STAR, wallpaperType = WallpaperType.LAVENDER_DREAM)) {
        Box(modifier = Modifier.fillMaxSize()) {
            WallpaperBackdrop()
            Column(modifier = Modifier.padding(18.dp)) {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 18.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "科目时间占比",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "总计 46小时45分",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        SubjectDonutChart(
                            breakdown = listOf(
                                SubjectBreakdownItem(1, "数学", 0xFF0284C7, "banner_art_wave", 153240L, 18, 0.9105f),
                                SubjectBreakdownItem(2, "英语", 0xFFD9534F, "banner_art_fuji", 12900L, 5, 0.0766f),
                                SubjectBreakdownItem(3, "期末复习", 0xFF06B6D4, "banner_nature_lake", 2100L, 1, 0.0125f)
                            ),
                            totalSeconds = 168240L
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Stats - Day 24h (No 23时)")
@Composable
fun StatsDayPreview() {
    val today = LocalDate.of(2026, 12, 19)
    val dayBars = (0 until 24).map { h ->
        val lbl = if (h in listOf(0, 4, 8, 12, 16, 20)) "${h}时" else ""
        val sec = when (h) {
            9 -> 2700L
            10 -> 3600L
            14 -> 3000L
            15 -> 1800L
            20 -> 3600L
            21 -> 2400L
            else -> 0L
        }
        BarChartEntry(
            label = lbl,
            detailLabel = String.format("%02d:00 - %02d:59", h, h),
            seconds = sec,
            isHighlighted = sec > 0L
        )
    }
    StudyLogTheme(config = ThemeConfig(preset = ThemePreset.DEEP_FOCUS, wallpaperType = WallpaperType.AURORA)) {
        Box(modifier = Modifier.fillMaxSize()) {
            WallpaperBackdrop()
            StatsScreen(
                state = StatsUiState(
                    period = StatsPeriod.DAY,
                    anchorDate = today,
                    stats = PeriodStatsResult(
                        period = StatsPeriod.DAY,
                        rangeTitle = "2026年12月19日",
                        chartTitle = "今日时段分布",
                        totalSeconds = 17100L,
                        dailyAverageSeconds = 17100L,
                        activeDays = 1,
                        totalDaysInPeriod = 1,
                        goalMetDays = 1,
                        sessionCount = 6,
                        bars = dayBars,
                        goalLineSeconds = null,
                        subjectBreakdown = listOf(
                            SubjectBreakdownItem(1, "专业核心", 0xFF7C4DFF, "banner_anime_night", 9900L, 4, 0.58f),
                            SubjectBreakdownItem(2, "英语", 0xFF10B981, "banner_art_monet", 7200L, 2, 0.42f)
                        )
                    ),
                    streak = StreakInfo(12, 21, true, 48),
                    heatmapColumns = StudyAnalyticsCalculator.buildAnnualHeatmap(emptyList(), 120, today, weeks = 20),
                    dailyGoalMinutes = 120
                ),
                onSelectPeriod = {},
                onShiftPeriod = {},
                onResetCurrent = {}
            )
        }
    }
}

@Preview(showBackground = true, name = "Stats - Custom Range")
@Composable
fun StatsCustomPreview() {
    val start = LocalDate.of(2026, 12, 6)
    val end = LocalDate.of(2026, 12, 19)
    val bars = (0 until 14).map { idx ->
        val d = start.plusDays(idx.toLong())
        val lbl = if (idx in listOf(0, 3, 6, 9, 13)) "${d.monthValue}/${d.dayOfMonth}" else ""
        BarChartEntry(
            label = lbl,
            detailLabel = "${d.year}年${d.monthValue}月${d.dayOfMonth}日",
            seconds = ((idx % 4) + 1) * 2400L,
            isHighlighted = d == end
        )
    }
    StudyLogTheme(config = ThemeConfig(preset = ThemePreset.DEEP_FOCUS, wallpaperType = WallpaperType.AURORA)) {
        Box(modifier = Modifier.fillMaxSize()) {
            WallpaperBackdrop()
            StatsScreen(
                state = StatsUiState(
                    period = StatsPeriod.CUSTOM,
                    anchorDate = end,
                    customStartDate = start,
                    customEndDate = end,
                    stats = PeriodStatsResult(
                        period = StatsPeriod.CUSTOM,
                        rangeTitle = "2026年12月6日 - 12/19",
                        chartTitle = "每日学习趋势（共 14 天）",
                        totalSeconds = 81600L,
                        dailyAverageSeconds = 5828L,
                        activeDays = 14,
                        totalDaysInPeriod = 14,
                        goalMetDays = 7,
                        sessionCount = 28,
                        bars = bars,
                        goalLineSeconds = 7200L,
                        subjectBreakdown = listOf(
                            SubjectBreakdownItem(1, "专业核心", 0xFF7C4DFF, "banner_anime_night", 46800L, 16, 0.57f),
                            SubjectBreakdownItem(2, "高等数学", 0xFF3B82F6, "banner_art_starry", 34800L, 12, 0.43f)
                        )
                    ),
                    streak = StreakInfo(12, 21, true, 48),
                    heatmapColumns = StudyAnalyticsCalculator.buildAnnualHeatmap(emptyList(), 120, end, weeks = 20),
                    dailyGoalMinutes = 120
                ),
                onSelectPeriod = {},
                onShiftPeriod = {},
                onResetCurrent = {}
            )
        }
    }
}
