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
    fun crossMidnightSessionSplitsProportionallyAndConservesDuration() {
        // 23:30 -> 00:30 (half on Dec 19, half on Dec 20), with 40 minutes actual focus (pauses excluded)
        val start = LocalDateTime.of(2026, 12, 19, 23, 30).atZone(zone).toInstant().toEpochMilli()
        val end = LocalDateTime.of(2026, 12, 20, 0, 30).atZone(zone).toInstant().toEpochMilli()

        val result = SessionSplitter.splitByMidnight(
            subjectId = 2L,
            startTimeMillis = start,
            endTimeMillis = end,
            durationSeconds = 2400L,
            mode = SessionMode.STOPWATCH,
            zoneId = zone
        )

        assertEquals(2, result.size)
        assertEquals(LocalDate.of(2026, 12, 19).toEpochDay(), result[0].dateEpochDay)
        assertEquals(LocalDate.of(2026, 12, 20).toEpochDay(), result[1].dateEpochDay)
        assertEquals(1200L, result[0].durationSeconds)
        assertEquals(1200L, result[1].durationSeconds)
        assertEquals(2400L, result.sumOf { it.durationSeconds })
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
