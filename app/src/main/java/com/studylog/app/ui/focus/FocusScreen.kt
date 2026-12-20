package com.studylog.app.ui.focus

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studylog.app.data.local.entity.SubjectEntity
import com.studylog.app.domain.DurationFormatter
import com.studylog.app.domain.StreakInfo
import com.studylog.app.domain.StudyQuote
import com.studylog.app.domain.StudyQuotes
import com.studylog.app.service.TimerMode
import com.studylog.app.service.TimerPhase
import com.studylog.app.service.TimerState
import com.studylog.app.ui.common.CircularGoalRing
import com.studylog.app.ui.common.GlassCard
import com.studylog.app.ui.common.PillTabBar
import com.studylog.app.ui.common.SubjectBannerImage
import com.studylog.app.ui.common.SubjectBanners
import com.studylog.app.ui.common.WallpaperBackdrop
import com.studylog.app.ui.settings.SubjectBannerEditorDialog
import com.studylog.app.ui.theme.FangSongFontFamily
import com.studylog.app.ui.theme.LocalStudyThemeExtras
import com.studylog.app.ui.theme.StudyLogTheme
import com.studylog.app.ui.theme.ThemeConfig
import com.studylog.app.ui.theme.ThemePreset
import com.studylog.app.ui.theme.WallpaperType
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Redesigned Subject-First Home Hub:
 * Vertical stack of cinematic horizontal artwork subject cards (anime / classic paintings / landscapes / custom photos).
 */
