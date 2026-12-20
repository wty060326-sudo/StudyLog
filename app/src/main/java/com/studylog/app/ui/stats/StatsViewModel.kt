package com.studylog.app.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.studylog.app.data.preferences.UserPreferencesRepository
import com.studylog.app.data.repository.StudyRepository
import com.studylog.app.domain.HeatmapDayCell
import com.studylog.app.domain.PeriodStatsResult
import com.studylog.app.domain.StatsPeriod
import com.studylog.app.domain.StreakInfo
import com.studylog.app.domain.StudyAnalyticsCalculator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class StatsUiState(
    val period: StatsPeriod = StatsPeriod.WEEK,
    val anchorDate: LocalDate = LocalDate.now(),
    val customStartDate: LocalDate = LocalDate.now().minusDays(6),
    val customEndDate: LocalDate = LocalDate.now(),
    val stats: PeriodStatsResult = StudyAnalyticsCalculator.calculatePeriodStats(
        period = StatsPeriod.WEEK,
        anchorDate = LocalDate.now(),
        sessions = emptyList(),
        dailyGoalMinutes = 120
    ),
    val streak: StreakInfo = StreakInfo(0, 0, false, 0),
    val heatmapColumns: List<List<HeatmapDayCell>> = emptyList(),
    val dailyGoalMinutes: Int = 120
)

private data class StatsQueryParams(
    val period: StatsPeriod,
    val anchorDate: LocalDate,
    val customStart: LocalDate,
    val customEnd: LocalDate
)

@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModel(
    private val repository: StudyRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val periodFlow = MutableStateFlow(StatsPeriod.WEEK)
    private val anchorDateFlow = MutableStateFlow(LocalDate.now())
    private val customEndFlow = MutableStateFlow(LocalDate.now())

    // Persisted custom start date: always restores the user's last picked start date across sessions
    private val customStartFlow = preferencesRepository.preferencesFlow
        .map { prefs ->
            prefs.customStatsStartEpochDay?.let { LocalDate.ofEpochDay(it) }
                ?: LocalDate.now().minusDays(6)
        }
        .distinctUntilChanged()

    private val queryParamsFlow = combine(
        periodFlow,
        anchorDateFlow,
        customStartFlow,
        customEndFlow
    ) { period, anchor, savedStart, selectedEnd ->
        val normalizedEnd = if (savedStart.isAfter(selectedEnd)) savedStart else selectedEnd
        StatsQueryParams(period, anchor, savedStart, normalizedEnd)
    }

    private val periodSessionsFlow = queryParamsFlow.flatMapLatest { params ->
        val (start, end) = StudyAnalyticsCalculator.dateRangeFor(
            period = params.period,
            anchorDate = params.anchorDate,
            customStart = params.customStart,
            customEnd = params.customEnd
        )
        repository.observeSessionsBetween(start, end)
    }

    val uiState: StateFlow<StatsUiState> = combine(
        queryParamsFlow,
        periodSessionsFlow,
        repository.observeAllDailyDurations(),
        preferencesRepository.preferencesFlow
    ) { params, sessions, allDaily, prefs ->
        val stats = StudyAnalyticsCalculator.calculatePeriodStats(
            period = params.period,
            anchorDate = params.anchorDate,
            sessions = sessions,
            dailyGoalMinutes = prefs.dailyGoalMinutes,
            customStart = params.customStart,
            customEnd = params.customEnd
        )
        val streak = StudyAnalyticsCalculator.calculateStreak(
            dailyDurations = allDaily,
            dailyGoalMinutes = prefs.dailyGoalMinutes
        )
        val heatmap = StudyAnalyticsCalculator.buildAnnualHeatmap(
            dailyDurations = allDaily,
            dailyGoalMinutes = prefs.dailyGoalMinutes
        )
        StatsUiState(
            period = params.period,
            anchorDate = params.anchorDate,
            customStartDate = params.customStart,
            customEndDate = params.customEnd,
            stats = stats,
            streak = streak,
            heatmapColumns = heatmap,
            dailyGoalMinutes = prefs.dailyGoalMinutes
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StatsUiState()
    )

    fun selectPeriod(period: StatsPeriod) {
        periodFlow.value = period
        if (period == StatsPeriod.CUSTOM) {
            // Refresh end date to today whenever entering custom view if it fell behind start
            val today = LocalDate.now()
            if (customEndFlow.value.isBefore(today)) {
                customEndFlow.value = today
            }
        }
    }

    fun shiftPeriod(delta: Long) {
        anchorDateFlow.value = when (periodFlow.value) {
            StatsPeriod.DAY -> anchorDateFlow.value.plusDays(delta)
            StatsPeriod.WEEK -> anchorDateFlow.value.plusWeeks(delta)
            StatsPeriod.MONTH -> anchorDateFlow.value.plusMonths(delta)
            StatsPeriod.CUSTOM -> anchorDateFlow.value
        }
    }

    fun resetToCurrent() {
        anchorDateFlow.value = LocalDate.now()
    }

    fun setCustomStartDate(start: LocalDate) {
        if (start.isAfter(customEndFlow.value)) {
            customEndFlow.value = start
        }
        viewModelScope.launch {
            preferencesRepository.setCustomStatsStartEpochDay(start.toEpochDay())
        }
    }

    fun setCustomEndDate(end: LocalDate) {
        customEndFlow.value = end
        val currentStart = uiState.value.customStartDate
        if (end.isBefore(currentStart)) {
            viewModelScope.launch {
                preferencesRepository.setCustomStatsStartEpochDay(end.toEpochDay())
            }
        }
    }

    class Factory(
        private val repository: StudyRepository,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StatsViewModel(repository, preferencesRepository) as T
        }
    }
}
