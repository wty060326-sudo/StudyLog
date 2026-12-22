package com.studylog.app.ui.focus

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.studylog.app.data.local.entity.SubjectEntity
import com.studylog.app.data.preferences.UserPreferencesRepository
import com.studylog.app.data.repository.StudyRepository
import com.studylog.app.domain.CountdownItem
import com.studylog.app.domain.StreakInfo
import com.studylog.app.domain.StudyAnalyticsCalculator
import com.studylog.app.service.TimerController
import com.studylog.app.service.TimerEvent
import com.studylog.app.service.TimerMode
import com.studylog.app.service.TimerState
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class FocusUiState(
    val timer: TimerState = TimerState(),
    val subjects: List<SubjectEntity> = emptyList(),
    val todaySubjectSeconds: Map<Long, Long> = emptyMap(),
    val selectedSubject: SubjectEntity? = null,
    val todayTotalSeconds: Long = 0L,
    val dailyGoalMinutes: Int = 120,
    val streak: StreakInfo = StreakInfo(0, 0, false, 0),
    val pomodoroFocusMinutes: Int = 25,
    val pomodoroShortBreakMinutes: Int = 5,
    val pomodoroCyclesTarget: Int = 4,
    val countdowns: List<CountdownItem> = emptyList()
)

class FocusViewModel(
    private val repository: StudyRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val timerController: TimerController
) : ViewModel() {

    val events: SharedFlow<TimerEvent> = timerController.events

    private val todayFlow = combine(
        repository.observeTotalSecondsForDate(LocalDate.now()),
        repository.observeSubjectDurationsForDate(LocalDate.now()),
        repository.observeAllDailyDurations()
    ) { todaySeconds, subjectTuples, allDaily ->
        Triple(
            todaySeconds,
            subjectTuples.associate { it.subjectId to it.totalSeconds },
            allDaily
        )
    }

    val uiState: StateFlow<FocusUiState> = combine(
        timerController.state,
        repository.observeActiveSubjects(),
        todayFlow,
        preferencesRepository.preferencesFlow
    ) { timer, subjects, todayTriple, prefs ->
        val (todaySeconds, subjectSecondsMap, allDaily) = todayTriple
        val selected = when {
            timer.isActive -> subjects.find { it.id == timer.subjectId } ?: subjects.firstOrNull()
            prefs.selectedSubjectId > 0L -> subjects.find { it.id == prefs.selectedSubjectId } ?: subjects.firstOrNull()
            else -> subjects.firstOrNull()
        }

        val streak = StudyAnalyticsCalculator.calculateStreak(
            dailyDurations = allDaily,
            dailyGoalMinutes = prefs.dailyGoalMinutes
        )

        FocusUiState(
            timer = timer,
            subjects = subjects,
            todaySubjectSeconds = subjectSecondsMap,
            selectedSubject = selected,
            todayTotalSeconds = todaySeconds,
            dailyGoalMinutes = prefs.dailyGoalMinutes,
            streak = streak,
            pomodoroFocusMinutes = prefs.pomodoro.focusMinutes,
            pomodoroShortBreakMinutes = prefs.pomodoro.shortBreakMinutes,
            pomodoroCyclesTarget = prefs.pomodoro.cyclesBeforeLongBreak,
            countdowns = prefs.countdowns
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FocusUiState()
    )

    fun selectMode(mode: TimerMode) {
        timerController.selectMode(mode)
    }

    fun selectSubject(subject: SubjectEntity) {
        timerController.selectSubject(subject.id, subject.name)
        viewModelScope.launch {
            preferencesRepository.setSelectedSubjectId(subject.id)
        }
    }

    fun launchFocusForSubject(subject: SubjectEntity, mode: TimerMode, autoStart: Boolean = true) {
        viewModelScope.launch {
            preferencesRepository.setSelectedSubjectId(subject.id)
        }
        timerController.launchWithSubject(subject.id, subject.name, mode, autoStart)
    }

    fun quickAddSubject(name: String, colorArgb: Long, iconKey: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = repository.addSubject(name, colorArgb, iconKey)
            preferencesRepository.setSelectedSubjectId(id)
        }
    }

    fun updateSubject(subject: SubjectEntity) {
        if (subject.name.isBlank()) return
        viewModelScope.launch {
            repository.updateSubject(subject)
            if (timerController.state.value.subjectId == subject.id) {
                timerController.selectSubject(subject.id, subject.name.trim())
            }
        }
    }

    suspend fun countSessionsForSubject(subjectId: Long): Int =
        repository.countSessionsForSubject(subjectId)

    fun deleteSubject(subjectId: Long) {
        viewModelScope.launch {
            timerController.discardIfSubjectMatches(subjectId)
            repository.deleteSubjectAndSessions(subjectId)
        }
    }

    fun upsertCountdown(item: CountdownItem) {
        if (item.title.isBlank()) return
        viewModelScope.launch {
            preferencesRepository.upsertCountdown(item)
        }
    }

    fun deleteCountdown(id: String) {
        viewModelScope.launch {
            preferencesRepository.deleteCountdown(id)
        }
    }

    fun startOrResume() {
        val selected = uiState.value.selectedSubject
        if (selected != null) {
            timerController.start(selected.id, selected.name)
        } else {
            timerController.start()
        }
    }

    fun pause() = timerController.pause()

    fun startPendingBreak() = timerController.startPendingBreak()

    fun skipBreak() = timerController.skipBreak()

    fun finishAndSave(note: String = "") = timerController.finishAndSave(note)

    fun discard() = timerController.discard()

    class Factory(
        private val repository: StudyRepository,
        private val preferencesRepository: UserPreferencesRepository,
        private val timerController: TimerController
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FocusViewModel(repository, preferencesRepository, timerController) as T
        }
    }
}
