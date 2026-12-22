package com.studylog.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.studylog.app.data.local.entity.StudySessionEntity
import com.studylog.app.data.preferences.UserPreferences
import com.studylog.app.domain.DurationFormatter
import com.studylog.app.service.TimerEvent
import com.studylog.app.ui.common.DockNavItem
import com.studylog.app.ui.common.FloatingBottomDock
import com.studylog.app.ui.common.WallpaperBackdrop
import com.studylog.app.ui.focus.ActiveFocusTimerScreen
import com.studylog.app.ui.focus.FocusHomeScreen
import com.studylog.app.ui.focus.FocusViewModel
import com.studylog.app.ui.history.HistoryScreen
import com.studylog.app.ui.history.HistoryViewModel
import com.studylog.app.ui.history.ManualEntrySheet
import com.studylog.app.ui.settings.SettingsScreen
import com.studylog.app.ui.settings.SettingsViewModel
import com.studylog.app.ui.settings.ThemeStudioSheet
import com.studylog.app.ui.stats.StatsScreen
import com.studylog.app.ui.stats.StatsViewModel
import com.studylog.app.ui.theme.StudyLogTheme
import kotlinx.coroutines.launch
import java.time.LocalDate

private enum class AppTab(val label: String, val icon: ImageVector) {
    HOME("首页", Icons.Rounded.GridView),
    HISTORY("记录", Icons.Rounded.History),
    STATS("统计", Icons.Rounded.BarChart),
    SETTINGS("设置", Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as StudyLogApplication).container

        setContent {
            val prefs by container.preferencesRepository.preferencesFlow
                .collectAsStateWithLifecycle(initialValue = UserPreferences())

            StudyLogTheme(config = prefs.theme) {
                StudyLogApp(container = container)
            }
        }
    }
}

