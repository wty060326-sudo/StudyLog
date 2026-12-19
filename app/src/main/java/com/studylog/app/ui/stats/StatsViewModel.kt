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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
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
    private val customRangeFlow = MutableStateFlow(LocalDate.now().minusDays(6) to LocalDate.now())

    private val queryParamsFlow = combine(
        periodFlow,
        anchorDateFlow,
        customRangeFlow
    ) { period, anchor, (customStart, customEnd) ->
        StatsQueryParams(period, anchor, customStart, customEnd)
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
        val currentEnd = customRangeFlow.value.second
        val normalizedEnd = if (start.isAfter(currentEnd)) start else currentEnd
        customRangeFlow.value = start to normalizedEnd
    }

    fun setCustomEndDate(end: LocalDate) {
        val currentStart = customRangeFlow.value.first
        val normalizedStart = if (end.isBefore(currentStart)) end else currentStart
        customRangeFlow.value = normalizedStart to end
    }

    fun setCustomRange(start: LocalDate, end: LocalDate) {
        customRangeFlow.value = if (start.isAfter(end)) end to start else start to end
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
