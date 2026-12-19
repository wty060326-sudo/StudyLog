package com.studylog.app.domain

import com.studylog.app.data.local.entity.DailyDurationTuple
import com.studylog.app.data.local.entity.StudySessionWithSubject
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

enum class StatsPeriod(val label: String) {
    DAY("日"),
    WEEK("周"),
    MONTH("月"),
    CUSTOM("自定义")
}

data class BarChartEntry(
    val label: String,
    val detailLabel: String,
    val seconds: Long,
    val isHighlighted: Boolean = false
)

data class SubjectBreakdownItem(
    val subjectId: Long,
    val subjectName: String,
    val colorArgb: Long,
    val iconKey: String,
    val totalSeconds: Long,
    val sessionCount: Int,
    val ratio: Float
)

data class StreakInfo(
    val currentStreakDays: Int,
    val longestStreakDays: Int,
    val todayMetGoal: Boolean,
    val totalActiveDays: Int
)

data class HeatmapDayCell(
    val date: LocalDate,
    val totalSeconds: Long,
    val intensityLevel: Int // 0..4
)

data class PeriodStatsResult(
    val period: StatsPeriod,
    val rangeTitle: String,
    val chartTitle: String = "",
    val totalSeconds: Long,
    val dailyAverageSeconds: Long,
    val activeDays: Int,
    val totalDaysInPeriod: Int,
    val goalMetDays: Int,
    val sessionCount: Int,
    val bars: List<BarChartEntry>,
    val goalLineSeconds: Long?, // Null for hourly / aggregated multi-day bucket views
    val subjectBreakdown: List<SubjectBreakdownItem>
)

object StudyAnalyticsCalculator {

    private val shortDateFmt = DateTimeFormatter.ofPattern("M/d")
    private val fullDateFmt = DateTimeFormatter.ofPattern("yyyy年M月d日")
    private val monthFmt = DateTimeFormatter.ofPattern("yyyy年M月")

    fun dateRangeFor(
        period: StatsPeriod,
        anchorDate: LocalDate,
        customStart: LocalDate = anchorDate.minusDays(6),
        customEnd: LocalDate = anchorDate
    ): Pair<LocalDate, LocalDate> {
        return when (period) {
            StatsPeriod.DAY -> anchorDate to anchorDate
            StatsPeriod.WEEK -> {
                val start = anchorDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val end = start.plusDays(6)
                start to end
            }
            StatsPeriod.MONTH -> {
                val ym = YearMonth.from(anchorDate)
                ym.atDay(1) to ym.atEndOfMonth()
            }
            StatsPeriod.CUSTOM -> {
                if (customStart.isAfter(customEnd)) customEnd to customStart else customStart to customEnd
            }
        }
    }

