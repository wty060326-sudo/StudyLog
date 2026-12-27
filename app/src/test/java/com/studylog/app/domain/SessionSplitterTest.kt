package com.studylog.app.domain

import com.studylog.app.data.local.entity.SessionMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class SessionSplitterTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    @Test
    fun sameDaySessionReturnsSingleSegment() {
        val start = LocalDateTime.of(2026, 12, 19, 14, 0).atZone(zone).toInstant().toEpochMilli()
        val end = LocalDateTime.of(2026, 12, 19, 15, 30).atZone(zone).toInstant().toEpochMilli()

        val result = SessionSplitter.splitByMidnight(
            subjectId = 1L,
            startTimeMillis = start,
            endTimeMillis = end,
            durationSeconds = 5400L,
            mode = SessionMode.STOPWATCH,
            note = "高数微积分",
            zoneId = zone
        )

        assertEquals(1, result.size)
        assertEquals(LocalDate.of(2026, 12, 19).toEpochDay(), result[0].dateEpochDay)
        assertEquals(5400L, result[0].durationSeconds)
        assertEquals("高数微积分", result[0].note)
    }

    @Test
    fun crossMidnightSessionStartedBeforeMidnightBelongsCompletelyToStartDay() {
        // Started at 23:30 on Dec 19, finished at 00:45 on Dec 20 -> entire session counts toward Dec 19
        val start = LocalDateTime.of(2026, 12, 19, 23, 30).atZone(zone).toInstant().toEpochMilli()
        val end = LocalDateTime.of(2026, 12, 20, 0, 45).atZone(zone).toInstant().toEpochMilli()

        val result = SessionSplitter.splitByMidnight(
            subjectId = 2L,
            startTimeMillis = start,
            endTimeMillis = end,
            durationSeconds = 4500L,
            mode = SessionMode.STOPWATCH,
            pomodoroCount = 1,
            note = "夜读刷题",
            zoneId = zone
        )

        assertEquals(1, result.size)
        assertEquals(LocalDate.of(2026, 12, 19).toEpochDay(), result[0].dateEpochDay)
        assertEquals(start, result[0].startTimeMillis)
        assertEquals(end, result[0].endTimeMillis)
        assertEquals(4500L, result[0].durationSeconds)
        assertEquals(1, result[0].pomodoroCount)
        assertEquals("夜读刷题", result[0].note)
    }

    @Test
    fun sessionStartedOneSecondBeforeMidnightStaysOnFirstDay() {
        val start = LocalDateTime.of(2026, 12, 19, 23, 59, 59).atZone(zone).toInstant().toEpochMilli()
        val end = LocalDateTime.of(2026, 12, 20, 1, 15, 0).atZone(zone).toInstant().toEpochMilli()

        val result = SessionSplitter.splitByMidnight(
            subjectId = 3L,
            startTimeMillis = start,
            endTimeMillis = end,
            durationSeconds = 4501L,
            mode = SessionMode.POMODORO,
            zoneId = zone
        )

        assertEquals(1, result.size)
        assertEquals(LocalDate.of(2026, 12, 19).toEpochDay(), result[0].dateEpochDay)
        assertEquals(4501L, result[0].durationSeconds)
    }

    @Test
    fun zeroDurationSessionReturnsEmpty() {
        val start = LocalDateTime.of(2026, 12, 19, 10, 0).atZone(zone).toInstant().toEpochMilli()
        val result = SessionSplitter.splitByMidnight(
            subjectId = 1L,
            startTimeMillis = start,
            endTimeMillis = start,
            durationSeconds = 0L,
            mode = SessionMode.MANUAL,
            zoneId = zone
        )
        assertTrue(result.isEmpty())
    }
}
