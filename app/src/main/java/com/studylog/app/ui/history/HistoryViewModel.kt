package com.studylog.app.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.studylog.app.data.local.entity.SessionMode
import com.studylog.app.data.local.entity.StudySessionEntity
import com.studylog.app.data.local.entity.StudySessionWithSubject
import com.studylog.app.data.local.entity.SubjectEntity
import com.studylog.app.data.preferences.UserPreferencesRepository
import com.studylog.app.data.repository.StudyRepository
import com.studylog.app.domain.StudyAnalyticsCalculator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

data class HistoryUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val weekDates: List<LocalDate> = emptyList(),
    val weekDailyTotals: Map<LocalDate, Long> = emptyMap(),
    val sessions: List<StudySessionWithSubject> = emptyList(),
    val dayTotalSeconds: Long = 0L,
    val dailyGoalMinutes: Int = 120,
    val currentStreakDays: Int = 0,
    val activeSubjects: List<SubjectEntity> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(
    private val repository: StudyRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val selectedDateFlow = MutableStateFlow(LocalDate.now())
    private var lastDeletedSession: StudySessionEntity? = null

    private val weekRangeFlow = selectedDateFlow.flatMapLatest { date ->
        val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val sunday = monday.plusDays(6)
        repository.observeDailyDurationsBetween(monday, sunday)
    }

    private val daySessionsFlow = selectedDateFlow.flatMapLatest { date ->
        repository.observeSessionsForDate(date)
    }

    private val allDailyAndSubjectsFlow = combine(
        repository.observeAllDailyDurations(),
        repository.observeActiveSubjects()
    ) { allDaily, subjects -> allDaily to subjects }

    val uiState: StateFlow<HistoryUiState> = combine(
        selectedDateFlow,
        weekRangeFlow,
        daySessionsFlow,
        allDailyAndSubjectsFlow,
        preferencesRepository.preferencesFlow
    ) { date, weekDurations, sessions, (allDaily, subjects), prefs ->
        val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val weekDates = (0 until 7).map { monday.plusDays(it.toLong()) }
        val totalsMap = weekDurations.associate { LocalDate.ofEpochDay(it.dateEpochDay) to it.totalSeconds }
        val dayTotal = sessions.sumOf { it.session.durationSeconds }
        val streak = StudyAnalyticsCalculator.calculateStreak(
            dailyDurations = allDaily,
            dailyGoalMinutes = prefs.dailyGoalMinutes
        ).currentStreakDays

        HistoryUiState(
            selectedDate = date,
            weekDates = weekDates,
            weekDailyTotals = totalsMap,
            sessions = sessions,
            dayTotalSeconds = dayTotal,
            dailyGoalMinutes = prefs.dailyGoalMinutes,
            currentStreakDays = streak,
            activeSubjects = subjects
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HistoryUiState()
    )

    fun selectDate(date: LocalDate) {
        selectedDateFlow.value = date
    }

    fun shiftWeek(weeksDelta: Long) {
        selectedDateFlow.value = selectedDateFlow.value.plusWeeks(weeksDelta)
    }

    fun jumpToToday() {
        selectedDateFlow.value = LocalDate.now()
    }

    fun addManualSession(
        subjectId: Long,
        date: LocalDate,
        startTime: LocalTime,
        durationMinutes: Int,
        note: String
    ) {
        val safeMinutes = durationMinutes.coerceIn(1, 24 * 60)
        val zone = ZoneId.systemDefault()
        val startMillis = date.atTime(startTime).atZone(zone).toInstant().toEpochMilli()
        val durationSeconds = safeMinutes * 60L
        val endMillis = startMillis + durationSeconds * 1000L

        viewModelScope.launch {
            repository.recordSession(
                subjectId = subjectId,
                startTimeMillis = startMillis,
                endTimeMillis = endMillis,
                durationSeconds = durationSeconds,
                mode = SessionMode.MANUAL,
                note = note,
                zoneId = zone
            )
            selectedDateFlow.value = date
        }
    }

    fun updateExistingSession(
        original: StudySessionEntity,
        subjectId: Long,
        date: LocalDate,
        startTime: LocalTime,
        durationMinutes: Int,
        note: String
    ) {
        val safeMinutes = durationMinutes.coerceIn(1, 24 * 60)
        val zone = ZoneId.systemDefault()
        val startMillis = date.atTime(startTime).atZone(zone).toInstant().toEpochMilli()
        val durationSeconds = safeMinutes * 60L
        val endMillis = startMillis + durationSeconds * 1000L

        viewModelScope.launch {
            repository.updateSession(
                original.copy(
                    subjectId = subjectId,
                    startTimeMillis = startMillis,
                    endTimeMillis = endMillis,
                    durationSeconds = durationSeconds,
                    dateEpochDay = date.toEpochDay(),
                    note = note.trim()
                )
            )
        }
    }

    fun deleteSession(session: StudySessionEntity) {
        lastDeletedSession = session
        viewModelScope.launch {
            repository.deleteSession(session)
        }
    }

    fun undoLastDelete() {
        val session = lastDeletedSession ?: return
        lastDeletedSession = null
        viewModelScope.launch {
            repository.insertRawSession(session.copy(id = 0L))
        }
    }

    class Factory(
        private val repository: StudyRepository,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HistoryViewModel(repository, preferencesRepository) as T
        }
    }
}