@Composable
fun FocusHomeScreen(
    state: FocusUiState,
    onLaunchTimerForSubject: (SubjectEntity, TimerMode) -> Unit,
    onResumeActiveTimerView: () -> Unit,
    onOpenManualEntryForSubject: (Long?) -> Unit,
    onOpenThemeStudio: () -> Unit,
    onQuickAddSubject: (String, Long, String) -> Unit,
    onUpdateSubject: (SubjectEntity) -> Unit,
    onCountSessionsForSubject: suspend (Long) -> Int,
    onDeleteSubject: (SubjectEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val corner = LocalStudyThemeExtras.current.cardCornerRadius
    val today = remember { LocalDate.now() }
    val dateLabel = remember(today) {
        today.format(DateTimeFormatter.ofPattern("M月d日 · EEEE", Locale.CHINESE))
    }
    val greeting = remember {
        when (LocalTime.now().hour) {
            in 5..11 -> "早安，开始今天的学习"
            in 12..17 -> "午后专注时光"
            in 18..22 -> "夜晚自习室"
            else -> "深夜静心学习"
        }
    }

    var tappedSubject by remember { mutableStateOf<SubjectEntity?>(null) }
    var showCreateSubjectDialog by remember { mutableStateOf(false) }
    var editingSubject by remember { mutableStateOf<SubjectEntity?>(null) }
    var pendingDeleteSubject by remember { mutableStateOf<SubjectEntity?>(null) }
    var pendingDeleteSessionCount by remember { mutableIntStateOf(0) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Top Greeting Bar + Quick Wallpaper / Add Subject
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassCard(
                        cornerRadius = 14.dp,
                        onClick = onOpenThemeStudio
                    ) {
                        Box(
                            modifier = Modifier.size(42.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = "壁纸与主题",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    GlassCard(
                        cornerRadius = 14.dp,
                        onClick = { showCreateSubjectDialog = true }
                    ) {
                        Box(
                            modifier = Modifier.size(42.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "新建科目",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2. Hero Daily Summary Card
        item {
            HeroDailyDashboardCard(
                todaySeconds = state.todayTotalSeconds,
                dailyGoalMinutes = state.dailyGoalMinutes,
                streak = state.streak,
                corner = corner
            )
        }

        // 3. Active Background Timer Floating Banner
        if (state.timer.isActive) {
            item {
                val activeSubject = state.subjects.find { it.id == state.timer.subjectId }
                val activeColor = activeSubject?.let {
                    Color(SubjectBanners.accentForKey(it.iconKey, it.colorArgb, it.id))
                } ?: MaterialTheme.colorScheme.primary

                GlassCard(
                    cornerRadius = corner,
                    accentBorderColor = activeColor,
                    onClick = onResumeActiveTimerView
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(activeColor.copy(alpha = 0.16f), Color.Transparent)
                                )
                            )
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(activeColor.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (state.timer.mode == TimerMode.POMODORO) Icons.Rounded.HourglassTop else Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = activeColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${state.timer.subjectName} · ${state.timer.phase.label}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (state.timer.isPaused) "已暂停，点击返回计时" else "后台精准计时中，点击查看",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = activeColor
                        ) {
                            Text(
                                text = DurationFormatter.formatClock(state.timer.displaySeconds),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // 4. Section Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "我的学习科目",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "点击任意卡片开始正向计时、番茄钟或补录",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 5. Horizontal Stacked Artwork Subject Cards
        items(state.subjects, key = { it.id }) { subject ->
            val studiedToday = state.todaySubjectSeconds[subject.id] ?: 0L
            val isActiveThis = state.timer.isActive && state.timer.subjectId == subject.id
            HorizontalArtworkSubjectCard(
                subject = subject,
                todaySeconds = studiedToday,
                isCurrentlyTiming = isActiveThis,
                liveClockText = if (isActiveThis) DurationFormatter.formatClock(state.timer.displaySeconds) else null,
                corner = corner,
                onClick = {
                    if (isActiveThis) {
                        onResumeActiveTimerView()
                    } else {
                        tappedSubject = subject
                    }
                }
            )
        }

        // 6. Add New Subject Horizontal Glass Bar
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = corner,
                onClick = { showCreateSubjectDialog = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp, horizontal = 18.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "新建学习科目卡片",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }

    // Mode Selection Sheet when tapping a Subject Card
    tappedSubject?.let { subject ->
        SubjectModeChooserSheet(
            subject = subject,
            todaySeconds = state.todaySubjectSeconds[subject.id] ?: 0L,
            pomodoroFocusMinutes = state.pomodoroFocusMinutes,
            pomodoroShortBreakMinutes = state.pomodoroShortBreakMinutes,
            hasOtherActiveTimer = state.timer.isActive && state.timer.subjectId != subject.id,
            activeSubjectName = state.timer.subjectName,
            onChooseStopwatch = {
                tappedSubject = null
                onLaunchTimerForSubject(subject, TimerMode.STOPWATCH)
            },
            onChoosePomodoro = {
                tappedSubject = null
                onLaunchTimerForSubject(subject, TimerMode.POMODORO)
            },
            onChooseManual = {
                tappedSubject = null
                onOpenManualEntryForSubject(subject.id)
            },
            onResumeOtherActive = {
                tappedSubject = null
                onResumeActiveTimerView()
            },
            onEdit = {
                tappedSubject = null
                editingSubject = subject
            },
            onDelete = {
                tappedSubject = null
                scope.launch {
                    pendingDeleteSessionCount = onCountSessionsForSubject(subject.id)
                    pendingDeleteSubject = subject
                }
            },
            onDismiss = { tappedSubject = null }
        )
    }

    if (showCreateSubjectDialog) {
        SubjectBannerEditorDialog(
            initial = null,
            onDismiss = { showCreateSubjectDialog = false },
            onConfirm = { name, colorArgb, bannerKey ->
                onQuickAddSubject(name, colorArgb, bannerKey)
                showCreateSubjectDialog = false
            }
        )
    }

    editingSubject?.let { target ->
        SubjectBannerEditorDialog(
            initial = target,
            onDismiss = { editingSubject = null },
            onConfirm = { name, colorArgb, bannerKey ->
                onUpdateSubject(target.copy(name = name, colorArgb = colorArgb, iconKey = bannerKey))
                editingSubject = null
            }
        )
    }

    pendingDeleteSubject?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSubject = null },
            title = { Text("删除科目「${target.name}」？") },
            text = {
                Text(
                    if (pendingDeleteSessionCount > 0) {
                        "该科目下共有 $pendingDeleteSessionCount 条历史学习记录，删除后将同时清除这些记录且无法恢复。"
                    } else {
                        "确认永久删除该科目卡片吗？"
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSubject(target)
                        pendingDeleteSubject = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("确认删除") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSubject = null }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun HeroDailyDashboardCard(
    todaySeconds: Long,
    dailyGoalMinutes: Int,
    streak: StreakInfo,
    corner: androidx.compose.ui.unit.Dp
) {
    val goalSeconds = dailyGoalMinutes.coerceAtLeast(1) * 60L
    val progress = (todaySeconds.toFloat() / goalSeconds.toFloat()).coerceIn(0f, 1f)
    val percent = (progress * 100f).roundToInt()
    val remaining = (goalSeconds - todaySeconds).coerceAtLeast(0L)

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = corner
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.05f),
                            Color.Transparent
                        )
                    )
                )
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "今日专注",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "连续 ${streak.currentStreakDays} 天",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = DurationFormatter.formatHuman(todaySeconds),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = if (remaining == 0L) {
                        "今日目标 ${DurationFormatter.formatHuman(goalSeconds)} 已达成！"
                    } else {
                        "距目标 ${DurationFormatter.formatHuman(goalSeconds)} 还差 ${DurationFormatter.formatHuman(remaining)}"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (remaining == 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            CircularGoalRing(
                progress = progress,
                percentText = "$percent%",
                size = 74.dp
            )
        }
    }
}

/**
 * Editorial full-width horizontal artwork card with left-to-right cinematic gradient scrim
 * and frosted glass play action on the right.
 */
@Composable
private fun HorizontalArtworkSubjectCard(
    subject: SubjectEntity,
    todaySeconds: Long,
    isCurrentlyTiming: Boolean,
    liveClockText: String?,
    corner: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(corner)
    val accentColor = Color(SubjectBanners.accentForKey(subject.iconKey, subject.colorArgb, subject.id))

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(114.dp)
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = accentColor.copy(alpha = 0.28f),
                spotColor = accentColor.copy(alpha = 0.24f)
            )
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        border = BorderStroke(
            width = if (isCurrentlyTiming) 2.dp else 1.dp,
            color = if (isCurrentlyTiming) Color.White else Color.White.copy(alpha = 0.28f)
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // 1. Full-bleed crisp widescreen artwork (anime / classic painting / landscape / custom)
            SubjectBannerImage(
                bannerKey = subject.iconKey,
                subjectId = subject.id,
                modifier = Modifier.fillMaxSize(),
                contentDescription = subject.name
            )

            // 2. Smooth cinematic left-to-right scrim for crisp editorial white typography
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0.00f to Color(0xBD0D101B),
                                0.52f to Color(0x780D101B),
                                1.00f to Color(0x280D101B)
                            )
                        )
                    )
            )

            // 3. Card Foreground Content
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = subject.name,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.2.sp
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isCurrentlyTiming) accentColor.copy(alpha = 0.92f)
                        else Color.White.copy(alpha = 0.20f),
                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.32f))
                    ) {
                        Text(
                            text = when {
                                isCurrentlyTiming && liveClockText != null -> "计时中 · $liveClockText"
                                todaySeconds > 0L -> "今日已学 ${DurationFormatter.formatHuman(todaySeconds)}"
                                else -> "点击开始专注"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Frosted circular play pill on the right
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.24f),
                    border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.65f)),
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isCurrentlyTiming) Icons.Rounded.Timer else Icons.Rounded.PlayArrow,
                            contentDescription = "开始专注",
                            tint = Color.White,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubjectModeChooserSheet(
    subject: SubjectEntity,
    todaySeconds: Long,
    pomodoroFocusMinutes: Int,
    pomodoroShortBreakMinutes: Int,
    hasOtherActiveTimer: Boolean,
    activeSubjectName: String,
    onChooseStopwatch: () -> Unit,
    onChoosePomodoro: () -> Unit,
    onChooseManual: () -> Unit,
    onResumeOtherActive: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val subColor = Color(SubjectBanners.accentForKey(subject.iconKey, subject.colorArgb, subject.id))

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 30.dp)
        ) {
            // Mini Cinema Artwork Header + Edit / Delete
            Surface(
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(88.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    SubjectBannerImage(
                        bannerKey = subject.iconKey,
                        subjectId = subject.id,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xC80D101B), Color(0x680D101B))
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = subject.name,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Text(
                                text = if (todaySeconds > 0L) "今日已学 ${DurationFormatter.formatHuman(todaySeconds)}" else "选择专注方式开始学习",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Rounded.Edit, contentDescription = "编辑科目", tint = Color.White)
                        }
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除科目", tint = Color(0xFFFFB4AB))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (hasOtherActiveTimer) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onResumeOtherActive)
                ) {
                    Text(
                        text = "「$activeSubjectName」正在计时中，点击返回当前专注页面",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            ModeOptionCard(
                icon = Icons.Rounded.Timer,
                accentColor = subColor,
                title = "正向计时",
                subtitle = "自由学习不限时，随时暂停、锁屏保活并保存",
                enabled = !hasOtherActiveTimer,
                onClick = onChooseStopwatch
            )

            Spacer(modifier = Modifier.height(10.dp))

            ModeOptionCard(
                icon = Icons.Rounded.HourglassTop,
                accentColor = MaterialTheme.colorScheme.primary,
                title = "番茄钟专注",
                subtitle = "${pomodoroFocusMinutes} 分钟专注 + ${pomodoroShortBreakMinutes} 分钟休息，到点自动保存",
                enabled = !hasOtherActiveTimer,
                onClick = onChoosePomodoro
            )

            Spacer(modifier = Modifier.height(10.dp))

            ModeOptionCard(
                icon = Icons.Rounded.EditCalendar,
                accentColor = MaterialTheme.colorScheme.secondary,
                title = "手动补录记录",
                subtitle = "忘记开计时器？为「${subject.name}」补充历史时长",
                enabled = true,
                onClick = onChooseManual
            )
        }
    }
}

