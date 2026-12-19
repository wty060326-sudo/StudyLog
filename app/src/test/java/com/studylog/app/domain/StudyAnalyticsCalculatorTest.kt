package com.studylog.app.domain

import com.studylog.app.data.local.entity.DailyDurationTuple
import com.studylog.app.data.local.entity.SessionMode
import com.studylog.app.data.local.entity.StudySessionEntity
import com.studylog.app.data.local.entity.StudySessionWithSubject
import com.studylog.app.data.local.entity.SubjectEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class StudyAnalyticsCalculatorTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    @Test
    fun streakCountsTodayAndYesterdayContinuously() {
        val today = LocalDate.of(2026, 12, 19)
        val durations = listOf(
            // Old 4-day run
            DailyDurationTuple(today.minusDays(10).toEpochDay(), 3600L),
            DailyDurationTuple(today.minusDays(9).toEpochDay(), 3600L),
            DailyDurationTuple(today.minusDays(8).toEpochDay(), 3600L),
            DailyDurationTuple(today.minusDays(7).toEpochDay(), 3600L),
            // Current 3-day run ending today
            DailyDurationTuple(today.minusDays(2).toEpochDay(), 1800L),
            DailyDurationTuple(today.minusDays(1).toEpochDay(), 4200L),
            DailyDurationTuple(today.toEpochDay(), 7500L)
        )

        val streak = StudyAnalyticsCalculator.calculateStreak(
            dailyDurations = durations,
            dailyGoalMinutes = 120,
            today = today
        )

        assertEquals(3, streak.currentStreakDays)
        assertEquals(4, streak.longestStreakDays)
        assertTrue(streak.todayMetGoal)
        assertEquals(7, streak.totalActiveDays)
    }

    @Test
    fun streakPreservesYesterdayIfTodayNotStudiedYet() {
        val today = LocalDate.of(2026, 12, 19)
        val durations = listOf(
            DailyDurationTuple(today.minusDays(2).toEpochDay(), 1800L),
            DailyDurationTuple(today.minusDays(1).toEpochDay(), 1800L)
        )

        val streak = StudyAnalyticsCalculator.calculateStreak(
            dailyDurations = durations,
            dailyGoalMinutes = 120,
            today = today
        )

        assertEquals(2, streak.currentStreakDays)
        assertFalse(streak.todayMetGoal)
    }

    @Test
    fun weeklyStatsComputesBarsAndSubjectBreakdownAccurately() {
        val today = LocalDate.of(2026, 12, 19) // Saturday
        val monday = LocalDate.of(2026, 12, 14)

        val math = SubjectEntity(1, "数学", 0xFFF59E0B, "math")
        val code = SubjectEntity(2, "编程", 0xFF8B5CF6, "code")

        val s1Start = LocalDateTime.of(2026, 12, 14, 9, 0).atZone(zone).toInstant().toEpochMilli()
        val s2Start = LocalDateTime.of(2026, 12, 19, 15, 0).atZone(zone).toInstant().toEpochMilli()

        val sessions = listOf(
            StudySessionWithSubject(
                session = StudySessionEntity(1, 1, s1Start, s1Start + 3600_000L, 3600L, monday.toEpochDay(), SessionMode.STOPWATCH),
                subject = math
            ),
            StudySessionWithSubject(
                session = StudySessionEntity(2, 2, s2Start, s2Start + 7200_000L, 7200L, today.toEpochDay(), SessionMode.POMODORO),
                subject = code
            )
        )

        val stats = StudyAnalyticsCalculator.calculatePeriodStats(
            period = StatsPeriod.WEEK,
            anchorDate = today,
            sessions = sessions,
            dailyGoalMinutes = 120,
            today = today,
            zoneId = zone
        )

        assertEquals(7, stats.bars.size)
        assertEquals(10800L, stats.totalSeconds)
        assertEquals(2, stats.activeDays)
        assertEquals(1, stats.goalMetDays) // only Saturday reached 120min (7200s)
        assertEquals(2, stats.subjectBreakdown.size)
        assertEquals("编程", stats.subjectBreakdown[0].subjectName)
        assertEquals(2f / 3f, stats.subjectBreakdown[0].ratio, 0.001f)
    }

    @Test
    fun annualHeatmapGenerates52ColumnsWithValidIntensityLevels() {
        val today = LocalDate.of(2026, 12, 19)
        val durations = listOf(
            DailyDurationTuple(today.toEpochDay(), 7200L), // 100% of 120m -> level 4
            DailyDurationTuple(today.minusDays(1).toEpochDay(), 1200L) // 16.6% -> level 1
        )

        val columns = StudyAnalyticsCalculator.buildAnnualHeatmap(
            dailyDurations = durations,
            dailyGoalMinutes = 120,
            today = today,
            weeks = 52
        )

        assertEquals(52, columns.size)
        assertTrue(columns.all { it.size == 7 })

        val allCells = columns.flatten()
        val todayCell = allCells.first { it.date == today }
        val yesterdayCell = allCells.first { it.date == today.minusDays(1) }

        assertEquals(4, todayCell.intensityLevel)
        assertEquals(1, yesterdayCell.intensityLevel)
    }

    @Test
    fun dayStatsOmits23HourLabelAndCustomRangeAggregatesCorrectly() {
        val start = LocalDate.of(2026, 12, 10)
        val end = LocalDate.of(2026, 12, 19)
        val subject = SubjectEntity(1, "专业核心", 0xFF7C4DFF, "banner_anime_night")
        val s1Start = LocalDateTime.of(2026, 12, 19, 20, 0).atZone(zone).toInstant().toEpochMilli()
        val s2Start = LocalDateTime.of(2026, 12, 12, 10, 0).atZone(zone).toInstant().toEpochMilli()

        val sessions = listOf(
            StudySessionWithSubject(
                StudySessionEntity(1, 1, s1Start, s1Start + 3600_000L, 3600L, end.toEpochDay(), SessionMode.STOPWATCH),
                subject
            ),
            StudySessionWithSubject(
                StudySessionEntity(2, 1, s2Start, s2Start + 5400_000L, 5400L, LocalDate.of(2026, 12, 12).toEpochDay(), SessionMode.POMODORO),
                subject
            )
        )

        val dayStats = StudyAnalyticsCalculator.calculatePeriodStats(
            period = StatsPeriod.DAY,
            anchorDate = end,
            sessions = listOf(sessions[0]),
            dailyGoalMinutes = 120,
            today = end,
            zoneId = zone
        )
        assertEquals(listOf("0时", "4时", "8时", "12时", "16时", "20时"), dayStats.bars.map { it.label }.filter { it.isNotBlank() })

        val customStats = StudyAnalyticsCalculator.calculatePeriodStats(
            period = StatsPeriod.CUSTOM,
            anchorDate = end,
            sessions = sessions,
            dailyGoalMinutes = 120,
            today = end,
            zoneId = zone,
            customStart = start,
            customEnd = end
        )
        assertEquals(10, customStats.totalDaysInPeriod)
        assertEquals(10, customStats.bars.size)
        assertEquals(9000L, customStats.totalSeconds)
        assertEquals(2, customStats.activeDays)
    }
}