    fun calculatePeriodStats(
        period: StatsPeriod,
        anchorDate: LocalDate,
        sessions: List<StudySessionWithSubject>,
        dailyGoalMinutes: Int,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        customStart: LocalDate = anchorDate.minusDays(6),
        customEnd: LocalDate = anchorDate
    ): PeriodStatsResult {
        val (startDate, endDate) = dateRangeFor(period, anchorDate, customStart, customEnd)
        val goalSeconds = dailyGoalMinutes.coerceAtLeast(1) * 60L

        val totalSeconds = sessions.sumOf { it.session.durationSeconds }
        val dailyTotals = sessions.groupBy { LocalDate.ofEpochDay(it.session.dateEpochDay) }
            .mapValues { (_, list) -> list.sumOf { it.session.durationSeconds } }

        val activeDays = dailyTotals.count { it.value > 0L }
        val goalMetDays = dailyTotals.count { it.value >= goalSeconds }

        val bars: List<BarChartEntry>
        val totalDays: Int
        val rangeTitle: String
        val chartTitle: String
        val goalLineSeconds: Long?

        when (period) {
            StatsPeriod.DAY -> {
                totalDays = 1
                rangeTitle = anchorDate.format(fullDateFmt)
                chartTitle = "今日时段分布"
                goalLineSeconds = null
                bars = buildHourlyBars(anchorDate, sessions, today, zoneId)
            }

            StatsPeriod.WEEK -> {
                totalDays = 7
                rangeTitle = "${startDate.format(shortDateFmt)} - ${endDate.format(shortDateFmt)}"
                chartTitle = "本周每日时长"
                goalLineSeconds = goalSeconds
                val weekdayNames = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
                bars = (0 until 7).map { offset ->
                    val d = startDate.plusDays(offset.toLong())
                    BarChartEntry(
                        label = weekdayNames[offset],
                        detailLabel = "${d.format(shortDateFmt)} (${weekdayNames[offset]})",
                        seconds = dailyTotals[d] ?: 0L,
                        isHighlighted = d == today
                    )
                }
            }

            StatsPeriod.MONTH -> {
                val ym = YearMonth.from(anchorDate)
                totalDays = ym.lengthOfMonth()
                rangeTitle = anchorDate.format(monthFmt)
                chartTitle = "本月学习趋势"
                goalLineSeconds = goalSeconds
                bars = (1..totalDays).map { dayOfMonth ->
                    val d = ym.atDay(dayOfMonth)
                    val showLast = dayOfMonth == totalDays && (totalDays - 25 >= 3)
                    val label = when {
                        dayOfMonth == 1 -> "1日"
                        dayOfMonth in listOf(5, 10, 15, 20, 25) -> "${dayOfMonth}日"
                        showLast -> "${dayOfMonth}日"
                        else -> ""
                    }
                    BarChartEntry(
                        label = label,
                        detailLabel = d.format(fullDateFmt),
                        seconds = dailyTotals[d] ?: 0L,
                        isHighlighted = d == today
                    )
                }
            }

            StatsPeriod.CUSTOM -> {
                totalDays = (endDate.toEpochDay() - startDate.toEpochDay() + 1L).toInt().coerceAtLeast(1)
                rangeTitle = if (startDate.year == endDate.year) {
                    "${startDate.format(fullDateFmt)} - ${endDate.format(shortDateFmt)}"
                } else {
                    "${startDate.format(fullDateFmt)} - ${endDate.format(fullDateFmt)}"
                }
                when {
                    totalDays == 1 -> {
                        chartTitle = "当日时段分布"
                        goalLineSeconds = null
                        bars = buildHourlyBars(startDate, sessions, today, zoneId)
                    }
                    totalDays <= 45 -> {
                        chartTitle = "每日学习趋势（共 ${totalDays} 天）"
                        goalLineSeconds = goalSeconds
                        val step = when {
                            totalDays <= 7 -> 1
                            totalDays <= 14 -> 2
                            totalDays <= 24 -> 4
                            else -> 6
                        }
                        bars = (0 until totalDays).map { offset ->
                            val d = startDate.plusDays(offset.toLong())
                            val isEdge = offset == 0 || offset == totalDays - 1
                            val isTick = offset % step == 0 && (totalDays - 1 - offset >= (step / 2).coerceAtLeast(1))
                            val label = if (isEdge || isTick) d.format(shortDateFmt) else ""
                            BarChartEntry(
                                label = label,
                                detailLabel = d.format(fullDateFmt),
                                seconds = dailyTotals[d] ?: 0L,
                                isHighlighted = d == today
                            )
                        }
                    }
                    totalDays <= 180 -> {
                        chartTitle = "每周学习汇总（共 ${totalDays} 天）"
                        goalLineSeconds = null
                        val weekBars = mutableListOf<BarChartEntry>()
                        var cursor = startDate
                        while (!cursor.isAfter(endDate)) {
                            val bucketEnd = minOf(cursor.plusDays(6), endDate)
                            var sum = 0L
                            var dayIter = cursor
                            while (!dayIter.isAfter(bucketEnd)) {
                                sum += dailyTotals[dayIter] ?: 0L
                                dayIter = dayIter.plusDays(1)
                            }
                            weekBars += BarChartEntry(
                                label = "",
                                detailLabel = "${cursor.format(shortDateFmt)} - ${bucketEnd.format(shortDateFmt)}",
                                seconds = sum,
                                isHighlighted = !today.isBefore(cursor) && !today.isAfter(bucketEnd)
                            )
                            cursor = bucketEnd.plusDays(1)
                        }
                        val tickStep = (weekBars.size / 5).coerceAtLeast(1)
                        bars = weekBars.mapIndexed { idx, entry ->
                            val show = idx == 0 || idx == weekBars.lastIndex || idx % tickStep == 0
                            if (show) entry.copy(label = entry.detailLabel.substringBefore(" -")) else entry
                        }
                    }
                    else -> {
                        chartTitle = "每月学习汇总（共 ${totalDays} 天）"
                        goalLineSeconds = null
                        val monthBars = mutableListOf<BarChartEntry>()
                        var ymCursor = YearMonth.from(startDate)
                        val ymEnd = YearMonth.from(endDate)
                        while (!ymCursor.isAfter(ymEnd)) {
                            val bStart = maxOf(startDate, ymCursor.atDay(1))
                            val bEnd = minOf(endDate, ymCursor.atEndOfMonth())
                            var sum = 0L
                            var dayIter = bStart
                            while (!dayIter.isAfter(bEnd)) {
                                sum += dailyTotals[dayIter] ?: 0L
                                dayIter = dayIter.plusDays(1)
                            }
                            val lbl = if (ymCursor.monthValue == 1) "${ymCursor.year % 100}/${ymCursor.monthValue}月" else "${ymCursor.monthValue}月"
                            monthBars += BarChartEntry(
                                label = lbl,
                                detailLabel = ymCursor.atDay(1).format(monthFmt),
                                seconds = sum,
                                isHighlighted = YearMonth.from(today) == ymCursor
                            )
                            ymCursor = ymCursor.plusMonths(1)
                        }
                        bars = monthBars
                    }
                }
            }
        }

        val elapsedDaysInPeriod = when {
            endDate.isBefore(today) -> totalDays
            startDate.isAfter(today) -> totalDays
            else -> (today.toEpochDay() - startDate.toEpochDay() + 1).toInt().coerceIn(1, totalDays)
        }
        val dailyAverage = if (elapsedDaysInPeriod > 0) totalSeconds / elapsedDaysInPeriod else 0L

        val subjectBreakdown = sessions
            .groupBy { it.subject }
            .map { (subject, list) ->
                val subSec = list.sumOf { it.session.durationSeconds }
                SubjectBreakdownItem(
                    subjectId = subject.id,
                    subjectName = subject.name,
                    colorArgb = subject.colorArgb,
                    iconKey = subject.iconKey,
                    totalSeconds = subSec,
                    sessionCount = list.size,
                    ratio = if (totalSeconds > 0L) subSec.toFloat() / totalSeconds.toFloat() else 0f
                )
            }
            .sortedByDescending { it.totalSeconds }

        return PeriodStatsResult(
            period = period,
            rangeTitle = rangeTitle,
            chartTitle = chartTitle,
            totalSeconds = totalSeconds,
            dailyAverageSeconds = dailyAverage,
            activeDays = activeDays,
            totalDaysInPeriod = totalDays,
            goalMetDays = goalMetDays,
            sessionCount = sessions.size,
            bars = bars,
            goalLineSeconds = goalLineSeconds,
            subjectBreakdown = subjectBreakdown
        )
    }