@Composable
private fun ModeOptionCard(
    icon: ImageVector,
    accentColor: Color,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, accentColor.copy(alpha = if (enabled) 0.25f else 0.08f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentColor.copy(alpha = if (enabled) 0.16f else 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) accentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 0.9f else 0.45f)
                )
            }
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = if (enabled) accentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
            )
        }
    }
}

/**
 * Full-height Balanced Immersive Focus Timer Screen:
 * Top Zone (navigation + mode pill) | Center Weight(1f) Hero Dial | Bottom Anchored Thumb-Reach Controls.
 */
@Composable
fun ActiveFocusTimerScreen(
    state: FocusUiState,
    onBackToHub: () -> Unit,
    onSelectMode: (TimerMode) -> Unit,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onStartBreak: () -> Unit,
    onSkipBreak: () -> Unit,
    onFinishAndSave: (String) -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier,
    initialQuoteIndex: Int? = null
) {
    val corner = LocalStudyThemeExtras.current.cardCornerRadius
    val timer = state.timer
    val subject = state.subjects.find { it.id == timer.subjectId } ?: state.selectedSubject
    val subjectColor = subject?.let {
        Color(SubjectBanners.accentForKey(it.iconKey, it.colorArgb, it.id))
    } ?: MaterialTheme.colorScheme.primary
    val accent = if (timer.phase == TimerPhase.SHORT_BREAK || timer.phase == TimerPhase.LONG_BREAK) {
        MaterialTheme.colorScheme.secondary
    } else {
        subjectColor
    }

    var showFinishDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var finishNote by remember { mutableStateOf("") }
    var quoteIndex by remember(initialQuoteIndex) {
        mutableIntStateOf(initialQuoteIndex ?: (0 until StudyQuotes.all.size).random())
    }
    val currentQuote = StudyQuotes.all[quoteIndex % StudyQuotes.all.size]

    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // === TOP ZONE: Compact Navigation + Mode Switcher ===
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            GlassCard(
                cornerRadius = 14.dp,
                onClick = onBackToHub
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "返回科目页",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("返回科目", style = MaterialTheme.typography.labelMedium)
                }
            }

            GlassCard(
                cornerRadius = 50.dp,
                accentBorderColor = subjectColor
            ) {
                Row(
                    modifier = Modifier.padding(start = 5.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SubjectBannerImage(
                        bannerKey = subject?.iconKey ?: "banner_anime_night",
                        subjectId = subject?.id ?: 0L,
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = subject?.name ?: timer.subjectName,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        PillTabBar(
            items = TimerMode.entries,
            selected = timer.mode,
            labelProvider = { it.label },
            onSelect = onSelectMode,
            enabled = !timer.isActive,
            modifier = Modifier
                .fillMaxWidth(0.74f)
                .height(40.dp)
        )

        AnimatedVisibility(visible = timer.mode == TimerMode.POMODORO) {
            Row(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val targetCycles = state.pomodoroCyclesTarget.coerceIn(2, 8)
                val filled = timer.completedPomodoroCycles % targetCycles
                repeat(targetCycles) { idx ->
                    val isDone = idx < filled || (timer.completedPomodoroCycles > 0 && filled == 0 && timer.phase == TimerPhase.LONG_BREAK)
                    Box(
                        modifier = Modifier
                            .size(if (isDone) 9.dp else 7.dp)
                            .clip(CircleShape)
                            .background(if (isDone) accent else MaterialTheme.colorScheme.outlineVariant)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${state.pomodoroFocusMinutes}分专注 / ${state.pomodoroShortBreakMinutes}分休息",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // === CENTER HERO ZONE (Airy SpaceEvenly + scroll safety so long quotes NEVER clip!) ===
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                TimerVisualDisplay(
                    displaySeconds = timer.displaySeconds,
                    progress = timer.progress,
                    mode = timer.mode,
                    phase = timer.phase,
                    isRunning = timer.isRunning,
                    isPaused = timer.isPaused,
                    waitingForBreak = timer.waitingForBreakStart,
                    accentColor = accent
                )

                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f)
                ) {
                    Text(
                        text = "今日累计 ${DurationFormatter.formatHuman(state.todayTotalSeconds)} · 目标 ${DurationFormatter.formatHuman(state.dailyGoalMinutes * 60L)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Curated Poetic / Literary Quote in FangSong (tap gently to cycle)
            FangSongQuoteBlock(
                quote = currentQuote,
                onNextQuote = {
                    quoteIndex = (quoteIndex + 1) % StudyQuotes.all.size
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
            )
        }

        // === BOTTOM THUMB-REACH CONTROL DOCK (Sleek & compact to maximize center breathing room) ===
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 4.dp),
            cornerRadius = corner
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when {
                    !timer.isActive -> {
                        Button(
                            onClick = onStartOrResume,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accent)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (timer.mode == TimerMode.POMODORO) "开始番茄专注" else "开始正向计时",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }

                    timer.waitingForBreakStart -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onSkipBreak,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("跳过休息")
                            }
                            Button(
                                onClick = onStartBreak,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = accent)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("开始${timer.phase.label}")
                            }
                        }
                    }

                    timer.phase == TimerPhase.SHORT_BREAK || timer.phase == TimerPhase.LONG_BREAK -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { if (timer.isRunning) onPause() else onStartOrResume() },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(if (timer.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (timer.isRunning) "暂停休息" else "继续休息")
                            }
                            OutlinedButton(
                                onClick = onSkipBreak,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("结束休息")
                            }
                        }
                    }

                    else -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { if (timer.isRunning) onPause() else onStartOrResume() },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = accent)
                            ) {
                                Icon(if (timer.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (timer.isRunning) "暂停" else "继续", style = MaterialTheme.typography.titleMedium)
                            }

                            FilledTonalButton(
                                onClick = {
                                    finishNote = ""
                                    showFinishDialog = true
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("结束保存", style = MaterialTheme.typography.titleMedium)
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { showDiscardDialog = true }
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "放弃本次计时",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFinishDialog) {
        AlertDialog(
            onDismissRequest = { showFinishDialog = false },
            title = { Text("结束并保存本次学习？") },
            text = {
                Column {
                    Text(
                        text = "科目：${subject?.name ?: timer.subjectName}\n已专注：${DurationFormatter.formatHuman(timer.elapsedMillis / 1000L)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = finishNote,
                        onValueChange = { finishNote = it },
                        label = { Text("备注（可选）") },
                        placeholder = { Text("例如：完成第三章习题") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    showFinishDialog = false
                    onFinishAndSave(finishNote)
                    onBackToHub()
                }) { Text("保存记录") }
            },
            dismissButton = {
                TextButton(onClick = { showFinishDialog = false }) { Text("继续专注") }
            }
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("放弃本次计时？") },
            text = { Text("当前尚未保存的计时进度将被清空，无法恢复。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onDiscard()
                        onBackToHub()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("确认放弃") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun FangSongQuoteBlock(
    quote: StudyQuote,
    onNextQuote: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = quote,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "fangSongQuote",
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onNextQuote
            )
            .padding(vertical = 4.dp)
    ) { item ->
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val isBilingual = !item.translation.isNullOrBlank()
            Text(
                text = item.text,
                fontFamily = FangSongFontFamily,
                fontSize = if (isBilingual) 14.sp else 16.5.sp,
                lineHeight = if (isBilingual) 20.sp else 26.sp,
                letterSpacing = if (isBilingual) 0.15.sp else 0.7.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f)
            )
            if (isBilingual) {
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = item.translation!!,
                    fontFamily = FangSongFontFamily,
                    fontSize = 14.5.sp,
                    lineHeight = 21.sp,
                    letterSpacing = 0.5.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.80f)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "—— ${item.author}",
                fontFamily = FangSongFontFamily,
                fontSize = 12.sp,
                letterSpacing = 0.4.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f)
            )
        }
    }
}

