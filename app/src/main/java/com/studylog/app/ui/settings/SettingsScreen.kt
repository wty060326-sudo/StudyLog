package com.studylog.app.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.studylog.app.data.local.entity.SubjectEntity
import com.studylog.app.data.local.entity.SubjectIconKeys
import com.studylog.app.data.preferences.PomodoroConfig
import com.studylog.app.data.preferences.ReminderConfig
import com.studylog.app.domain.CountdownCalculator
import com.studylog.app.domain.CountdownItem
import com.studylog.app.domain.DurationFormatter
import com.studylog.app.domain.backup.ParsedBackup
import com.studylog.app.ui.common.CountdownEditorDialog
import com.studylog.app.ui.common.CountdownManagerSheet
import com.studylog.app.ui.common.GlassCard
import com.studylog.app.ui.common.WallpaperBackdrop
import com.studylog.app.ui.theme.LocalStudyThemeExtras
import com.studylog.app.ui.theme.StudyLogTheme
import com.studylog.app.ui.theme.ThemeConfig
import com.studylog.app.ui.theme.ThemePreset
import com.studylog.app.ui.theme.WallpaperType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onOpenThemeStudio: () -> Unit,
    onAddSubject: (String, Long, String) -> Unit,
    onUpdateSubject: (SubjectEntity) -> Unit,
    onSetSubjectArchived: (SubjectEntity, Boolean) -> Unit,
    onCountSessionsForSubject: suspend (Long) -> Int,
    onDeleteSubject: (SubjectEntity) -> Unit,
    onSetDailyGoalMinutes: (Int) -> Unit,
    onUpdatePomodoro: (PomodoroConfig) -> Unit,
    onUpdateReminder: (ReminderConfig) -> Unit,
    onGenerateJsonBackup: suspend () -> String,
    onGenerateCsvExport: suspend () -> String,
    onParseBackupJson: (String) -> Result<ParsedBackup>,
    onImportBackup: (ParsedBackup, Boolean) -> Unit,
    onNotifyMessage: (String) -> Unit,
    onUpsertCountdown: (CountdownItem) -> Unit = {},
    onDeleteCountdown: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val corner = LocalStudyThemeExtras.current.cardCornerRadius
    val prefs = state.preferences

    var showSubjectManager by remember { mutableStateOf(false) }
    var showCountdownManager by remember { mutableStateOf(false) }
    var showCreateCountdownDialog by remember { mutableStateOf(false) }
    var showReminderTimePicker by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<ParsedBackup?>(null) }

    val dateStamp = remember { LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd")) }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val content = onGenerateJsonBackup()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(content.toByteArray(Charsets.UTF_8))
                        } ?: error("无法写入目标文件")
                    }
                }.onSuccess {
                    onNotifyMessage("JSON 完整备份已导出")
                }.onFailure {
                    onNotifyMessage("导出失败：${it.message}")
                }
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val content = onGenerateCsvExport()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(content.toByteArray(Charsets.UTF_8))
                        } ?: error("无法写入目标文件")
                    }
                }.onSuccess {
                    onNotifyMessage("CSV 明细表已导出（支持 Excel 直接打开）")
                }.onFailure {
                    onNotifyMessage("导出失败：${it.message}")
                }
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val readResult = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                            it.readText()
                        } ?: error("无法读取所选文件")
                    }
                }
                readResult.onSuccess { raw ->
                    onParseBackupJson(raw)
                        .onSuccess { parsed -> pendingImport = parsed }
                        .onFailure { err -> onNotifyMessage("备份文件无效：${err.message}") }
                }.onFailure { err ->
                    onNotifyMessage("读取文件失败：${err.message}")
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "设置与个性化",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }

        // 1. Wallpaper/Theme Studio & Subject Manager
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = corner
            ) {
                SettingsActionRow(
                    icon = Icons.Rounded.Palette,
                    title = "壁纸与主题工坊",
                    subtitle = buildString {
                        append(if (prefs.theme.useCustomAccent) "自定义主色" else prefs.theme.preset.displayName)
                        append(" · ")
                        append(prefs.theme.wallpaperType.displayName)
                        append(" · ")
                        append(prefs.theme.timerVisualStyle.displayName)
                    },
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                        }
                    },
                    onClick = onOpenThemeStudio
                )

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                )

                    val activeCount = state.allSubjects.count { !it.isArchived }
                    SettingsActionRow(
                        icon = Icons.Rounded.Category,
                        title = "科目与标签管理",
                        subtitle = "当前共有 $activeCount 个活跃科目（更换卡片封面 / 归档 / 删除）",
                        trailingContent = {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                        },
                        onClick = { showSubjectManager = true }
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )

                    val countdownSubtitle = when {
                        prefs.countdowns.isEmpty() -> "未设置（点击填写距离 __ 还有 __ 天）"
                        prefs.countdowns.size == 1 -> CountdownCalculator.formatSummarySentence(prefs.countdowns.first())
                        else -> "${CountdownCalculator.formatSummarySentence(prefs.countdowns.first())} 等 ${prefs.countdowns.size} 项"
                    }
                    SettingsActionRow(
                        icon = Icons.Rounded.Flag,
                        title = "目标倒计时",
                        subtitle = countdownSubtitle,
                        trailingContent = {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                        },
                        onClick = {
                            if (prefs.countdowns.isEmpty()) {
                                showCreateCountdownDialog = true
                            } else {
                                showCountdownManager = true
                            }
                        }
                    )
            }
        }

        // 2. Daily Goal & Pomodoro Settings
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = corner
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("学习目标与番茄钟", style = MaterialTheme.typography.titleMedium)
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("每日学习目标", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = DurationFormatter.formatHuman(prefs.dailyGoalMinutes * 60L),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = prefs.dailyGoalMinutes.toFloat().coerceIn(30f, 600f),
                        onValueChange = { raw ->
                            val snapped = (raw / 15f).roundToInt() * 15
                            onSetDailyGoalMinutes(snapped.coerceIn(15, 600))
                        },
                        valueRange = 30f..600f
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(60, 120, 240, 360, 480, 600).forEach { mins ->
                            FilterChip(
                                selected = prefs.dailyGoalMinutes == mins,
                                onClick = { onSetDailyGoalMinutes(mins) },
                                label = { Text("${mins / 60}h") }
                            )
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )

                    StepperSettingRow(
                        label = "番茄专注时长",
                        valueText = "${prefs.pomodoro.focusMinutes} 分钟",
                        onMinus = {
                            if (prefs.pomodoro.focusMinutes > 5) {
                                onUpdatePomodoro(prefs.pomodoro.copy(focusMinutes = prefs.pomodoro.focusMinutes - 5))
                            }
                        },
                        onPlus = {
                            if (prefs.pomodoro.focusMinutes < 120) {
                                onUpdatePomodoro(prefs.pomodoro.copy(focusMinutes = prefs.pomodoro.focusMinutes + 5))
                            }
                        }
                    )

                    StepperSettingRow(
                        label = "短休息时长",
                        valueText = "${prefs.pomodoro.shortBreakMinutes} 分钟",
                        onMinus = {
                            if (prefs.pomodoro.shortBreakMinutes > 1) {
                                onUpdatePomodoro(prefs.pomodoro.copy(shortBreakMinutes = prefs.pomodoro.shortBreakMinutes - 1))
                            }
                        },
                        onPlus = {
                            if (prefs.pomodoro.shortBreakMinutes < 30) {
                                onUpdatePomodoro(prefs.pomodoro.copy(shortBreakMinutes = prefs.pomodoro.shortBreakMinutes + 1))
                            }
                        }
                    )

                    StepperSettingRow(
                        label = "长休息时长",
                        valueText = "${prefs.pomodoro.longBreakMinutes} 分钟",
                        onMinus = {
                            if (prefs.pomodoro.longBreakMinutes > 5) {
                                onUpdatePomodoro(prefs.pomodoro.copy(longBreakMinutes = prefs.pomodoro.longBreakMinutes - 5))
                            }
                        },
                        onPlus = {
                            if (prefs.pomodoro.longBreakMinutes < 60) {
                                onUpdatePomodoro(prefs.pomodoro.copy(longBreakMinutes = prefs.pomodoro.longBreakMinutes + 5))
                            }
                        }
                    )

                    ToggleSettingRow(
                        title = "专注结束自动开始休息",
                        checked = prefs.pomodoro.autoStartBreak,
                        onCheckedChange = { onUpdatePomodoro(prefs.pomodoro.copy(autoStartBreak = it)) }
                    )
                    ToggleSettingRow(
                        title = "完成时播放提示音",
                        checked = prefs.pomodoro.enableSound,
                        onCheckedChange = { onUpdatePomodoro(prefs.pomodoro.copy(enableSound = it)) }
                    )
                    ToggleSettingRow(
                        title = "完成时轻柔震动提醒",
                        checked = prefs.pomodoro.enableVibration,
                        onCheckedChange = { onUpdatePomodoro(prefs.pomodoro.copy(enableVibration = it)) }
                    )
                }
            }
        }

        // 3. Daily Reminder
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = corner
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("每日定时学习提醒", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    ToggleSettingRow(
                        title = "开启每日学习提醒",
                        checked = prefs.reminder.enabled,
                        onCheckedChange = { onUpdateReminder(prefs.reminder.copy(enabled = it)) }
                    )

                    if (prefs.reminder.enabled) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showReminderTimePicker = true }
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("提醒时间", style = MaterialTheme.typography.bodyLarge)
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = String.format("%02d:%02d", prefs.reminder.hour, prefs.reminder.minute),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                                )
                            }
                        }

                        ToggleSettingRow(
                            title = "今日已达标时自动免打扰",
                            checked = prefs.reminder.skipIfGoalMet,
                            onCheckedChange = { onUpdateReminder(prefs.reminder.copy(skipIfGoalMet = it)) }
                        )
                    }
                }
            }
        }

        // 4. Local Backup & Export
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = corner
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text("本地数据备份与导出", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "所有数据仅存储于本机，支持随时导出 JSON 备份或 CSV 表格",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { exportJsonLauncher.launch("studylog_backup_$dateStamp.json") },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("导出 JSON")
                        }
                        OutlinedButton(
                            onClick = { exportCsvLauncher.launch("studylog_records_$dateStamp.csv") },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.TableView, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("导出 CSV")
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = { importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("从 JSON 备份导入恢复")
                    }
                }
            }
        }
    }

    if (showSubjectManager) {
        SubjectManagerSheet(
            subjects = state.allSubjects,
            onAddSubject = onAddSubject,
            onUpdateSubject = onUpdateSubject,
            onSetArchived = onSetSubjectArchived,
            onCountSessionsForSubject = onCountSessionsForSubject,
            onDeleteSubject = onDeleteSubject,
            onDismiss = { showSubjectManager = false }
        )
    }

    if (showCreateCountdownDialog) {
        CountdownEditorDialog(
            initial = null,
            onSave = { item ->
                onUpsertCountdown(item)
                showCreateCountdownDialog = false
            },
            onDelete = null,
            onDismiss = { showCreateCountdownDialog = false }
        )
    }

    if (showCountdownManager) {
        CountdownManagerSheet(
            countdowns = prefs.countdowns,
            onUpsert = onUpsertCountdown,
            onDelete = onDeleteCountdown,
            onDismiss = { showCountdownManager = false }
        )
    }

    if (showReminderTimePicker) {
        val pickerState = rememberTimePickerState(
            initialHour = prefs.reminder.hour,
            initialMinute = prefs.reminder.minute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showReminderTimePicker = false },
            title = { Text("设置每日提醒时间") },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateReminder(
                        prefs.reminder.copy(
                            hour = pickerState.hour,
                            minute = pickerState.minute
                        )
                    )
                    showReminderTimePicker = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showReminderTimePicker = false }) { Text("取消") }
            }
        )
    }

    pendingImport?.let { parsed ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("导入备份数据") },
            text = {
                Text(
                    "解析成功！该备份包含 ${parsed.subjects.size} 个科目与 ${parsed.sessions.size} 条学习记录。\n\n" +
                        "• 合并导入：保留现有数据，自动去重并追加新记录\n" +
                        "• 覆盖恢复：清空当前全部记录并以备份替换"
                )
            },
            confirmButton = {
                Button(onClick = {
                    onImportBackup(parsed, false)
                    pendingImport = null
                }) { Text("合并导入") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { pendingImport = null }) { Text("取消") }
                    TextButton(onClick = {
                        onImportBackup(parsed, true)
                        pendingImport = null
                    }) {
                        Text("覆盖恢复", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailingContent: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        trailingContent()
    }
}

@Composable
private fun StepperSettingRow(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onMinus) { Text("－") }
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            TextButton(onClick = onPlus) { Text("＋") }
        }
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Preview(showBackground = true, name = "Settings - Lavender Star")
@Composable
fun SettingsScreenPreview() {
    StudyLogTheme(config = ThemeConfig(preset = ThemePreset.LAVENDER_STAR, wallpaperType = WallpaperType.LAVENDER_DREAM)) {
        Box(modifier = Modifier.fillMaxSize()) {
            WallpaperBackdrop()
            SettingsScreen(
                state = SettingsUiState(
                    allSubjects = listOf(
                        SubjectEntity(1, "专业核心", 0xFF7C4DFF, SubjectIconKeys.BOOK),
                        SubjectEntity(2, "英语", 0xFF10B981, SubjectIconKeys.LANGUAGE),
                        SubjectEntity(3, "数学", 0xFFF59E0B, SubjectIconKeys.MATH)
                    )
                ),
                onOpenThemeStudio = {},
                onAddSubject = { _, _, _ -> },
                onUpdateSubject = {},
                onSetSubjectArchived = { _, _ -> },
                onCountSessionsForSubject = { 0 },
                onDeleteSubject = {},
                onSetDailyGoalMinutes = {},
                onUpdatePomodoro = {},
                onUpdateReminder = {},
                onGenerateJsonBackup = { "" },
                onGenerateCsvExport = { "" },
                onParseBackupJson = { Result.failure(Exception()) },
                onImportBackup = { _, _ -> },
                onNotifyMessage = {}
            )
        }
    }
}