    private fun buildHourlyBars(
        date: LocalDate,
        sessions: List<StudySessionWithSubject>,
        today: LocalDate,
        zoneId: ZoneId
    ): List<BarChartEntry> {
        val hourBuckets = LongArray(24)
        for (item in sessions) {
            val hour = Instant.ofEpochMilli(item.session.startTimeMillis)
                .atZone(zoneId)
                .hour
                .coerceIn(0, 23)
            hourBuckets[hour] += item.session.durationSeconds
        }
        return (0 until 24).map { h ->
            val label = when (h) {
                0, 4, 8, 12, 16, 20 -> "${h}时"
                else -> ""
            }
            BarChartEntry(
                label = label,
                detailLabel = String.format("%02d:00 - %02d:59", h, h),
                seconds = hourBuckets[h],
                isHighlighted = date == today && hourBuckets[h] > 0L
            )
        }
    }

    /**
     * Calculates study streak. A day counts as active if studied >= [minThresholdSeconds]
     * (default 60s so meaningful study sessions maintain momentum; goal-met flag uses dailyGoalMinutes).
     */
    fun calculateStreak(
        dailyDurations: List<DailyDurationTuple>,
        dailyGoalMinutes: Int,
        today: LocalDate = LocalDate.now(),
        minThresholdSeconds: Long = 60L
    ): StreakInfo {
        val dayMap = dailyDurations.associate { it.dateEpochDay to it.totalSeconds }
        val activeDays = dayMap.filterValues { it >= minThresholdSeconds }.keys.sorted()
        val todayEpoch = today.toEpochDay()
        val todaySeconds = dayMap[todayEpoch] ?: 0L
        val todayMetGoal = todaySeconds >= dailyGoalMinutes.coerceAtLeast(1) * 60L

        if (activeDays.isEmpty()) {
            return StreakInfo(
                currentStreakDays = 0,
                longestStreakDays = 0,
                todayMetGoal = todayMetGoal,
                totalActiveDays = 0
            )
        }

        // Longest streak across all history
        var longest = 1
        var run = 1
        for (i in 1 until activeDays.size) {
            if (activeDays[i] == activeDays[i - 1] + 1L) {
                run++
                if (run > longest) longest = run
            } else {
                run = 1
            }
        }

        // Current streak: start from today if active, else from yesterday if active
        val activeSet = activeDays.toHashSet()
        var cursor = when {
            todayEpoch in activeSet -> todayEpoch
            (todayEpoch - 1L) in activeSet -> todayEpoch - 1L
            else -> -1L
        }
        var current = 0
        while (cursor >= 0L && cursor in activeSet) {
            current++
            cursor--
        }

        return StreakInfo(
            currentStreakDays = current,
            longestStreakDays = longest,
            todayMetGoal = todayMetGoal,
            totalActiveDays = activeDays.size
        )
    }

