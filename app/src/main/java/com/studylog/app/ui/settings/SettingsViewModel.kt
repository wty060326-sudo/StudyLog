package com.studylog.app.ui.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.studylog.app.data.local.entity.SubjectEntity
import com.studylog.app.data.preferences.PomodoroConfig
import com.studylog.app.data.preferences.ReminderConfig
import com.studylog.app.data.preferences.UserPreferences
import com.studylog.app.data.preferences.UserPreferencesRepository
import com.studylog.app.data.repository.StudyRepository
import com.studylog.app.data.wallpaper.WallpaperStorage
import com.studylog.app.domain.CountdownItem
import com.studylog.app.domain.backup.BackupManager
import com.studylog.app.domain.backup.ParsedBackup
import com.studylog.app.reminder.DailyReminderScheduler
import com.studylog.app.service.TimerController
import com.studylog.app.ui.theme.AppearanceMode
import com.studylog.app.ui.theme.CardCornerStyle
import com.studylog.app.ui.theme.ThemePreset
import com.studylog.app.ui.theme.TimerVisualStyle
import com.studylog.app.ui.theme.WallpaperType
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val allSubjects: List<SubjectEntity> = emptyList()
)

class SettingsViewModel(
    private val appContext: Context,
    private val repository: StudyRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val timerController: TimerController,
    private val onRefreshWidget: suspend () -> Unit
) : ViewModel() {

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.preferencesFlow,
        repository.observeAllSubjects()
    ) { prefs, subjects ->
        SettingsUiState(
            preferences = prefs,
            allSubjects = subjects
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    // --- Theme Studio & Wallpaper ---
    fun selectThemePreset(preset: ThemePreset) {
        viewModelScope.launch {
            preferencesRepository.updateTheme { current ->
                val pairedWallpaper = if (current.wallpaperType == WallpaperType.CUSTOM_IMAGE) {
                    WallpaperType.CUSTOM_IMAGE
                } else {
                    when (preset) {
                        ThemePreset.LAVENDER_STAR -> WallpaperType.LAVENDER_DREAM
                        ThemePreset.DEEP_FOCUS -> WallpaperType.AURORA
                        ThemePreset.WARM_PAPER -> WallpaperType.SUNSET_PAPER
                        ThemePreset.FOREST_CALM -> WallpaperType.BOTANICAL_MIST
                        ThemePreset.MATERIAL_YOU -> WallpaperType.NONE
                    }
                }
                current.copy(
                    preset = preset,
                    useCustomAccent = false,
                    wallpaperType = pairedWallpaper
                )
            }
            onRefreshWidget()
        }
    }

    fun setAppearanceMode(mode: AppearanceMode) {
        viewModelScope.launch {
            preferencesRepository.updateTheme { it.copy(appearanceMode = mode) }
            onRefreshWidget()
        }
    }

    fun setUseCustomAccent(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateTheme { it.copy(useCustomAccent = enabled) }
            onRefreshWidget()
        }
    }

    fun setCustomAccentArgb(argb: Long) {
        viewModelScope.launch {
            preferencesRepository.updateTheme { it.copy(useCustomAccent = true, customAccentArgb = argb) }
            onRefreshWidget()
        }
    }

    fun setTimerVisualStyle(style: TimerVisualStyle) {
        viewModelScope.launch {
            preferencesRepository.updateTheme { it.copy(timerVisualStyle = style) }
        }
    }

    fun setCardCornerStyle(style: CardCornerStyle) {
        viewModelScope.launch {
            preferencesRepository.updateTheme { it.copy(cardCornerStyle = style) }
        }
    }

    fun selectWallpaperType(type: WallpaperType) {
        viewModelScope.launch {
            preferencesRepository.updateTheme { it.copy(wallpaperType = type) }
        }
    }

    fun uploadCustomWallpaper(uri: Uri) {
        viewModelScope.launch {
            WallpaperStorage.saveFromUri(appContext, uri)
                .onSuccess { savedPath ->
                    preferencesRepository.updateTheme {
                        it.copy(
                            wallpaperType = WallpaperType.CUSTOM_IMAGE,
                            customWallpaperPath = savedPath
                        )
                    }
                    _messages.tryEmit("自定义壁纸已更换成功")
                }
                .onFailure { err ->
                    _messages.tryEmit("壁纸加载失败：${err.message ?: "请换一张图片重试"}")
                }
        }
    }

    fun clearCustomWallpaper() {
        viewModelScope.launch {
            WallpaperStorage.clear(appContext)
            preferencesRepository.updateTheme {
                it.copy(
                    wallpaperType = WallpaperType.LAVENDER_DREAM,
                    customWallpaperPath = ""
                )
            }
            _messages.tryEmit("已移除自定义壁纸")
        }
    }

    fun setWallpaperDimAlpha(alpha: Float) {
        viewModelScope.launch {
            preferencesRepository.updateTheme { it.copy(wallpaperDimAlpha = alpha.coerceIn(0f, 0.85f)) }
        }
    }

    fun setWallpaperBlurDp(blur: Float) {
        viewModelScope.launch {
            preferencesRepository.updateTheme { it.copy(wallpaperBlurDp = blur.coerceIn(0f, 24f)) }
        }
    }

    fun setCardTransparency(alpha: Float) {
        viewModelScope.launch {
            preferencesRepository.updateTheme { it.copy(cardTransparency = alpha.coerceIn(0.5f, 1f)) }
        }
    }

    // --- Subjects ---
    fun addSubject(name: String, colorArgb: Long, iconKey: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.addSubject(name, colorArgb, iconKey)
            _messages.tryEmit("已添加科目「${name.trim()}」")
        }
    }

    fun updateSubject(subject: SubjectEntity) {
        if (subject.name.isBlank()) return
        viewModelScope.launch {
            repository.updateSubject(subject)
            if (timerController.state.value.subjectId == subject.id) {
                timerController.selectSubject(subject.id, subject.name.trim())
            }
            _messages.tryEmit("已更新科目「${subject.name.trim()}」")
        }
    }

    fun setSubjectArchived(subject: SubjectEntity, archived: Boolean) {
        viewModelScope.launch {
            repository.setSubjectArchived(subject.id, archived)
            _messages.tryEmit(if (archived) "已归档「${subject.name}」（历史记录仍保留）" else "已恢复「${subject.name}」")
        }
    }

    suspend fun countSessionsForSubject(subjectId: Long): Int =
        repository.countSessionsForSubject(subjectId)

    fun deleteSubject(subject: SubjectEntity) {
        viewModelScope.launch {
            timerController.discardIfSubjectMatches(subject.id)
            repository.deleteSubjectAndSessions(subject.id)
            _messages.tryEmit("已删除科目「${subject.name}」")
        }
    }

    // --- Countdowns ---
    fun upsertCountdown(item: CountdownItem) {
        if (item.title.isBlank()) return
        viewModelScope.launch {
            preferencesRepository.upsertCountdown(item)
            _messages.tryEmit("已保存倒计时「${item.title.trim()}」")
        }
    }

    fun deleteCountdown(id: String) {
        viewModelScope.launch {
            preferencesRepository.deleteCountdown(id)
            _messages.tryEmit("已删除倒计时")
        }
    }

    // --- Goal & Pomodoro ---
    fun setDailyGoalMinutes(minutes: Int) {
        viewModelScope.launch {
            preferencesRepository.setDailyGoalMinutes(minutes)
            onRefreshWidget()
        }
    }

    fun updatePomodoro(config: PomodoroConfig) {
        viewModelScope.launch {
            preferencesRepository.updatePomodoro(config)
        }
    }

    // --- Daily Reminder ---
    fun updateReminder(config: ReminderConfig) {
        viewModelScope.launch {
            preferencesRepository.updateReminder(config)
            DailyReminderScheduler.sync(appContext, config)
            if (config.enabled) {
                _messages.tryEmit(String.format("已开启每日 %02d:%02d 学习提醒", config.hour, config.minute))
            } else {
                _messages.tryEmit("已关闭每日学习提醒")
            }
        }
    }

    // --- Backup & Export ---
    suspend fun generateJsonBackup(): String {
        val subjects = repository.getAllSubjectsOnce()
        val sessions = repository.getAllSessionsOnce()
        val prefs = preferencesRepository.getPreferencesOnce()
        return BackupManager.exportToJson(subjects, sessions, prefs)
    }

    suspend fun generateCsvExport(): String {
        val sessions = repository.getAllSessionsWithSubjectOnce()
        return BackupManager.exportToCsv(sessions)
    }

    fun parseBackupJson(raw: String): Result<ParsedBackup> = BackupManager.parseFromJson(raw)

    fun importBackup(parsed: ParsedBackup, replaceAll: Boolean) {
        viewModelScope.launch {
            runCatching {
                if (replaceAll) {
                    repository.replaceAllData(parsed.subjects, parsed.sessions)
                    parsed.preferences?.let { prefs ->
                        preferencesRepository.setDailyGoalMinutes(prefs.dailyGoalMinutes)
                        preferencesRepository.updatePomodoro(prefs.pomodoro)
                        preferencesRepository.updateTheme { prefs.theme }
                        preferencesRepository.updateReminder(prefs.reminder)
                        preferencesRepository.saveCountdowns(prefs.countdowns)
                        DailyReminderScheduler.sync(appContext, prefs.reminder)
                    }
                    _messages.tryEmit("已覆盖恢复 ${parsed.subjects.size} 个科目与 ${parsed.sessions.size} 条学习记录")
                } else {
                    val (addedSubjects, addedSessions) = repository.mergeData(parsed.subjects, parsed.sessions)
                    _messages.tryEmit("合并导入成功：新增 $addedSubjects 个科目、$addedSessions 条学习记录")
                }
            }.onFailure { err ->
                _messages.tryEmit("导入失败：${err.message ?: "未知错误"}")
            }
        }
    }

    fun notifyMessage(text: String) {
        _messages.tryEmit(text)
    }

    class Factory(
        private val appContext: Context,
        private val repository: StudyRepository,
        private val preferencesRepository: UserPreferencesRepository,
        private val timerController: TimerController,
        private val onRefreshWidget: suspend () -> Unit
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(appContext, repository, preferencesRepository, timerController, onRefreshWidget) as T
        }
    }
}