@Preview(showBackground = true, name = "Home - Horizontal Artwork Cards")
@Composable
fun FocusScreenPreview() {
    val sampleSubjects = listOf(
        SubjectEntity(1, "专业核心", 0xFF7C4DFF, "banner_anime_night"),
        SubjectEntity(2, "英语阅读", 0xFF10B981, "banner_art_monet"),
        SubjectEntity(3, "高等数学", 0xFF3B82F6, "banner_art_starry"),
        SubjectEntity(4, "编程开发", 0xFF06B6D4, "banner_nature_lake")
    )
    StudyLogTheme(config = ThemeConfig(preset = ThemePreset.LAVENDER_STAR, wallpaperType = WallpaperType.LAVENDER_DREAM)) {
        Box(modifier = Modifier.fillMaxSize()) {
            WallpaperBackdrop()
            FocusHomeScreen(
                state = FocusUiState(
                    subjects = sampleSubjects,
                    todaySubjectSeconds = mapOf(1L to 2700L, 2L to 1800L, 4L to 900L),
                    todayTotalSeconds = 5400L,
                    dailyGoalMinutes = 120,
                    streak = StreakInfo(7, 14, false, 20)
                ),
                onLaunchTimerForSubject = { _, _ -> },
                onResumeActiveTimerView = {},
                onOpenManualEntryForSubject = {},
                onOpenThemeStudio = {},
                onQuickAddSubject = { _, _, _ -> },
                onUpdateSubject = {},
                onCountSessionsForSubject = { 0 },
                onDeleteSubject = {}
            )
        }
    }
}