@Composable
private fun StudyLogApp(container: com.studylog.app.di.AppContainer) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val focusVm: FocusViewModel = viewModel(
        factory = FocusViewModel.Factory(
            container.repository,
            container.preferencesRepository,
            container.timerController
        )
    )
    val historyVm: HistoryViewModel = viewModel(
        factory = HistoryViewModel.Factory(
            container.repository,
            container.preferencesRepository
        )
    )
    val statsVm: StatsViewModel = viewModel(
        factory = StatsViewModel.Factory(
            container.repository,
            container.preferencesRepository
        )
    )
    val settingsVm: SettingsViewModel = viewModel(
        factory = SettingsViewModel.Factory(
            context.applicationContext,
            container.repository,
            container.preferencesRepository,
            container.timerController,
            onRefreshWidget = { container.refreshWidgets() }
        )
    )

    val focusState by focusVm.uiState.collectAsStateWithLifecycle()
    val historyState by historyVm.uiState.collectAsStateWithLifecycle()
    val statsState by statsVm.uiState.collectAsStateWithLifecycle()
    val settingsState by settingsVm.uiState.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    var showActiveTimerScreen by rememberSaveable { mutableStateOf(false) }
    var showThemeStudio by remember { mutableStateOf(false) }
    var showManualSheet by remember { mutableStateOf(false) }
    var manualInitialSubjectId by remember { mutableStateOf<Long?>(null) }
    var editingSession by remember { mutableStateOf<StudySessionEntity?>(null) }

    val dockItems = remember {
        AppTab.entries.map { DockNavItem(it, it.label, it.icon) }
    }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Granted or denied gracefully */ }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(focusVm) {
        focusVm.events.collect { event ->
            when (event) {
                is TimerEvent.SessionSaved -> {
                    snackbarHostState.showSnackbar(
                        "已保存「${event.subjectName}」${DurationFormatter.formatHuman(event.durationSeconds)}"
                    )
                }
                is TimerEvent.PomodoroPhaseCompleted -> {
                    snackbarHostState.showSnackbar("阶段完成：${event.finishedPhase.label} → ${event.nextPhase.label}")
                }
                is TimerEvent.Message -> {
                    snackbarHostState.showSnackbar(event.text)
                }
            }
        }
    }

    LaunchedEffect(settingsVm) {
        settingsVm.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-bleed wallpaper / atmospheric gradient background
        WallpaperBackdrop()

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { innerPadding ->
            val contentMod = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())

            if (showActiveTimerScreen) {
                ActiveFocusTimerScreen(
                    state = focusState,
                    onBackToHub = { showActiveTimerScreen = false },
                    onSelectMode = focusVm::selectMode,
                    onStartOrResume = focusVm::startOrResume,
                    onPause = focusVm::pause,
                    onStartBreak = focusVm::startPendingBreak,
                    onSkipBreak = focusVm::skipBreak,
                    onFinishAndSave = focusVm::finishAndSave,
                    onDiscard = focusVm::discard,
                    modifier = contentMod
                )
            } else {
                when (currentTab) {
                    AppTab.HOME -> FocusHomeScreen(
                        state = focusState,
                        onLaunchTimerForSubject = { subject, mode ->
                            focusVm.launchFocusForSubject(subject, mode, autoStart = true)
                            showActiveTimerScreen = true
                        },
                        onResumeActiveTimerView = {
                            showActiveTimerScreen = true
                        },
                        onOpenManualEntryForSubject = { subjectId ->
                            editingSession = null
                            manualInitialSubjectId = subjectId
                            showManualSheet = true
                        },
                        onQuickAddSubject = focusVm::quickAddSubject,
                        onUpdateSubject = focusVm::updateSubject,
                        onCountSessionsForSubject = focusVm::countSessionsForSubject,
                        onDeleteSubject = { subject ->
                            focusVm.deleteSubject(subject.id)
                            scope.launch {
                                snackbarHostState.showSnackbar("已删除科目「${subject.name}」")
                            }
                        },
                        onUpsertCountdown = { item ->
                            focusVm.upsertCountdown(item)
                            scope.launch {
                                snackbarHostState.showSnackbar("已保存倒计时「${item.title}」")
                            }
                        },
                        onDeleteCountdown = { id ->
                            focusVm.deleteCountdown(id)
                            scope.launch {
                                snackbarHostState.showSnackbar("已删除倒计时")
                            }
                        },
                        modifier = contentMod
                    )

                    AppTab.HISTORY -> HistoryScreen(
                        state = historyState,
                        onSelectDate = historyVm::selectDate,
                        onShiftWeek = historyVm::shiftWeek,
                        onJumpToday = historyVm::jumpToToday,
                        onRequestManualEntry = {
                            editingSession = null
                            manualInitialSubjectId = null
                            showManualSheet = true
                        },
                        onEditSession = { session ->
                            editingSession = session
                            manualInitialSubjectId = session.subjectId
                            showManualSheet = true
                        },
                        onNotify = { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        },
                        modifier = contentMod
                    )

                    AppTab.STATS -> StatsScreen(
                        state = statsState,
                        onSelectPeriod = statsVm::selectPeriod,
                        onShiftPeriod = statsVm::shiftPeriod,
                        onResetCurrent = statsVm::resetToCurrent,
                        onSetCustomStart = statsVm::setCustomStartDate,
                        onSetCustomEnd = statsVm::setCustomEndDate,
                        modifier = contentMod
                    )

                    AppTab.SETTINGS -> SettingsScreen(
                        state = settingsState,
                        onOpenThemeStudio = { showThemeStudio = true },
                        onAddSubject = settingsVm::addSubject,
                        onUpdateSubject = settingsVm::updateSubject,
                        onSetSubjectArchived = settingsVm::setSubjectArchived,
                        onCountSessionsForSubject = settingsVm::countSessionsForSubject,
                        onDeleteSubject = settingsVm::deleteSubject,
                        onSetDailyGoalMinutes = settingsVm::setDailyGoalMinutes,
                        onUpdatePomodoro = settingsVm::updatePomodoro,
                        onUpdateReminder = settingsVm::updateReminder,
                        onGenerateJsonBackup = settingsVm::generateJsonBackup,
                        onGenerateCsvExport = settingsVm::generateCsvExport,
                        onParseBackupJson = settingsVm::parseBackupJson,
                        onImportBackup = settingsVm::importBackup,
                        onNotifyMessage = settingsVm::notifyMessage,
                        onUpsertCountdown = settingsVm::upsertCountdown,
                        onDeleteCountdown = settingsVm::deleteCountdown,
                        modifier = contentMod
                    )
                }
            }
        }

        // Sleek floating bottom capsule dock (hidden during immersive focus timer)
        if (!showActiveTimerScreen) {
            FloatingBottomDock(
                items = dockItems,
                selected = currentTab,
                onSelect = { currentTab = it },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    if (showThemeStudio) {
        ThemeStudioSheet(
            config = settingsState.preferences.theme,
            onSelectPreset = settingsVm::selectThemePreset,
            onSelectAppearanceMode = settingsVm::setAppearanceMode,
            onToggleCustomAccent = settingsVm::setUseCustomAccent,
            onSelectCustomAccent = settingsVm::setCustomAccentArgb,
            onSelectTimerStyle = settingsVm::setTimerVisualStyle,
            onSelectCardCorner = settingsVm::setCardCornerStyle,
            onSelectWallpaperType = settingsVm::selectWallpaperType,
            onUploadCustomWallpaper = settingsVm::uploadCustomWallpaper,
            onClearCustomWallpaper = settingsVm::clearCustomWallpaper,
            onSetWallpaperDim = settingsVm::setWallpaperDimAlpha,
            onSetWallpaperBlur = settingsVm::setWallpaperBlurDp,
            onSetCardTransparency = settingsVm::setCardTransparency,
            onDismiss = { showThemeStudio = false }
        )
    }

    if (showManualSheet) {
        val initialDate = if (currentTab == AppTab.HISTORY) historyState.selectedDate else LocalDate.now()
        ManualEntrySheet(
            subjects = historyState.activeSubjects.ifEmpty { focusState.subjects },
            initialDate = initialDate,
            initialSubjectId = manualInitialSubjectId,
            editingSession = editingSession,
            onDismiss = {
                showManualSheet = false
                editingSession = null
                manualInitialSubjectId = null
            },
            onSave = { subjectId, date, startTime, durationMinutes, note ->
                val target = editingSession
                if (target == null) {
                    historyVm.addManualSession(subjectId, date, startTime, durationMinutes, note)
                    scope.launch {
                        snackbarHostState.showSnackbar("已补录 ${durationMinutes} 分钟学习记录")
                    }
                } else {
                    historyVm.updateExistingSession(target, subjectId, date, startTime, durationMinutes, note)
                    scope.launch {
                        snackbarHostState.showSnackbar("已更新学习记录")
                    }
                }
            },
            onDelete = { toDelete ->
                historyVm.deleteSession(toDelete)
                scope.launch {
                    val result = snackbarHostState.showSnackbar(
                        message = "已删除该条学习记录",
                        actionLabel = "撤销",
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        historyVm.undoLastDelete()
                    }
                }
            }
        )
    }
}