    /**
     * Generates a 52-week (or 53-week aligned to Monday) GitHub-style study heatmap ending on [today].
     * Returns columns (weeks), each containing 7 days (Mon..Sun).
     */
    fun buildAnnualHeatmap(
        dailyDurations: List<DailyDurationTuple>,
        dailyGoalMinutes: Int,
        today: LocalDate = LocalDate.now(),
        weeks: Int = 52
    ): List<List<HeatmapDayCell>> {
        val goalSeconds = dailyGoalMinutes.coerceAtLeast(1) * 60L
        val map = dailyDurations.associate { it.dateEpochDay to it.totalSeconds }

        val endOfCurrentWeek = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
        val startMonday = endOfCurrentWeek.minusWeeks((weeks - 1).toLong())
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

        val columns = mutableListOf<List<HeatmapDayCell>>()
        var weekStart = startMonday
        while (!weekStart.isAfter(endOfCurrentWeek)) {
            val weekCells = (0 until 7).map { dayOffset ->
                val date = weekStart.plusDays(dayOffset.toLong())
                val seconds = if (date.isAfter(today)) 0L else (map[date.toEpochDay()] ?: 0L)
                val level = computeHeatmapLevel(seconds, goalSeconds)
                HeatmapDayCell(date = date, totalSeconds = seconds, intensityLevel = level)
            }
            columns += weekCells
            weekStart = weekStart.plusWeeks(1)
        }
        return columns
    }

    fun computeHeatmapLevel(seconds: Long, goalSeconds: Long): Int {
        if (seconds <= 0L) return 0
        val ratio = seconds.toDouble() / goalSeconds.coerceAtLeast(60L).toDouble()
        return when {
            ratio < 0.25 -> 1
            ratio < 0.60 -> 2
            ratio < 1.00 -> 3
            else -> 4
        }
    }
}