@Preview(showBackground = true, name = "Active Timer - Chinese Poem (FangSong)")
@Composable
fun ActiveTimerScreenPreview() {
    val math = SubjectEntity(3, "高等数学", 0xFF3B82F6, "banner_art_starry")
    StudyLogTheme(config = ThemeConfig(preset = ThemePreset.WARM_PAPER, wallpaperType = WallpaperType.SUNSET_PAPER)) {
        Box(modifier = Modifier.fillMaxSize()) {
            WallpaperBackdrop()
            ActiveFocusTimerScreen(
                state = FocusUiState(
                    timer = TimerState(
                        mode = TimerMode.POMODORO,
                        phase = TimerPhase.FOCUS,
                        isRunning = true,
                        subjectId = 3L,
                        subjectName = "高等数学",
                        elapsedMillis = 12 * 60 * 1000L,
                        targetDurationMillis = 25 * 60 * 1000L,
                        completedPomodoroCycles = 2
                    ),
                    subjects = listOf(math),
                    selectedSubject = math,
                    todayTotalSeconds = 5400L,
                    dailyGoalMinutes = 120,
                    streak = StreakInfo(7, 14, false, 20)
                ),
                onBackToHub = {},
                onSelectMode = {},
                onStartOrResume = {},
                onPause = {},
                onStartBreak = {},
                onSkipBreak = {},
                onFinishAndSave = {},
                onDiscard = {},
                initialQuoteIndex = 1 // 陆游《秋夜读书》
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 740, name = "Active Timer - Compact Longest Quote")
@Composable
fun ActiveTimerBilingualPreview() {
    val eng = SubjectEntity(2, "英语阅读", 0xFF10B981, "banner_art_monet")
    StudyLogTheme(config = ThemeConfig(preset = ThemePreset.DEEP_FOCUS, wallpaperType = WallpaperType.AURORA)) {
        Box(modifier = Modifier.fillMaxSize()) {
            WallpaperBackdrop()
            ActiveFocusTimerScreen(
                state = FocusUiState(
                    timer = TimerState(
                        mode = TimerMode.POMODORO,
                        phase = TimerPhase.FOCUS,
                        isRunning = true,
                        subjectId = 2L,
                        subjectName = "英语阅读",
                        elapsedMillis = 12 * 60 * 1000L,
                        targetDurationMillis = 25 * 60 * 1000L,
                        completedPomodoroCycles = 2
                    ),
                    subjects = listOf(eng),
                    selectedSubject = eng,
                    todayTotalSeconds = 5400L,
                    dailyGoalMinutes = 120,
                    streak = StreakInfo(7, 14, false, 20)
                ),
                onBackToHub = {},
                onSelectMode = {},
                onStartOrResume = {},
                onPause = {},
                onStartBreak = {},
                onSkipBreak = {},
                onFinishAndSave = {},
                onDiscard = {},
                initialQuoteIndex = 20 // Rilke longest bilingual quote (stress test on compact 360x740dp!)
            )
        }
    }
}
