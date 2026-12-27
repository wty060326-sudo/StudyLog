package com.studylog.app.ui.history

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.studylog.app.data.local.entity.SessionMode
import com.studylog.app.data.local.entity.StudySessionEntity
import com.studylog.app.data.local.entity.StudySessionWithSubject
import com.studylog.app.data.local.entity.SubjectEntity
import com.studylog.app.data.local.entity.SubjectIconKeys
import com.studylog.app.domain.DurationFormatter
import com.studylog.app.ui.common.GlassCard
import com.studylog.app.ui.common.SmoothProgressBar
import com.studylog.app.ui.common.SubjectBannerImage
import com.studylog.app.ui.common.SubjectBanners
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    state: HistoryUiState,
    onSelectDate: (LocalDate) -> Unit,
    onShiftWeek: (Long) -> Unit,
    onJumpToday: () -> Unit,
    onRequestManualEntry: () -> Unit,
    onEditSession: (StudySessionEntity) -> Unit,
    onNotify: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val corner = LocalStudyThemeExtras.current.cardCornerRadius
    val today = remember { LocalDate.now() }
    val titleFmt = remember { DateTimeFormatter.ofPattern("yyyy年M月d日") }
    var showCalendarDialog by remember { mutableStateOf(false) }
    var showPosterExportDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 160.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header + Week strip
            item {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = state.selectedDate.format(titleFmt),
                                style = MaterialTheme.typography.titleLarge
                            )
                            IconButton(onClick = { showCalendarDialog = true }) {
                                Icon(
                                    Icons.Rounded.CalendarMonth,
                                    contentDescription = "选择日期",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (state.selectedDate != today) {
                                TextButton(onClick = onJumpToday) { Text("今天") }
                            }
                            IconButton(onClick = { onShiftWeek(-1) }) {
                                Icon(Icons.Rounded.ChevronLeft, contentDescription = "上一周")
                            }
                            IconButton(onClick = { onShiftWeek(1) }) {
                                Icon(Icons.Rounded.ChevronRight, contentDescription = "下一周")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    WeekCalendarStrip(
                        weekDates = state.weekDates,
                        selectedDate = state.selectedDate,
                        today = today,
                        dailyTotals = state.weekDailyTotals,
                        onSelectDate = onSelectDate,
                        corner = corner
                    )
                }
            }

            // Day summary card
            item {
                val goalSeconds = state.dailyGoalMinutes.coerceAtLeast(1) * 60L
                val progress = (state.dayTotalSeconds.toFloat() / goalSeconds.toFloat()).coerceIn(0f, 1f)
                val goalMet = state.dayTotalSeconds >= goalSeconds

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
                            Column {
                                Text(
                                    text = "当日累计",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = DurationFormatter.formatHuman(state.dayTotalSeconds),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { showPosterExportDialog = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Rounded.PhotoLibrary,
                                            contentDescription = "导出每日总结图",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "导出图片",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (goalMet) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                    }
                                    Text(
                                        text = if (goalMet) "已达标 · ${state.sessions.size} 条记录" else "${state.sessions.size} 条学习记录",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        SmoothProgressBar(progress = progress, height = 7.dp)
                    }
                }
            }

            if (state.sessions.isEmpty()) {
                item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = corner
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 46.dp, horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.HistoryEdu,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "这一天还没有学习记录",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "点击右下角「补录记录」或回到首页选择科目计时",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(state.sessions, key = { it.session.id }) { item ->
                    SessionTimelineCard(
                        item = item,
                        corner = corner,
                        onClick = { onEditSession(item.session) }
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = onRequestManualEntry,
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text("补录记录") },
            shape = RoundedCornerShape(50),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 92.dp)
        )
    }

    if (showPosterExportDialog) {
        DailyPosterExportDialog(
            date = state.selectedDate,
            totalSeconds = state.dayTotalSeconds,
            dailyGoalMinutes = state.dailyGoalMinutes,
            streakDays = state.currentStreakDays,
            sessions = state.sessions,
            onNotify = onNotify,
            onDismiss = { showPosterExportDialog = false }
        )
    }

    if (showCalendarDialog) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.selectedDate.atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showCalendarDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        val picked = Instant.ofEpochMilli(millis).atZone(ZoneId.of("UTC")).toLocalDate()
                        onSelectDate(picked)
                    }
                    showCalendarDialog = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showCalendarDialog = false }) { Text("取消") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun WeekCalendarStrip(
    weekDates: List<LocalDate>,
    selectedDate: LocalDate,
    today: LocalDate,
    dailyTotals: Map<LocalDate, Long>,
    onSelectDate: (LocalDate) -> Unit,
    corner: androidx.compose.ui.unit.Dp
) {
    val weekLabels = listOf("一", "二", "三", "四", "五", "六", "日")
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = corner
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            weekDates.forEachIndexed { idx, date ->
                val isSelected = date == selectedDate
                val isToday = date == today
                val hasStudy = (dailyTotals[date] ?: 0L) > 0L

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary
                            else Color.Transparent
                        )
                        .clickable { onSelectDate(date) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = weekLabels.getOrElse(idx) { "" },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = date.dayOfMonth.toString(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = when {
                            isSelected -> MaterialTheme.colorScheme.onPrimary
                            isToday -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    hasStudy && isSelected -> MaterialTheme.colorScheme.onPrimary
                                    hasStudy -> MaterialTheme.colorScheme.primary
                                    else -> Color.Transparent
                                }
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun SessionTimelineCard(
    item: StudySessionWithSubject,
    corner: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit
) {
    val zone = ZoneId.systemDefault()
    val timeFmt = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val startZdt = Instant.ofEpochMilli(item.session.startTimeMillis).atZone(zone)
    val endZdt = Instant.ofEpochMilli(item.session.endTimeMillis).atZone(zone)
    val startStr = startZdt.format(timeFmt)
    val endStr = if (endZdt.toLocalDate().isAfter(startZdt.toLocalDate())) {
        "次日${endZdt.format(timeFmt)}"
    } else {
        endZdt.format(timeFmt)
    }
    val subjectColor = Color(SubjectBanners.accentForKey(item.subject.iconKey, item.subject.colorArgb, item.subject.id))
    val modeLabel = when (item.session.mode) {
        SessionMode.STOPWATCH -> "正计时"
        SessionMode.POMODORO -> "番茄钟"
        SessionMode.MANUAL -> "手动补录"
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = corner,
        accentBorderColor = subjectColor.copy(alpha = 0.35f),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SubjectBannerImage(
                bannerKey = item.subject.iconKey,
                subjectId = item.subject.id,
                modifier = Modifier
                    .size(width = 58.dp, height = 42.dp)
                    .clip(RoundedCornerShape(11.dp))
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.subject.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = subjectColor.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = modeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = subjectColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "$startStr - $endStr" + if (item.session.note.isNotBlank()) " · ${item.session.note}" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = DurationFormatter.formatHuman(item.session.durationSeconds),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "编辑",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Preview(showBackground = true, name = "History - Forest Mist")
@Composable
fun HistoryScreenPreview() {
    val today = LocalDate.of(2026, 12, 19)
    val sub1 = SubjectEntity(1, "编程开发", 0xFF06B6D4, "banner_nature_lake")
    val sub2 = SubjectEntity(2, "高等数学", 0xFF3B82F6, "banner_art_starry")
    StudyLogTheme(config = ThemeConfig(preset = ThemePreset.FOREST_CALM, wallpaperType = WallpaperType.BOTANICAL_MIST)) {
        Box(modifier = Modifier.fillMaxSize()) {
            WallpaperBackdrop()
            HistoryScreen(
                state = HistoryUiState(
                    selectedDate = today,
                    weekDates = (0 until 7).map { today.minusDays(5).plusDays(it.toLong()) },
                    weekDailyTotals = mapOf(today to 6300L, today.minusDays(1) to 3600L),
                    sessions = listOf(
                        StudySessionWithSubject(
                            session = StudySessionEntity(
                                id = 1,
                                subjectId = 1,
                                startTimeMillis = 1797660000000L,
                                endTimeMillis = 1797664500000L,
                                durationSeconds = 4500L,
                                dateEpochDay = today.toEpochDay(),
                                mode = SessionMode.POMODORO,
                                note = "完成 Jetpack Compose 页面重构"
                            ),
                            subject = sub1
                        ),
                        StudySessionWithSubject(
                            session = StudySessionEntity(
                                id = 2,
                                subjectId = 2,
                                startTimeMillis = 1797650000000L,
                                endTimeMillis = 1797651800000L,
                                durationSeconds = 1800L,
                                dateEpochDay = today.toEpochDay(),
                                mode = SessionMode.STOPWATCH,
                                note = "线代特征值刷题"
                            ),
                            subject = sub2
                        )
                    ),
                    dayTotalSeconds = 6300L,
                    dailyGoalMinutes = 120,
                    activeSubjects = listOf(sub1, sub2)
                ),
                onSelectDate = {},
                onShiftWeek = {},
                onJumpToday = {},
                onRequestManualEntry = {},
                onEditSession = {}
            )
        }
    }
}
